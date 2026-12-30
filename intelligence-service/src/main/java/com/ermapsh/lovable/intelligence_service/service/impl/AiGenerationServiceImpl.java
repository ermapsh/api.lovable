package com.ermapsh.lovable.intelligence_service.service.impl;

import com.ermapsh.lovable.common_lib.enums.ChatEventStatus;
import com.ermapsh.lovable.common_lib.enums.ChatEventType;
import com.ermapsh.lovable.common_lib.enums.MessageRole;
import com.ermapsh.lovable.common_lib.event.FileStoreRequestEvent;
import com.ermapsh.lovable.common_lib.security.AuthUtil;
import com.ermapsh.lovable.intelligence_service.chat.StreamResponse;
import com.ermapsh.lovable.intelligence_service.client.WorkspaceClient;
import com.ermapsh.lovable.intelligence_service.entity.ChatEvent;
import com.ermapsh.lovable.intelligence_service.entity.ChatMessage;
import com.ermapsh.lovable.intelligence_service.entity.ChatSession;
import com.ermapsh.lovable.intelligence_service.entity.ChatSessionId;
import com.ermapsh.lovable.intelligence_service.llm.CodeGenerationTools;
import com.ermapsh.lovable.intelligence_service.llm.FileTreeContextAdvisor;
import com.ermapsh.lovable.intelligence_service.llm.LlmResponseParser;
import com.ermapsh.lovable.intelligence_service.llm.PromptUtils;
import com.ermapsh.lovable.intelligence_service.repository.ChatEventRepository;
import com.ermapsh.lovable.intelligence_service.repository.ChatMessageRepository;
import com.ermapsh.lovable.intelligence_service.repository.ChatSessionRepository;
import com.ermapsh.lovable.intelligence_service.service.AiGenerationService;
import com.ermapsh.lovable.intelligence_service.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiGenerationServiceImpl implements AiGenerationService {

    private final ChatClient chatClient;
    private final AuthUtil authUtil;
    private final FileTreeContextAdvisor fileTreeContextAdvisor;
    private final ChatSessionRepository chatSessionRepository;
    private final LlmResponseParser llmResponseParser;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatEventRepository chatEventRepository;
    private final UsageService usageService;
    private final WorkspaceClient workspaceClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    @PreAuthorize("@security.canEditProject(#projectId)")
    public Flux<StreamResponse> streamResponse(String userMessage, Long projectId) {

        // usageService.checkDailyTokensUsage();

        Long userId = authUtil.getCurrentUserId();
        ChatSession chatSession = createChatSessionIfNotExists(projectId, userId);

        Map<String, Object> advisorParams = Map.of(
                "userId", userId,
                "projectId", projectId
        );

        StringBuilder fullResponseBuffer = new StringBuilder();
        Object bufferLock = new Object();
        CodeGenerationTools codeGenerationTools = new CodeGenerationTools(projectId, workspaceClient);

        AtomicLong startTime = new AtomicLong();
        AtomicLong endTime = new AtomicLong();
        AtomicReference<Usage> usageRef = new AtomicReference<>();
        AtomicBoolean finalized = new AtomicBoolean(false);

        return chatClient.prompt()
                .system(PromptUtils.codeGenerationSystemPrompt())
                .user(userMessage)
                .tools(codeGenerationTools)
                .advisors(spec -> spec
                        .params(advisorParams)
                        .advisors(fileTreeContextAdvisor)
                )
                .stream()
                .chatResponse()
                .doOnSubscribe(sub -> startTime.set(System.currentTimeMillis()))
                .doOnNext(response -> {
                    if (response == null) {
                        return;
                    }

                    ChatResponseMetadata metadata = response.getMetadata();
                    if (metadata != null && metadata.getUsage() != null) {
                        Usage usage = metadata.getUsage();
                        Integer totalTokens = usage.getTotalTokens();
                        if (totalTokens != null && totalTokens > 0) {
                            usageRef.set(usage);
                        }
                    }

                    if (response.getResults() != null) {
                        response.getResults().forEach(result -> {
                            if (result.getOutput() != null) {
                                String text = result.getOutput().getText();
                                if (text != null && !text.isEmpty()) {
                                    synchronized (bufferLock) {
                                        fullResponseBuffer.append(text);
                                    }
                                }
                                log.debug("Tool calls for projectId {}: {}", projectId, result.getOutput().getToolCalls());
                            }
                        });
                    }
                })
                .doOnError(error ->
                        log.error("Error during streaming for projectId: {}", projectId, error)
                )
                .doFinally(signalType -> {
                    endTime.set(System.currentTimeMillis());

                    if (signalType == SignalType.ON_COMPLETE && finalized.compareAndSet(false, true)) {
                        long duration = Math.max(0L, (endTime.get() - startTime.get()) / 1000L);
                        String fullText;
                        synchronized (bufferLock) {
                            fullText = fullResponseBuffer.toString();
                        }
                        Usage usage = usageRef.get();

                        Schedulers.boundedElastic().schedule(() -> {
                            try {
                                finalizeChats(userMessage, chatSession, fullText, duration, usage, userId);
                            } catch (Exception ex) {
                                log.error("Failed to finalize chats for projectId: {}", projectId, ex);
                            }
                        });
                    }
                })
                .map(response -> {
                    if (response != null && response.getResults() != null && !response.getResults().isEmpty()) {
                        String text = response.getResult().getOutput().getText();
                        return new StreamResponse(text != null ? text : "");
                    }
                    return new StreamResponse("");
                });
    }

    private void finalizeChats(
            String userMessage,
            ChatSession chatSession,
            String fullText,
            Long duration,
            Usage usage,
            Long userId
    ) {
        Long projectId = chatSession.getId().getProjectId();
        Long sessionUserId = chatSession.getId().getUserId();

        Integer promptTokens = (usage != null) ? usage.getPromptTokens() : null;
        Integer completionTokens = (usage != null) ? usage.getCompletionTokens() : null;
        Integer totalTokens = (usage != null) ? usage.getTotalTokens() : null;

        if (totalTokens != null && totalTokens > 0) {
            usageService.recordTokenUsage(sessionUserId, totalTokens);
        }

        // Save the User message
        chatMessageRepository.save(
                ChatMessage.builder()
                        .chatSession(chatSession)
                        .role(MessageRole.USER)
                        .content(userMessage)
                        .tokensUsed(promptTokens)
                        .build()
        );

        ChatMessage assistantChatMessage = ChatMessage.builder()
                .role(MessageRole.ASSISTANT)
                .content(fullText)
                .chatSession(chatSession)
                .tokensUsed(completionTokens)
                .build();

        assistantChatMessage = chatMessageRepository.save(assistantChatMessage);

        List<ChatEvent> parsedEvents = llmResponseParser.parseChatEvents(fullText, assistantChatMessage);
        List<ChatEvent> chatEventList = new ArrayList<>(parsedEvents != null ? parsedEvents : List.of());

        for (int i = 0; i < chatEventList.size(); i++) {
            chatEventList.get(i).setSequenceOrder(i + 1);
        }

        chatEventList.addFirst(
                ChatEvent.builder()
                        .type(ChatEventType.THOUGHT)
                        .status(ChatEventStatus.CONFIRMED)
                        .chatMessage(assistantChatMessage)
                        .content("Thought for " + duration + "s")
                        .sequenceOrder(0)
                        .build()
        );

        List<ChatEvent> fileEditEvents = chatEventList.stream()
                .filter(e -> e.getType() == ChatEventType.FILE_EDIT)
                .peek(e -> {
                    if (e.getSagaId() == null) {
                        e.setSagaId(UUID.randomUUID().toString());
                    }
                })
                .toList();

        List<ChatEvent> savedEvents = chatEventRepository.saveAll(chatEventList);

        savedEvents.stream()
                .filter(e -> e.getType() == ChatEventType.FILE_EDIT)
                .forEach(e -> {
                    FileStoreRequestEvent fileStoreRequestEvent = new FileStoreRequestEvent(
                            projectId,
                            e.getSagaId(),
                            e.getFilePath(),
                            e.getContent(),
                            userId
                    );
                    log.info("Storage request event sent: {}", e.getFilePath());
                    kafkaTemplate.send("file-storage-request-event", "project-" + projectId, fileStoreRequestEvent);
                });
    }

    private ChatSession createChatSessionIfNotExists(Long projectId, Long userId) {
        ChatSessionId chatSessionId = new ChatSessionId(projectId, userId);
        ChatSession chatSession = chatSessionRepository.findById(chatSessionId).orElse(null);

        if (chatSession == null) {
            chatSession = ChatSession.builder()
                    .id(chatSessionId)
                    .build();

            chatSession = chatSessionRepository.save(chatSession);
        }
        return chatSession;
    }
}
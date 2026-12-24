package com.ermapsh.lovable.intelligence_service.service.impl;

import com.ermapsh.lovable.common_lib.security.AuthUtil;
import com.ermapsh.lovable.intelligence_service.chat.ChatResponse;
import com.ermapsh.lovable.intelligence_service.entity.ChatMessage;
import com.ermapsh.lovable.intelligence_service.entity.ChatSession;
import com.ermapsh.lovable.intelligence_service.entity.ChatSessionId;
import com.ermapsh.lovable.intelligence_service.mapper.ChatMapper;
import com.ermapsh.lovable.intelligence_service.repository.ChatMessageRepository;
import com.ermapsh.lovable.intelligence_service.repository.ChatSessionRepository;
import com.ermapsh.lovable.intelligence_service.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatServiceImpl implements ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final AuthUtil authUtil;
    private final ChatMapper chatMapper;

    @Override
    public List<ChatResponse> getProjectChatHistory(Long projectId) {
        Long userId = authUtil.getCurrentUserId();

        ChatSession chatSession = chatSessionRepository.getReferenceById(
                new ChatSessionId(projectId, userId)
        );

        List<ChatMessage> chatMessageList = chatMessageRepository.findByChatSession(chatSession);

        return chatMapper.fromListOfChatMessage(chatMessageList);
    }
}

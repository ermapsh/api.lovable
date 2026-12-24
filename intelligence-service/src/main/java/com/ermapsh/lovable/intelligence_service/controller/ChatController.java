package com.ermapsh.lovable.intelligence_service.controller;

import com.ermapsh.lovable.intelligence_service.chat.ChatRequest;
import com.ermapsh.lovable.intelligence_service.chat.ChatResponse;
import com.ermapsh.lovable.intelligence_service.chat.StreamResponse;
import com.ermapsh.lovable.intelligence_service.service.AiGenerationService;
import com.ermapsh.lovable.intelligence_service.service.ChatService;
import com.ermapsh.lovable.common_lib.dto.res.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/chat")
public class ChatController {

    private final AiGenerationService aiGenerationService;
    private final ChatService chatService;

    @PostMapping(
            value = "/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<ServerSentEvent<StreamResponse>> streamChat(
            @RequestBody ChatRequest request
    ) {
        return aiGenerationService
                .streamResponse(request.message(), request.projectId())
                .map(data -> ServerSentEvent.<StreamResponse>builder()
                        .data(data)
                        .build());
    }

    @GetMapping("/projects/{projectId}")
    public ResponseEntity<ApiResponse<List<ChatResponse>>> getChatHistory(
            @PathVariable Long projectId
    ) {
        List<ChatResponse> history =
                chatService.getProjectChatHistory(projectId);

        return ApiResponse.ok(
                "Chat history fetched successfully",
                history
        );
    }
}
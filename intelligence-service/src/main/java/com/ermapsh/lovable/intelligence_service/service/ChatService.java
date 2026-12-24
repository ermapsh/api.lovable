package com.ermapsh.lovable.intelligence_service.service;

import com.ermapsh.lovable.intelligence_service.chat.ChatResponse;

import java.util.List;

public interface ChatService {

    List<ChatResponse> getProjectChatHistory(Long projectId);
}

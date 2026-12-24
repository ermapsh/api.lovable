package com.ermapsh.lovable.intelligence_service.service;

import com.ermapsh.lovable.intelligence_service.chat.StreamResponse;
import reactor.core.publisher.Flux;

public interface AiGenerationService {
    Flux<StreamResponse> streamResponse(String message, Long projectId);
}

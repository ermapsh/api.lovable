package com.ermapsh.lovable.intelligence_service.repository;

import com.ermapsh.lovable.intelligence_service.entity.ChatSession;
import com.ermapsh.lovable.intelligence_service.entity.ChatSessionId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatSessionRepository extends JpaRepository<ChatSession, ChatSessionId> {
}

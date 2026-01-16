package com.cm.service;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.Map;
import java.util.stream.Stream;

/**
 * @author 31373
 */
public interface KnowledgeQaService {

    Stream<String> answerQuestionStream(Map<String, String> request, Long currentId);

    void saveChatHistory(Long currentId, String currentUserMessage, AssistantMessage assistantMessage);

    EmbeddingResponse text2embed(String text);

    Stream<String> toolStream(Map<String, String> request, Long currentId);
}

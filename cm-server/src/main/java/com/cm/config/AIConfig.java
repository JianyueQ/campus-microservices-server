package com.cm.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author 31373
 */
@Slf4j
@Configuration
public class AIConfig {

    @Bean
    public ChatClient chatClient(DeepSeekChatModel deepSeekChatModel, ToolCallbackProvider toolCallbackProvider) {
        log.info("初始化ChatClient");
        return ChatClient.builder(deepSeekChatModel).defaultToolCallbacks(toolCallbackProvider.getToolCallbacks()).build();
    }
}


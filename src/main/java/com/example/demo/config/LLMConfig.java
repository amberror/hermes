package com.example.demo.config;

import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LLMConfig {

    @Bean
    public GoogleGenAiChatOptions sqlLlmOptions() {

        return GoogleGenAiChatOptions.builder()
                .model(GoogleGenAiChatModel.ChatModel.GEMINI_3_FLASH_PREVIEW.value)
                .temperature(0.2)
                .thinkingLevel(GoogleGenAiThinkingLevel.LOW)
                .build();
    }

    @Bean
    public GoogleGenAiChatOptions dataInterpreterLlmOptions() {
        return GoogleGenAiChatOptions.builder()
                .model(GoogleGenAiChatModel.ChatModel.GEMINI_3_FLASH_PREVIEW.value)
                .temperature(0.7)
                .thinkingLevel(GoogleGenAiThinkingLevel.LOW)
                .build();
    }

}

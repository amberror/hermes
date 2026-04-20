package com.example.demo.service.impl;

import com.example.demo.service.ResultToTextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResultToTextServiceImpl implements ResultToTextService {

    private final GoogleGenAiChatOptions dataInterpreterLlmOptions;
    private final ChatModel chatModel;
    private final JsonMapper jsonMapper;

    @Override
    public String convertResultToText(final List<Map<String, Object>> result) {
        final ChatResponse response = this.call(jsonMapper.writeValueAsString(result));
        log.info("generated response {}", response.getResult());
        return response.getResult().getOutput().getText();
    }

    private ChatResponse call(String prompt) {
        return chatModel.call(new Prompt(prompt, dataInterpreterLlmOptions));
    }

}

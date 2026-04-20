package com.example.demo.service.impl;

import com.example.demo.domain.SchemaTableMapping;
import com.example.demo.exception.SqlSecurityException;
import com.example.demo.provider.ResourceProvider;
import com.example.demo.service.ResourceService;
import com.example.demo.service.TextToSQLService;
import com.example.demo.ulits.ResourceUtils;
import com.example.demo.validator.SqlValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TextToSQLServiceImpl implements TextToSQLService {

    private final GoogleGenAiChatOptions sqlLlmOptions;
    private final ChatModel chatModel;
    private final ResourceProvider resourceProvider;
    private final SqlValidator sqlValidator;
    private final ResourceService resourceService;
    
    @Value("${app.sql.max-retry-attempts}")
    private int maxRetryAttempts;

    @Override
    public String convertTextToSQL(String text, List<String> tablesContext) {
        boolean isValid = false;
        String sqlResult = this.call(text, tablesContext);
        int retries = maxRetryAttempts;
        List<String> validationMessages = List.of();
        
        do {
            try {
                validationMessages = sqlValidator.validate(sqlResult);
                if (!validationMessages.isEmpty()) {
                    throw new SqlSecurityException("SQL validation failed: " + validationMessages);
                }
                isValid = true;
            } catch (SqlSecurityException exception) {
                log.warn("SQL validation failed: {}", exception.getMessage());
                sqlResult = this.callWithValidation(sqlResult, tablesContext, validationMessages);
            }
        } while (!isValid && retries-- > 0);
        
        if (!isValid) {
            throw new SqlSecurityException("SQL validation failed after " + maxRetryAttempts + " retry attempts");
        }
        
        return sqlResult;
    }

    private String call(String text, List<String> tablesContext) {
        Message systemPrompt = this.buildSystemPrompt(tablesContext);

        Message userPrompt = new UserMessage("""
            Convert this natural language question into a SQL SELECT statement:
            %s
            """.formatted(text));

        final ChatResponse response = this.callSQLConverter(systemPrompt, userPrompt);
        String result = response.getResult().getOutput().getText().trim();

        log.info("generated response {}", result);

        // Handle CANNOT_ANSWER response
        if (result.equals("CANNOT_ANSWER")) {
            log.warn("LLM unable to answer query: {}", text);
            throw new IllegalArgumentException("The question cannot be answered from the available schema");
        }

        return result;
    }

    private String callWithValidation(String sql, List<String> tablesContext, List<String> validationMessages) {
        if (validationMessages.isEmpty()) {
            throw new IllegalArgumentException("Validation messages cannot be empty");
        }
        Message systemPrompt = this.buildSystemPrompt(tablesContext);
        Message userPrompt = new UserMessage("""
            SQL QUERY TO FIX:
            %s
            
            VALIDATION FEEDBACK:
            %s
            """.formatted(sql, String.join("\n", validationMessages)));

        final ChatResponse response = this.callSQLConverter(systemPrompt, userPrompt);
        String result = response.getResult().getOutput().getText().trim();
        log.info("generated response {}", result);

        return result;
    }

    private ChatResponse callSQLConverter(Message userPrompt, Message systemPrompt) {
        List<Message> messages = List.of(systemPrompt, userPrompt);
        Prompt prompt = new Prompt(messages, sqlLlmOptions);

        final ChatResponse response;
        try {
            response = chatModel.call(prompt);
        } catch (Exception e) {
            log.error("Error calling LLM", e);
            throw new RuntimeException("Error calling LLM", e);
        }

        return response;
    }


    private Message buildSystemPrompt(List<String> tablesContext) {
        List<SchemaTableMapping> schemaTableMapping = tablesContext.stream().map(SchemaTableMapping::new).toList();
        String databaseDescriptionJSON = resourceService.databaseDescriptionToJson(
                                                resourceService.getSchemaContextByTableNames(schemaTableMapping));
        String rulesResource = ResourceUtils.extractTextResourceContent(resourceProvider.rules());
        return new SystemMessage("""
            You are an expert SQL generator for a multi-tenant application.
            Your task is to convert natural language questions into safe, efficient SQL SELECT statements or fix provided SQL statement according to the validation feedback.
            AVAILABLE DATABASE SCHEMA:
            %s
            
            %s
            
            GENERATION GUIDELINES:
            - Generate ONLY a single SELECT statement
            - No explanations, markdown, or code fences
            - Prioritize readability and performance
            - Use proper column aliases for clarity
            - If the question cannot be answered, respond with exactly: CANNOT_ANSWER
            """.formatted(databaseDescriptionJSON, rulesResource));
    }

}
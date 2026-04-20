package com.example.demo.ulits;

import io.modelcontextprotocol.spec.McpSchema;

import java.util.stream.Collectors;

public class ResourceUtils {

    public static String extractTextResourceContent(McpSchema.ReadResourceResult resource) {
        return resource.contents().stream()
                .map(r -> (McpSchema.TextResourceContents) r)
                .map(McpSchema.TextResourceContents::text)
                .collect(Collectors.joining("\n"));
    }

}

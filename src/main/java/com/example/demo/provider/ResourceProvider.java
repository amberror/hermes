package com.example.demo.provider;

import com.example.demo.service.ResourceService;
import com.example.demo.ulits.ResourceUtils;
import io.modelcontextprotocol.spec.McpSchema.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ResourceProvider {

    @Value("${app.sql.max-rows}")
    private int maxRows;

    private final ResourceService resourceService;

    /**
     * Full human-readable schema — used by the SQL generation prompt
     * to understand table structure.
     */
    @McpResource(
            uri         = "schema://app/tables",
            name        = "Application schema",
            description = "Table definitions available for querying",
            mimeType    = "text/plain"
    )
    public ReadResourceResult schema() {
        return result("schema://app/tables", resourceService.getSchemaContextJson());
    }

    /**
     * Machine-readable list of whitelisted tables — the validator and
     * the generation prompt can both reference this to stay in sync.
     */
    @McpResource(
            uri         = "schema://app/restricted-tables",
            name        = "Restricted tables",
            description = "Comma-separated list of tables the LLM must not reference",
            mimeType    = "text/plain"
    )
    public ReadResourceResult restrictedTablesResource() {
        return result("schema://app/restricted-tables", String.join(",", resourceService.getRestrictedTables()));
    }

    /**
     * SQL generation rules as a standalone resource — referenced by
     * both the sql_generation prompt and the validator config.
     */
    @McpResource(
            uri         = "schema://app/rules",
            name        = "SQL generation rules",
            description = "Constraints the LLM must follow when producing SQL",
            mimeType    = "text/plain"
    )
    public ReadResourceResult rules() {
        String content = """
            SQL GENERATION RULES:
            1. Generate ONLY a single SELECT statement — no semicolons, no stacked queries.
            3. NEVER use: INSERT, UPDATE, DELETE, DROP, ALTER, CREATE, TRUNCATE
            4. NEVER use CTEs (WITH ...) or subqueries
            5. NEVER use tables with names : %s
            6. Do NOT add LIMIT — the system appends it automatically (max %d rows)
            7. Return ONLY raw SQL — no markdown, no explanations, no code fences
            8. Do NOT use schema_name.table_name.* for all columns select, list all columns explicitly like schema_name.table_name.column_name
            9. Use shema name always explicitly
            10. Do NOT use aliases for columns and tables
            11. If the question cannot be answered from the schema, return exactly: CANNOT_ANSWER
            """.formatted(ResourceUtils.extractTextResourceContent(this.restrictedTablesResource()), maxRows);

        return result("schema://app/rules", content);
    }

    private static ReadResourceResult result(String uri, String text) {
        return new ReadResourceResult(
                List.of(new TextResourceContents(uri, "text/plain", text))
        );
    }
}

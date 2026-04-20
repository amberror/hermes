package com.example.demo.config;

import com.example.demo.domain.schema.DatabaseDescription;
import com.example.demo.service.ResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class RAGConfig {

    private final EmbeddingModel embeddingModel;

    @Bean
    public VectorStore schemaVectorStore(ResourceService resourceService) {
        SimpleVectorStore store = SimpleVectorStore
                .builder(embeddingModel)
                .build();

        List<Document> documents = this.buildDocumentFromDBDescription(resourceService.getSchemaContext());
        store.add(documents);

        log.info("Schema vector store loaded with {} table documents", documents.size());
        return store;
    }

    private List<Document> buildDocumentFromDBDescription(DatabaseDescription databaseDescription) {
        List<Document> documents = new ArrayList<>();

        for (DatabaseDescription.Schema schema : databaseDescription.schemas) {
            for (DatabaseDescription.Table table : schema.tables) {

                String content = buildTableText(schema, table);

                Map<String, Object> metadata = Map.of(
                        "schema",    schema.name,
                        "table",     table.name,
                        "fullName",  schema.name + "." + table.name
                );

                documents.add(new Document(content, metadata));
            }
        }
        return documents;
    }

    private String buildTableText(DatabaseDescription.Schema schema, DatabaseDescription.Table table) {
        StringBuilder sb = new StringBuilder();

        sb.append("Table: ").append(schema.name).append(".").append(table.name)
                .append("\n");

        sb.append("Description: ").append(table.summary)
                .append("\n");

        sb.append("Columns:\n");
        for (DatabaseDescription.Column col : table.columns) {
            sb.append("  - ").append(col.name)
                    .append(" (").append(col.type).append("): ")
                    .append(col.meaning)
                    .append(" | aliases: ")
                    .append(col.name.replace("_", " "))
                    .append("\n");
        }

        sb.append("Relations:\n");
        for (DatabaseDescription.Relationship relation : table.relationships) {
            sb.append("  - ").append("{ ").append(relation.from).append(" -> ").append(relation.to).append(" }")
                    .append("\n");
        }

        return sb.toString();
    }

}

package com.example.demo.controller;

import com.example.demo.domain.SQLExecutionStatement;
import com.example.demo.domain.SchemaTableMapping;
import com.example.demo.dto.request.TextToSQLRequest;
import com.example.demo.enums.RoleEnum;
import com.example.demo.service.*;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.util.*;


@RestController
@RequestMapping("/api/text-to-sql")
@RequiredArgsConstructor
@Slf4j
public class TextToSQLController {

    private final TextToSQLService textToSQLService;
    private final DatabaseExecutorService databaseExecutorService;
    private final DatabaseGraphService databaseGraphService;
    private final RAGSearchService ragSearchService;


    @GetMapping("/visualize")
    public ResponseEntity<byte[]> visualizeGraph() {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            databaseGraphService.visualizeGraph(outputStream);
            return ResponseEntity.ok()
                    .header("Content-Type", "image/png")
                    .body(outputStream.toByteArray());
        } catch (Exception e) {
            log.error("Error visualizing graph", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/rag")
    public ResponseEntity<Map<String, Double>> ragSearch(@RequestBody TextToSQLRequest request,
                                                   @RequestParam Double threshold,
                                                   @RequestParam Integer topK) {
        return ResponseEntity.ok(ragSearchService.retrieveRelevantTableNamesAndScores(request.getQuestion(), topK, threshold));
    }


    @PostMapping("/preview")
    public ResponseEntity<Map<String, Object>> previewSQL(
            @RequestBody TextToSQLRequest request,
            @RequestParam Long userId,
            @RequestParam RoleEnum role) {
        
        try {
            log.info("Generating SQL preview for: {}", request.getQuestion());

            Map<String, Double> relevantTables = ragSearchService.retrieveRelevantTableNamesAndScores(request.getQuestion());
            List<SchemaTableMapping> schemaTableMappings = relevantTables.keySet().stream().map(SchemaTableMapping::new).toList();
            Set<String> ragRelationsAddon = databaseGraphService.getRagTablesRelationAddon(schemaTableMappings, role);
            Set<String> ragTablesWithRelationsAddon = new HashSet<>(relevantTables.keySet());
            ragTablesWithRelationsAddon.addAll(ragRelationsAddon);

            String sql = textToSQLService.convertTextToSQL(request.getQuestion(), ragTablesWithRelationsAddon.stream().toList());
            SQLExecutionStatement statement = databaseGraphService.getSqlStatementWithTempTablesDataRestrictionByUserId(sql, role);
            List<Map<String, Object>> data = databaseExecutorService.executeQuery(statement, new MapSqlParameterSource("userId", userId));
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "question", request.getQuestion(),
                "rag", relevantTables,
                "ragRelationsAddon", ragRelationsAddon,
                "sql", sql,
                    "data", data
            ));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        } catch (Exception e) {
            log.error("Error generating SQL preview", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }
}


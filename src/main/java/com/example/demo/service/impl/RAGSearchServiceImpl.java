package com.example.demo.service.impl;

import com.example.demo.service.RAGSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RAGSearchServiceImpl implements RAGSearchService {

    private final VectorStore schemaVectorStore;

    private static final Integer DEFAULT_TOP_K = 2;
    private static final Double DEFAULT_SIMILARITY_THRESHOLD = 0.5;

    @Override
    public List<String> retrieveRelevantSchemas(String userInput) {
        return retrieveRelevantSchemas(userInput, DEFAULT_TOP_K, DEFAULT_SIMILARITY_THRESHOLD);
    }

    @Override
    public List<String> retrieveRelevantSchemas(String userInput, Integer topK, Double threshold) {
        SearchRequest request = SearchRequest.builder()
                .query(userInput)
                .topK(topK)
                .similarityThreshold(threshold)
                .build();

        List<Document> matched = schemaVectorStore.similaritySearch(request);

        matched.forEach(doc -> {
            log.info("Match: {} score={}",
                    doc.getMetadata().get("fullName"),
                    doc.getScore()
            );
        });

        log.info("Input '{}' matched {} tables: {}",
                userInput,
                matched.size(),
                matched.stream()
                        .map(d -> (String) d.getMetadata().get("fullName"))
                        .toList()
        );

        return matched.stream()
                .map(Document::getText)
                .toList();
    }

    @Override
    public List<String> retrieveRelevantTableNames(String userInput) {
        return this.retrieveRelevantTableNames(userInput, DEFAULT_TOP_K, DEFAULT_SIMILARITY_THRESHOLD);
    }

    @Override
    public List<String> retrieveRelevantTableNames(String userInput, Integer topK, Double threshold) {
        SearchRequest request = SearchRequest.builder()
                .query(userInput)
                .topK(topK)
                .similarityThreshold(threshold)
                .build();

        return schemaVectorStore.similaritySearch(request).stream()
                .map(d -> (String) d.getMetadata().get("fullName"))
                .toList();
    }

    @Override
    public Map<String, Double> retrieveRelevantTableNamesAndScores(String userInput) {
        return this.retrieveRelevantTableNamesAndScores(userInput, DEFAULT_TOP_K, DEFAULT_SIMILARITY_THRESHOLD);
    }

    @Override
    public Map<String, Double> retrieveRelevantTableNamesAndScores(String userInput, Integer topK, Double threshold) {
        SearchRequest request = SearchRequest.builder()
                .query(userInput)
                .topK(topK)
                .similarityThreshold(threshold)
                .build();

        return schemaVectorStore.similaritySearch(request).stream()
                .sorted(Comparator.comparing(Document::getScore).reversed())
                .collect(Collectors.toMap(
                        d -> (String) d.getMetadata().get("fullName"),
                        Document::getScore,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }
}


package com.example.demo.service;

import java.util.List;
import java.util.Map;

public interface RAGSearchService {

    List<String> retrieveRelevantSchemas(String userInput);

    List<String> retrieveRelevantSchemas(String userInput, Integer topK, Double threshold);

    List<String> retrieveRelevantTableNames(String userInput);

    List<String> retrieveRelevantTableNames(String userInput, Integer topK, Double threshold);

    Map<String, Double> retrieveRelevantTableNamesAndScores(String userInput, Integer topK, Double threshold);

    Map<String, Double> retrieveRelevantTableNamesAndScores(String userInput);

}

package com.example.demo.service;

import com.example.demo.domain.SQLExecutionStatement;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.util.List;
import java.util.Map;

public interface DatabaseExecutorService {

    List<Map<String, Object>> executeQuery(SQLExecutionStatement statement, MapSqlParameterSource params);

}

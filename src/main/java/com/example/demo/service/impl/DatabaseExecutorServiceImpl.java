package com.example.demo.service.impl;

import com.example.demo.domain.SQLExecutionStatement;
import com.example.demo.service.DatabaseExecutorService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DatabaseExecutorServiceImpl implements DatabaseExecutorService {

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    @Override
    @Transactional
    public List<Map<String, Object>> executeQuery(SQLExecutionStatement statement, MapSqlParameterSource params) {
        if (statement == null) {
            throw new IllegalArgumentException("SQL execution statement cannot be null");
        }
        String sql = statement.toString();
        if (sql.isBlank()) {
            throw new IllegalArgumentException("SQL execution statement cannot be blank");
        }
        return namedParameterJdbcTemplate.queryForList(sql.trim(), params);
    }

}

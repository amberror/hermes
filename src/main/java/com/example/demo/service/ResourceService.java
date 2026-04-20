package com.example.demo.service;

import com.example.demo.domain.SchemaTableMapping;
import com.example.demo.domain.schema.DatabaseDescription;

import java.util.List;

public interface ResourceService {

    String databaseDescriptionToJson(DatabaseDescription databaseDescription);

    String getSchemaContextJson();

    DatabaseDescription getSchemaContext();

    List<String> getRestrictedTables();

    DatabaseDescription getSchemaContextByTableNames(List<SchemaTableMapping> mappings);

}

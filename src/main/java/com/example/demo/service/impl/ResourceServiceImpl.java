package com.example.demo.service.impl;

import com.example.demo.domain.SchemaTableMapping;
import com.example.demo.domain.schema.DatabaseDescription;
import com.example.demo.service.ResourceService;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ResourceServiceImpl implements ResourceService {

    private static String SCHEMA_RESOURCE_JSON;
    private static String RESTRICTED_TABLES_RESOURCE;
    private static DatabaseDescription DATABASE_DESCRIPTION;

    private static final ObjectMapper jsonWriter = JsonMapper.builder()
            .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_NULL))
            .build();

    @PostConstruct
    public static void init() throws IOException {
        RESTRICTED_TABLES_RESOURCE = extractResourceFileContent(new ClassPathResource("mcp/resources/restricted-tables-resource.md"));

        ObjectMapper yamlReader = new ObjectMapper(new YAMLFactory());
        DATABASE_DESCRIPTION = yamlReader.readValue(new ClassPathResource("mcp/resources/schema-description.yml").getFilePath(), DatabaseDescription.class);
        SCHEMA_RESOURCE_JSON = jsonWriter.writeValueAsString(DATABASE_DESCRIPTION);
    }

    private static String extractResourceFileContent(ClassPathResource resource) {
        try {
            return new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("[SYSTEM-ERROR] Failed to read resource file", e);
        }
    }

    @Override
    public String databaseDescriptionToJson(DatabaseDescription databaseDescription) {
        return jsonWriter.writeValueAsString(databaseDescription);
    }

    @Override
    public String getSchemaContextJson() {
        return SCHEMA_RESOURCE_JSON;
    }

    @Override
    public DatabaseDescription getSchemaContext() {
        return DATABASE_DESCRIPTION;
    }

    public DatabaseDescription getSchemaContextByTableNames(List<SchemaTableMapping> mappings) {
        Map<String, List<String>> schemaToTablesMapping = mappings.stream()
                .collect(Collectors.groupingBy(
                        SchemaTableMapping::getSchema,
                        Collectors.mapping(SchemaTableMapping::getTable, Collectors.toList())
                ));

        DatabaseDescription databaseDescription = new DatabaseDescription();
        databaseDescription.schemas = new ArrayList<>();
        schemaToTablesMapping.forEach((schemaName, tableNames) ->
            DATABASE_DESCRIPTION.schemas.stream().filter(schema -> schema.name.equalsIgnoreCase(schemaName)).findFirst().ifPresent(schema -> {
                schema.tables = schema.tables.stream().filter(table -> tableNames.contains(table.name)).collect(Collectors.toSet());
                databaseDescription.schemas.add(schema);
            }));

        return databaseDescription;
    }

    @Override
    public List<String> getRestrictedTables() {
        return Arrays.stream(RESTRICTED_TABLES_RESOURCE.split("\n"))
                .map(tableName -> tableName.replace("\r", ""))
                .toList();
    }
}

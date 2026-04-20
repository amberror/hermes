package com.example.demo.service;

import com.example.demo.domain.SQLExecutionStatement;
import com.example.demo.domain.SchemaTableMapping;
import com.example.demo.domain.TableEdge;
import com.example.demo.domain.TableNode;
import com.example.demo.enums.RoleEnum;
import org.jgrapht.Graph;
import org.jgrapht.GraphPath;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;

public interface DatabaseGraphService {

    Graph<TableNode, TableEdge> getGraph();

    Set<String> getTablesFromQuery(String sql);

    GraphPath<TableNode, TableEdge> findPath(Graph<TableNode, TableEdge> graph, final TableNode source, final TableNode target, RoleEnum userRole);

    SQLExecutionStatement getSqlStatementWithTempTablesDataRestrictionByUserId(String sql, RoleEnum userRole);

    void visualizeGraph(ByteArrayOutputStream os) throws IOException;

    TableNode getTableNode(final SchemaTableMapping schemaTableMapping);

    Set<String> getRagTablesRelationAddon(List<SchemaTableMapping> mappings, RoleEnum role);

}

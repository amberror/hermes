package com.example.demo.service.impl;

import com.example.demo.domain.SQLExecutionStatement;
import com.example.demo.domain.SchemaTableMapping;
import com.example.demo.domain.TableEdge;
import com.example.demo.domain.TableNode;
import com.example.demo.domain.schema.DatabaseDescription;
import com.example.demo.enums.RoleEnum;
import com.example.demo.service.DatabaseGraphService;
import com.example.demo.service.ResourceService;
import com.example.demo.ulits.CodeUtils;
import com.mxgraph.layout.hierarchical.mxHierarchicalLayout;
import com.mxgraph.layout.mxCircleLayout;
import com.mxgraph.layout.mxIGraphLayout;
import com.mxgraph.model.mxCell;
import com.mxgraph.util.mxCellRenderer;
import com.mxgraph.util.mxConstants;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import net.sf.jsqlparser.util.deparser.StatementDeParser;
import org.jgrapht.Graph;
import org.jgrapht.GraphPath;
import org.jgrapht.alg.shortestpath.DijkstraShortestPath;
import org.jgrapht.ext.JGraphXAdapter;
import org.jgrapht.graph.AsSubgraph;
import org.jgrapht.graph.DirectedMultigraph;
import org.jgrapht.graph.Multigraph;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseGraphServiceImpl implements DatabaseGraphService {

    private final ResourceService resourceService;

    private Graph<TableNode, TableEdge> graph = new DirectedMultigraph<>(TableEdge.class);

    @PostConstruct
    public void init() {
        DatabaseDescription schema = resourceService.getSchemaContext();
        graph = this.parseSchemaIntoGraph(schema);
        SQLExecutionStatement sql = this.getSqlStatementWithTempTablesDataRestrictionByUserId(
                "SELECT dbo.user_data.phone FROM dbo.user_data JOIN dbo.users ON dbo.user_data.user_id = dbo.users.id JOIN test_schema.orders ON dbo.users.id = test_schema.orders.user_id GROUP BY dbo.user_data.phone ORDER BY SUM(test_schema.orders.amount) DESC",
                RoleEnum.ADMIN);
    }

    @Override
    public Graph<TableNode, TableEdge> getGraph() {
        return graph;
    }

    @Override
    public Set<String> getTablesFromQuery(String sql) {
        return this.getStatementTables(this.parse(sql));
    }

    @Override
    public GraphPath<TableNode, TableEdge> findPath(Graph<TableNode, TableEdge> graph,
                                                              final TableNode source,
                                                              final TableNode target,
                                                              RoleEnum userRole) {

        try {
            Set<TableNode> allowedNodes = graph.vertexSet().stream()
                    .filter(node -> node.getRoles() == null || node.getRoles().isEmpty() || node.getRoles().contains(userRole))
                    .collect(Collectors.toSet());

            Graph<TableNode, TableEdge> filteredByUserRoleGraph = new AsSubgraph<>(graph, allowedNodes);

            DijkstraShortestPath<TableNode, TableEdge> dijkstra = new DijkstraShortestPath<>(filteredByUserRoleGraph);
            GraphPath<TableNode, TableEdge> path = dijkstra.getPath(source, target);

            if (path != null) {
                System.out.println("Path: " + path.getVertexList());
                return path;
            } else {
                throw new IllegalArgumentException("No path found from " + source + " to " + target + " for role " + userRole);
            }
        } catch (Exception e) {
            System.out.println("No path found from " + source + " to " + target + " for role " + userRole);
            throw new IllegalArgumentException("User does not have permissions to search that data");
        }
    }



    @Override
    public SQLExecutionStatement getSqlStatementWithTempTablesDataRestrictionByUserId(String sql, RoleEnum userRole) {
        final SchemaTableMapping usersTableName = SchemaTableMapping.builder().schema("dbo").table("users").build();
        final TableNode userTable = this.getTableNode(usersTableName);
        SQLExecutionStatement statement = new SQLExecutionStatement();
        sql = this.replaceTableNames(sql, usersTableName);
        Set<String> tables = this.getTablesFromQuery(sql);
        TableNode tableNode;
        // adding CTE with the users table, as the default table for all queries
        StringBuilder tempTablesCreationStatementStringBuilder = new StringBuilder("WITH ")
                .append(usersTableName.getSchema()).append("__").append(usersTableName.getTable()).append("__").append(CodeUtils.generateMD5Hash(usersTableName)).append(" AS (SELECT ")
                .append(userTable.getSchema()).append(".").append(usersTableName.getTable()).append(".* ")
                .append(" FROM ").append(usersTableName.getSchema()).append(".").append(usersTableName.getTable())
                .append(" WHERE ")
                .append(userTable.getSchema()).append(".").append(userTable.getName()).append(".id = :userId")
                .append("),\n");;

        for(String tempTableFullName : tables) {
            String[] tempTableNameParts = tempTableFullName.split("__");
            SchemaTableMapping schemaTableMapping = SchemaTableMapping.builder()
                    .schema(tempTableNameParts[0])
                    .table(tempTableNameParts[1])
                    .build();
            if (schemaTableMapping.toString().equalsIgnoreCase(usersTableName.toString())) {
                continue;
            }
            tableNode = this.getTableNode(schemaTableMapping);
            GraphPath<TableNode, TableEdge> path = this.findPath(graph, userTable, tableNode, userRole);

            tempTablesCreationStatementStringBuilder
                    .append(tempTableFullName).append(" AS (SELECT ")
                    .append(tableNode.getSchema()).append(".").append(schemaTableMapping.getTable()).append(".* ")
                    .append(this.pathToSqlJoins(path, graph))
                    .append(" WHERE ")
                    .append(userTable.getSchema()).append(".").append(userTable.getName()).append(".id = :userId")
                    .append("),\n");
        }
        tempTablesCreationStatementStringBuilder.delete(tempTablesCreationStatementStringBuilder.length() - 2,
                                                        tempTablesCreationStatementStringBuilder.length() - 1);
        statement.setTempTablesCreationStatement(tempTablesCreationStatementStringBuilder.toString());
        statement.setSqlSelectStatement(sql + ";\n");
        statement.setTempTablesDeletionStatement("");

        log.info("sql statement : {}", statement);

        return statement;
    }

    @Override
    public void visualizeGraph(ByteArrayOutputStream os) throws IOException {
        JGraphXAdapter<TableNode, TableEdge> graphAdapter = new JGraphXAdapter<>(this.getGraph());

        Map<String, Object> edgeStyle = graphAdapter.getStylesheet().getDefaultEdgeStyle();
        edgeStyle.put(mxConstants.STYLE_ENDARROW, mxConstants.ARROW_CLASSIC);
        edgeStyle.put(mxConstants.STYLE_EDGE, mxConstants.EDGESTYLE_ELBOW);
        edgeStyle.put(mxConstants.SHAPE_CURVE, true);

        graphAdapter.getModel().beginUpdate();
        try {
            for (Object cell : graphAdapter.getChildVertices(graphAdapter.getDefaultParent())) {
                mxCell mxCell = (mxCell) cell;
                TableNode node = (TableNode) mxCell.getValue();
                mxCell.setValue(node.getSchema() + "." + node.getName());
            }
            for (Object cell : graphAdapter.getChildEdges(graphAdapter.getDefaultParent())) {
                mxCell mxCell = (mxCell) cell;
                TableEdge edge = (TableEdge) mxCell.getValue();

                mxCell.setValue(edge.getMainTableColumn() + " -> " + edge.getToJoinColumn());
            }
        } finally {
            graphAdapter.getModel().endUpdate();
        }

        mxIGraphLayout layout = new mxHierarchicalLayout(graphAdapter);
        layout.execute(graphAdapter.getDefaultParent());

        BufferedImage image = mxCellRenderer.createBufferedImage(graphAdapter, null, 2, Color.WHITE, true, null);
        ImageIO.write(image, "PNG", os);
    }

    private String pathToSqlJoins(GraphPath<TableNode, TableEdge> path, Graph<TableNode, TableEdge> graph) {
        List<TableEdge> edges = path.getEdgeList();
        if (edges.isEmpty()) {
            throw new IllegalArgumentException("Path must contain at least one edge to generate SQL joins");
        }
        TableNode rootTable = graph.getEdgeSource(edges.get(0));
        Set<TableNode> usedTablesInJoin = new HashSet<>() {{ add(rootTable); }};

        return String.format(" FROM %s.%s", rootTable.getSchema(), rootTable.getName()) +
                path.getEdgeList().stream().map(edge -> {
                    TableNode source = graph.getEdgeSource(edge);
                    TableNode target = graph.getEdgeTarget(edge);
                    String targetTableColumn = edge.getToJoinColumn();
                    String sourceTableColumn = edge.getMainTableColumn();
                    // switch source and target if target already used in join
                    if (usedTablesInJoin.contains(target) && !usedTablesInJoin.contains(source)) {
                        TableNode tempVarToSwitch = source;
                        source = target;
                        target = tempVarToSwitch;

                        String tempVarToSwitchTableColumn = sourceTableColumn;
                        sourceTableColumn = targetTableColumn;
                        targetTableColumn = tempVarToSwitchTableColumn;
                    }
                    usedTablesInJoin.add(target);
                    return String.format(edge.getDefaultJoinStatement(), target.getSchema(), target.getName(), source.getSchema(), source.getName(), sourceTableColumn, target.getSchema(), target.getName(), targetTableColumn);
                }).collect(Collectors.joining(" \n"));
    }

    private void replaceTableName(Table table) {
        final SchemaTableMapping schemaTableMapping = new SchemaTableMapping(table);
        table.setAlias(new Alias(schemaTableMapping.getSchema() + "__" + schemaTableMapping.getTable(), Boolean.TRUE));
        table.setName(schemaTableMapping.getSchema() + "__" + schemaTableMapping.getTable() + "__" + CodeUtils.generateMD5Hash(schemaTableMapping));
        table.setSchemaName(null);
    }

    private Graph<TableNode, TableEdge> parseSchemaIntoGraph(DatabaseDescription databaseDescription) {
        Graph<TableNode, TableEdge> graph = new Multigraph<>(TableEdge.class);
        for (DatabaseDescription.Schema schema : databaseDescription.schemas) {
            //adding all vertexes
            schema.tables.stream()
                    .map(table -> new TableNode(table.name, schema.name, table.roles))
                    .forEach(graph::addVertex);
        }
        for (DatabaseDescription.Schema schema : databaseDescription.schemas) {
            //adding all edges
            schema.tables.forEach(table -> {
                TableNode source = graph.vertexSet().stream()
                        .filter(t -> t.getName().equalsIgnoreCase(table.name))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Table not found: " + table.name));
                table.relationships.forEach(relationship -> {
                    if (relationship != null) {
                        String thisTableJoinColumn = relationship.from;
                        String[] tableToJoinParts = relationship.to.split("\\.");
                        String targetTableName = this.getTableNameFromRelationMapping(tableToJoinParts);
                        String targetTableColumnName = this.getTableColumnFromRelationMapping(tableToJoinParts);
                        String tableSchemaName = tableToJoinParts.length == 3 ? tableToJoinParts[0] : schema.name;
                        TableNode target = graph.vertexSet().stream()
                                .filter(t -> t.getName().equalsIgnoreCase(targetTableName))
                                .filter(t -> t.getSchema().equalsIgnoreCase(tableSchemaName))
                                .findFirst()
                                .orElseThrow(() -> new IllegalArgumentException("Table not found: " + tableSchemaName + "." + targetTableName));
                        graph.addEdge(source, target, new TableEdge(thisTableJoinColumn, targetTableColumnName));
                    }
                });
            });
        }
        return graph;
    }

    private String getTableNameFromRelationMapping(String[] relationMapping) {
        // handle tableName.columnName format
        if (relationMapping.length == 2) {
            return relationMapping[0];
            //handle schemaName.tableName.columnName format
        } else if (relationMapping.length == 3) {
            return relationMapping[1];
        } else {
            throw new IllegalArgumentException("Invalid relation mapping format: " + String.join(".", relationMapping));
        }
    }

    private String getTableColumnFromRelationMapping(String[] relationMapping) {
        // handle tableName.columnName format
        if (relationMapping.length == 2) {
            return relationMapping[1];
            //handle schemaName.tableName.columnName format
        } else if (relationMapping.length == 3) {
            return relationMapping[2];
        } else {
            throw new IllegalArgumentException("Invalid relation mapping format: " + String.join(".", relationMapping));
        }
    }

    @Override
    public TableNode getTableNode(final SchemaTableMapping schemaTableMapping) {
        return graph.vertexSet().stream()
                .filter(table -> table.getName().equalsIgnoreCase(schemaTableMapping.getTable()))
                .filter(table -> table.getSchema().equalsIgnoreCase(schemaTableMapping.getSchema()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Table not found: " + schemaTableMapping));
    }

    @Override
    public Set<String> getRagTablesRelationAddon(List<SchemaTableMapping> mappings, RoleEnum role) {
        Set<String> ragRelationsAddon = new HashSet<>();
        for (int i = 0; i < mappings.size(); i++) {
            for (int j = i + 1; j < mappings.size(); j++) {
                try {
                    GraphPath<TableNode, TableEdge> path = this.findPath(
                            this.getGraph(),
                            this.getTableNode(mappings.get(i)),
                            this.getTableNode(mappings.get(j)),
                            role);
                    ragRelationsAddon.addAll(path.getVertexList().stream().map(vertex -> vertex.getSchema() + "." + vertex.getName()).toList());
                } catch (Exception e) {
                    log.info("[RAG relation addon] Can not find path between {} and {}", mappings.get(i), mappings.get(j));
                }
            }
        }
        return ragRelationsAddon;
    }

    private Set<String> getStatementTables(Statement statement) {
        return new TablesNamesFinder().getTables(statement);
    }

    private Statement parse(String sql) {
        try {
            return CCJSqlParserUtil.parse(sql);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse SQL", e);
        }
    }

    private String replaceTableNames(String sql, SchemaTableMapping usersTable) {
        try {
            // Parse SQL
            Set<String> tableNames = this.getTablesFromQuery(sql);
            Statement statement = CCJSqlParserUtil.parse(sql);

            // Replace tables in FROM and JOINs
            if (statement instanceof Select select) {
                Select body = select.getSelectBody();
                if (body instanceof PlainSelect plainSelect) {
                    // adding alias to columns by pattern schema__table__column
                    plainSelect.getSelectItems().forEach(selectItem -> {
                        if (selectItem.getExpression() instanceof Column column) {
                            Table table = column.getTable();
                            selectItem.setAlias(new Alias(table.getSchemaName() + "__" + table.getName() + "__" + column.getColumnName(), Boolean.TRUE));
                        } else if (selectItem.getExpression() instanceof Function function) {
                            selectItem.setAlias(new Alias(function.getName(), Boolean.TRUE));
                        } else {
                            throw new IllegalArgumentException("Only explicit column expressions are supported in SELECT statements. Found: " + selectItem);
                        }
                    });
                    // FROM table
                    if (plainSelect.getFromItem() instanceof Table table) {
                        this.replaceTableName(table);
                    }
                    // JOIN tables
                    if (plainSelect.getJoins() != null) {
                        plainSelect.getJoins().forEach(join -> {
                            if (join.getRightItem() instanceof Table t) {
                                this.replaceTableName(t);
                            }
                        });
                    }
                }
            }


            // Convert back to SQL string
            StringBuilder buffer = new StringBuilder();
            StatementDeParser deParser = new StatementDeParser(buffer);
            statement.accept(deParser);

            String replacedQuery = buffer.toString();

            for (String tableName : tableNames) {
                if (tableName.equalsIgnoreCase(usersTable.getTable())) {
                    continue;
                }
                String[] parts = tableName.split("\\.");
                String schema = parts[0];
                String table = parts[1];
                replacedQuery = replacedQuery.replace(schema + "." + table, schema + "__" + table);
            }

            return replacedQuery;

        } catch (Exception e) {
            throw new RuntimeException("Failed to parse SQL", e);
        }
    }

}

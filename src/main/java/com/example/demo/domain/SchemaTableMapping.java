package com.example.demo.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.select.SelectItem;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemaTableMapping {
    private String schema;
    private String table;

    public SchemaTableMapping(Table table) {
        this.schema = table.getSchemaName();
        this.table = table.getName();
    }

    public SchemaTableMapping(String dotExpression) {
        String[] parts = dotExpression.split("\\.");
        this.schema = parts[0];
        this.table = parts[1];
    }

    @Override
    public String toString() {
        return this.schema + "." + this.table;
    }
}

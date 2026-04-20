package com.example.demo.domain;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SQLExecutionStatement {
    private String tempTablesCreationStatement;
    private String sqlSelectStatement;
    private String tempTablesDeletionStatement;

    @Override
    public String toString() {
        return this.getTempTablesCreationStatement() +
                this.getSqlSelectStatement() +
                this.getTempTablesDeletionStatement();
    }

}

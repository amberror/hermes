package com.example.demo.domain;

import lombok.*;
import org.jgrapht.graph.DefaultEdge;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TableEdge extends DefaultEdge {

    private String defaultJoinStatement = " JOIN %s.%s ON %s.%s.%s = %s.%s.%s ";
    private String toJoinColumn;
    private String mainTableColumn;

    public TableEdge(String mainTableColumn, String toJoinColumn) {
        this.toJoinColumn = toJoinColumn;
        this.mainTableColumn = mainTableColumn;
    }

}

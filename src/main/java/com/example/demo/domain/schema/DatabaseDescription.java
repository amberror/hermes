package com.example.demo.domain.schema;

import com.example.demo.enums.RoleEnum;
import lombok.EqualsAndHashCode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class DatabaseDescription {

    public List<Schema> schemas;

    @EqualsAndHashCode
    public static class Schema {
        public String name;
        public String summary;
        public Set<Table> tables;
    }

    @EqualsAndHashCode
    public static class Table {
        public String name;
        public String summary;
        public Set<Column> columns;
        public Set<Relationship> relationships;
        public Set<RoleEnum> roles;
    }

    @EqualsAndHashCode
    public static class Column {
        public String name;
        public String type;
        public String meaning;
    }

    @EqualsAndHashCode
    public static class Relationship {
        public String from;
        public String to;
    }
}

package com.example.demo.validator;

import com.example.demo.service.ResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.*;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


@Slf4j
@Component
@RequiredArgsConstructor
public class SqlValidator {

    private final ResourceService resourceService;

    public List<String> validate(String sql) {
        List<String> validationMessages = new ArrayList<>();
        // ── 1. Parse ─────────────────────────────────────────────────────────
        Statement statement;
        try {
            statement = CCJSqlParserUtil.parse(sql);
        } catch (Exception e) {
            validationMessages.add("Failed to parse SQL, invalid syntax or structure");
            return validationMessages;
        }

        // ── 2. Only SELECT ────────────────────────────────────────────────────
        if (!(statement instanceof Select)) {
            validationMessages.add("Only SELECT statements are permitted. Got: " + statement.getClass().getSimpleName());
        }

        Select select = (Select) statement;

        // ── 3. No UNION / INTERSECT / EXCEPT ─────────────────────────────────
        if (select.getSelectBody() instanceof SetOperationList) {
            validationMessages.add("UNION / INTERSECT / EXCEPT are not permitted.");
        }

        // ── 4. No subqueries ──────────────────────────────────────────────────
        if (containsSubquery(sql)) {
            validationMessages.add("Subqueries are not permitted.");
        }

        // ── 5. Whitelisted tables only ────────────────────────────────────────
        var finder = new TablesNamesFinder();
        var tables = finder.getTables(statement);
        List<String> restrictedTables = resourceService.getRestrictedTables();
        for (String table : tables) {
            if (restrictedTables.contains(table.toLowerCase())) {
                validationMessages.add("Table '" + table + "' is not accessible. Restricted tables: " + restrictedTables);
            }
        }

        if (validationMessages.isEmpty()) {
            log.debug("SQL passed validation: {}", sql);
        } else {
            log.warn("SQL validation failed: {}. SQL: {}", validationMessages, sql);
        }
        return validationMessages;

    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean containsSubquery(String sql) {
        String upper = sql.toUpperCase(Locale.ROOT);
        int depth = 0;
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            if (depth > 0 && upper.startsWith("SELECT", i + 1)) {
                return true;
            }
        }
        return false;
    }

}
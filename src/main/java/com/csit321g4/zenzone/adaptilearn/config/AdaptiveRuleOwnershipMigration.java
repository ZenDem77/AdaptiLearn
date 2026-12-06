package com.csit321g4.zenzone.adaptilearn.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;

@Component
@Order(2)
public class AdaptiveRuleOwnershipMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    public AdaptiveRuleOwnershipMigration(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        makeLegacyQuizColumnNullable();
        jdbcTemplate.update("""
                UPDATE adaptive_rules ar
                SET owner_id = (
                    SELECT l.teacher_id
                    FROM quizzes q
                    JOIN lessons l ON l.id = q.lesson_id
                    WHERE q.id = ar.quiz_id
                ),
                name = COALESCE(ar.name, CONCAT('Existing rule ', ar.id))
                WHERE ar.owner_id IS NULL
                  AND ar.quiz_id IS NOT NULL
                  AND EXISTS (
                    SELECT 1
                    FROM quizzes q
                    JOIN lessons l ON l.id = q.lesson_id
                    WHERE q.id = ar.quiz_id
                      AND l.teacher_id IS NOT NULL
                  )
                """);
    }

    private void makeLegacyQuizColumnNullable() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            String tableName = findTableName(metadata, connection);
            if (tableName == null) {
                return;
            }
            String nullable = findQuizColumnNullability(metadata, connection, tableName);
            if (nullable == null || "YES".equalsIgnoreCase(nullable)) {
                return;
            }

            String database = metadata.getDatabaseProductName();
            if (database.contains("MySQL") || database.contains("MariaDB")) {
                jdbcTemplate.execute("ALTER TABLE adaptive_rules MODIFY COLUMN quiz_id BIGINT NULL");
            } else if (database.equalsIgnoreCase("H2")) {
                jdbcTemplate.execute("ALTER TABLE adaptive_rules ALTER COLUMN quiz_id SET NULL");
            } else {
                throw new IllegalStateException("Cannot migrate adaptive rule quiz_id column for database " + database);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not inspect the adaptive rule schema", exception);
        }
    }

    private String findTableName(DatabaseMetaData metadata, Connection connection) throws SQLException {
        for (String candidate : new String[]{"adaptive_rules", "ADAPTIVE_RULES"}) {
            try (ResultSet tables = metadata.getTables(connection.getCatalog(), null, candidate, new String[]{"TABLE"})) {
                if (tables.next()) {
                    return tables.getString("TABLE_NAME");
                }
            }
        }
        return null;
    }

    private String findQuizColumnNullability(
            DatabaseMetaData metadata,
            Connection connection,
            String tableName) throws SQLException {
        try (ResultSet columns = metadata.getColumns(connection.getCatalog(), null, tableName, "quiz_id")) {
            if (columns.next()) {
                return columns.getString("IS_NULLABLE");
            }
        }
        try (ResultSet columns = metadata.getColumns(connection.getCatalog(), null, tableName, "QUIZ_ID")) {
            return columns.next() ? columns.getString("IS_NULLABLE") : null;
        }
    }
}

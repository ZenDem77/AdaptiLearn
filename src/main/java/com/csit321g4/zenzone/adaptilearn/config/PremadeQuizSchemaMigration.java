package com.csit321g4.zenzone.adaptilearn.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;

@Component
@Order(0)
public class PremadeQuizSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public PremadeQuizSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            DatabaseMetaData metadata = connection.getMetaData();
            if (!"MySQL".equalsIgnoreCase(metadata.getDatabaseProductName())
                    && !"MariaDB".equalsIgnoreCase(metadata.getDatabaseProductName())) {
                return null;
            }

            try (ResultSet columns = metadata.getColumns(connection.getCatalog(), null, "quizzes", "lesson_id")) {
                if (columns.next() && columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls) {
                    try (var statement = connection.createStatement()) {
                        statement.execute("ALTER TABLE quizzes MODIFY COLUMN lesson_id BIGINT NULL");
                    }
                }
            }
            return null;
        });
    }
}

package com.csit321g4.zenzone.adaptilearn.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;

@Component
@Order(3)
public class ProgressTableRenameMigration implements ApplicationRunner {

    private static final String OLD_TABLE = "progress";
    private static final String NEW_TABLE = "student_lesson_skill_progress";

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    public ProgressTableRenameMigration(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            String oldTable = findTableName(metadata, connection, OLD_TABLE);
            if (oldTable == null) {
                return;
            }

            String newTable = findTableName(metadata, connection, NEW_TABLE);
            if (newTable != null) {
                Long rowCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM " + NEW_TABLE, Long.class);
                if (rowCount != null && rowCount > 0) {
                    throw new IllegalStateException(
                            "Both progress tables exist and " + NEW_TABLE
                                    + " contains data; refusing to discard either table");
                }
                jdbcTemplate.execute("DROP TABLE " + NEW_TABLE);
            }

            jdbcTemplate.execute("ALTER TABLE " + oldTable + " RENAME TO " + NEW_TABLE);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not inspect the progress table schema", exception);
        }
    }

    private String findTableName(
            DatabaseMetaData metadata,
            Connection connection,
            String candidate) throws SQLException {
        for (String name : new String[]{candidate, candidate.toUpperCase(java.util.Locale.ROOT)}) {
            try (ResultSet tables = metadata.getTables(
                    connection.getCatalog(), null, name, new String[]{"TABLE"})) {
                if (tables.next()) {
                    return tables.getString("TABLE_NAME");
                }
            }
        }
        return null;
    }
}

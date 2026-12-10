package com.csit321g4.zenzone.adaptilearn.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProgressTableRenameMigrationTests {

    @Test
    void renamesLegacyTableAndPreservesRowsWhenNewTableIsEmpty() {
        DataSource dataSource = createDataSource();
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE TABLE progress (id BIGINT PRIMARY KEY, skill_level DOUBLE NOT NULL)");
        jdbcTemplate.update("INSERT INTO progress (id, skill_level) VALUES (1, 82.5)");
        jdbcTemplate.execute("""
                CREATE TABLE student_lesson_skill_progress (
                    id BIGINT PRIMARY KEY,
                    skill_level DOUBLE NOT NULL
                )
                """);

        new ProgressTableRenameMigration(jdbcTemplate, dataSource)
                .run(new DefaultApplicationArguments(new String[0]));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT skill_level FROM student_lesson_skill_progress WHERE id = 1", Double.class))
                .isEqualTo(82.5);
        assertThatThrownBy(() -> jdbcTemplate.queryForObject("SELECT COUNT(*) FROM progress", Long.class))
                .isInstanceOf(BadSqlGrammarException.class);
    }

    @Test
    void refusesToDiscardDataWhenBothTablesContainRows() {
        DataSource dataSource = createDataSource();
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE TABLE progress (id BIGINT PRIMARY KEY, skill_level DOUBLE NOT NULL)");
        jdbcTemplate.update("INSERT INTO progress (id, skill_level) VALUES (1, 82.5)");
        jdbcTemplate.execute("""
                CREATE TABLE student_lesson_skill_progress (
                    id BIGINT PRIMARY KEY,
                    skill_level DOUBLE NOT NULL
                )
                """);
        jdbcTemplate.update(
                "INSERT INTO student_lesson_skill_progress (id, skill_level) VALUES (2, 91.0)");

        assertThatThrownBy(() -> new ProgressTableRenameMigration(jdbcTemplate, dataSource)
                .run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("refusing to discard either table");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM progress", Long.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM student_lesson_skill_progress", Long.class)).isEqualTo(1);
    }

    private DataSource createDataSource() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.h2.Driver");
        dataSource.setUrl("jdbc:h2:mem:progressrename"
                + UUID.randomUUID().toString().replace("-", "") + ";DB_CLOSE_DELAY=-1");
        dataSource.setUsername("sa");
        dataSource.setPassword("");
        return dataSource;
    }
}

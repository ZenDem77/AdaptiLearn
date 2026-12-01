package com.csit321g4.zenzone.adaptilearn.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ClassroomOwnerBackfillMigration implements ApplicationRunner {

    private static final String MIGRATION_KEY = "classroom-owner-backfill-v1";

    private final JdbcTemplate jdbcTemplate;

    public ClassroomOwnerBackfillMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS adaptilearn_migrations (
                    migration_key VARCHAR(100) NOT NULL PRIMARY KEY
                )
                """);
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM adaptilearn_migrations WHERE migration_key = ?",
                Integer.class,
                MIGRATION_KEY);
        if (applied != null && applied > 0) {
            return;
        }

        jdbcTemplate.update("""
                UPDATE classrooms
                SET owner_id = (
                    SELECT MIN(teacher_id)
                    FROM lessons
                    WHERE lessons.classroom_id = classrooms.id
                )
                WHERE owner_id IS NULL
                  AND (
                    SELECT COUNT(DISTINCT teacher_id)
                    FROM lessons
                    WHERE lessons.classroom_id = classrooms.id
                  ) = 1
                """);
        jdbcTemplate.update(
                "INSERT INTO adaptilearn_migrations (migration_key) VALUES (?)",
                MIGRATION_KEY);
    }
}

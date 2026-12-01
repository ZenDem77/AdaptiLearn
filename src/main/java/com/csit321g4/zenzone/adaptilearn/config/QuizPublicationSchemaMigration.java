package com.csit321g4.zenzone.adaptilearn.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class QuizPublicationSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public QuizPublicationSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.update("UPDATE quizzes SET published = TRUE WHERE published IS NULL");
    }
}

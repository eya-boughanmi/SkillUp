package com.skillup.backend.controller;

import com.skillup.backend.config.DatabaseMigrator;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Contrôle de santé pour l'hébergeur (Railway) : application démarrée et base joignable. */
@RestController
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final DatabaseMigrator migrator;

    public HealthController(JdbcTemplate jdbcTemplate, DatabaseMigrator migrator) {
        this.jdbcTemplate = jdbcTemplate;
        this.migrator = migrator;
    }

    @GetMapping("/api/public/health")
    public ResponseEntity<Map<String, String>> health() {
        if (!migrator.isCompleted()) {
            return ResponseEntity.status(503).body(Map.of("status", "STARTING", "database", "MIGRATING"));
        }
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "UP", "database", "UP"));
        } catch (Exception e) {
            return ResponseEntity.status(503).body(Map.of("status", "DOWN", "database", "DOWN"));
        }
    }
}

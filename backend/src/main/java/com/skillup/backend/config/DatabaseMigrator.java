package com.skillup.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

/**
 * Applique les scripts SQL de db/migration une seule fois (table schema_migrations).
 *
 * Sécurité des données :
 *  - V001 (schéma de base) n'est exécuté que si la table "users" n'existe pas encore
 *    (base neuve). Sur une base existante il est simplement marqué comme appliqué.
 *  - Les scripts suivants sont strictement additifs (CREATE IF NOT EXISTS, ADD COLUMN
 *    conditionnel, INSERT IGNORE). Aucun DROP, aucun DELETE.
 * Désactivable avec SKILLUP_DB_AUTO_MIGRATE=false.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DatabaseMigrator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrator.class);
    private static final List<String> SCRIPTS = List.of(
            "V001__base_schema.sql",
            "V002__skillup_platform.sql");

    private final DataSource dataSource;
    private final boolean enabled;
    /** Vrai une fois les migrations terminées (ou désactivées) : utilisé par le contrôle de santé. */
    private volatile boolean completed;

    public DatabaseMigrator(DataSource dataSource, @Value("${skillup.db.auto-migrate:true}") boolean enabled) {
        this.dataSource = dataSource;
        this.enabled = enabled;
    }

    public boolean isCompleted() {
        return completed;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try {
            migrate();
        } finally {
            completed = true;
        }
    }

    private void migrate() throws Exception {
        if (!enabled) {
            log.info("Migrations automatiques désactivées (skillup.db.auto-migrate=false).");
            return;
        }
        try (Connection connection = dataSource.getConnection()) {
            try (Statement st = connection.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS schema_migrations ("
                        + " version VARCHAR(100) NOT NULL PRIMARY KEY,"
                        + " applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP) ENGINE = InnoDB");
            }
            for (String script : SCRIPTS) {
                if (isApplied(connection, script)) continue;
                if (script.startsWith("V001") && tableExists(connection, "users")) {
                    log.info("Base existante détectée : {} marqué comme appliqué sans exécution.", script);
                } else {
                    log.info("Application de la migration {}", script);
                    EncodedResource resource = new EncodedResource(
                            new ClassPathResource("db/migration/" + script), StandardCharsets.UTF_8);
                    ScriptUtils.executeSqlScript(connection, resource, false, false,
                            ScriptUtils.DEFAULT_COMMENT_PREFIXES, ScriptUtils.DEFAULT_STATEMENT_SEPARATOR,
                            ScriptUtils.DEFAULT_BLOCK_COMMENT_START_DELIMITER, ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER);
                }
                try (PreparedStatement ps = connection.prepareStatement("INSERT INTO schema_migrations (version) VALUES (?)")) {
                    ps.setString(1, script);
                    ps.executeUpdate();
                }
            }
        }
    }

    private boolean isApplied(Connection connection, String version) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement("SELECT 1 FROM schema_migrations WHERE version = ?")) {
            ps.setString(1, version);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean tableExists(Connection connection, String table) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?")) {
            ps.setString(1, table);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}

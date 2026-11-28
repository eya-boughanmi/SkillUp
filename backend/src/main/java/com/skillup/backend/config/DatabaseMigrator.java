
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
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DatabaseMigrator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrator.class);

    private static final List<String> MYSQL_SCRIPTS = List.of(
            "V001__base_schema.sql",
            "V002__skillup_platform.sql"
    );

    private static final List<String> POSTGRES_SCRIPTS = List.of(
            "P001__base_schema.sql",
            "P002__skillup_platform.sql"
    );

    private final DataSource dataSource;
    private final boolean enabled;
    private volatile boolean completed;

    public DatabaseMigrator(
            DataSource dataSource,
            @Value("${skillup.db.auto-migrate:true}") boolean enabled) {
        this.dataSource = dataSource;
        this.enabled = enabled;
    }

    public boolean isCompleted() {
        return completed;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        migrate();
    }

    private void migrate() throws Exception {
        if (!enabled) {
            log.info("Automatic database migrations are disabled.");
            completed = true;
            return;
        }

        try (Connection connection = dataSource.getConnection()) {
            String database = connection.getMetaData().getDatabaseProductName()
                    .toLowerCase();

            boolean postgres = database.contains("postgresql");

            if (!postgres && !database.contains("mysql") && !database.contains("mariadb")) {
                throw new IllegalStateException(
                        "Unsupported database: " + database);
            }

            List<String> scripts = postgres ? POSTGRES_SCRIPTS : MYSQL_SCRIPTS;
            String folder = postgres ? "db/postgresql/" : "db/migration/";

            log.info("Database detected: {}. Migration folder: {}", database, folder);

            createMigrationTable(connection, postgres);

            for (String script : scripts) {
                if (isApplied(connection, script)) {
                    log.info("Migration already applied: {}", script);
                    continue;
                }

               if (script.startsWith("V001") || script.startsWith("P001")) {
    if (isBaseSchemaPresent(connection)) {
        log.info(
                "Complete SkillUp base schema detected. Base schema {} will be marked as applied.",
                script
        );
        markAsApplied(connection, script);
        continue;
    }

    log.info("Incomplete SkillUp base schema detected. Applying {}.", script);
}
                log.info("Applying migration: {}", script);

                EncodedResource resource = new EncodedResource(
                        new ClassPathResource(folder + script),
                        StandardCharsets.UTF_8
                );

                ScriptUtils.executeSqlScript(
                        connection,
                        resource,
                        false,
                        false,
                        ScriptUtils.DEFAULT_COMMENT_PREFIXES,
                        ScriptUtils.DEFAULT_STATEMENT_SEPARATOR,
                        ScriptUtils.DEFAULT_BLOCK_COMMENT_START_DELIMITER,
                        ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER
                );

                markAsApplied(connection, script);
                log.info("Migration completed: {}", script);
            }

            completed = true;
            log.info("All database migrations completed successfully.");
        } catch (Exception e) {
            completed = false;
            log.error("Database migration failed.", e);
            throw e;
        }
    }

    private void createMigrationTable(Connection connection, boolean postgres)
            throws Exception {

        String sql;

        if (postgres) {
            sql = """
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        version VARCHAR(100) PRIMARY KEY,
                        applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """;
        } else {
            sql = """
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        version VARCHAR(100) NOT NULL PRIMARY KEY,
                        applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE = InnoDB
                    """;
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private boolean isApplied(Connection connection, String version)
            throws Exception {

        String sql = "SELECT 1 FROM schema_migrations WHERE version = ?";

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, version);

            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private void markAsApplied(Connection connection, String version)
            throws Exception {

        String sql = "INSERT INTO schema_migrations (version) VALUES (?)";

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, version);
            statement.executeUpdate();
        }
    }

private boolean isBaseSchemaPresent(Connection connection) throws Exception {
    return tableExists(connection, "users")
            && tableExists(connection, "skills")
            && tableExists(connection, "companies")
            && tableExists(connection, "job_offers");
}

    private boolean tableExists(Connection connection, String table)
            throws Exception {

        DatabaseMetaData metadata = connection.getMetaData();

        try (ResultSet result = metadata.getTables(
                connection.getCatalog(),
                null,
                table,
                new String[]{"TABLE"})) {
            if (result.next()) {
                return true;
            }
        }

        try (ResultSet result = metadata.getTables(
                null,
                "public",
                table,
                new String[]{"TABLE"})) {
            return result.next();
        }
    }
}

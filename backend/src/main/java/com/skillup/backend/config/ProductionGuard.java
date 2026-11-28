package com.skillup.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Refuse de démarrer en production si la configuration est dangereuse ou incomplète.
 * Les valeurs ne sont jamais journalisées : seuls les noms des variables fautives le sont.
 */
@Component
@Profile("prod")
public class ProductionGuard {

    private static final Logger log = LoggerFactory.getLogger(ProductionGuard.class);

    public ProductionGuard(@Value("${skillup.jwt.secret:}") String jwtSecret,
                           @Value("${skillup.cors.allowed-origins:}") String corsOrigins,
                           @Value("${spring.datasource.url:}") String dbUrl) {
        List<String> problems = new ArrayList<>();
        if (jwtSecret == null || jwtSecret.length() < 32) {
            problems.add("SKILLUP_JWT_SECRET (obligatoire, 32 caractères minimum)");
        }
        List<String> origins = Arrays.stream(corsOrigins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        if (origins.isEmpty()) {
            problems.add("SKILLUP_CORS_ORIGINS (URL publique du frontend, ex. https://skillup.onrender.com)");
        } else if (origins.stream().anyMatch(o -> o.equals("*") || !o.startsWith("https://"))) {
            problems.add("SKILLUP_CORS_ORIGINS (uniquement des origines https://, pas de joker)");
        }
        if (dbUrl == null || dbUrl.isBlank() || dbUrl.contains("localhost") || dbUrl.contains("127.0.0.1")) {
            problems.add("DB_URL (URL JDBC de la base de production, pas localhost)");
        }
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Configuration de production invalide : " + String.join(" ; ", problems));
        }
        log.info("Configuration de production vérifiée ({} origine(s) CORS autorisée(s)).", origins.size());
    }
}

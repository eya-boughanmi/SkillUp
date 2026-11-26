package com.skillup.backend.security;

import com.skillup.backend.model.Role;
import com.skillup.backend.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JWT HS256 minimal (en-tête + charge utile + signature HMAC-SHA256).
 * Aucun secret n'est codé en dur : SKILLUP_JWT_SECRET, sinon clé aléatoire (dev).
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    private final byte[] secret;
    private final long expirationSeconds;
    private final ObjectMapper mapper;

    public JwtService(@Value("${skillup.jwt.secret:}") String configuredSecret,
                      @Value("${skillup.jwt.expiration-hours:12}") long expirationHours,
                      ObjectMapper mapper) {
        this.mapper = mapper;
        this.expirationSeconds = expirationHours * 3600;
        if (configuredSecret == null || configuredSecret.length() < 32) {
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            this.secret = random;
            log.warn("SKILLUP_JWT_SECRET absent ou trop court : clé aléatoire générée. "
                    + "Les sessions seront invalidées au redémarrage (acceptable en développement uniquement).");
        } else {
            this.secret = configuredSecret.getBytes(StandardCharsets.UTF_8);
        }
    }

    public String generate(User user) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", String.valueOf(user.getId()));
        claims.put("email", user.getEmail());
        claims.put("role", user.getRole().name());
        claims.put("iat", now);
        claims.put("exp", now + expirationSeconds);
        String header = ENC.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = ENC.encodeToString(mapper.writeValueAsBytes(claims));
        return header + "." + payload + "." + sign(header + "." + payload);
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    /** Retourne l'utilisateur du jeton, ou null si le jeton est invalide / expiré. */
    @SuppressWarnings("unchecked")
    public AuthUser parse(String token) {
        if (token == null) return null;
        String[] parts = token.split("\\.");
        if (parts.length != 3) return null;
        String expected = sign(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        try {
            Map<String, Object> claims = mapper.readValue(DEC.decode(parts[1]), Map.class);
            long exp = ((Number) claims.get("exp")).longValue();
            if (Instant.now().getEpochSecond() >= exp) return null;
            Role role = Role.fromInput((String) claims.get("role"));
            if (role == null) return null;
            return new AuthUser(Long.valueOf((String) claims.get("sub")), (String) claims.get("email"), role);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENC.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Signature JWT impossible", ex);
        }
    }
}

package com.skillup.backend.github;

import com.skillup.backend.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Client minimal de l'API REST GitHub (données publiques uniquement).
 * Le token éventuel (GITHUB_TOKEN) reste côté serveur et n'est jamais renvoyé au frontend.
 */
@Component
public class GithubClient {

    private static final Logger log = LoggerFactory.getLogger(GithubClient.class);

    private final RestClient client;
    private final boolean authenticated;
    private volatile int remaining = Integer.MAX_VALUE;
    private volatile long resetEpoch = 0;

    public GithubClient(@Value("${skillup.github.api-url}") String apiUrl,
                        @Value("${skillup.github.token:}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(8000);
        factory.setReadTimeout(15000);
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(apiUrl)
                .requestFactory(factory)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader("User-Agent", "SkillUp-Digital-Skill-Passport");
        this.authenticated = token != null && !token.isBlank();
        if (authenticated) builder.defaultHeader("Authorization", "Bearer " + token.trim());
        this.client = builder.build();
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public int remaining() {
        return remaining;
    }

    public String resetTime() {
        if (resetEpoch == 0) return "later";
        return DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(resetEpoch));
    }

    public record Response(int status, Object body) {
        public boolean ok() {
            return status >= 200 && status < 300;
        }

        @SuppressWarnings("unchecked")
        public Map<String, Object> map() {
            return body instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        }

        @SuppressWarnings("unchecked")
        public List<Object> list() {
            return body instanceof List<?> l ? (List<Object>) l : List.of();
        }

        public String text() {
            return body instanceof String s ? s : null;
        }
    }

    /** GET JSON. Lève RateLimitException si le quota est épuisé. */
    public Response getJson(String path) {
        return call(path, false);
    }

    /** GET contenu brut (README, fichiers de configuration). */
    public Response getRaw(String path) {
        return call(path, true);
    }

    private Response call(String path, boolean raw) {
        try {
            return client.get().uri(path)
                    .headers(h -> {
                        if (raw) h.set("Accept", "application/vnd.github.raw+json");
                    })
                    .exchange((req, res) -> {
                        updateRate(res.getHeaders().getFirst("X-RateLimit-Remaining"), res.getHeaders().getFirst("X-RateLimit-Reset"));
                        int status = res.getStatusCode().value();
                        if ((status == 403 || status == 429) && remaining == 0) {
                            throw new RateLimitException(resetTime());
                        }
                        if (status == 429) throw new RateLimitException(resetTime());
                        if (status < 200 || status >= 300) return new Response(status, null);
                        if (raw) {
                            byte[] bytes = res.getBody().readNBytes(64 * 1024);
                            return new Response(status, new String(bytes, StandardCharsets.UTF_8));
                        }
                        return new Response(status, res.bodyTo(Object.class));
                    });
        } catch (RateLimitException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("Appel GitHub {} impossible : {}", path, ex.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "GitHub is unreachable right now. Please try again later.");
        }
    }

    private void updateRate(String rem, String reset) {
        try {
            if (rem != null) remaining = Integer.parseInt(rem);
            if (reset != null) resetEpoch = Long.parseLong(reset);
        } catch (NumberFormatException ignored) {
            // en-têtes absents ou invalides : on garde les dernières valeurs connues
        }
    }

    public static class RateLimitException extends RuntimeException {
        private final String resetAt;

        public RateLimitException(String resetAt) {
            super("GitHub rate limit reached");
            this.resetAt = resetAt;
        }

        public String getResetAt() {
            return resetAt;
        }
    }
}

package com.skillup.backend.security;

import com.skillup.backend.model.Role;
import com.skillup.backend.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789-abcdefghijklmnop";

    private static User user() {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", 42L);
        u.setEmail("a@b.c");
        u.setRole(Role.RECRUITER);
        return u;
    }

    @Test
    void roundTripsAValidToken() {
        JwtService jwt = new JwtService(SECRET, 1, JsonMapper.builder().build());
        AuthUser parsed = jwt.parse(jwt.generate(user()));
        assertThat(parsed).isEqualTo(new AuthUser(42L, "a@b.c", Role.RECRUITER));
    }

    @Test
    void rejectsTamperedAndForeignTokens() {
        JwtService jwt = new JwtService(SECRET, 1, JsonMapper.builder().build());
        String token = jwt.generate(user());
        String[] parts = token.split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"role\":\"ADMIN\",\"exp\":9999999999}".getBytes());
        assertThat(jwt.parse(parts[0] + "." + forgedPayload + "." + parts[2])).isNull();

        JwtService other = new JwtService("another-secret-0123456789-abcdefghijklmno", 1, JsonMapper.builder().build());
        assertThat(other.parse(token)).isNull();
        assertThat(jwt.parse("garbage")).isNull();
    }

    @Test
    void rejectsExpiredTokens() {
        JwtService jwt = new JwtService(SECRET, 0, JsonMapper.builder().build());
        assertThat(jwt.parse(jwt.generate(user()))).isNull();
    }
}

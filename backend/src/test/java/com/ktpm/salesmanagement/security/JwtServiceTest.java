package com.ktpm.salesmanagement.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ktpm.salesmanagement.entity.User;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private static final String SECRET_A = "test-secret-A-must-be-at-least-32-bytes-long";
    private static final String SECRET_B = "test-secret-B-must-be-at-least-32-bytes-long";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void validJwtContainsSessionIdentityRoleAuthVersionAndTempPasswordFlag() {
        JwtService service = service(SECRET_A, 60_000, NOW);
        String sid = UUID.randomUUID().toString();
        var claims = service.parseAndValidate(service.generateToken(principal(sid, true), sid, NOW.plusSeconds(60)));

        assertThat(claims.getSubject()).isEqualTo("10");
        assertThat(claims.get("sid", String.class)).isEqualTo(sid);
        assertThat(claims.get("userId", Long.class)).isEqualTo(10L);
        assertThat(claims.get("username", String.class)).isEqualTo("admin01");
        assertThat(claims.get("role", String.class)).isEqualTo("MANAGER");
        assertThat(claims.get("ver", Long.class)).isEqualTo(3L);
        assertThat(claims.get("mcp", Boolean.class)).isTrue();
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    void jwtWithWrongSignatureIsRejected() {
        String sid = UUID.randomUUID().toString();
        String token = service(SECRET_A, 60_000, NOW).generateToken(principal(sid, false));
        assertThatThrownBy(() -> service(SECRET_B, 60_000, NOW).parseAndValidate(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredJwtIsRejected() {
        String sid = UUID.randomUUID().toString();
        String token = service(SECRET_A, 1_000, NOW).generateToken(principal(sid, false));
        JwtService later = service(SECRET_A, 1_000, NOW.plusSeconds(10));
        assertThatThrownBy(() -> later.parseAndValidate(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    private static JwtService service(String secret, long expiration, Instant now) {
        return new JwtService(new JwtProperties(secret, expiration), Clock.fixed(now, ZoneOffset.UTC));
    }

    private static CustomUserPrincipal principal(String sessionId, boolean mustChangePassword) {
        User user = new User();
        user.setId(10L);
        user.setUsername("admin01");
        user.setPasswordHash("unused-hash");
        user.setFullName("Manager Demo");
        user.setRole("MANAGER");
        user.setStatus("ACTIVE");
        user.setAuthVersion(3L);
        user.setMustChangePassword(mustChangePassword);
        return CustomUserPrincipal.from(user, sessionId);
    }
}

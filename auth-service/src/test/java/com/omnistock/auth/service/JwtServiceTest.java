package com.omnistock.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

class JwtServiceTest {

    private static final String SECRET = "OmniStockSecretKeyForJwtAuthentication2026";

    private final JwtService jwtService = new JwtService(SECRET, 3_600_000);

    @Test
    void generatedTokenContainsUsernameAndRole() {
        String token = jwtService.generateToken("alice", "ADMIN");

        Claims claims = jwtService.parseToken(token);

        assertNotNull(token);
        assertEquals("alice", claims.getSubject());
        assertEquals("ADMIN", claims.get("role", String.class));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService shortLived = new JwtService(SECRET, -1_000);
        String token = shortLived.generateToken("alice", "USER");

        assertThrows(JwtException.class, () -> jwtService.parseToken(token));
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        JwtService other = new JwtService("AnotherSecretKeyThatIsAtLeast32Bytes!!", 3_600_000);
        String forged = other.generateToken("mallory", "ADMIN");

        assertThrows(JwtException.class, () -> jwtService.parseToken(forged));
    }

    @Test
    void garbageTokenIsRejected() {
        assertThrows(JwtException.class, () -> jwtService.parseToken("not-a-jwt"));
    }
}

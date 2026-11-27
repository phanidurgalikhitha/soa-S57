package com.omnistock.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import reactor.core.publisher.Mono;

class JwtAuthenticationFilterTest {

    private static final String SECRET = "OmniStockSecretKeyForJwtAuthentication2026";

    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(SECRET);

    private final AtomicBoolean chainCalled = new AtomicBoolean(false);
    private final AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    private final GatewayFilterChain chain = exchange -> {
        chainCalled.set(true);
        forwarded.set(exchange);
        return Mono.empty();
    };

    private String token(String secret, String user, String role, long ttlMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject(user)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMs))
                .signWith(key)
                .compact();
    }

    private MockServerWebExchange get(String path, String authHeader) {
        MockServerHttpRequest.BaseBuilder<?> builder = MockServerHttpRequest.get(path);
        if (authHeader != null) {
            builder.header("Authorization", authHeader);
        }
        return MockServerWebExchange.from(builder.build());
    }

    private MockServerWebExchange delete(String path, String authHeader) {
        return MockServerWebExchange.from(
                MockServerHttpRequest.delete(path).header("Authorization", authHeader).build());
    }

    private int run(MockServerWebExchange exchange) {
        filter.filter(exchange, chain).block();
        return exchange.getResponse().getStatusCode() == null
                ? 200
                : exchange.getResponse().getStatusCode().value();
    }

    // ---------- public endpoints ----------

    @Test
    void loginIsPublic() {
        int status = run(get("/auth-service/auth/login", null));

        assertTrue(chainCalled.get());
        assertEquals(200, status);
    }

    @Test
    void registerIsPublic() {
        run(get("/auth-service/auth/register", null));

        assertTrue(chainCalled.get());
    }

    // ---------- rejected requests ----------

    @Test
    void missingTokenIsRejectedWith401() {
        int status = run(get("/product-service/products", null));

        assertEquals(401, status);
        assertFalse(chainCalled.get());
    }

    @Test
    void nonBearerHeaderIsRejectedWith401() {
        int status = run(get("/product-service/products", "Basic dXNlcjpwYXNz"));

        assertEquals(401, status);
        assertFalse(chainCalled.get());
    }

    @Test
    void garbageTokenIsRejectedWith401() {
        int status = run(get("/product-service/products", "Bearer not-a-jwt"));

        assertEquals(401, status);
        assertFalse(chainCalled.get());
    }

    @Test
    void expiredTokenIsRejectedWith401() {
        String expired = token(SECRET, "alice", "USER", -60_000);

        int status = run(get("/order-service/orders", "Bearer " + expired));

        assertEquals(401, status);
        assertFalse(chainCalled.get());
    }

    @Test
    void tokenSignedWithWrongSecretIsRejectedWith401() {
        String forged = token("AnotherSecretKeyThatIsAtLeast32Bytes!!", "mallory", "ADMIN", 60_000);

        int status = run(get("/inventory-service/inventory", "Bearer " + forged));

        assertEquals(401, status);
        assertFalse(chainCalled.get());
    }

    // ---------- accepted requests ----------

    @Test
    void validTokenIsForwardedWithUserHeaders() {
        String valid = token(SECRET, "alice", "USER", 60_000);

        int status = run(get("/product-service/products", "Bearer " + valid));

        assertEquals(200, status);
        assertTrue(chainCalled.get());
        assertNotNull(forwarded.get());
        assertEquals("alice",
                forwarded.get().getRequest().getHeaders().getFirst("X-User-Name"));
        assertEquals("USER",
                forwarded.get().getRequest().getHeaders().getFirst("X-User-Role"));
    }

    // ---------- role-based access ----------

    @Test
    void deleteAsUserIsForbiddenWith403() {
        String user = token(SECRET, "alice", "USER", 60_000);

        int status = run(delete("/product-service/products/1", "Bearer " + user));

        assertEquals(403, status);
        assertFalse(chainCalled.get());
    }

    @Test
    void deleteAsAdminIsAllowed() {
        String admin = token(SECRET, "admin", "ADMIN", 60_000);

        int status = run(delete("/product-service/products/1", "Bearer " + admin));

        assertEquals(200, status);
        assertTrue(chainCalled.get());
    }
}

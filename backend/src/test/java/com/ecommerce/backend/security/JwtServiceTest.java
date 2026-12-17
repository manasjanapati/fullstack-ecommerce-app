package com.ecommerce.backend.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey",
                "test-secret-key-that-is-at-least-32-bytes-long");
    }

    @Test
    void tokenRoundTripKeepsTheEmail() {
        String token = jwtService.generateToken("alice@example.com");

        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractEmail(token)).isEqualTo("alice@example.com");
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateToken("alice@example.com");
        String tampered = token.substring(0, token.length() - 2)
                + (token.endsWith("AA") ? "BB" : "AA");

        assertThat(jwtService.isTokenValid(tampered)).isFalse();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService other = new JwtService();
        ReflectionTestUtils.setField(other, "secretKey",
                "a-completely-different-secret-key-of-32-bytes");

        assertThat(jwtService.isTokenValid(other.generateToken("alice@example.com"))).isFalse();
    }
}

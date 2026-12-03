package com.civicpulse;

import com.civicpulse.model.Role;
import com.civicpulse.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private final JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123456");

    @Test
    void roundTripKeepsClaims() {
        String token = jwt.generate(7L, "a@b.com", Role.ADMIN);
        Claims c = jwt.parse(token);
        assertEquals("a@b.com", c.getSubject());
        assertEquals("ADMIN", c.get("role", String.class));
        assertEquals(7L, ((Number) c.get("uid")).longValue());
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwt.generate(1L, "a@b.com", Role.CITIZEN);
        assertThrows(JwtException.class, () -> jwt.parse(token + "x"));
    }
}

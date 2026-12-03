package com.civicpulse.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Duration;

/**
 * Brute-force protection: max 20 login/register calls per minute per client IP, counted in Redis.
 * If Redis is down we let the request through (availability over strictness).
 * Behind a reverse proxy, read X-Forwarded-For instead of getRemoteAddr().
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_PER_MINUTE = 20;
    private final StringRedisTemplate redis;

    public RateLimitFilter(StringRedisTemplate redis) { this.redis = redis; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !("POST".equals(req.getMethod()) && req.getRequestURI().startsWith("/api/auth/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean blocked = false;
        try {
            String key = "rl:auth:" + req.getRemoteAddr();
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1) redis.expire(key, Duration.ofMinutes(1));
            blocked = count != null && count > MAX_PER_MINUTE;
        } catch (Exception ignored) {
            // Redis unavailable -> do not block users
        }
        if (blocked) {
            res.setStatus(429);
            res.setContentType("application/json");
            res.getWriter().write("{\"message\":\"Too many attempts. Please wait a minute and try again.\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}

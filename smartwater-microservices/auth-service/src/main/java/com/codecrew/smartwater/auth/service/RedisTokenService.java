package com.codecrew.smartwater.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class RedisTokenService {

    private static final Logger logger = LoggerFactory.getLogger(RedisTokenService.class);

    private static final String BLACKLIST_KEY_PREFIX = "smartwater::jwt:blacklist:";
    private static final String RESET_TOKEN_KEY_PREFIX = "smartwater::reset:token:";
    private static final String RESET_USER_KEY_PREFIX = "smartwater::reset:user:";

    private final StringRedisTemplate redisTemplate;

    public RedisTokenService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    // ==================== JWT Logout Blacklist ====================

    public void blacklistJwt(String token, long remainingExpirationMs) {
        if (token == null || token.isBlank() || remainingExpirationMs <= 0) {
            return;
        }
        redisTemplate.opsForValue().set(
                BLACKLIST_KEY_PREFIX + token,
                "REVOKED",
                Duration.ofMillis(remainingExpirationMs)
        );
        logger.info("Blacklisted JWT in Redis (TTL={}s)", remainingExpirationMs / 1000);
    }

    public boolean isJwtBlacklisted(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_KEY_PREFIX + token));
    }

    // ==================== Auto-Expiring Password Reset Tokens ====================

    public void storePasswordResetToken(Long userId, String token, Duration ttl) {
        String userKey = RESET_USER_KEY_PREFIX + userId;

        // Revoke any earlier active reset token for the same user
        String previousToken = redisTemplate.opsForValue().get(userKey);
        if (previousToken != null && !previousToken.isBlank()) {
            redisTemplate.delete(RESET_TOKEN_KEY_PREFIX + previousToken);
        }

        redisTemplate.opsForValue().set(RESET_TOKEN_KEY_PREFIX + token, String.valueOf(userId), ttl);
        redisTemplate.opsForValue().set(userKey, token, ttl);
        logger.info("Stored auto-expiring password reset token in Redis for userId={} (TTL={} min)",
                userId, ttl.toMinutes());
    }

    public Optional<Long> getUserIdByResetToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String userIdStr = redisTemplate.opsForValue().get(RESET_TOKEN_KEY_PREFIX + token.trim());
        if (userIdStr == null || userIdStr.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(userIdStr));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    public void deletePasswordResetToken(Long userId, String token) {
        if (token != null && !token.isBlank()) {
            redisTemplate.delete(RESET_TOKEN_KEY_PREFIX + token.trim());
        }
        if (userId != null) {
            redisTemplate.delete(RESET_USER_KEY_PREFIX + userId);
        }
    }
}
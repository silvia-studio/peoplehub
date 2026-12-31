package com.silviastudio.peoplehub.common.security;

import com.silviastudio.peoplehub.common.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;

@Service
public class JwtService {

    private final SecretKey key;
    private final long accessSeconds;
    private final long refreshSeconds;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public JwtService(AppProperties props, Clock clock) {
        byte[] raw = props.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (raw.length < 32) {
            throw new IllegalStateException("peoplehub.jwt.secret 至少 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(raw);
        this.accessSeconds = props.jwt().accessTtl().toSeconds();
        this.refreshSeconds = props.jwt().refreshTtl().toSeconds();
        this.clock = clock;
    }

    public String createAccessToken(Long userId, String username) {
        Instant now = Instant.now(clock);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessSeconds)))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String generateRefreshToken() {
        byte[] buf = new byte[32];
        random.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    public String hashRefreshToken(String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public long getAccessExpiresInSeconds() {
        return accessSeconds;
    }

    public long getRefreshExpiresInSeconds() {
        return refreshSeconds;
    }
}

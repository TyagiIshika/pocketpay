package com.ishika.pocketpay.auth;

import com.ishika.pocketpay.user.Role;
import com.ishika.pocketpay.user.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/**
 * Stateless auth: server pe session store nahi karte, token me hi user id + role sign karke dete hai.
 * Har request pe sirf signature verify karna hota hai, DB call nahi.
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final Duration expiry;
    private final Clock clock;

    public JwtService(@Value("${pocketpay.jwt.secret}") String base64Secret,
                      @Value("${pocketpay.jwt.expiry-minutes}") long expiryMinutes,
                      Clock clock) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.expiry = Duration.ofMinutes(expiryMinutes);
        this.clock = clock;
    }

    public String generateToken(User user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .setSubject(String.valueOf(user.getId()))
                .claim("phone", user.getPhone())
                .claim("role", user.getRole().name())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plus(expiry)))
                .signWith(key)
                .compact();
    }

    public long expirySeconds() {
        return expiry.toSeconds();
    }

    /** Token valid hai to AuthUser, warna empty (expired, tampered, garbage sab ka yahi result) */
    public Optional<AuthUser> parse(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .setClock(() -> Date.from(clock.instant()))
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return Optional.of(new AuthUser(
                    Long.valueOf(claims.getSubject()),
                    claims.get("phone", String.class),
                    Role.valueOf(claims.get("role", String.class))));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}

package com.silviastudio.peoplehub.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserContextLoader userContextLoader;

    public JwtAuthenticationFilter(JwtService jwtService, UserContextLoader userContextLoader) {
        this.jwtService = jwtService;
        this.userContextLoader = userContextLoader;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader(HttpHeaders.AUTHORIZATION);
        String token = null;
        if (header != null && header.startsWith("Bearer ")) {
            token = header.substring(7).trim();
        } else if ("/api/sse/subscribe".equals(req.getRequestURI())) {
            String q = req.getParameter("token");
            if (q != null && !q.isBlank()) token = q.trim();
        }
        if (token != null) {
            try {
                Claims claims = jwtService.parse(token);
                Long userId = Long.parseLong(claims.getSubject());
                LoginUser user = userContextLoader.loadById(userId);
                if (user != null) {
                    List<SimpleGrantedAuthority> authorities = user.permissions().stream()
                            .map(SimpleGrantedAuthority::new)
                            .toList();
                    var auth = new UsernamePasswordAuthenticationToken(user, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (JwtException | IllegalArgumentException ignored) {
                // 无效令牌交给 Spring Security 统一返回 401
            }
        }
        chain.doFilter(req, res);
    }
}

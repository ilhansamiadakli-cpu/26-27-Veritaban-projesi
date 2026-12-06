package com.otel.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String REJECT_REASON_ATTR = "otel.jwt.rejectReason";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            if (token.isEmpty()) {
                request.setAttribute(REJECT_REASON_ATTR, "GECERSIZ");
                SecurityContextHolder.clearContext();
            } else {
                try {
                    AppPrincipal principal = jwtService.parseAndValidate(token);
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + principal.rol().name()));
                    var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    MDC.put("user", principal.kullaniciAdi());
                    MDC.put("rol", principal.rol().name());
                } catch (ExpiredJwtException ex) {
                    request.setAttribute(REJECT_REASON_ATTR, "SURESI_DOLMUS");
                    SecurityContextHolder.clearContext();
                } catch (JwtException | IllegalArgumentException ex) {
                    request.setAttribute(REJECT_REASON_ATTR, "GECERSIZ");
                    SecurityContextHolder.clearContext();
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}

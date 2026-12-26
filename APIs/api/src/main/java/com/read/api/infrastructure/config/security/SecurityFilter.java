package com.read.api.infrastructure.config.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.read.api.api.dto.ResponseHTTP;
import com.read.api.infrastructure.config.security.classes.UserPrincipal;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.HttpStatus;

import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SecurityFilter extends OncePerRequestFilter {

    TokenService tokenService;
    CustomUserDetailsService userDetailsService;
    ObjectMapper mapper;

    @Override
    @ObservedMetric("security.filter.do.filter.internal")
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String token = this.recoverToken(request);
        if (token != null && !authenticate(token, response)) return;

        filterChain.doFilter(request, response);
    }

    private boolean authenticate(String token, HttpServletResponse response) throws IOException {
        Result<Long> userId = tokenService.validateAccessToken(token);
        if (userId.isFailure()) return reject(response, userId.getMessage());

        try {
            UserPrincipal user = userDetailsService.loadUserById(userId.getValue());
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
            return true;
        } catch (AuthenticationException e) {
            return reject(response, e.getMessage());
        }
    }

    private boolean reject(HttpServletResponse response, String reason) throws IOException {
        log.warn("Authentication failed: {}", reason);
        SecurityContextHolder.clearContext();
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json;charset=UTF-8");
        mapper.writeValue(response.getWriter(), ResponseHTTP.error(reason));
        return false;
    }

    public String recoverToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || authHeader.isBlank() || !authHeader.startsWith("Bearer ")) {
            return null;
        }

        return authHeader.replace("Bearer ", "");
    }

}
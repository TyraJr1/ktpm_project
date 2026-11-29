package com.ktpm.salesmanagement.security;

import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.entity.UserSession;
import com.ktpm.salesmanagement.exception.ApiErrorResponse;
import com.ktpm.salesmanagement.repository.UserRepository;
import com.ktpm.salesmanagement.repository.UserSessionRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final String BEARER_PREFIX = "Bearer ";
    private static final Set<String> TEMP_PASSWORD_ALLOWED_PATHS = Set.of(
            "/api/auth/change-password",
            "/api/auth/logout",
            "/api/auth/me"
    );

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            ObjectMapper objectMapper
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if ("/api/auth/login".equals(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Claims claims = jwtService.parseAndValidate(authorization.substring(BEARER_PREFIX.length()));
                String sessionId = claims.get("sid", String.class);
                Number userIdNum = claims.get("userId", Number.class);
                Number authVersionNum = claims.get("ver", Number.class);
                String tokenRole = claims.get("role", String.class);
                if (sessionId == null || userIdNum == null || authVersionNum == null) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }

                Long userId = userIdNum.longValue();
                Long tokenAuthVersion = authVersionNum.longValue();
                Instant now = jwtService.nowInstant();

                UserSession session = userSessionRepository.findById(sessionId).orElse(null);
                User user = userRepository.findById(userId).orElse(null);

                if (session == null || user == null
                        || session.getRevokedAt() != null
                        || !session.getExpiresAt().isAfter(now)
                        || !Objects.equals(session.getUser().getId(), userId)
                        || !"ACTIVE".equals(user.getStatus())
                        || !Objects.equals(session.getAuthVersion(), user.getAuthVersion())
                        || !Objects.equals(tokenAuthVersion, user.getAuthVersion())
                        || !Objects.equals(tokenRole, user.getRole())) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }

                CustomUserPrincipal principal = CustomUserPrincipal.from(user, sessionId);
                var authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);

                if (principal.isMustChangePassword()) {
                    boolean allowedTempPath = TEMP_PASSWORD_ALLOWED_PATHS.contains(path)
                            || ("GET".equalsIgnoreCase(request.getMethod()) && path.startsWith("/api/uploads/"));
                    if (!allowedTempPath) {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        response.setCharacterEncoding("UTF-8");
                        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                                Instant.now(),
                                403,
                                "Forbidden",
                                "PASSWORD_CHANGE_REQUIRED",
                                "Tài khoản đang sử dụng mật khẩu tạm. Vui lòng đổi mật khẩu cá nhân trước khi sử dụng chức năng.",
                                path,
                                Map.of(),
                                Map.of()
                        ));
                        return;
                    }
                }
            } catch (JwtException | IllegalArgumentException exception) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}

package com.eams.course.security;

import com.eams.common.api.Result;
import com.eams.common.context.UserContext;
import com.eams.common.enums.PlatformRole;
import com.eams.common.enums.ResultCode;
import com.eams.common.security.JwtTokenService;
import com.eams.course.mapper.PlatformAccountMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** 在进入课程服务的 Controller 前校验登录状态。 */
@Component
public class CourseJwtFilter extends OncePerRequestFilter {
    public static final String PLAYBACK_COOKIE = "eams_learning";
    private static final Pattern PLAYBACK_PATH = Pattern.compile("/learning/(?:preview/)?courses/[0-9]+/lessons/[0-9]+/video");
    private static final Pattern CATALOG_PATH = Pattern.compile(
            "/catalog/(?:packages(?:/[0-9]+)?|courses(?:/[0-9]+(?:/lessons(?:/[0-9]+/preview)?)?)?|creators/[0-9]+)");

    private final JwtTokenService jwtTokenService;
    private final ObjectMapper objectMapper;

    private final PlatformAccountMapper platformAccountMapper;

    public CourseJwtFilter(JwtTokenService jwtTokenService, ObjectMapper objectMapper,
                           PlatformAccountMapper platformAccountMapper) {
        this.jwtTokenService = jwtTokenService;
        this.objectMapper = objectMapper;
        this.platformAccountMapper = platformAccountMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        String method = request.getMethod();
        boolean catalogRead = isReadMethod(method) && CATALOG_PATH.matcher(path).matches();
        // 文档和静态资源可直接打开，文档发出的业务请求仍会经过过滤器。
        return CorsUtils.isPreFlightRequest(request)
                || (HttpMethod.DELETE.matches(method) && "/learning/session".equals(path))
                || catalogRead
                || "/doc.html".equals(path)
                || "/favicon.ico".equals(path)
                || "/swagger-ui.html".equals(path)
                || path.startsWith("/swagger-ui/")
                || path.startsWith("/webjars/")
                || "/v3/api-docs".equals(path)
                || "/v3/api-docs.yaml".equals(path)
                || path.startsWith("/v3/api-docs/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        UserContext.UserInfo user = authorization == null && isReadMethod(request.getMethod()) && PLAYBACK_PATH.matcher(request.getServletPath()).matches()
                ? jwtTokenService.authenticatePlayback(readPlaybackCookie(request))
                : jwtTokenService.authenticate(authorization);
        PlatformRole role = user == null ? null : platformAccountMapper.findActiveRole(user.getUserId());
        if (role == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getOutputStream(), Result.failed(ResultCode.UNAUTHORIZED));
            return;
        }

        user.setPlatformRole(role);
        UserContext.set(user);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // 请求结束后清除身份，避免线程复用时带到下一个请求。
            UserContext.remove();
        }
    }

    private boolean isReadMethod(String method) {
        return HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method);
    }

    private String readPlaybackCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (PLAYBACK_COOKIE.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }
}

package com.trippact.trippact.config;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

@Configuration
public class SecurityConfig implements WebMvcConfigurer, HandlerInterceptor {
    private static final Set<String> PUBLIC_PAGES = Set.of("/login", "/register");
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    private static final PathPattern ADMIN_PATH = PathPatternParser.defaultInstance.parse("/admin/**");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/**").excludePathPatterns("/css/**", "/error");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        var path = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication();
        var session = request.getSession(false);
        UserView user = session == null ? null : (UserView) session.getAttribute("user");

        // Protected pages require a logged-in session.
        if (!PUBLIC_PAGES.contains(path.value()) && user == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        if (ADMIN_PATH.matches(path) && (user == null || user.role() != AccountRole.ADMIN)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }

        // A hidden form token must match the token in this browser's session.
        String token = session == null ? null : (String) session.getAttribute("csrfToken");
        if (SAFE_METHODS.contains(request.getMethod())) {
            if (token == null) {
                token = UUID.randomUUID().toString();
                request.getSession().setAttribute("csrfToken", token);
            }
        } else if (token == null || !token.equals(request.getParameter("_csrf"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid request token.");
            return false;
        }

        request.setAttribute("csrfToken", token);
        response.setHeader("Cache-Control", "no-store");
        return true;
    }
}

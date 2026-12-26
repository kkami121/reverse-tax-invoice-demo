package com.example.taxinvoice.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Optional;

@RequiredArgsConstructor
public class LoginInterceptor implements HandlerInterceptor {

    public static final String LOGIN_USER = "LOGIN_USER";

    private final CurrentUserProvider currentUserProvider;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        Optional<LoginUser> user = currentUserProvider.resolve(request);
        if (user.isPresent()) {
            request.setAttribute(LOGIN_USER, user.get());
            return true;
        }

        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains("text/html")) {
            response.sendRedirect(request.getContextPath() + "/unauthorized.html");
        } else {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"UNAUTHORIZED\"}");
        }
        return false;
    }
}

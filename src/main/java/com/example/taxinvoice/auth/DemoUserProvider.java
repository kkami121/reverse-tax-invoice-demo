package com.example.taxinvoice.auth;

import com.example.taxinvoice.client.InvoiceApiProperties;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** 누구나 가짜 사용자로 자동 로그인시키는 데모용 구현. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.auth-mode", havingValue = "demo", matchIfMissing = true)
public class DemoUserProvider implements CurrentUserProvider {

    private static final LoginUser DEMO_USER = new LoginUser("DEMO-001", "홍길동", "hong@example.com");

    private final InvoiceApiProperties properties;

    @PostConstruct
    void warnWhenConnectedToRealApi() {
        if ("http".equalsIgnoreCase(properties.getMode())) {
            log.warn("[Auth] 데모 로그인 상태로 외부 API에 연결합니다. 접속한 누구나 발행할 수 있으니 외부에 공개하지 마세요.");
        }
    }

    @Override
    public Optional<LoginUser> resolve(HttpServletRequest request) {
        return Optional.of(DEMO_USER);
    }
}

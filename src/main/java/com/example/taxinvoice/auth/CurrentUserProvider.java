package com.example.taxinvoice.auth;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

/**
 * 요청을 보낸 사용자를 알아내는 자리. 실제 인증(SSO, OAuth 등)을 붙일 때 이 인터페이스를 구현한다.
 * 빈 값을 돌려주면 접근이 거부된다.
 */
public interface CurrentUserProvider {

    Optional<LoginUser> resolve(HttpServletRequest request);
}

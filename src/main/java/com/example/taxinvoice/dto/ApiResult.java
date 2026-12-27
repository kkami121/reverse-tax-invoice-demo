package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

/** 세 가지 응답의 공통 부분. */
@Getter
@Setter
public class ApiResult {

    /** 요청이 처리됐는지 알 수 없을 때(응답 없음)의 코드. 다시 발행하면 중복될 수 있다. */
    public static final String NO_RESPONSE = "API_NO_RESPONSE";

    private boolean success;
    private String code;
    private String message;

    /** 외부에서 실제로 처리됐는지 알 수 없는 결과인지. 게이트웨이 오류(5xx)도 처리된 뒤에 날 수 있다. */
    public boolean isUnknown() {
        return !success && code != null && (code.equals(NO_RESPONSE) || code.startsWith("API_HTTP_5"));
    }

    public static <T extends ApiResult> T fail(T result, String code, String message) {
        result.setSuccess(false);
        result.setCode(code);
        result.setMessage(message);
        return result;
    }
}

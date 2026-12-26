package com.example.taxinvoice.logging;

import java.util.regex.Pattern;

/**
 * 로그에 남기기 전에 개인정보와 토큰을 가린다. 모든 로그가 이 클래스를 거친다(logback-spring.xml).
 * 이름은 모양만으로 구분할 수 없으므로 로그를 남기는 쪽에서 {@link #maskName}을 써야 한다.
 */
public final class SensitiveDataMasker {

    private static final Pattern EMAIL = Pattern.compile("[\\w.%+-]+@[\\w-]+(?:\\.[\\w-]+)+");
    private static final Pattern PHONE = Pattern.compile("(?<![\\w-])0\\d{1,2}-?\\d{3,4}-?\\d{4}(?![\\w-])");
    private static final Pattern BUSINESS_NO = Pattern.compile("(?<![\\w-])\\d{3}-?\\d{2}-?\\d{5}(?![\\w-])");
    private static final Pattern BEARER = Pattern.compile("(?i)\\b(bearer|basic)\\s+[\\w.~+/=-]{6,}");
    private static final Pattern KEY_VALUE = Pattern.compile(
            "(?i)(token|authorization|password|secret)(\"?\\s*[=:]\\s*\"?)[^\\s\",}]+");
    /** DB 오류 메시지에 붙는 행 내용. */
    private static final Pattern ROW_CONTENTS = Pattern.compile("(?i)(failing row contains|실패한 자료)[^\\r\\n]*");

    private SensitiveDataMasker() {
    }

    public static String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String masked = ROW_CONTENTS.matcher(text).replaceAll("$1 ***");
        masked = BEARER.matcher(masked).replaceAll("$1 ***");
        masked = KEY_VALUE.matcher(masked).replaceAll("$1$2***");
        masked = EMAIL.matcher(masked).replaceAll("***@***");
        masked = PHONE.matcher(masked).replaceAll("***-****-****");
        return BUSINESS_NO.matcher(masked).replaceAll("***-**-*****");
    }

    /** 첫 글자만 남긴다: 홍길동 → 홍** */
    public static String maskName(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        return name.length() == 1 ? "*" : name.charAt(0) + "*".repeat(name.length() - 1);
    }
}

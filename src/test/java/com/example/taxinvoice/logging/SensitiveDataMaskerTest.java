package com.example.taxinvoice.logging;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SensitiveDataMaskerTest {

    @Test
    void masksPersonalDataAndTokens() {
        String masked = SensitiveDataMasker.mask(
                "mail=hong@example.com tel=010-0000-0000 biz=000-00-00000 raw=0000000000 token=abc123 Bearer abcdefgh");
        assertThat(masked).doesNotContain("hong", "0000", "abc123", "abcdefgh");
    }

    @Test
    void keepsApprovalNumberReadable() {
        assertThat(SensitiveDataMasker.mask("approval DEMO-20300115-000001")).contains("DEMO-20300115-000001");
    }

    @Test
    void masksName() {
        assertThat(SensitiveDataMasker.maskName("홍길동")).isEqualTo("홍**");
        assertThat(SensitiveDataMasker.maskName("홍")).isEqualTo("*");
    }
}

package com.example.taxinvoice.client;

import java.util.List;

public class InvalidInvoiceApiSettingsException extends RuntimeException {

    public InvalidInvoiceApiSettingsException(List<String> problems) {
        super("외부 API 설정이 올바르지 않습니다.\n  - " + String.join("\n  - ", problems));
    }
}

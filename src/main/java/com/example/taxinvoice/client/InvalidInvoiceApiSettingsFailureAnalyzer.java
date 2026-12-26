package com.example.taxinvoice.client;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** 설정이 빠졌을 때 긴 스택 대신 무엇이 빠졌는지만 보여준다. */
public class InvalidInvoiceApiSettingsFailureAnalyzer
        extends AbstractFailureAnalyzer<InvalidInvoiceApiSettingsException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, InvalidInvoiceApiSettingsException cause) {
        return new FailureAnalysis(cause.getMessage(),
                ".env.example과 config/field-mapping.example.json을 참고해 값을 채우거나, "
                        + "INVOICE_API_MODE=mock으로 실행하세요.", cause);
    }
}

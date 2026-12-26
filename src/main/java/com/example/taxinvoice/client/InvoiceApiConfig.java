package com.example.taxinvoice.client;

import com.example.taxinvoice.client.http.FieldMapping;
import com.example.taxinvoice.client.http.HttpInvoiceApiClient;
import com.example.taxinvoice.client.http.HttpSettingsValidator;
import com.example.taxinvoice.client.mock.MockInvoiceApiClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;

/** INVOICE_API_MODE에 따라 구현을 고르는 유일한 곳. */
@Slf4j
@Configuration
public class InvoiceApiConfig {

    @Bean
    InvoiceApiClient invoiceApiClient(InvoiceApiProperties properties) {
        String mode = properties.getMode() == null || properties.getMode().isBlank()
                ? "mock" : properties.getMode().trim().toLowerCase();
        log.info("[InvoiceApi] mode={}", mode);
        return switch (mode) {
            case "mock" -> new MockInvoiceApiClient(Clock.systemDefaultZone(), properties.getMockStateStep());
            case "http" -> {
                FieldMapping mapping = HttpSettingsValidator.validate(properties);
                yield new HttpInvoiceApiClient(properties, mapping);
            }
            default -> throw new InvalidInvoiceApiSettingsException(
                    List.of("INVOICE_API_MODE: mock 또는 http만 쓸 수 있습니다."));
        };
    }
}

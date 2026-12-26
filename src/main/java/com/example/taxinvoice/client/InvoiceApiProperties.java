package com.example.taxinvoice.client;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** 외부 API 접속 정보. 토큰이 있으므로 toString을 만들지 않는다. */
@Getter
@Setter
@ConfigurationProperties(prefix = "invoice.api")
public class InvoiceApiProperties {

    private String mode;
    private String baseUrl;
    private String pathIssue;
    private String pathList;
    private String pathState;
    private String authHeader;
    private String authFormat;
    private String token;
    private String channel;
    private String companyBusinessNo;
    private String mappingFile;
    private Duration connectTimeout = Duration.ofSeconds(5);
    private Duration readTimeout = Duration.ofSeconds(30);

    /** 가짜 API에서 상태가 한 단계 바뀌는 데 걸리는 시간. */
    private Duration mockStateStep = Duration.ofSeconds(20);
}

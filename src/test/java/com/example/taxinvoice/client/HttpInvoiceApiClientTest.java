package com.example.taxinvoice.client;

import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 저장소에 있는 예시 대응표로 로컬 가짜 서버와 통신한다. 외부로 나가는 요청은 없다. */
@ExtendWith(OutputCaptureExtension.class)
class HttpInvoiceApiClientTest {

    private HttpServer server;
    private String path;
    private String authHeader;
    private JsonNode body;
    private int status = 200;
    private String reply = "{}";
    private long delayMillis;
    private InvoiceApiProperties properties;

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestURI().getPath();
            authHeader = exchange.getRequestHeaders().getFirst("X-Demo-Key");
            body = JsonMapper.builder().build().readTree(exchange.getRequestBody().readAllBytes());
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();

        properties = new InvoiceApiProperties();
        properties.setMode("http");
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setPathIssue("/demo/invoices");
        properties.setPathList("/demo/invoices/search");
        properties.setPathState("/demo/invoices/states");
        properties.setAuthHeader("X-Demo-Key");
        properties.setAuthFormat("Demo {token}");
        properties.setToken("fake-token-value");
        properties.setChannel("DEMO");
        properties.setCompanyBusinessNo("0000000000");
        properties.setMappingFile("config/field-mapping.example.json");
        properties.setReadTimeout(Duration.ofMillis(700));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private InvoiceApiClient client() {
        return new InvoiceApiConfig().invoiceApiClient(properties);
    }

    @Test
    void issueSendsConfiguredPathHeaderAndFieldNames(CapturedOutput output) {
        reply = """
                {"outcome":{"ok":"yes","no":"0"},"body":{"receipt":"R-1"}}""";
        IssueRequest request = MockInvoiceApiClientTest.request("비고");
        request.getSupplier().setEmail("hong@example.com");

        IssueResult result = client().issue(request);

        assertThat(path).isEqualTo("/demo/invoices");
        assertThat(authHeader).isEqualTo("Demo fake-token-value");
        assertThat(body.at("/demoSource").asString()).isEqualTo("DEMO");
        assertThat(body.at("/demoOwner").asString()).isEqualTo("0000000000");
        assertThat(body.at("/demoSheets/0/sheetKind").asString()).isEqualTo("doc-a");
        assertThat(body.at("/demoSheets/0/seller/title").asString()).isEqualTo("예시물산");
        assertThat(body.at("/demoSheets/0/seller/phone/0").asString()).isEqualTo("010");
        assertThat(body.at("/demoSheets/0/sums/all").asString()).isEqualTo("110000");
        assertThat(body.at("/demoLines/0/goods").asString()).isEqualTo("샘플 품목");
        assertThat(body.at("/demoLines/0/writer").asString()).isEqualTo("DEMO-001");
        assertThat(body.at("/demoLines/0/count").isNumber()).isTrue();
        assertThat(body.toString()).doesNotContain("supplierName", "approvalNumber", "$");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getApprovalNumber()).isEqualTo("R-1");
        assertThat(output.getAll()).doesNotContain("fake-token-value", "hong@example.com", "예시물산", "0000000000");
    }

    @Test
    void listTranslatesRows() {
        reply = """
                {"outcome":{"ok":"yes"},"body":{"rows":[{"sheetDay":"20300115","receipt":"R-1","seller":"예시물산",
                "purchaser":"샘플상사","net":100000,"vat":10000,"all":110000,"kindText":"가","modeText":"나"}]}}""";
        ListRequest request = new ListRequest();
        request.setInvoiceKind("TAX");
        request.setDirection("PURCHASE");
        request.setIssueMode("REVERSE");
        request.setIncludeLines("Y");

        ListResult result = client().list(request);

        assertThat(path).isEqualTo("/demo/invoices/search");
        assertThat(body.at("/side").asString()).isEqualTo("dir-b");
        assertThat(body.at("/mode").asString()).isEqualTo("mode-c");
        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getRows().get(0).getSupplierName()).isEqualTo("예시물산");
        assertThat(result.getRows().get(0).getTotal()).isEqualTo(110_000L);
    }

    @Test
    void stateTranslatesRowsAndCodes() {
        reply = """
                {"outcome":{"ok":"yes"},"body":{"size":7,"rows":[{"writer":"DEMO-001","step":"S1",
                "stepText":"처리 중","gone":"no","sheetKey":"K-1"}]}}""";
        StateRequest request = new StateRequest();
        request.setDateBasis("ISSUED");
        request.setFrom("20300101");
        request.setTo("20300131");

        StateResult result = client().state(request);

        assertThat(path).isEqualTo("/demo/invoices/states");
        assertThat(body.at("/filter/basis").asString()).isEqualTo("by-b");
        assertThat(body.at("/filter/since").asString()).isEqualTo("20300101");
        assertThat(result.getTotalCount()).isEqualTo(7);
        assertThat(result.getRows().get(0).getStateName()).isEqualTo("처리 중");
        assertThat(result.getRows().get(0).getDeleted()).isEqualTo("N");
    }

    @Test
    void failureResponseKeepsCodeAndMessage() {
        reply = """
                {"outcome":{"ok":"no"},"body":{"failNo":"F-9","failText":"처리할 수 없습니다"}}""";
        IssueResult result = client().issue(MockInvoiceApiClientTest.request(""));
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getCode()).isEqualTo("F-9");
        assertThat(result.getMessage()).isEqualTo("처리할 수 없습니다");
    }

    @Test
    void httpErrorTimeoutAndBrokenBodyBecomeFailures() {
        status = 500;
        assertThat(client().issue(MockInvoiceApiClientTest.request("")).getCode()).isEqualTo("API_HTTP_500");

        status = 200;
        reply = "not json";
        assertThat(client().issue(MockInvoiceApiClientTest.request("")).getCode()).isEqualTo(ApiResult.NO_RESPONSE);

        reply = "{}";
        delayMillis = 1500;
        assertThat(client().issue(MockInvoiceApiClientTest.request("")).getCode()).isEqualTo(ApiResult.NO_RESPONSE);
    }

    @Test
    void missingSettingsAreAllReportedWithoutValues() {
        properties.setBaseUrl("");
        properties.setAuthHeader(null);
        properties.setMappingFile("config/no-such-file.json");
        assertThatThrownBy(this::client)
                .isInstanceOf(InvalidInvoiceApiSettingsException.class)
                .hasMessageContaining("INVOICE_API_BASE_URL")
                .hasMessageContaining("INVOICE_API_AUTH_HEADER")
                .hasMessageContaining("INVOICE_API_MAPPING_FILE")
                .hasMessageNotContaining("fake-token-value");
    }

    @Test
    void typoInMappingFileIsReported(@TempDir Path dir) throws Exception {
        String example = Files.readString(Path.of("config/field-mapping.example.json"));
        Path broken = dir.resolve("mapping.json");
        Files.writeString(broken, example.replace("$supplier.name", "$supplier.nmae"));
        properties.setMappingFile(broken.toString());
        assertThatThrownBy(this::client).hasMessageContaining("$supplier.nmae");
    }

    @Test
    void unknownModeStops() {
        properties.setMode("htp");
        assertThatThrownBy(this::client).hasMessageContaining("INVOICE_API_MODE");
    }
}

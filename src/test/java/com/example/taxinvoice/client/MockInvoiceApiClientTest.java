package com.example.taxinvoice.client;

import com.example.taxinvoice.client.mock.MockInvoiceApiClient;
import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class MockInvoiceApiClientTest {

    private static class MovableClock extends Clock {
        private Instant now = Instant.parse("2030-01-15T03:00:00Z");

        @Override public ZoneId getZone() { return ZoneId.of("Asia/Seoul"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(int seconds) { now = now.plusSeconds(seconds); }
    }

    private final MovableClock clock = new MovableClock();
    private final MockInvoiceApiClient client = new MockInvoiceApiClient(clock, Duration.ofSeconds(20));

    @Test
    void issuedInvoiceAppearsInListAndItsStateChangesOverTime() {
        IssueResult issued = client.issue(request(""));
        assertThat(issued.isSuccess()).isTrue();

        ListResult.Row row = list("PURCHASE").getRows().get(0);
        assertThat(row.getApprovalNumber()).isEqualTo(issued.getApprovalNumber());
        assertThat(row.getSupplierName()).isEqualTo("예시물산");
        assertThat(row.getTotal()).isEqualTo(110_000L);

        assertThat(latestState().getStateCode()).isEqualTo("REQUESTED");
        clock.advance(20);
        assertThat(latestState().getStateCode()).isEqualTo("APPROVED");
        clock.advance(20);
        assertThat(latestState().getStateCode()).isEqualTo("SENT");
    }

    @Test
    void rejectedInvoiceEndsAsRejected() {
        assertThat(client.issue(request("#반려")).isSuccess()).isTrue();
        clock.advance(60);
        assertThat(latestState().getStateCode()).isEqualTo("REJECTED");
    }

    @ParameterizedTest
    @CsvSource({"#오류,DEMO-400", "#중복,DEMO-409", "#무응답," + ApiResult.NO_RESPONSE})
    void failureKeywordsReproduceFailures(String note, String code) {
        int before = list("PURCHASE").getRows().size();
        IssueResult result = client.issue(request(note));
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getCode()).isEqualTo(code);
        assertThat(list("PURCHASE").getRows()).hasSize(before);
    }

    @Test
    void samplesFillMoreThanOnePage() {
        assertThat(list("SALES").getRows()).hasSizeGreaterThan(10);
        assertThat(list("PURCHASE").getRows()).hasSizeGreaterThan(10);
    }

    private ListResult list(String direction) {
        ListRequest request = new ListRequest();
        request.setInvoiceKind("TAX");
        request.setDirection(direction);
        request.setIssueMode("ALL");
        return client.list(request);
    }

    private StateResult.Row latestState() {
        StateRequest request = new StateRequest();
        request.setDateBasis("ISSUED");
        request.setFrom("20300101");
        request.setTo("20300131");
        request.setRequesterId("DEMO-001");
        return client.state(request).getRows().get(0);
    }

    static IssueRequest request(String note) {
        IssueRequest request = new IssueRequest();
        request.setRequesterId("DEMO-001");
        request.setDocumentKind("TAX_INVOICE");
        request.setTaxation("TAXABLE");
        request.setSettlement("CLAIM");
        request.setDeliveryTarget("PARTNER");
        request.setAmendReason("");
        request.setSmsRequested("N");
        request.setWrittenOn("20300115");
        request.setSupplyTotal("100000");
        request.setTaxTotal("10000");
        request.setGrandTotal("110000");
        request.getSupplier().setName("예시물산");
        request.getSupplier().setBusinessNo("0000000000");
        request.getSupplier().setPhone1("010");
        request.getBuyer().setName("샘플상사");
        request.setNote(note);
        IssueRequest.Line line = new IssueRequest.Line();
        line.setLineNo("1");
        line.setProduct("샘플 품목");
        line.setQuantity("2");
        line.setUnitPrice("50000");
        line.setSupply("100000");
        line.setTax("10000");
        request.getLines().add(line);
        return request;
    }
}

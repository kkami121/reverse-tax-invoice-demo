package com.example.taxinvoice.service;

import com.example.taxinvoice.client.InvoiceApiClient;
import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.repository.InvoiceId;
import com.example.taxinvoice.repository.InvoiceMapper;
import com.example.taxinvoice.repository.PreviousInvoice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InvoiceServiceTest {

    private final InvoiceMapper mapper = mock(InvoiceMapper.class);
    private final InvoiceApiClient api = mock(InvoiceApiClient.class);
    private final InvoiceService service =
            new InvoiceService(api, new InvoiceRecorder(mapper), new IssueRequestValidator());

    @BeforeEach
    void setUp() {
        doAnswer(call -> {
            call.<InvoiceId>getArgument(0).setValue(8L);
            return null;
        }).when(mapper).insertInvoice(any(), any(), anyString());
        IssueResult success = new IssueResult();
        success.setSuccess(true);
        when(api.issue(any())).thenReturn(success);
    }

    private void previous(String status, boolean inProgress) {
        PreviousInvoice previous = new PreviousInvoice();
        previous.setId(7L);
        previous.setStatus(status);
        previous.setRequestedAt("2030.01.15 09:00");
        previous.setInProgress(inProgress);
        when(mapper.findLatestSameContent(anyString())).thenReturn(previous);
    }

    @Test
    void invalidRequestIsNeitherSavedNorSent() {
        IssueRequest request = IssueRequests.valid();
        request.setGrandTotal("1");
        assertThat(service.issue(request).getCode()).isEqualTo(IssueResult.INVALID_REQUEST);
        verifyNoInteractions(mapper, api);
    }

    @Test
    void sameContentIsBlockedUntilUserConfirms() {
        previous("SUCCESS", false);
        IssueRequest request = IssueRequests.valid();

        IssueResult blocked = service.issue(request);
        assertThat(blocked.getCode()).isEqualTo(IssueResult.DUPLICATE_REQUEST);
        assertThat(blocked.getDuplicateOf()).isEqualTo(7L);

        // 이미 한 번 재발송해 번호가 지난 요청도 막는다.
        request.setResendOf(6L);
        assertThat(service.issue(request).isSuccess()).isFalse();
        verify(api, never()).issue(any());

        request.setResendOf(7L);
        assertThat(service.issue(request).isSuccess()).isTrue();
    }

    @Test
    void requestInProgressCannotBeResent() {
        previous("REQUESTED", true);
        IssueRequest request = IssueRequests.valid();
        request.setResendOf(7L);
        IssueResult blocked = service.issue(request);
        assertThat(blocked.getCode()).isEqualTo(IssueResult.DUPLICATE_REQUEST);
        assertThat(blocked.getDuplicateOf()).isNull();
        verify(api, never()).issue(any());
    }

    @ParameterizedTest
    @CsvSource({"API_NO_RESPONSE,UNKNOWN", "API_HTTP_504,UNKNOWN", "API_HTTP_400,FAILED", "F-9,FAILED"})
    void uncertainOutcomesAreNotRecordedAsFailure(String code, String status) {
        when(api.issue(any())).thenReturn(ApiResult.fail(new IssueResult(), code, ""));
        service.issue(IssueRequests.valid());
        verify(mapper).updateOutcome(anyLong(), eq(status), any());
    }

    @Test
    void contentHashFollowsTheDealNotTheMemo() {
        String hash = ContentHash.of(IssueRequests.valid());

        IssueRequest memo = IssueRequests.valid();
        memo.setNote("다른 비고");
        memo.getSupplier().setContact("다른 담당자");
        memo.setSupplyTotal("0130000");
        assertThat(ContentHash.of(memo)).isEqualTo(hash);

        IssueRequest product = IssueRequests.valid();
        product.getLines().get(0).setProduct("다른 품목");
        assertThat(ContentHash.of(product)).isNotEqualTo(hash);
    }
}

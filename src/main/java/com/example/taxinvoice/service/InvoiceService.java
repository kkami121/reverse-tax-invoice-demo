package com.example.taxinvoice.service;

import com.example.taxinvoice.client.InvoiceApiClient;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import com.example.taxinvoice.logging.SensitiveDataMasker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceApiClient invoiceApiClient;
    private final InvoiceRecorder invoiceRecorder;

    /**
     * 요청 저장 → 외부 API 호출 → 결과 갱신. 외부 호출은 트랜잭션 밖에서 한다.
     * 호출 도중 문제가 생겨도 요청 이력이 REQUESTED로 남아 나중에 확인할 수 있다.
     */
    public IssueResult issue(IssueRequest request) {
        long invoiceId = invoiceRecorder.begin(request);
        log.info("[Invoice] issue id={} supplier={} businessNo={} lines={}", invoiceId,
                SensitiveDataMasker.maskName(request.getSupplier().getName()),
                SensitiveDataMasker.mask(request.getSupplier().getBusinessNo()), request.getLines().size());

        IssueResult result = invoiceApiClient.issue(request);

        try {
            invoiceRecorder.complete(invoiceId, result);
        } catch (RuntimeException e) {
            // 이미 발행된 건을 실패로 알리면 다시 발행하게 되므로, API 결과를 그대로 돌려준다.
            log.error("[Invoice] 발행 결과를 저장하지 못했습니다. id={} success={}", invoiceId, result.isSuccess(), e);
        }
        return result;
    }

    public ListResult list(ListRequest request) {
        return invoiceApiClient.list(request);
    }

    public StateResult state(StateRequest request) {
        return invoiceApiClient.state(request);
    }
}

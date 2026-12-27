package com.example.taxinvoice.service;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.repository.InvoiceId;
import com.example.taxinvoice.repository.InvoiceMapper;
import com.example.taxinvoice.repository.PreviousInvoice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 역발행 요청과 결과를 DB에 남긴다. */
@Component
@RequiredArgsConstructor
public class InvoiceRecorder {

    private final InvoiceMapper invoiceMapper;

    /** 저장했으면 invoiceId가, 중복이라 저장하지 않았으면 duplicate가 있다. */
    public record Begin(Long invoiceId, PreviousInvoice duplicate) {
    }

    /**
     * 같은 내용의 요청이 없을 때만 저장한다. 동시에 들어온 같은 요청은 잠금으로 줄을 세워 하나만 통과시킨다.
     * 사용자가 확인하고 다시 보낼 때는 resendOf에 이전 요청 번호가 온다. 가장 최근 요청의 번호와 같아야 하므로,
     * 재발송 요청이 두 번 들어와도 한 번만 나간다.
     */
    @Transactional
    public Begin begin(IssueRequest request) {
        String hash = ContentHash.of(request);
        invoiceMapper.lockContent(hash);
        PreviousInvoice previous = invoiceMapper.findLatestSameContent(hash);
        if (previous != null && (previous.isInProgress() || !previous.getId().equals(request.getResendOf()))) {
            return new Begin(null, previous);
        }

        InvoiceId id = new InvoiceId();
        invoiceMapper.insertInvoice(id, request, hash);
        for (IssueRequest.Line line : request.getLines()) {
            invoiceMapper.insertLine(id.getValue(), line);
        }
        return new Begin(id.getValue(), null);
    }

    @Transactional
    public void complete(long invoiceId, IssueResult result) {
        String status = result.isSuccess() ? "SUCCESS" : result.isUnknown() ? "UNKNOWN" : "FAILED";
        invoiceMapper.updateOutcome(invoiceId, status, result);
    }
}

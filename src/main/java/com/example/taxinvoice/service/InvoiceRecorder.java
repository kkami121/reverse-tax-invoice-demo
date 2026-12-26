package com.example.taxinvoice.service;

import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.repository.InvoiceId;
import com.example.taxinvoice.repository.InvoiceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 역발행 요청과 결과를 DB에 남긴다. */
@Component
@RequiredArgsConstructor
public class InvoiceRecorder {

    private final InvoiceMapper invoiceMapper;

    @Transactional
    public long begin(IssueRequest request) {
        InvoiceId id = new InvoiceId();
        invoiceMapper.insertInvoice(id, request);
        for (IssueRequest.Line line : request.getLines()) {
            invoiceMapper.insertLine(id.getValue(), line);
        }
        return id.getValue();
    }

    @Transactional
    public void complete(long invoiceId, IssueResult result) {
        String status = result.isSuccess() ? "SUCCESS"
                : ApiResult.NO_RESPONSE.equals(result.getCode()) ? "UNKNOWN" : "FAILED";
        invoiceMapper.updateOutcome(invoiceId, status, result);
    }
}

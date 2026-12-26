package com.example.taxinvoice.repository;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import org.apache.ibatis.annotations.Param;

public interface InvoiceMapper {

    void insertInvoice(@Param("id") InvoiceId id, @Param("r") IssueRequest request);

    void insertLine(@Param("invoiceId") long invoiceId, @Param("line") IssueRequest.Line line);

    void updateOutcome(@Param("invoiceId") long invoiceId, @Param("status") String status,
                       @Param("result") IssueResult result);
}

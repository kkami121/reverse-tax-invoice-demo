package com.example.taxinvoice.repository;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import org.apache.ibatis.annotations.Param;

public interface InvoiceMapper {

    /** 같은 내용의 요청을 트랜잭션이 끝날 때까지 한 번에 하나씩만 처리하게 한다. */
    String lockContent(@Param("contentHash") String contentHash);

    /** 실패가 확정된 요청은 다시 보내도 되므로 빼고 찾는다. */
    PreviousInvoice findLatestSameContent(@Param("contentHash") String contentHash);

    void insertInvoice(@Param("id") InvoiceId id, @Param("r") IssueRequest request,
                       @Param("contentHash") String contentHash);

    void insertLine(@Param("invoiceId") long invoiceId, @Param("line") IssueRequest.Line line);

    void updateOutcome(@Param("invoiceId") long invoiceId, @Param("status") String status,
                       @Param("result") IssueResult result);
}

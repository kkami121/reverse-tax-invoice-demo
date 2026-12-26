package com.example.taxinvoice.client;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;

/**
 * 전자세금계산서 API. 화면과 서비스는 이 인터페이스만 안다.
 * 통신 오류도 예외가 아니라 실패 결과(success=false)로 돌려준다.
 */
public interface InvoiceApiClient {

    IssueResult issue(IssueRequest request);

    ListResult list(ListRequest request);

    StateResult state(StateRequest request);
}

package com.example.taxinvoice.service;

import com.example.taxinvoice.client.InvoiceApiClient;
import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import com.example.taxinvoice.logging.SensitiveDataMasker;
import com.example.taxinvoice.repository.PreviousInvoice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private static final int MAX_MESSAGES = 5;

    private final InvoiceApiClient invoiceApiClient;
    private final InvoiceRecorder invoiceRecorder;
    private final IssueRequestValidator validator;

    /**
     * 검증 → 중복 확인과 요청 저장 → 외부 API 호출 → 결과 갱신. 외부 호출은 트랜잭션 밖에서 한다.
     * 호출 도중 문제가 생겨도 요청 이력이 REQUESTED로 남아 나중에 확인할 수 있다.
     */
    public IssueResult issue(IssueRequest request) {
        List<String> errors = validator.validate(request);
        if (!errors.isEmpty()) {
            log.info("[Invoice] issue 거절: 검증 오류 {}건", errors.size());
            return ApiResult.fail(new IssueResult(), IssueResult.INVALID_REQUEST,
                    String.join(" ", errors.subList(0, Math.min(errors.size(), MAX_MESSAGES))));
        }
        InvoiceRecorder.Begin begin = invoiceRecorder.begin(request);
        if (begin.duplicate() != null) {
            log.info("[Invoice] issue 거절: id={}와 같은 내용", begin.duplicate().getId());
            return duplicate(begin.duplicate());
        }
        long invoiceId = begin.invoiceId();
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

    private static IssueResult duplicate(PreviousInvoice previous) {
        IssueResult result = new IssueResult();
        if (previous.isInProgress()) {
            return ApiResult.fail(result, IssueResult.DUPLICATE_REQUEST,
                    "같은 내용의 요청을 처리하고 있습니다. 잠시 후 역발행 상태에서 확인해 주세요.");
        }
        result.setDuplicateOf(previous.getId());
        return ApiResult.fail(result, IssueResult.DUPLICATE_REQUEST, "SUCCESS".equals(previous.getStatus())
                ? "같은 거래를 " + previous.getRequestedAt() + "에 이미 보냈습니다."
                        + (previous.getApprovalNumber() == null ? "" : " 승인번호는 " + previous.getApprovalNumber() + "입니다.")
                : "같은 거래를 " + previous.getRequestedAt() + "에 보냈지만 처리 결과를 확인하지 못했습니다.");
    }

    public ListResult list(ListRequest request) {
        return invoiceApiClient.list(request);
    }

    public StateResult state(StateRequest request) {
        return invoiceApiClient.state(request);
    }
}

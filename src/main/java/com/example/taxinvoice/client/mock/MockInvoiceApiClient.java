package com.example.taxinvoice.client.mock;

import com.example.taxinvoice.client.InvoiceApiClient;
import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * 외부 통신이 전혀 없는 가짜 API. 데이터는 메모리에만 있어 재시작하면 처음 상태로 돌아간다.
 *
 * <p>비고에 아래 단어를 넣으면 실패를 재현한다.
 * {@code #오류}: 입력값 오류, {@code #중복}: 중복 발행, {@code #무응답}: 응답 없음,
 * {@code #반려}: 발행은 되지만 나중에 공급자가 반려.
 */
@Slf4j
public class MockInvoiceApiClient implements InvoiceApiClient {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter SECOND = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Set<String> NON_TAX_DOCUMENTS = Set.of("INVOICE", "PURCHASE_INVOICE", "AMENDED_INVOICE");
    private static final List<String> SAMPLE_PARTNERS = List.of("예시물산", "테스트상회", "데모유통", "가짜산업", "견본전자");
    private static final String SAMPLE_COMPANY = "샘플상사";
    private static final String SAMPLE_REQUESTER = "DEMO-001";
    private static final int MAX_ROWS = 1000;

    private final Clock clock;
    private final Duration step;
    private final Deque<Entry> entries = new ArrayDeque<>();
    private int sequence;

    private record Entry(int number, boolean taxable, boolean sales, boolean reverse, boolean rejected,
                         String requesterId, String writtenOn, LocalDateTime issuedAt,
                         String supplier, String buyer, long supply, long tax) {
    }

    private record State(String code, String name, LocalDateTime at, String outcomeCode, String outcomeMessage) {
    }

    public MockInvoiceApiClient(Clock clock, Duration step) {
        this.clock = clock;
        this.step = step;
        addSamples();
    }

    /** 매출 정발행 14건, 매입 역발행 14건, 계산서(면세) 4건. */
    private void addSamples() {
        LocalDateTime base = LocalDateTime.now(clock).withHour(9).withMinute(0).withSecond(0).withNano(0);
        for (int i = 32; i >= 1; i--) {
            boolean taxable = i % 8 != 0;
            boolean sales = i % 2 == 0 ? i % 4 == 0 || i % 8 == 2 : i % 8 == 5;
            String partner = SAMPLE_PARTNERS.get(i % SAMPLE_PARTNERS.size());
            LocalDateTime issuedAt = base.minusDays(i).plusMinutes(i * 7L);
            long supply = (i % 9 + 1) * 100_000L;
            add(taxable, sales, !sales, i % 11 == 0, SAMPLE_REQUESTER, issuedAt.format(DAY), issuedAt,
                    sales ? SAMPLE_COMPANY : partner, sales ? partner : SAMPLE_COMPANY,
                    supply, taxable ? supply / 10 : 0);
        }
    }

    private Entry add(boolean taxable, boolean sales, boolean reverse, boolean rejected, String requesterId,
                      String writtenOn, LocalDateTime issuedAt, String supplier, String buyer, long supply, long tax) {
        Entry entry = new Entry(++sequence, taxable, sales, reverse, rejected, requesterId, writtenOn, issuedAt,
                supplier, buyer, supply, tax);
        entries.addFirst(entry);
        if (entries.size() > MAX_ROWS) {
            entries.removeLast();
        }
        return entry;
    }

    @Override
    public synchronized IssueResult issue(IssueRequest request) {
        String note = request.getNote() == null ? "" : request.getNote();
        IssueResult result = new IssueResult();
        if (note.contains("#오류")) {
            ApiResult.fail(result, "DEMO-400", "입력값이 올바르지 않습니다. (데모 실패 응답)");
        } else if (note.contains("#중복")) {
            ApiResult.fail(result, "DEMO-409", "이미 발행된 세금계산서입니다. (데모 실패 응답)");
        } else if (note.contains("#무응답")) {
            ApiResult.fail(result, ApiResult.NO_RESPONSE, "외부 API의 응답을 받지 못했습니다. (데모 실패 응답)");
        } else {
            Entry entry = add(!NON_TAX_DOCUMENTS.contains(String.valueOf(request.getDocumentKind())), false, true,
                    note.contains("#반려"), request.getRequesterId(), request.getWrittenOn(), LocalDateTime.now(clock),
                    request.getSupplier().getName(), request.getBuyer().getName(),
                    amount(request.getSupplyTotal()), amount(request.getTaxTotal()));
            result.setSuccess(true);
            result.setCode("OK");
            result.setApprovalNumber(approvalNumber(entry));
        }
        log.info("[InvoiceApi:mock] issue success={} code={}", result.isSuccess(), result.getCode());
        return result;
    }

    @Override
    public synchronized ListResult list(ListRequest request) {
        ListResult result = new ListResult();
        result.setSuccess(true);
        result.setCode("OK");
        entries.stream()
                .filter(e -> e.taxable() != "NON_TAX".equals(request.getInvoiceKind()))
                .filter(e -> e.sales() != "PURCHASE".equals(request.getDirection()))
                .filter(e -> !"FORWARD".equals(request.getIssueMode()) || !e.reverse())
                .filter(e -> !"REVERSE".equals(request.getIssueMode()) || e.reverse())
                .sorted(Comparator.comparing(Entry::issuedAt).reversed())
                .forEach(e -> {
                    ListResult.Row row = new ListResult.Row();
                    row.setWrittenOn(e.writtenOn());
                    row.setIssuedOn(e.issuedAt().format(DAY));
                    row.setApprovalNumber(approvalNumber(e));
                    row.setSupplierName(e.supplier());
                    row.setBuyerName(e.buyer());
                    row.setSupply(e.supply());
                    row.setTax(e.tax());
                    row.setTotal(e.supply() + e.tax());
                    row.setInvoiceKindName(e.taxable() ? "전자세금계산서" : "전자계산서");
                    row.setIssueModeName(e.reverse() ? "역발행" : "정발행");
                    result.getRows().add(row);
                });
        return result;
    }

    @Override
    public synchronized StateResult state(StateRequest request) {
        StateResult result = new StateResult();
        result.setSuccess(true);
        result.setCode("OK");
        entries.stream()
                .filter(Entry::reverse)
                .filter(e -> isBlank(request.getRequesterId()) || request.getRequesterId().equals(e.requesterId()))
                .filter(e -> inRange(basisDay(e, request.getDateBasis()), request.getFrom(), request.getTo()))
                .sorted(Comparator.comparing(Entry::issuedAt).reversed())
                .forEach(e -> {
                    State state = stateOf(e);
                    StateResult.Row row = new StateResult.Row();
                    row.setRequesterId(e.requesterId());
                    row.setIssuedOn(e.issuedAt().format(DAY));
                    row.setStateCode(state.code());
                    row.setStateName(state.name());
                    row.setStateAt(state.at().format(SECOND));
                    row.setOutcomeCode(state.outcomeCode());
                    row.setOutcomeMessage(state.outcomeMessage());
                    row.setDeleted("N");
                    row.setIssuanceId("demo-" + String.format("%06d", e.number()));
                    result.getRows().add(row);
                });
        result.setTotalCount(result.getRows().size());
        return result;
    }

    /** 발행 후 지난 시간으로 상태를 정한다: 역발행 요청 → 공급자 승인(또는 반려) → 국세청 전송 완료. */
    private State stateOf(Entry entry) {
        Duration elapsed = Duration.between(entry.issuedAt(), LocalDateTime.now(clock));
        if (elapsed.compareTo(step) < 0) {
            return new State("REQUESTED", "역발행 요청", entry.issuedAt(), "", "");
        }
        if (entry.rejected()) {
            return new State("REJECTED", "공급자 반려", entry.issuedAt().plus(step), "DEMO-900", "공급자가 반려했습니다.");
        }
        if (elapsed.compareTo(step.multipliedBy(2)) < 0) {
            return new State("APPROVED", "공급자 승인", entry.issuedAt().plus(step), "", "");
        }
        return new State("SENT", "국세청 전송 완료", entry.issuedAt().plus(step.multipliedBy(2)), "OK", "정상");
    }

    private String basisDay(Entry entry, String basis) {
        if ("WRITTEN".equals(basis)) {
            return entry.writtenOn();
        }
        if ("SENT".equals(basis)) {
            State state = stateOf(entry);
            return "SENT".equals(state.code()) ? state.at().format(DAY) : null;
        }
        return entry.issuedAt().format(DAY);
    }

    private static boolean inRange(String day, String from, String to) {
        return day != null
                && (isBlank(from) || day.compareTo(from) >= 0)
                && (isBlank(to) || day.compareTo(to) <= 0);
    }

    private static String approvalNumber(Entry entry) {
        return "DEMO-" + LocalDate.from(entry.issuedAt()).format(DAY) + "-" + String.format("%06d", entry.number());
    }

    private static long amount(String value) {
        return isBlank(value) ? 0 : Long.parseLong(value);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

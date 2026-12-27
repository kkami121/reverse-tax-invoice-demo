package com.example.taxinvoice.service;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.Party;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** 역발행 요청 검증. 화면을 거치지 않은 요청도 있으므로 서버에서 모든 값을 다시 확인한다. */
@Component
public class IssueRequestValidator {

    private static final Set<String> DOCUMENT_KINDS = Set.of("TAX_INVOICE", "INVOICE", "PURCHASE_TAX_INVOICE",
            "PURCHASE_INVOICE", "AMENDED_TAX_INVOICE", "AMENDED_INVOICE");
    private static final Set<String> AMEND_REASONS = Set.of("CORRECTION", "AMOUNT_CHANGE", "RETURNED", "CANCELLED",
            "LOCAL_LC", "DUPLICATED");
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("uuuuMMdd").withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,18}");
    private static final int[] BUSINESS_NO_WEIGHTS = {1, 3, 7, 1, 3, 7, 1, 3, 5};
    /** 세액의 원 단위를 버리거나 반올림하는 회사가 있어 10원 미만 차이는 허용한다. */
    private static final BigInteger TAX_TOLERANCE = BigInteger.TEN;

    /** 문제가 없으면 빈 목록을 돌려준다. */
    public List<String> validate(IssueRequest request) {
        List<String> errors = new ArrayList<>();
        code(errors, request.getDocumentKind(), DOCUMENT_KINDS, "문서 유형");
        code(errors, request.getTaxation(), Set.of("TAXABLE", "ZERO_RATED", "EXEMPT"), "과세 유형");
        code(errors, request.getSettlement(), Set.of("RECEIPT", "CLAIM"), "거래 구분");
        code(errors, request.getDeliveryTarget(), Set.of("PARTNER", "TAX_OFFICE"), "전송 구분");
        code(errors, request.getSmsRequested(), Set.of("Y", "N"), "문자 알림");
        if (!isBlank(request.getAmendReason())) {
            code(errors, request.getAmendReason(), AMEND_REASONS, "수정 사유");
        }
        length(errors, request.getRequesterId(), 50, "ERP 사용자 ID");
        length(errors, request.getOriginalApprovalId(), 100, "원본 승인 ID");
        if (!isDay(request.getWrittenOn())) {
            errors.add("작성일자가 올바르지 않습니다.");
        }

        party(errors, request.getSupplier(), "공급자", true, true);
        party(errors, request.getBuyer(), "공급받는자", false, "Y".equals(request.getSmsRequested()));
        amounts(errors, request);
        return errors;
    }

    private static void party(List<String> errors, Party party, String who, boolean supplier, boolean phoneRequired) {
        if (party == null) {
            errors.add(who + " 정보가 없습니다.");
            return;
        }
        if (!isBusinessNo(party.getBusinessNo())) {
            errors.add(who + " 사업자등록번호가 올바르지 않습니다.");
        }
        text(errors, party.getName(), true, 200, who + " 상호");
        text(errors, party.getCeo(), true, 100, who + " 대표자");
        text(errors, party.getBusinessType(), false, 200, who + " 업태");
        text(errors, party.getBusinessItem(), false, 200, who + " 업종");
        text(errors, party.getAddress(), true, 300, who + " 주소");
        text(errors, party.getAddressDetail(), supplier, 300, who + " 상세주소");
        text(errors, party.getContact(), true, 100, who + " 담당자");
        text(errors, party.getEmail(), true, 200, who + " 이메일");
        if (!isBlank(party.getEmail()) && !EMAIL.matcher(party.getEmail()).matches()) {
            errors.add(who + " 이메일 형식이 올바르지 않습니다.");
        }
        if (isBlank(party.getPostcode()) ? !supplier : !party.getPostcode().matches("\\d{5}")) {
            errors.add(who + " 우편번호는 숫자 5자리여야 합니다.");
        }
        if (isBlank(party.getPhone()) ? phoneRequired : !party.getPhone().matches("\\d{2,3}-\\d{3,4}-\\d{4}")) {
            errors.add(who + " 연락처가 올바르지 않습니다.");
        }
    }

    private static void amounts(List<String> errors, IssueRequest request) {
        for (String paid : new String[]{request.getPaidCash(), request.getPaidCheck(),
                request.getPaidNote(), request.getPaidCredit()}) {
            if (!isBlank(paid) && amount(paid) == null) {
                errors.add("결제 금액은 숫자여야 합니다.");
                break;
            }
        }

        List<IssueRequest.Line> lines = request.getLines();
        if (lines == null || lines.isEmpty()) {
            errors.add("품목이 없습니다.");
            return;
        }
        BigInteger supplySum = BigInteger.ZERO;
        BigInteger taxSum = BigInteger.ZERO;
        boolean readable = true;
        for (int i = 0; i < lines.size(); i++) {
            IssueRequest.Line line = lines.get(i);
            String where = (i + 1) + "번 품목";
            if (line == null) {
                errors.add(where + "의 내용이 없습니다.");
                readable = false;
                continue;
            }
            length(errors, line.getLineNo(), 10, where + " 순번");
            length(errors, line.getProduct(), 300, where + " 품목명");
            length(errors, line.getSpec(), 200, where + " 규격");
            if (!isDay(line.getYear() + line.getMonth() + line.getDay())) {
                errors.add(where + "의 거래일이 올바르지 않습니다.");
            }

            BigInteger quantity = amount(line.getQuantity());
            BigInteger unitPrice = amount(line.getUnitPrice());
            BigInteger supply = amount(line.getSupply());
            BigInteger tax = amount(line.getTax());
            if (quantity == null || unitPrice == null || supply == null || tax == null || supply.signum() == 0) {
                errors.add(where + "의 수량, 단가, 공급가액, 세액을 확인해 주세요.");
                readable = false;
                continue;
            }
            if (!quantity.multiply(unitPrice).equals(supply)) {
                errors.add(where + "의 공급가액이 수량 × 단가와 다릅니다.");
            }
            if (!isTaxRight(request.getTaxation(), supply, tax)) {
                errors.add(where + ("TAXABLE".equals(request.getTaxation())
                        ? "의 세액이 공급가액의 10%와 다릅니다." : "은 영세 또는 면세라서 세액이 0원이어야 합니다."));
            }
            supplySum = supplySum.add(supply);
            taxSum = taxSum.add(tax);
        }
        // 읽지 못한 품목이 있으면 합계 오류는 그 결과일 뿐이라 따로 알리지 않는다.
        if (readable && !(supplySum.equals(amount(request.getSupplyTotal()))
                && taxSum.equals(amount(request.getTaxTotal()))
                && supplySum.add(taxSum).equals(amount(request.getGrandTotal())))) {
            errors.add("합계 금액이 품목의 합과 다릅니다.");
        }
    }

    private static boolean isTaxRight(String taxation, BigInteger supply, BigInteger tax) {
        if (!"TAXABLE".equals(taxation)) {
            return tax.signum() == 0;
        }
        // |세액 - 공급가액/10| < 10 을 나눗셈 없이 비교한다.
        return tax.multiply(BigInteger.TEN).subtract(supply).abs()
                .compareTo(TAX_TOLERANCE.multiply(BigInteger.TEN)) < 0;
    }

    /** 숫자 10자리이고 마지막 자리가 검증식과 맞는지 본다. 실제로 등록된 번호인지는 알 수 없다. */
    static boolean isBusinessNo(String value) {
        if (value == null || !value.matches("\\d{10}")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < BUSINESS_NO_WEIGHTS.length; i++) {
            sum += (value.charAt(i) - '0') * BUSINESS_NO_WEIGHTS[i];
        }
        sum += (value.charAt(8) - '0') * 5 / 10;
        return (10 - sum % 10) % 10 == value.charAt(9) - '0';
    }

    private static boolean isDay(String value) {
        if (value == null || !value.matches("\\d{8}")) {
            return false;
        }
        try {
            LocalDate.parse(value, DAY);
            return true;
        } catch (DateTimeException e) {
            return false;
        }
    }

    private static BigInteger amount(String value) {
        return value != null && AMOUNT.matcher(value).matches() ? new BigInteger(value) : null;
    }

    private static void code(List<String> errors, String value, Set<String> allowed, String label) {
        if (value == null || !allowed.contains(value)) {
            errors.add(label + " 값이 올바르지 않습니다.");
        }
    }

    private static void text(List<String> errors, String value, boolean required, int max, String label) {
        if (required && isBlank(value)) {
            errors.add(label + " 항목이 비어 있습니다.");
        }
        length(errors, value, max, label);
    }

    private static void length(List<String> errors, String value, int max, String label) {
        if (value != null && value.length() > max) {
            errors.add(label + " 항목은 " + max + "자까지 쓸 수 있습니다.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

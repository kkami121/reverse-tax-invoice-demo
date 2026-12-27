package com.example.taxinvoice.service;

import com.example.taxinvoice.dto.IssueRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class IssueRequestValidatorTest {

    private final IssueRequestValidator validator = new IssueRequestValidator();

    private void assertError(Consumer<IssueRequest> change, String message) {
        IssueRequest request = IssueRequests.valid();
        change.accept(request);
        assertThat(validator.validate(request)).anyMatch(error -> error.contains(message));
    }

    @Test
    void validRequestPasses() {
        assertThat(validator.validate(IssueRequests.valid())).isEmpty();
    }

    /** 검증식에 맞게 지어낸 번호와 한 자리씩 틀린 번호. */
    @ParameterizedTest
    @CsvSource({"0000000000,true", "1234567891,true", "1234567890,false", "0000000001,false",
            "123456789,false", "123-45-678,false", "12345678911,false"})
    void businessNumberUsesCheckDigit(String value, boolean valid) {
        assertThat(IssueRequestValidator.isBusinessNo(value)).isEqualTo(valid);
    }

    @Test
    void wrongAmountsAreRejected() {
        assertError(r -> r.setGrandTotal("1"), "합계 금액");
        assertError(r -> r.setSupplyTotal(null), "합계 금액");
        assertError(r -> r.getLines().get(0).setQuantity("11"), "1번 품목의 공급가액");
        assertError(r -> r.getLines().get(1).setTax("1"), "2번 품목의 세액");
        assertError(r -> r.getLines().get(0).setTax("-3000"), "1번 품목의 수량");
        assertError(r -> r.getLines().get(0).setUnitPrice("1234567890123456789"), "1번 품목의 수량");
        assertError(r -> r.setPaidCash("천원"), "결제 금액");
    }

    @ParameterizedTest
    @CsvSource({"2991,true", "3009,true", "2990,false", "3010,false"})
    void taxMayDifferByLessThanTenWon(String tax, boolean valid) {
        IssueRequest request = IssueRequests.valid();
        request.getLines().get(0).setTax(tax);
        int total = 10_000 + Integer.parseInt(tax);
        request.setTaxTotal(String.valueOf(total));
        request.setGrandTotal(String.valueOf(130_000 + total));
        assertThat(validator.validate(request).isEmpty()).isEqualTo(valid);
    }

    @Test
    void exemptInvoiceMustHaveZeroTax() {
        assertError(r -> r.setTaxation("EXEMPT"), "0원이어야");

        IssueRequest request = IssueRequests.valid();
        request.setTaxation("EXEMPT");
        request.getLines().forEach(line -> line.setTax("0"));
        request.setTaxTotal("0");
        request.setGrandTotal("130000");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void missingOrBrokenFieldsAreRejected() {
        assertError(r -> r.getSupplier().setName(" "), "공급자 상호");
        assertError(r -> r.getSupplier().setPhone2(""), "공급자 연락처");
        assertError(r -> r.getBuyer().setEmail("sample"), "공급받는자 이메일");
        assertError(r -> r.getBuyer().setPostcode(""), "공급받는자 우편번호");
        assertError(r -> r.setWrittenOn("20300230"), "작성일자");
        assertError(r -> r.getLines().get(0).setMonth("13"), "거래일");
        assertError(r -> r.setTaxation("ETC"), "과세 유형");
        assertError(r -> r.getSupplier().setName("가".repeat(201)), "200자");
    }

    @Test
    void nullPartsDoNotThrow() {
        assertError(r -> r.setSupplier(null), "공급자 정보");
        assertError(r -> r.setLines(null), "품목이 없습니다");
        assertError(r -> r.getLines().set(0, null), "1번 품목");
        assertThat(validator.validate(new IssueRequest())).isNotEmpty();
    }

    @Test
    void buyerPhoneIsRequiredOnlyForSms() {
        IssueRequest request = IssueRequests.valid();
        request.getBuyer().setPhone1("");
        request.getBuyer().setPhone2("");
        request.getBuyer().setPhone3("");
        assertThat(validator.validate(request)).isEmpty();
        request.setSmsRequested("Y");
        assertThat(validator.validate(request)).containsExactly("공급받는자 연락처가 올바르지 않습니다.");
    }
}

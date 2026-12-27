package com.example.taxinvoice.service;

import com.example.taxinvoice.dto.IssueRequest;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 같은 거래인지 비교하는 값. 거래 당사자, 작성일, 금액, 품목으로 만든다.
 * 비고, 담당자, 결제 수단은 바뀌어도 같은 거래이므로 넣지 않는다.
 */
final class ContentHash {

    private ContentHash() {
    }

    /** 검증을 통과한 요청만 받는다. */
    static String of(IssueRequest request) {
        StringBuilder text = new StringBuilder();
        add(text, request.getDocumentKind(), request.getAmendReason(), request.getOriginalApprovalId(),
                request.getTaxation(), request.getWrittenOn(),
                request.getSupplier().getBusinessNo(), request.getBuyer().getBusinessNo(),
                number(request.getSupplyTotal()), number(request.getTaxTotal()));
        for (IssueRequest.Line line : request.getLines()) {
            add(text, line.getYear(), line.getMonth(), line.getDay(), line.getProduct(), line.getSpec(),
                    number(line.getQuantity()), number(line.getUnitPrice()), number(line.getTax()));
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 길이를 함께 적어 "가"+"나다"와 "가나"+"다"를 구분한다. */
    private static void add(StringBuilder text, String... values) {
        for (String value : values) {
            String trimmed = value == null ? "" : value.trim();
            text.append(trimmed.length()).append(':').append(trimmed);
        }
    }

    private static String number(String value) {
        return new BigInteger(value).toString();
    }
}

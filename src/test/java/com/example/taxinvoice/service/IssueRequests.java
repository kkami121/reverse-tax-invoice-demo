package com.example.taxinvoice.service;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.Party;

/** 검증을 통과하는 요청. 테스트마다 한 곳씩 바꿔 쓴다. */
final class IssueRequests {

    private IssueRequests() {
    }

    static IssueRequest valid() {
        IssueRequest request = new IssueRequest();
        request.setRequesterId("DEMO-001");
        request.setDocumentKind("TAX_INVOICE");
        request.setTaxation("TAXABLE");
        request.setSettlement("CLAIM");
        request.setDeliveryTarget("PARTNER");
        request.setSmsRequested("N");
        request.setWrittenOn("20300115");
        request.setSupplyTotal("130000");
        request.setTaxTotal("13000");
        request.setGrandTotal("143000");
        fill(request.getSupplier(), "예시물산");
        fill(request.getBuyer(), "샘플상사");
        request.getLines().add(line("샘플 노트", "10", "3000", "30000", "3000"));
        request.getLines().add(line("데모 볼펜", "200", "500", "100000", "10000"));
        return request;
    }

    private static void fill(Party party, String name) {
        party.setBusinessNo("0000000000");
        party.setName(name);
        party.setCeo("김샘플");
        party.setPostcode("00000");
        party.setAddress("예시시 견본구 샘플로 2");
        party.setAddressDetail("3층");
        party.setContact("이예시");
        party.setEmail("sample@example.com");
        party.setPhone1("010");
        party.setPhone2("0000");
        party.setPhone3("0000");
    }

    private static IssueRequest.Line line(String product, String quantity, String unitPrice, String supply, String tax) {
        IssueRequest.Line line = new IssueRequest.Line();
        line.setLineNo("1");
        line.setYear("2030");
        line.setMonth("01");
        line.setDay("15");
        line.setProduct(product);
        line.setQuantity(quantity);
        line.setUnitPrice(unitPrice);
        line.setSupply(supply);
        line.setTax(tax);
        return line;
    }
}

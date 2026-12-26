package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ListResult extends ApiResult {

    private List<Row> rows = new ArrayList<>();

    @Getter
    @Setter
    public static class Row {
        private String writtenOn;
        private String issuedOn;
        private String approvalNumber;
        private String supplierName;
        private String buyerName;
        private Long supply;
        private Long tax;
        private Long total;
        private String invoiceKindName;
        private String issueModeName;
    }
}

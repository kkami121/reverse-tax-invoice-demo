package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ListRequest {

    private String invoiceKind;
    private String direction;
    private String issueMode;
    private String includeLines;
}

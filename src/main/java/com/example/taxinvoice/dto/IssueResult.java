package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IssueResult extends ApiResult {

    public static final String INVALID_REQUEST = "INVALID_REQUEST";
    public static final String DUPLICATE_REQUEST = "DUPLICATE_REQUEST";

    private String approvalNumber;
    /** 중복으로 막았을 때, 확인 후 다시 보내려면 resendOf에 넣을 번호. 다시 보낼 수 없으면 비어 있다. */
    private Long duplicateOf;
}

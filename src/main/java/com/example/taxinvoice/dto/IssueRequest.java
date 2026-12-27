package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** 역발행 요청. 개인정보가 있으므로 toString을 만들지 않는다. */
@Getter
@Setter
public class IssueRequest {

    /** 중복 안내를 확인하고 다시 보낼 때만 쓴다. {@link IssueResult#getDuplicateOf()} 값. */
    private Long resendOf;

    private String requesterId;
    private String documentKind;
    private String amendReason;
    private String originalApprovalId;
    private String deliveryTarget;
    private String taxation;
    private String settlement;
    private String writtenOn;

    private String supplyTotal;
    private String taxTotal;
    private String grandTotal;
    private String paidCash;
    private String paidCheck;
    private String paidNote;
    private String paidCredit;

    private Party supplier = new Party();
    private Party buyer = new Party();

    private String note;
    private String smsRequested;

    private List<Line> lines = new ArrayList<>();

    @Getter
    @Setter
    public static class Line {
        private String lineNo;
        private String year;
        private String month;
        private String day;
        private String product;
        private String spec;
        private String quantity;
        private String unitPrice;
        private String supply;
        private String tax;
        private String note;
    }
}

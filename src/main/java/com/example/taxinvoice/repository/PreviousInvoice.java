package com.example.taxinvoice.repository;

import lombok.Getter;
import lombok.Setter;

/** 같은 내용으로 먼저 보낸 요청. */
@Getter
@Setter
public class PreviousInvoice {

    private Long id;
    private String status;
    private String approvalNumber;
    /** yyyy.MM.dd HH:mm */
    private String requestedAt;
    /** 방금 보내서 아직 응답을 기다리는 중인지 */
    private boolean inProgress;
}

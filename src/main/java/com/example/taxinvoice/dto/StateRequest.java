package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StateRequest {

    private String dateBasis;
    /** yyyyMMdd */
    private String from;
    /** yyyyMMdd */
    private String to;
    private String requesterId;
}

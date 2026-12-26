package com.example.taxinvoice.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class StateResult extends ApiResult {

    private Integer totalCount;
    private List<Row> rows = new ArrayList<>();

    @Getter
    @Setter
    public static class Row {
        private String requesterId;
        private String issuedOn;
        private String stateCode;
        private String stateName;
        private String stateAt;
        private String outcomeCode;
        private String outcomeMessage;
        private String deleted;
        private String issuanceId;
    }
}

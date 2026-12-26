package com.example.taxinvoice.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 공급자 또는 공급받는자. 개인정보가 있으므로 toString을 만들지 않는다. */
@Getter
@Setter
public class Party {

    private String businessNo;
    private String name;
    private String ceo;
    private String businessType;
    private String businessItem;
    private String postcode;
    private String address;
    private String addressDetail;
    private String contact;
    private String phone1;
    private String phone2;
    private String phone3;
    private String email;

    @JsonIgnore
    public String getPhone() {
        return Stream.of(phone1, phone2, phone3)
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining("-"));
    }
}

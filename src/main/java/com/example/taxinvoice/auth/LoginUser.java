package com.example.taxinvoice.auth;

import java.io.Serializable;

public record LoginUser(String userId, String name, String email) implements Serializable {

    /** 이름과 이메일이 로그에 찍히지 않게 한다. */
    @Override
    public String toString() {
        return "LoginUser[masked]";
    }
}

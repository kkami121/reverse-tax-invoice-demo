package com.example.taxinvoice.controller;

import com.example.taxinvoice.auth.LoginInterceptor;
import com.example.taxinvoice.auth.LoginUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    @GetMapping("/me")
    public LoginUser me(@RequestAttribute(LoginInterceptor.LOGIN_USER) LoginUser user) {
        return user;
    }
}

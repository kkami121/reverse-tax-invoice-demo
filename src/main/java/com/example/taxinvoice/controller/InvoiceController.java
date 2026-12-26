package com.example.taxinvoice.controller;

import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import com.example.taxinvoice.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    // 역발행
    @PostMapping("/issue")
    public IssueResult issue(@RequestBody IssueRequest request) {
        return invoiceService.issue(request);
    }

    // 세금계산서 조회
    @PostMapping("/list")
    public ListResult list(@RequestBody ListRequest request) {
        return invoiceService.list(request);
    }

    // 역발행 상태 조회
    @PostMapping("/state")
    public StateResult state(@RequestBody StateRequest request) {
        return invoiceService.state(request);
    }
}

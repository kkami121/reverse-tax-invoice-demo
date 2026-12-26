package com.example.taxinvoice.client.http;

import com.example.taxinvoice.client.InvalidInvoiceApiSettingsException;
import com.example.taxinvoice.client.InvoiceApiProperties;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.StateRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** http 모드에서 빠지거나 잘못된 설정을 실행 시점에 한꺼번에 찾는다. 메시지에 설정값은 넣지 않는다. */
public final class HttpSettingsValidator {

    private HttpSettingsValidator() {
    }

    public static FieldMapping validate(InvoiceApiProperties p) {
        List<String> problems = new ArrayList<>();

        Map<String, String> required = new LinkedHashMap<>();
        required.put("INVOICE_API_BASE_URL", p.getBaseUrl());
        required.put("INVOICE_API_PATH_ISSUE", p.getPathIssue());
        required.put("INVOICE_API_PATH_LIST", p.getPathList());
        required.put("INVOICE_API_PATH_STATE", p.getPathState());
        required.put("INVOICE_API_AUTH_HEADER", p.getAuthHeader());
        required.put("INVOICE_API_AUTH_FORMAT", p.getAuthFormat());
        required.put("INVOICE_API_TOKEN", p.getToken());
        required.put("INVOICE_API_CHANNEL", p.getChannel());
        required.put("INVOICE_API_COMPANY_BUSINESS_NO", p.getCompanyBusinessNo());
        required.put("INVOICE_API_MAPPING_FILE", p.getMappingFile());
        required.forEach((name, value) -> {
            if (value == null || value.isBlank()) {
                problems.add(name + ": 값이 없습니다.");
            }
        });
        if (p.getAuthFormat() != null && !p.getAuthFormat().isBlank() && !p.getAuthFormat().contains("{token}")) {
            problems.add("INVOICE_API_AUTH_FORMAT: {token} 자리가 없습니다.");
        }

        FieldMapping mapping = null;
        if (p.getMappingFile() != null && !p.getMappingFile().isBlank()) {
            mapping = load(p.getMappingFile(), problems);
        }
        if (mapping != null) {
            check(mapping, p, problems);
        }
        if (!problems.isEmpty()) {
            throw new InvalidInvoiceApiSettingsException(problems);
        }
        return mapping;
    }

    private static FieldMapping load(String file, List<String> problems) {
        Path path = Path.of(file);
        if (!Files.isRegularFile(path)) {
            problems.add("INVOICE_API_MAPPING_FILE: 파일을 찾을 수 없습니다.");
            return null;
        }
        try {
            return new FieldMapping(JsonMapper.builder().build().readTree(path.toFile()));
        } catch (JacksonException e) {
            problems.add("INVOICE_API_MAPPING_FILE: JSON 형식이 올바르지 않습니다.");
            return null;
        }
    }

    private static void check(FieldMapping mapping, InvoiceApiProperties p, List<String> problems) {
        IssueRequest issue = new IssueRequest();
        issue.getLines().add(new IssueRequest.Line());
        Map<String, Object> samples = new LinkedHashMap<>();
        samples.put("issue", issue);
        samples.put("list", new ListRequest());
        samples.put("state", new StateRequest());

        samples.forEach((operation, sample) -> {
            JsonNode section = mapping.root().path(operation);
            if (!section.path("request").isObject()) {
                problems.add("대응표 " + operation + ".request: 항목이 없습니다.");
            } else {
                try {
                    mapping.buildRequest(operation, HttpInvoiceApiClient.source(sample, p), true);
                } catch (FieldMapping.MappingException e) {
                    problems.add("대응표 " + operation + ".request: " + e.getMessage());
                }
            }
            JsonNode response = section.path("response");
            if (!response.path("success").isArray() || response.path("success").isEmpty()) {
                problems.add("대응표 " + operation + ".response.success: 성공 판정 기준이 없습니다.");
            }
            if (operation.equals("issue")) {
                if (!response.path("fields").has("approvalNumber")) {
                    problems.add("대응표 issue.response.fields.approvalNumber: 항목이 없습니다.");
                }
            } else if (!response.path("rows").isString() || !response.path("rowFields").isObject()) {
                problems.add("대응표 " + operation + ".response: rows와 rowFields가 필요합니다.");
            }
        });
    }
}

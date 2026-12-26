package com.example.taxinvoice.client.http;

import com.example.taxinvoice.client.InvoiceApiClient;
import com.example.taxinvoice.client.InvoiceApiProperties;
import com.example.taxinvoice.dto.ApiResult;
import com.example.taxinvoice.dto.IssueRequest;
import com.example.taxinvoice.dto.IssueResult;
import com.example.taxinvoice.dto.ListRequest;
import com.example.taxinvoice.dto.ListResult;
import com.example.taxinvoice.dto.StateRequest;
import com.example.taxinvoice.dto.StateResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.function.BiConsumer;

/** 실제 API 연결용 구현. 주소와 인증은 환경변수, 필드명은 대응표 파일에서 온다. */
@Slf4j
public class HttpInvoiceApiClient implements InvoiceApiClient {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final InvoiceApiProperties properties;
    private final FieldMapping mapping;
    private final RestClient restClient;

    public HttpInvoiceApiClient(InvoiceApiProperties properties, FieldMapping mapping) {
        this.properties = properties;
        this.mapping = mapping;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getConnectTimeout());
        factory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .defaultHeader(properties.getAuthHeader(),
                        properties.getAuthFormat().replace("{token}", properties.getToken()))
                .requestFactory(factory)
                .build();
    }

    @Override
    public IssueResult issue(IssueRequest request) {
        return call("issue", properties.getPathIssue(), request, new IssueResult(), (response, result) ->
                result.setApprovalNumber(
                        mapping.readFields("issue", "fields", response).path("approvalNumber").asString(null)));
    }

    @Override
    public ListResult list(ListRequest request) {
        return call("list", properties.getPathList(), request, new ListResult(), (response, result) -> {
            for (JsonNode row : mapping.rows("list", response)) {
                result.getRows().add(JSON.treeToValue(
                        mapping.readFields("list", "rowFields", row), ListResult.Row.class));
            }
        });
    }

    @Override
    public StateResult state(StateRequest request) {
        return call("state", properties.getPathState(), request, new StateResult(), (response, result) -> {
            for (JsonNode row : mapping.rows("state", response)) {
                result.getRows().add(JSON.treeToValue(
                        mapping.readFields("state", "rowFields", row), StateResult.Row.class));
            }
            String total = mapping.readFields("state", "fields", response).path("totalCount").asString(null);
            result.setTotalCount(total == null ? result.getRows().size() : Integer.valueOf(total));
        });
    }

    /** 요청 본문과 응답 본문은 로그에 남기지 않는다. 동작 이름, 결과, 걸린 시간만 남긴다. */
    private <T extends ApiResult> T call(String operation, String path, Object request, T result,
                                         BiConsumer<JsonNode, T> reader) {
        long started = System.nanoTime();
        try {
            byte[] body = JSON.writeValueAsBytes(
                    mapping.buildRequest(operation, source(request, properties), false));
            byte[] bytes = restClient.post().uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(byte[].class);
            JsonNode response = JSON.readTree(bytes == null ? new byte[0] : bytes);

            result.setSuccess(mapping.isSuccess(operation, response));
            result.setCode(mapping.firstText(operation, "code", response));
            result.setMessage(mapping.firstText(operation, "message", response));
            if (result.isSuccess()) {
                reader.accept(response, result);
            }
        } catch (FieldMapping.MappingException e) {
            ApiResult.fail(result, "API_MAPPING", "요청 값을 외부 API 형식으로 바꾸지 못했습니다.");
        } catch (RestClientResponseException e) {
            ApiResult.fail(result, "API_HTTP_" + e.getStatusCode().value(), "외부 API가 오류를 반환했습니다.");
        } catch (ResourceAccessException e) {
            ApiResult.fail(result, ApiResult.NO_RESPONSE,
                    "외부 API의 응답을 받지 못했습니다. 다시 요청하기 전에 상태 조회로 처리 여부를 확인해 주세요.");
        } catch (JacksonException | RestClientException | IllegalArgumentException e) {
            // 요청은 이미 전달됐으므로 처리 여부를 단정하지 않는다.
            ApiResult.fail(result, ApiResult.NO_RESPONSE,
                    "외부 API의 응답을 해석하지 못했습니다. 다시 요청하기 전에 상태 조회로 처리 여부를 확인해 주세요.");
        }
        log.info("[InvoiceApi] {} success={} code={} {}ms", operation, result.isSuccess(), result.getCode(),
                (System.nanoTime() - started) / 1_000_000);
        return result;
    }

    static JsonNode source(Object request, InvoiceApiProperties properties) {
        ObjectNode source = JSON.valueToTree(request);
        source.put("channel", properties.getChannel());
        source.put("companyBusinessNo", properties.getCompanyBusinessNo());
        return source;
    }
}

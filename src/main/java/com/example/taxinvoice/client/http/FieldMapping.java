package com.example.taxinvoice.client.http;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;

/**
 * 외부 JSON 파일에 적힌 요청·응답 대응표. 실제 API의 필드명은 이 파일에만 있고 코드에는 없다.
 *
 * <p>요청 틀에서 쓰는 식: {@code $a.b}(요청 값), {@code $.a}(반복 중인 항목의 값),
 * {@code |code:표이름}(코드값 변환), {@code |number}(숫자로 전송).
 * {@code $}로 시작하지 않는 문자열은 그대로 보낸다.
 */
public class FieldMapping {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JsonNode root;

    public FieldMapping(JsonNode root) {
        this.root = root;
    }

    // ── 요청

    /** @param strict 대응표가 없는 필드를 가리키면 오류로 볼지 여부(실행 시 검사용) */
    JsonNode buildRequest(String operation, JsonNode source, boolean strict) {
        return render(root.path(operation).path("request"), source, source, strict);
    }

    private JsonNode render(JsonNode template, JsonNode source, JsonNode item, boolean strict) {
        if (template.isObject() && template.has("$each")) {
            ArrayNode array = JSON.createArrayNode();
            JsonNode rows = source.path(template.get("$each").asString());
            if (strict && !rows.isArray()) {
                throw new MappingException("반복할 수 없는 항목: " + template.get("$each").asString());
            }
            for (JsonNode row : rows) {
                array.add(render(template.path("$item"), source, row, strict));
            }
            return array;
        }
        if (template.isObject()) {
            ObjectNode object = JSON.createObjectNode();
            for (Map.Entry<String, JsonNode> entry : template.properties()) {
                object.set(entry.getKey(), render(entry.getValue(), source, item, strict));
            }
            return object;
        }
        if (template.isArray()) {
            ArrayNode array = JSON.createArrayNode();
            for (JsonNode child : template) {
                array.add(render(child, source, item, strict));
            }
            return array;
        }
        if (template.isString() && template.asString().startsWith("$")) {
            return evaluate(template.asString(), source, item, strict);
        }
        return template;
    }

    private JsonNode evaluate(String expression, JsonNode source, JsonNode item, boolean strict) {
        String[] parts = expression.split("\\|");
        String path = parts[0].substring(1);
        JsonNode value = path.startsWith(".") ? at(item, path.substring(1)) : at(source, path);
        if (strict && value.isMissingNode()) {
            throw new MappingException("알 수 없는 항목: " + parts[0]);
        }
        String text = text(value);
        for (int i = 1; i < parts.length; i++) {
            if (parts[i].startsWith("code:")) {
                text = toExternalCode(parts[i].substring(5), text, strict);
            } else if (parts[i].equals("number")) {
                try {
                    return text == null || text.isBlank() ? JSON.nullNode()
                            : JSON.getNodeFactory().numberNode(new java.math.BigDecimal(text));
                } catch (NumberFormatException e) {
                    throw new MappingException("숫자가 아닌 값: " + parts[0]);
                }
            } else {
                throw new MappingException("알 수 없는 변환: " + parts[i]);
            }
        }
        return text == null ? JSON.nullNode() : JSON.getNodeFactory().stringNode(text);
    }

    private String toExternalCode(String table, String value, boolean strict) {
        JsonNode codes = root.path("codes").path(table);
        if (strict && !codes.isObject()) {
            throw new MappingException("codes에 없는 표: " + table);
        }
        if (value == null || value.isBlank()) {
            return value;
        }
        String code = text(codes.path(value));
        if (code == null) {
            throw new MappingException("codes." + table + "에 없는 값: " + value);
        }
        return code;
    }

    // ── 응답

    boolean isSuccess(String operation, JsonNode response) {
        JsonNode conditions = root.path(operation).path("response").path("success");
        for (JsonNode condition : conditions) {
            if (!condition.path("equals").asString("").equals(text(at(response, condition.path("path").asString(""))))) {
                return false;
            }
        }
        return conditions.isArray() && !conditions.isEmpty();
    }

    /** 후보 경로를 차례로 보고 처음 나온 값을 돌려준다. */
    String firstText(String operation, String key, JsonNode response) {
        for (JsonNode path : root.path(operation).path("response").path(key)) {
            String value = text(at(response, path.asString()));
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    ObjectNode readFields(String operation, String key, JsonNode response) {
        ObjectNode result = JSON.createObjectNode();
        for (Map.Entry<String, JsonNode> entry : root.path(operation).path("response").path(key).properties()) {
            String[] parts = entry.getValue().asString().split("\\|code:");
            String value = text(at(response, parts[0]));
            result.put(entry.getKey(), parts.length > 1 ? toInternalCode(parts[1], value) : value);
        }
        return result;
    }

    JsonNode rows(String operation, JsonNode response) {
        return at(response, root.path(operation).path("response").path("rows").asString(""));
    }

    private String toInternalCode(String table, String code) {
        for (Map.Entry<String, JsonNode> entry : root.path("codes").path(table).properties()) {
            if (entry.getValue().asString().equals(code)) {
                return entry.getKey();
            }
        }
        return code;
    }

    JsonNode root() {
        return root;
    }

    private static JsonNode at(JsonNode node, String path) {
        JsonNode current = node;
        for (String key : path.split("\\.")) {
            current = current.path(key);
        }
        return current;
    }

    private static String text(JsonNode node) {
        return node.isMissingNode() || node.isNull() || node.isContainer() ? null : node.asString();
    }

    public static class MappingException extends RuntimeException {
        MappingException(String message) {
            super(message);
        }
    }
}

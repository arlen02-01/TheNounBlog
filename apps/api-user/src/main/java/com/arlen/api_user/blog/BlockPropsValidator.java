package com.arlen.api_user.blog;

import com.arlen.weberror.ApiException;
import com.arlen.weberror.design.DesignErrorCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// The catalog supports a closed subset of JSON Schema. Never execute expressions supplied by a definition.
final class BlockPropsValidator {
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Set<String> KEYWORDS = Set.of("type", "properties", "additionalProperties",
            "required", "enum", "maxLength", "format", "minimum", "maximum", "items", "maxItems");

    private BlockPropsValidator() {}

    static void validate(Map<String, Object> props, Map<String, Object> rule) {
        if (!matches(props, rule)) {
            throw new ApiException(DesignErrorCode.INVALID_BLOCK_PROPS);
        }
    }

    static boolean matches(Object value, Object schema) {
        if (!(schema instanceof Map<?, ?> rule) || !(rule.get("type") instanceof String type)
                || !KEYWORDS.containsAll(rule.keySet()) || value == null) return false;
        if (rule.containsKey("enum") && (!(rule.get("enum") instanceof List<?> allowed)
                || !allowed.contains(value))) return false;

        return switch (type) {
            case "object" -> value instanceof Map<?, ?> map && objectMatches(map, rule);
            case "array" -> value instanceof List<?> items && withinLimit(items.size(), rule.get("maxItems"))
                    && items.stream().allMatch(item -> matches(item, rule.get("items")));
            case "string" -> value instanceof String text
                    && withinLimit(text.codePointCount(0, text.length()), rule.get("maxLength"))
                    && (!rule.containsKey("format") || ("hex-color".equals(rule.get("format")) && HEX.matcher(text).matches()));
            case "integer", "number" -> value instanceof Number n && numeric(n, rule, type.equals("integer"));
            case "boolean" -> value instanceof Boolean;
            default -> false;
        };
    }

    private static boolean objectMatches(Map<?, ?> props, Map<?, ?> rule) {
        if (!Boolean.FALSE.equals(rule.get("additionalProperties"))
                || !(rule.get("properties") instanceof Map<?, ?> fields)) return false;
        if (rule.containsKey("required") && (!(rule.get("required") instanceof List<?> required)
                || !props.keySet().containsAll(required))) return false;
        return props.entrySet().stream().allMatch(e -> matches(e.getValue(), fields.get(e.getKey())));
    }

    private static boolean withinLimit(int size, Object limit) {
        return limit == null || (limit instanceof Number n && size <= n.longValue());
    }

    private static boolean numeric(Number n, Map<?, ?> rule, boolean integer) {
        if (!Double.isFinite(n.doubleValue())) return false;
        BigDecimal value = new BigDecimal(n.toString());
        if (integer && value.stripTrailingZeros().scale() > 0) return false;
        return (!rule.containsKey("minimum") || (rule.get("minimum") instanceof Number min
                && value.compareTo(new BigDecimal(min.toString())) >= 0))
                && (!rule.containsKey("maximum") || (rule.get("maximum") instanceof Number max
                && value.compareTo(new BigDecimal(max.toString())) <= 0));
    }
}

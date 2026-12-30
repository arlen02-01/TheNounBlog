package com.arlen.api_user.blog;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class BlockPropsValidatorTest {
    @Test
    void nestedValuesRespectLimitsAndTypes() {
        var rule = Map.of("type", "array", "items", Map.of("type", "number", "minimum", 0, "maximum", 1), "maxItems", 2);
        assertTrue(BlockPropsValidator.matches(List.of(0, 1), rule));
        assertTrue(BlockPropsValidator.matches(List.of(0.5), rule));
        assertFalse(BlockPropsValidator.matches(List.of(-1), rule));
        assertFalse(BlockPropsValidator.matches(List.of(Double.NaN), rule));
        assertFalse(BlockPropsValidator.matches(List.of(0, 0, 0), rule));
        assertFalse(BlockPropsValidator.matches("true", Map.of("type", "boolean")));
        assertTrue(BlockPropsValidator.matches(true, Map.of("type", "boolean")));
    }

    @Test
    void objectSchemaRequiresKnownKeysAndUnicodeLength() {
        var rule = Map.of("type","object", "required",List.of("text"), "additionalProperties",false,
                "properties", Map.of("text", Map.of("type","string","maxLength",1)));
        assertTrue(BlockPropsValidator.matches(Map.of("text","🌱"),rule));
        assertFalse(BlockPropsValidator.matches(Map.of("text","두글"),rule));
        assertFalse(BlockPropsValidator.matches(Map.of("text","x","unknown",1),rule));
        assertFalse(BlockPropsValidator.matches(Map.of(),rule));
        assertFalse(BlockPropsValidator.matches(null,rule));
    }

    @Test
    void colorAndEnumAreRestricted() {
        var hex = Map.of("type","string","format","hex-color");
        assertTrue(BlockPropsValidator.matches("#aAbb00",hex));
        assertFalse(BlockPropsValidator.matches("#xyz123",hex));
        assertFalse(BlockPropsValidator.matches("left", Map.of("type","string","enum",List.of("right"))));
        assertFalse(BlockPropsValidator.matches("x",Map.of("type","string","unknownRule",true)));
        assertFalse(BlockPropsValidator.matches(1.2, Map.of("type","integer")));
    }
}

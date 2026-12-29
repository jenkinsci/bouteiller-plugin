package io.jenkins.plugins.bouteiller.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The plain Java types and the limits that {@link Json} keeps above the JSON library of Jenkins. */
class JsonTest {
    @Test
    void readsPlainJavaTypes() {
        Map<String, Object> json = Json.parseObject(
                "{\"small\":200,\"large\":1766700000000,\"flag\":true,\"text\":\"é\\n\\u00e9\",\"absent\":null,"
                        + "\"list\":[1,null,{\"absent\":null}]}");
        assertEquals(200L, json.get("small"));
        assertEquals(1766700000000L, json.get("large"));
        assertEquals(true, json.get("flag"));
        assertEquals("é\né", json.get("text"));
        assertTrue(json.containsKey("absent"));
        assertNull(json.get("absent"));
        List<?> list = (List<?>) json.get("list");
        assertEquals(Arrays.asList(1L, null), list.subList(0, 2));
        assertNull(((Map<?, ?>) list.get(2)).get("absent"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[main] fix", "[1,2]", "{}", "{\"a\":1}", "'quoted'", "\"quoted\"", "a\\b", "</x>",
        "// comment", "tab\t line\n \u0001 \u2028", "[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[["})
    void textsThatLookLikeJsonStayTexts(String text) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("text", text);
        json.put("list", List.of(text));
        json.put("object", Map.of("text", text));
        assertEquals(json, Json.parseObject(Json.write(json)));
    }

    @Test
    void writesNullValues() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("absent", null);
        json.put("number", 1766700000000L);
        assertEquals("{\"absent\":null,\"number\":1766700000000}", Json.write(json));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "not json", "5", "{", "{\"a\":1", "{\"a\":\"b}", "[1] x", "{\"a\":1} x", "{'a':1}",
        "{\"a\":/* comment */1}"})
    void refusesMalformedDocuments(String text) {
        assertThrows(IllegalArgumentException.class, () -> Json.parse(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "null"})
    void refusesAnotherValueThanAnObject(String text) {
        assertThrows(IllegalArgumentException.class, () -> Json.parseObject(text));
    }

    @Test
    void refusesHostileNesting() {
        assertTrue(Json.parse("[".repeat(33) + "]".repeat(33)) instanceof List<?>);
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[".repeat(34) + "]".repeat(34)));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[".repeat(100_000)));
        // Nesting cannot hide in what only a lenient reader takes for a string or for its end.
        String nested = "[".repeat(100_000);
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{'\"':" + nested));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\":b\"c" + nested));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\\\"\":" + nested));
    }
}

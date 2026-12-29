package io.jenkins.plugins.bouteiller.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.sf.json.JSONArray;
import net.sf.json.JSONException;
import net.sf.json.JSONNull;
import net.sf.json.JSONObject;
import net.sf.json.JSONSerializer;

/**
 * The small documents of the API and of the events, read and written with the JSON library of Jenkins.
 *
 * <p>Objects are read as {@link Map}, arrays as {@link List}, integers as {@link Long}, and {@code null}, booleans and
 * strings as their Java counterparts: callers never see the types of the library, such as {@link JSONNull}.
 */
public final class Json {
    /** Nesting limit: the library reads nested values recursively, a hostile document would exhaust the stack. */
    private static final int MAX_DEPTH = 32;

    private Json() {}

    /** Parses an object or an array; throws {@link IllegalArgumentException} when it is malformed. */
    public static Object parse(String text) {
        checkStructure(text);
        try {
            return toJava(JSONSerializer.toJSON(text));
        } catch (JSONException e) {
            throw new IllegalArgumentException("Invalid JSON: " + e.getMessage(), e);
        }
    }

    /** Parses a document that must be an object. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String text) {
        if (parse(text) instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new IllegalArgumentException("a JSON object is expected");
    }

    /** Serializes an object, whose values are maps, lists, strings, numbers, booleans or {@code null}. */
    public static String write(Map<String, ?> object) {
        return JSONObject.fromObject(object).toString();
    }

    /**
     * Refuses documents nested too deeply, before the library reads them. Outside strings, also refuses the characters
     * that JSON does not have but that the library accepts (single quotes, comments): the strings found here are then
     * the ones the library finds, and no nesting can hide in them.
     */
    private static void checkStructure(String text) {
        int depth = 0;
        boolean inString = false;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (inString) {
                if (character == '\\') {
                    index++;
                } else if (character == '"') {
                    inString = false;
                }
                continue;
            }
            switch (character) {
                case '"' -> inString = true;
                case '{', '[' -> {
                    // The document itself is at depth 0.
                    if (++depth > MAX_DEPTH + 1) {
                        throw new IllegalArgumentException("Invalid JSON at " + index + ": too deeply nested");
                    }
                }
                case '}', ']' -> depth--;
                default -> {
                    if (!isPlain(character)) {
                        throw new IllegalArgumentException("Invalid JSON at " + index + ": unexpected character");
                    }
                }
            }
        }
    }

    /** Whether JSON has this character outside strings, brackets aside: separators, numbers and literals. */
    private static boolean isPlain(char character) {
        return (character >= 'a' && character <= 'z')
                || (character >= '0' && character <= '9')
                || " \t\r\n,:+-.E".indexOf(character) >= 0;
    }

    /** Converts a value of the library into plain Java types. */
    private static Object toJava(Object value) {
        return switch (value) {
            case null -> null;
            case JSONNull ignored -> null;
            case JSONObject object -> {
                // Also what the library makes of the literal null: an object without content.
                if (object.isNullObject()) {
                    yield null;
                }
                Map<String, Object> map = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) object).entrySet()) {
                    map.put((String) entry.getKey(), toJava(entry.getValue()));
                }
                yield map;
            }
            case JSONArray array -> {
                List<Object> list = new ArrayList<>(array.size());
                for (Object element : array) {
                    list.add(toJava(element));
                }
                yield list;
            }
            // The library picks the smallest type: one type for all the integers.
            case Integer integer -> integer.longValue();
            default -> value;
        };
    }
}

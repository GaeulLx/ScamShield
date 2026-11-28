package scamshield.ai;

/**
 * Manual JSON construction and parsing using only String methods
 * (indexOf, substring, replace, split, charAt) — no external JSON
 * library, per the coursework constraint.
 *
 * Supported scope is deliberately small: flat JSON objects with
 * string, integer and boolean values, plus one level of nested
 * object and arrays of strings. That covers every request and
 * response ScamShield exchanges with the AI service.
 */
public class JsonHelper {

    /**
     * Escapes a value for inclusion in a JSON string: backslash,
     * double quote, newline, carriage return and tab.
     *
     * @param value the raw text
     * @return the escaped text safe inside JSON quotes
     */
    public static String escapeString(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\\", "\\\\");
        escaped = escaped.replace("\"", "\\\"");
        escaped = escaped.replace("\r", "\\r");
        escaped = escaped.replace("\n", "\\n");
        escaped = escaped.replace("\t", "\\t");
        return escaped;
    }

    /**
     * Builds a JSON string value: "escaped text".
     */
    public static String jsonString(String value) {
        return "\"" + escapeString(value) + "\"";
    }

    /**
     * Builds a JSON object from alternating key/value pairs. Values
     * may be String (auto-quoted), Integer, Boolean, or a
     * pre-built JSON fragment from the other builder methods.
     *
     * @param pairs key1, value1, key2, value2, ...
     * @return the JSON object text
     */
    public static String jsonObject(Object... pairs) {
        StringBuilder json = new StringBuilder("{");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (i > 0) {
                json.append(",");
            }
            json.append(jsonString(pairs[i].toString()));
            json.append(":");
            json.append(jsonValue(pairs[i + 1]));
        }
        json.append("}");
        return json.toString();
    }

    /**
     * Builds a JSON array of pre-built JSON fragments (objects,
     * nested arrays) without quoting them again — for example the
     * messages array of a chat request.
     */
    public static String jsonArrayRaw(String[] fragments) {
        StringBuilder json = new StringBuilder("[");
        if (fragments != null) {
            for (int i = 0; i < fragments.length; i++) {
                if (i > 0) {
                    json.append(",");
                }
                json.append(fragments[i]);
            }
        }
        json.append("]");
        return json.toString();
    }

    /**
     * Builds a JSON array of strings.
     */
    public static String jsonArray(String[] values) {
        StringBuilder json = new StringBuilder("[");
        if (values != null) {
            for (int i = 0; i < values.length; i++) {
                if (i > 0) {
                    json.append(",");
                }
                json.append(jsonString(values[i]));
            }
        }
        json.append("]");
        return json.toString();
    }

    /**
     * Marks a pre-built JSON fragment (object or array) so
     * jsonObject() embeds it verbatim instead of quoting it as a
     * String. Example: fragment(JsonHelper.jsonArray(values)).
     */
    public static class Fragment {
        private final String text;

        public Fragment(String text) {
            this.text = text;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /**
     * Wraps pre-built JSON text so builders embed it verbatim.
     */
    public static Fragment fragment(String jsonText) {
        return new Fragment(jsonText);
    }

    /**
     * Formats one value: Strings are quoted, Fragments are embedded
     * verbatim, other types are used as-is.
     */
    private static String jsonValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Fragment) {
            return value.toString();
        }
        if (value instanceof String) {
            return jsonString((String) value);
        }
        return value.toString();
    }

    /**
     * Extracts a nested JSON object as raw text from a field, using
     * brace matching so commas inside the nested object do not end
     * the scan. The caller can then call getString on the result.
     *
     * @param json the JSON object text
     * @param key  the field name holding the nested object
     * @return the nested object's text including braces, or null
     */
    public static String getObject(String json, String key) {
        int valueStart = findValueStart(json, key);
        if (valueStart < 0 || valueStart >= json.length()
                || json.charAt(valueStart) != '{') {
            return null;
        }
        int depth = 0;
        boolean inQuotes = false;
        for (int i = valueStart; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inQuotes) {
                if (c == '\\') {
                    i++; // skip the escaped character
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return json.substring(valueStart, i + 1);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------------

    /**
     * Extracts a top-level string field from flat JSON text.
     *
     * @param json the JSON object text
     * @param key  the field name (no quotes)
     * @return the unescaped field value, or null if absent
     */
    public static String getString(String json, String key) {
        int valueStart = findValueStart(json, key);
        if (valueStart < 0) {
            return null;
        }
        if (json.charAt(valueStart) != '"') {
            // Non-string value: take it up to the next delimiter.
            int end = valueStart;
            while (end < json.length() && json.charAt(end) != ','
                    && json.charAt(end) != '}') {
                end++;
            }
            return json.substring(valueStart, end).trim();
        }
        // Walk the string honouring escape sequences.
        StringBuilder value = new StringBuilder();
        int i = valueStart + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == '"') {
                    value.append('"');
                } else if (next == '\\') {
                    value.append('\\');
                } else if (next == 'n') {
                    value.append('\n');
                } else if (next == 'r') {
                    value.append('\r');
                } else if (next == 't') {
                    value.append('\t');
                } else {
                    value.append(next);
                }
                i += 2;
            } else if (c == '"') {
                break;
            } else {
                value.append(c);
                i++;
            }
        }
        return value.toString();
    }

    /**
     * Extracts a top-level integer field from flat JSON text.
     *
     * @param json the JSON object text
     * @param key  the field name
     * @return the parsed integer, or -1 if absent or not a number
     */
    public static int getInt(String json, String key) {
        String raw = getString(json, key);
        if (raw == null) {
            return -1;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Extracts a boolean field from flat JSON text.
     *
     * @param json the JSON object text
     * @param key  the field name
     * @return the parsed boolean, or false if absent
     */
    public static boolean getBoolean(String json, String key) {
        String raw = getString(json, key);
        return raw != null && "true".equalsIgnoreCase(raw.trim());
    }

    /**
     * Extracts an array of strings from a top-level JSON field,
     * e.g. "indicators": ["a", "b"].
     *
     * @param json the JSON object text
     * @param key  the field name
     * @return the elements (never null; empty when absent)
     */
    public static String[] getStringArray(String json, String key) {
        int valueStart = findValueStart(json, key);
        if (valueStart < 0 || valueStart >= json.length()
                || json.charAt(valueStart) != '[') {
            return new String[0];
        }
        int end = valueStart + 1;
        while (end < json.length() && json.charAt(end) != ']') {
            end++;
        }
        if (end >= json.length()) {
            return new String[0];
        }
        String inner = json.substring(valueStart + 1, end).trim();
        if (inner.isEmpty()) {
            return new String[0];
        }
        // Count elements: commas outside quotes; \" inside quotes is
        // not a quote boundary.
        int count = 1;
        boolean inQuotes = false;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if (inQuotes && c == '\\') {
                i++; // skip the escaped character
            } else if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                count++;
            }
        }
        String[] elements = new String[count];
        int elementIndex = 0;
        StringBuilder current = new StringBuilder();
        inQuotes = false;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < inner.length()) {
                    current.append(c);
                    current.append(inner.charAt(i + 1));
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                elements[elementIndex] = unquote(current.toString());
                elementIndex++;
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        elements[elementIndex] = unquote(current.toString());
        return elements;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Locates the first character of the value for a key, skipping
     * whitespace after the colon. Returns -1 when the key is absent.
     * Package-visible so AIHelper can reuse it for array fields.
     */
    static int findValueStart(String json, String key) {
        return findValueStartFrom(json, key, 0);
    }

    /**
     * Locates the first character of an array field's value (the
     * '[' itself). Package-visible so AIHelper can pull the first
     * object out of an array of objects.
     */
    static int findArrayValueStart(String json, String key) {
        int valueStart = findValueStart(json, key);
        if (valueStart < 0 || valueStart >= json.length()
                || json.charAt(valueStart) != '[') {
            return -1;
        }
        return valueStart;
    }

    /**
     * Extracts an array field's raw text (from '[' to its matching
     * ']'), so callers can parse arrays of objects as well as
     * arrays of strings.
     *
     * @param json the JSON object text
     * @param key  the field name holding the array
     * @return the raw array text, or null when absent
     */
    public static String getStringArrayAsRaw(String json, String key) {
        int valueStart = findArrayValueStart(json, key);
        if (valueStart < 0) {
            return null;
        }
        int end = valueStart + 1;
        while (end < json.length() && json.charAt(end) != ']') {
            end++;
        }
        if (end >= json.length()) {
            return null;
        }
        return json.substring(valueStart, end + 1);
    }

    /**
     * Same as findValueStart but scoped from an offset.
     */
    private static int findValueStartFrom(String json, String key, int from) {
        if (json == null || key == null) {
            return -1;
        }
        String needle = "\"" + key + "\"";
        int keyIndex = json.indexOf(needle, from);
        while (keyIndex >= 0) {
            int colon = json.indexOf(':', keyIndex + needle.length());
            if (colon < 0) {
                return -1;
            }
            int valueStart = colon + 1;
            while (valueStart < json.length()
                    && (json.charAt(valueStart) == ' ' || json.charAt(valueStart) == '\t')) {
                valueStart++;
            }
            if (valueStart < json.length()) {
                return valueStart;
            }
            keyIndex = json.indexOf(needle, keyIndex + 1);
        }
        return -1;
    }

    /**
     * Strips surrounding quotes and unescapes a split element.
     * Escapes are resolved in a single left-to-right pass so a
     * sequence like \\" (escaped backslash + closing quote) is
     * handled correctly.
     */
    private static String unquote(String element) {
        String trimmed = element.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '\\' && i + 1 < trimmed.length()) {
                char next = trimmed.charAt(i + 1);
                if (next == '"') {
                    result.append('"');
                } else if (next == '\\') {
                    result.append('\\');
                } else if (next == 'n') {
                    result.append('\n');
                } else if (next == 't') {
                    result.append('\t');
                } else {
                    result.append(next);
                }
                i++;
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }
}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.canonical;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * RFC 8785 JSON Canonicalization Scheme (JCS) for Jackson trees.
 * <ul>
 *     <li>No whitespace; object members sorted by their names compared as UTF-16 code units
 *     ({@link String#compareTo} does exactly that).</li>
 *     <li>Strings escaped as ECMAScript {@code JSON.stringify} does: {@code \"}, {@code \\}, the short escapes
 *     {@code \b \f \n \r \t}, other control characters as a lower-case six-character escape (backslash, {@code u00xx}); everything else literal.</li>
 *     <li>Numbers are IEEE 754 doubles serialized as ECMAScript {@code Number.prototype.toString} does
 *     (RFC 8785 section 3.2.2.3). Integers with more than 53 bits lose precision, as in any JCS implementation.</li>
 * </ul>
 * The shortest round-trip digits come from {@link Double#toString}; on Java 17 that is shortest for all but a few
 * rare values (JDK-4511638), which is acceptable for plan hashing because the server is the only party that fixes
 * the hash. When A2 needs byte-identical output offline, this class moves to {@code telemetra-diff}.
 */
public final class JsonCanonicalizer {

    private JsonCanonicalizer() {
    }

    public static String canonicalize(JsonNode node) {
        StringBuilder sb = new StringBuilder();
        write(node, sb);
        return sb.toString();
    }

    private static void write(JsonNode node, StringBuilder sb) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            sb.append("null");
        } else if (node.isObject()) {
            List<String> names = new ArrayList<>();
            Iterator<String> it = node.fieldNames();
            while (it.hasNext()) {
                names.add(it.next());
            }
            names.sort(String::compareTo);
            sb.append('{');
            boolean first = true;
            for (String name : names) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                writeString(name, sb);
                sb.append(':');
                write(node.get(name), sb);
            }
            sb.append('}');
        } else if (node.isArray()) {
            sb.append('[');
            for (int i = 0; i < node.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                write(node.get(i), sb);
            }
            sb.append(']');
        } else if (node.isTextual()) {
            writeString(node.textValue(), sb);
        } else if (node.isBoolean()) {
            sb.append(node.booleanValue() ? "true" : "false");
        } else if (node.isNumber()) {
            sb.append(formatNumber(node.doubleValue()));
        } else if (node.isBinary()) {
            throw new IllegalArgumentException("Binary JSON values cannot be canonicalized");
        } else {
            // POJO nodes and the like: canonicalize their JSON text form
            writeString(node.asText(), sb);
        }
    }

    static void writeString(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append("\\u00");
                        sb.append(Character.forDigit((c >> 4) & 0xF, 16));
                        sb.append(Character.forDigit(c & 0xF, 16));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    /**
     * ECMAScript Number.prototype.toString for a finite double (ECMA-262, Number::toString, radix 10).
     */
    static String formatNumber(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new IllegalArgumentException("NaN and Infinity are not valid JSON numbers");
        }
        if (v == 0) {
            return "0"; // also -0
        }
        StringBuilder sb = new StringBuilder();
        if (v < 0) {
            sb.append('-');
            v = -v;
        }
        BigDecimal d = new BigDecimal(Double.toString(v)).stripTrailingZeros();
        String digits = d.unscaledValue().toString(); // k significant digits, no trailing zeros
        int k = digits.length();
        int n = k - d.scale(); // value = digits * 10^(n - k)
        if (k <= n && n <= 21) {
            sb.append(digits);
            sb.append("0".repeat(n - k));
        } else if (0 < n && n <= 21) {
            sb.append(digits, 0, n).append('.').append(digits, n, k);
        } else if (-6 < n && n <= 0) {
            sb.append("0.").append("0".repeat(-n)).append(digits);
        } else {
            int e = n - 1;
            sb.append(digits.charAt(0));
            if (k > 1) {
                sb.append('.').append(digits, 1, k);
            }
            sb.append('e').append(e < 0 ? '-' : '+').append(Math.abs(e));
        }
        return sb.toString();
    }

}

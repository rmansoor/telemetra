// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.telemetra.ai.egress.AllowlistEntry;
import com.telemetra.ai.egress.EndpointKind;
import org.thingsboard.server.common.data.ai.provider.AiProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Parses the configured allowlist:
 * <pre>[{"urlPrefix": "http://ollama:11434", "kind": "local", "providers": ["OLLAMA"]}]</pre>
 * Unknown providers, unknown fields, URLs with credentials and malformed URLs are rejected, so a typo fails at
 * startup instead of silently widening or narrowing the list.
 */
public final class AllowlistParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> FIELDS = Set.of("urlPrefix", "kind", "providers");

    private AllowlistParser() {
    }

    public static List<AllowlistEntry> parse(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            throw new IllegalArgumentException("telemetra.ai.endpointAllowlist is not valid JSON");
        }
        if (!root.isArray()) {
            throw new IllegalArgumentException("telemetra.ai.endpointAllowlist must be a JSON array");
        }
        List<AllowlistEntry> entries = new ArrayList<>();
        int index = 0;
        for (JsonNode node : root) {
            String where = "telemetra.ai.endpointAllowlist[" + index++ + "]";
            if (!node.isObject()) {
                throw new IllegalArgumentException(where + " must be an object");
            }
            node.fieldNames().forEachRemaining(name -> {
                if (!FIELDS.contains(name)) {
                    throw new IllegalArgumentException(where + " has unknown field '" + name + "'");
                }
            });
            JsonNode urlPrefix = node.get("urlPrefix");
            if (urlPrefix == null || !urlPrefix.isTextual()) {
                throw new IllegalArgumentException(where + ".urlPrefix is required");
            }
            JsonNode kind = node.get("kind");
            if (kind == null || !kind.isTextual()) {
                throw new IllegalArgumentException(where + ".kind is required: 'local' or 'cloud'");
            }
            Set<String> providers = new TreeSet<>();
            JsonNode providersNode = node.get("providers");
            if (providersNode != null && !providersNode.isNull()) {
                if (!providersNode.isArray()) {
                    throw new IllegalArgumentException(where + ".providers must be an array");
                }
                for (JsonNode provider : providersNode) {
                    providers.add(parseProvider(where, provider.asText()));
                }
            }
            try {
                entries.add(AllowlistEntry.of(urlPrefix.asText(), EndpointKind.parse(kind.asText()), providers));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(where + ": " + e.getMessage());
            }
        }
        return List.copyOf(entries);
    }

    private static String parseProvider(String where, String value) {
        try {
            return AiProvider.valueOf(value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(where + ".providers has unknown provider '" + value + "'");
        }
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;
import com.telemetra.ai.egress.EndpointKind;
import org.thingsboard.server.common.data.ai.provider.AiProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Community allowlist source: {@code telemetra.ai.localEndpoint} (if set) plus
 * {@code telemetra.ai.endpointAllowlist}. Invalid configuration fails at startup.
 */
public class ConfiguredAiEndpointAllowlistSource implements AiEndpointAllowlistSource {

    private final AiEndpointGuardProperties properties;

    private volatile Snapshot snapshot;

    public ConfiguredAiEndpointAllowlistSource(AiEndpointGuardProperties properties) {
        this.properties = properties;
        getEntries(); // fail fast on invalid configuration
    }

    @Override
    public List<AllowlistEntry> getEntries() {
        String raw = properties.getEndpointAllowlist();
        String local = properties.getLocalEndpoint();
        Snapshot current = snapshot;
        if (current != null && Objects.equals(current.raw, raw) && Objects.equals(current.local, local)) {
            return current.entries;
        }
        List<AllowlistEntry> entries = new ArrayList<>();
        if (local != null && !local.isBlank()) {
            try {
                entries.add(AllowlistEntry.of(local.trim(), EndpointKind.LOCAL,
                        Set.of(AiProvider.OLLAMA.name(), AiProvider.OPENAI.name())));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("telemetra.ai.localEndpoint: " + e.getMessage());
            }
        }
        entries.addAll(AllowlistParser.parse(raw));
        List<AllowlistEntry> result = List.copyOf(entries);
        snapshot = new Snapshot(raw, local, result);
        return result;
    }

    private record Snapshot(String raw, String local, List<AllowlistEntry> entries) {
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;

import java.util.List;

/**
 * Public view of the model endpoint policy returned by {@code GET /api/telemetra/ai/endpointPolicy}. Contains no
 * credentials: allowlist URLs cannot carry user info, and provider keys are never part of the list.
 */
public record AiEndpointPolicy(List<Entry> entries, boolean adHocChatEnabled) {

    public record Entry(String urlPrefix, String kind, List<String> providers) {
    }

    public static AiEndpointPolicy of(AiEndpointGuard guard) {
        List<Entry> entries = guard.allowlist().stream()
                .map(AiEndpointPolicy::toEntry)
                .toList();
        return new AiEndpointPolicy(entries, guard.isAdHocChatEnabled());
    }

    private static Entry toEntry(AllowlistEntry entry) {
        return new Entry(entry.urlPrefix().toString(), entry.kind().jsonValue(), List.copyOf(entry.providers()));
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * One entry of the model endpoint allowlist: {@code {urlPrefix, kind: local|cloud, providers[]}}.
 * An empty provider set means "any provider".
 */
public record AllowlistEntry(EndpointUrl urlPrefix, EndpointKind kind, Set<String> providers) {

    public AllowlistEntry {
        if (urlPrefix == null) {
            throw new IllegalArgumentException("urlPrefix is required");
        }
        if (kind == null) {
            throw new IllegalArgumentException("kind is required");
        }
        providers = providers == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(providers));
    }

    public static AllowlistEntry of(String urlPrefix, EndpointKind kind, Collection<String> providers) {
        EndpointUrl prefix;
        try {
            prefix = EndpointUrl.parse(urlPrefix);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid allowlist urlPrefix: " + e.getMessage(), e);
        }
        Set<String> normalized = new TreeSet<>();
        if (providers != null) {
            for (String provider : providers) {
                if (provider != null && !provider.isBlank()) {
                    normalized.add(provider.trim().toUpperCase(Locale.ROOT));
                }
            }
        }
        return new AllowlistEntry(prefix, kind, normalized);
    }

    public boolean permitsProvider(String provider) {
        return providers.isEmpty() || (provider != null && providers.contains(provider.toUpperCase(Locale.ROOT)));
    }

    public boolean matches(EndpointUrl url, String provider) {
        return url.isUnder(urlPrefix) && permitsProvider(provider);
    }

}

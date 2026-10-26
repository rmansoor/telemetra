// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import dev.langchain4j.http.client.HttpClientBuilder;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * langchain4j {@link HttpClientBuilder} for model calls through the egress policy. Pass it to a model builder's
 * {@code httpClientBuilder(...)}. Endpoints checked beforehand ({@link EgressPolicy#resolveAndCheck}) are pinned:
 * connections to their host go to the checked addresses without another lookup.
 */
public final class PinnedHttpClientBuilder implements HttpClientBuilder {

    /** Upper bound for a buffered (non-streaming) model response. */
    public static final long DEFAULT_MAX_RESPONSE_BYTES = 16L * 1024 * 1024;

    private final EgressPolicy policy;
    private final String provider;
    private final List<CheckedEndpoint> pinned;
    private Duration connectTimeout;
    private Duration readTimeout;
    private long maxResponseBytes = DEFAULT_MAX_RESPONSE_BYTES;

    public PinnedHttpClientBuilder(EgressPolicy policy, String provider, List<CheckedEndpoint> pinned) {
        this.policy = Objects.requireNonNull(policy, "policy");
        this.provider = provider;
        this.pinned = List.copyOf(pinned);
    }

    @Override
    public Duration connectTimeout() {
        return connectTimeout;
    }

    @Override
    public PinnedHttpClientBuilder connectTimeout(Duration timeout) {
        this.connectTimeout = timeout;
        return this;
    }

    @Override
    public Duration readTimeout() {
        return readTimeout;
    }

    @Override
    public PinnedHttpClientBuilder readTimeout(Duration timeout) {
        this.readTimeout = timeout;
        return this;
    }

    public PinnedHttpClientBuilder maxResponseBytes(long maxResponseBytes) {
        if (maxResponseBytes <= 0) {
            throw new IllegalArgumentException("maxResponseBytes must be positive");
        }
        this.maxResponseBytes = maxResponseBytes;
        return this;
    }

    @Override
    public PinnedHttpClient build() {
        return new PinnedHttpClient(policy, provider, pinned, connectTimeout, readTimeout, maxResponseBytes);
    }

}

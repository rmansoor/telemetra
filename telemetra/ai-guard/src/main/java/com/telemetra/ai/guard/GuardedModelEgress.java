// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.CheckedEndpoint;
import com.telemetra.ai.egress.PinnedHttpClientBuilder;

import java.util.List;

/**
 * The result of {@link AiEndpointGuard#prepareRequest}: the checked endpoints of one model configuration and an
 * HTTP client builder pinned to them, for langchain4j model builders that accept one.
 */
public record GuardedModelEgress(List<CheckedEndpoint> endpoints, PinnedHttpClientBuilder httpClientBuilder) {

    public GuardedModelEgress {
        endpoints = List.copyOf(endpoints);
    }

}

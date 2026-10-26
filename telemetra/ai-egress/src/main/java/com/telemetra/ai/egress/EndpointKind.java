// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import java.util.Locale;

/**
 * How an allowlisted endpoint is reached.
 * <ul>
 *     <li>{@link #LOCAL}: a model server on the operator's own network (Ollama, llama.cpp, vLLM). Its host name
 *     may resolve to loopback or private addresses.</li>
 *     <li>{@link #CLOUD}: a hosted provider. Its host name must resolve to public addresses only.</li>
 * </ul>
 * Cloud metadata, link-local, multicast and reserved addresses are refused for both kinds.
 */
public enum EndpointKind {

    LOCAL,
    CLOUD;

    public String jsonValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static EndpointKind parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Endpoint kind is required: 'local' or 'cloud'");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown endpoint kind '" + value + "': expected 'local' or 'cloud'");
        }
    }

}

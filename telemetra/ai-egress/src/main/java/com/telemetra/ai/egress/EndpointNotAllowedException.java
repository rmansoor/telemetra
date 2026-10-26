// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

/**
 * Thrown when a model endpoint is not on the allowlist, or resolves to an address the allowlist entry does not
 * permit. The message is safe to show to the caller: it never contains resolved addresses or anything the target
 * returned. The detailed reason is kept separately for server logs.
 */
public class EndpointNotAllowedException extends EgressException {

    public static final String DEFAULT_MESSAGE = "AI model endpoint not allowed by the system administrator";

    private final String reason;

    public EndpointNotAllowedException(String reason) {
        this(DEFAULT_MESSAGE, reason);
    }

    public EndpointNotAllowedException(String message, String reason) {
        super(message);
        this.reason = reason;
    }

    /**
     * Detailed reason for server logs. May contain the URL and resolved addresses; do not return it to API callers.
     */
    public String getReason() {
        return reason;
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

/**
 * Base class for errors raised by the egress layer before or instead of contacting a model endpoint.
 */
public class EgressException extends RuntimeException {

    public EgressException(String message) {
        super(message);
    }

    public EgressException(String message, Throwable cause) {
        super(message, cause);
    }

}

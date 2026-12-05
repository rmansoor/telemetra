// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

/**
 * Thrown when a request needs a paid capability that the running edition or licence does not include.
 * The platform's REST error handler turns it into HTTP 403 with {@link EditionRequiredErrorResponse}.
 */
public class EditionRequiredException extends RuntimeException {

    private final transient Capability capability;

    public EditionRequiredException(Capability capability) {
        super(capability.message());
        this.capability = capability;
    }

    public Capability getCapability() {
        return capability;
    }

}

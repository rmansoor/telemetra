// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

/**
 * Classes of IP addresses relevant to model egress, see {@link AddressClassifier}.
 */
public enum AddressClass {

    /** Cloud instance metadata services. Never allowed. */
    METADATA,
    /** 169.254.0.0/16, fe80::/10. Never allowed. */
    LINK_LOCAL,
    /** 0.0.0.0/8, ::. Never allowed. */
    UNSPECIFIED,
    /** Multicast and broadcast. Never allowed. */
    MULTICAST,
    /** Documentation, benchmarking, future-use and transition ranges we do not route to. Never allowed. */
    RESERVED,
    /** 127.0.0.0/8, ::1. Allowed only for {@link EndpointKind#LOCAL} entries. */
    LOOPBACK,
    /** RFC 1918, CGNAT 100.64.0.0/10, unique local fc00::/7. Allowed only for {@link EndpointKind#LOCAL} entries. */
    PRIVATE,
    /** Everything else. Allowed for both kinds. */
    PUBLIC;

    public boolean allowedFor(EndpointKind kind) {
        return switch (this) {
            case PUBLIC -> true;
            case LOOPBACK, PRIVATE -> kind == EndpointKind.LOCAL;
            default -> false;
        };
    }

}

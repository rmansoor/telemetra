// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import java.net.InetAddress;
import java.util.List;

/**
 * An endpoint that matched an allowlist entry and whose host was resolved once; every address in
 * {@link #addresses()} was checked against the entry's kind. Connections must go to these addresses only.
 */
public record CheckedEndpoint(EndpointUrl url, AllowlistEntry entry, List<InetAddress> addresses) {

    public CheckedEndpoint {
        addresses = List.copyOf(addresses);
    }

}

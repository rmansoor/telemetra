// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/**
 * Name resolution used by the egress policy. The policy resolves a host once, checks every address and pins the
 * result for the connection, so this is the only place where DNS answers enter the egress path.
 */
@FunctionalInterface
public interface HostResolver {

    List<InetAddress> resolve(String host) throws UnknownHostException;

    /** Resolution through the JVM (system resolver and the JVM's own cache). */
    HostResolver SYSTEM = host -> List.of(InetAddress.getAllByName(host));

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;

/**
 * Classifies IP addresses for the egress policy. IPv4 addresses embedded in IPv6 (mapped, NAT64, 6to4) are
 * classified by the embedded address, so {@code ::ffff:169.254.169.254} is still metadata.
 */
public final class AddressClassifier {

    /** Well-known instance metadata endpoints that are not inside a link-local range. */
    private static final Set<String> METADATA_ADDRESSES = Set.of(
            "169.254.169.254",  // AWS, GCP, Azure, OpenStack, DigitalOcean, Oracle
            "169.254.170.2",    // AWS ECS task metadata
            "168.63.129.16",    // Azure WireServer (public range)
            "100.100.100.200",  // Alibaba Cloud (CGNAT range)
            "192.0.0.192"       // Oracle Cloud legacy
    );

    /** Host names that point at metadata services; refused before any lookup. */
    private static final Set<String> METADATA_HOST_NAMES = Set.of(
            "metadata.google.internal",
            "metadata.goog",
            "metadata",
            "instance-data",
            "instance-data.ec2.internal"
    );

    private AddressClassifier() {
    }

    public static boolean isMetadataHostName(String host) {
        return host != null && METADATA_HOST_NAMES.contains(host.toLowerCase(Locale.ROOT));
    }

    public static AddressClass classify(InetAddress address) {
        if (address instanceof Inet4Address v4) {
            return classifyV4(v4.getAddress());
        }
        if (address instanceof Inet6Address v6) {
            return classifyV6(v6.getAddress());
        }
        return AddressClass.RESERVED;
    }

    private static AddressClass classifyV4(byte[] b) {
        int a0 = b[0] & 0xff;
        int a1 = b[1] & 0xff;
        int a2 = b[2] & 0xff;
        int a3 = b[3] & 0xff;
        String dotted = a0 + "." + a1 + "." + a2 + "." + a3;
        if (METADATA_ADDRESSES.contains(dotted)) {
            return AddressClass.METADATA;
        }
        if (a0 == 0) {
            return AddressClass.UNSPECIFIED;
        }
        if (a0 == 127) {
            return AddressClass.LOOPBACK;
        }
        if (a0 == 169 && a1 == 254) {
            return AddressClass.LINK_LOCAL;
        }
        if (a0 == 10 || (a0 == 172 && a1 >= 16 && a1 <= 31) || (a0 == 192 && a1 == 168)) {
            return AddressClass.PRIVATE;
        }
        if (a0 == 100 && a1 >= 64 && a1 <= 127) {
            return AddressClass.PRIVATE; // carrier-grade NAT, also used by some cluster networks
        }
        if (a0 >= 224) {
            return a0 <= 239 ? AddressClass.MULTICAST : AddressClass.RESERVED; // 240/4 and broadcast
        }
        if ((a0 == 192 && a1 == 0 && a2 == 0)        // IETF protocol assignments
                || (a0 == 192 && a1 == 0 && a2 == 2)    // TEST-NET-1
                || (a0 == 198 && a1 == 51 && a2 == 100) // TEST-NET-2
                || (a0 == 203 && a1 == 0 && a2 == 113)  // TEST-NET-3
                || (a0 == 198 && (a1 == 18 || a1 == 19)) // benchmarking
                || (a0 == 192 && a1 == 88 && a2 == 99)) { // 6to4 relay anycast
            return AddressClass.RESERVED;
        }
        return AddressClass.PUBLIC;
    }

    private static AddressClass classifyV6(byte[] b) {
        if (isAllZero(b, 0, 16)) {
            return AddressClass.UNSPECIFIED;
        }
        if (isAllZero(b, 0, 15) && b[15] == 1) {
            return AddressClass.LOOPBACK;
        }
        // ::ffff:a.b.c.d (normally converted to Inet4Address by the JDK) and NAT64 64:ff9b::/96
        if ((isAllZero(b, 0, 10) && (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff)
                || ((b[0] & 0xff) == 0x00 && (b[1] & 0xff) == 0x64 && (b[2] & 0xff) == 0xff && (b[3] & 0xff) == 0x9b
                && isAllZero(b, 4, 12))) {
            return classifyV4(new byte[]{b[12], b[13], b[14], b[15]});
        }
        // IPv4-compatible ::a.b.c.d (deprecated)
        if (isAllZero(b, 0, 12)) {
            return AddressClass.RESERVED;
        }
        // 6to4 2002::/16 embeds an IPv4 address in bytes 2..5
        if ((b[0] & 0xff) == 0x20 && (b[1] & 0xff) == 0x02) {
            AddressClass embedded = classifyV4(new byte[]{b[2], b[3], b[4], b[5]});
            return embedded == AddressClass.PUBLIC ? AddressClass.PUBLIC : AddressClass.RESERVED;
        }
        // AWS IMDS over IPv6: fd00:ec2::254
        if (isAwsIpv6Metadata(b)) {
            return AddressClass.METADATA;
        }
        if ((b[0] & 0xff) == 0xfe && (b[1] & 0xc0) == 0x80) {
            return AddressClass.LINK_LOCAL;
        }
        if ((b[0] & 0xff) == 0xfe && (b[1] & 0xc0) == 0xc0) {
            return AddressClass.PRIVATE; // deprecated site-local fec0::/10
        }
        if ((b[0] & 0xfe) == 0xfc) {
            return AddressClass.PRIVATE; // unique local fc00::/7
        }
        if ((b[0] & 0xff) == 0xff) {
            return AddressClass.MULTICAST;
        }
        if ((b[0] & 0xff) == 0x20 && (b[1] & 0xff) == 0x01 && (b[2] & 0xff) == 0x0d && (b[3] & 0xff) == 0xb8) {
            return AddressClass.RESERVED; // documentation 2001:db8::/32
        }
        if ((b[0] & 0xff) == 0x20 && (b[1] & 0xff) == 0x01 && b[2] == 0 && b[3] == 0) {
            return AddressClass.RESERVED; // Teredo 2001::/32
        }
        return AddressClass.PUBLIC;
    }

    private static boolean isAwsIpv6Metadata(byte[] b) {
        try {
            return InetAddress.getByAddress(b).equals(InetAddress.getByName("fd00:ec2::254"));
        } catch (UnknownHostException e) {
            return false;
        }
    }

    private static boolean isAllZero(byte[] b, int from, int to) {
        for (int i = from; i < to; i++) {
            if (b[i] != 0) {
                return false;
            }
        }
        return true;
    }

}

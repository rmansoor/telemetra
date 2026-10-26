// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The model endpoint allowlist plus the address rules, as one immutable value.
 * <ul>
 *     <li>{@link #match} is the static check used when a model is saved: the URL must be under an entry's prefix,
 *     the entry must permit the provider, and an IP-literal host must be permitted for the entry's kind.</li>
 *     <li>{@link #resolveAndCheck} is the check before a connection: it also resolves the host once and requires
 *     every address to be permitted. The returned addresses are the ones to connect to (see
 *     {@link PinnedHttpClientBuilder}).</li>
 * </ul>
 * Metadata host names, metadata and link-local addresses are refused even for a listed host.
 */
public final class EgressPolicy {

    private static final Logger log = LoggerFactory.getLogger(EgressPolicy.class);

    private static final Pattern IPV4_LITERAL = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    private final List<AllowlistEntry> entries;
    private final HostResolver resolver;

    public EgressPolicy(List<AllowlistEntry> entries, HostResolver resolver) {
        this.entries = List.copyOf(entries);
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    public List<AllowlistEntry> entries() {
        return entries;
    }

    public HostResolver resolver() {
        return resolver;
    }

    /**
     * Static check without name resolution.
     *
     * @throws EndpointNotAllowedException when the URL is malformed, not listed, or an IP literal of a refused class
     */
    public AllowlistEntry match(String url, String provider) {
        EndpointUrl parsed;
        try {
            parsed = EndpointUrl.parse(url);
        } catch (IllegalArgumentException e) {
            throw notAllowed("invalid URL: " + e.getMessage());
        }
        return match(parsed, provider);
    }

    public AllowlistEntry match(EndpointUrl url, String provider) {
        if (AddressClassifier.isMetadataHostName(url.hostForResolution())) {
            throw notAllowed("metadata host name " + url.host());
        }
        AllowlistEntry entry = entries.stream()
                .filter(e -> e.matches(url, provider))
                .findFirst()
                .orElseThrow(() -> notAllowed("no allowlist entry for " + url + " and provider " + provider));
        InetAddress literal = literalAddress(url);
        if (literal != null) {
            checkAddress(url, entry, literal);
        }
        return entry;
    }

    /**
     * Static check, then resolve the host once and check every address.
     *
     * @throws EndpointNotAllowedException when the URL or any resolved address is not permitted
     * @throws EgressException             when the host cannot be resolved
     */
    public CheckedEndpoint resolveAndCheck(String url, String provider) {
        EndpointUrl parsed;
        try {
            parsed = EndpointUrl.parse(url);
        } catch (IllegalArgumentException e) {
            throw notAllowed("invalid URL: " + e.getMessage());
        }
        return resolveAndCheck(parsed, provider);
    }

    public CheckedEndpoint resolveAndCheck(EndpointUrl url, String provider) {
        AllowlistEntry entry = match(url, provider);
        InetAddress literal = literalAddress(url);
        List<InetAddress> addresses;
        if (literal != null) {
            addresses = List.of(literal);
        } else {
            try {
                addresses = resolver.resolve(url.hostForResolution());
            } catch (UnknownHostException e) {
                throw new EgressException("AI model endpoint host could not be resolved");
            }
            if (addresses == null || addresses.isEmpty()) {
                throw new EgressException("AI model endpoint host could not be resolved");
            }
            for (InetAddress address : addresses) {
                checkAddress(url, entry, address);
            }
        }
        return new CheckedEndpoint(url, entry, addresses);
    }

    private static void checkAddress(EndpointUrl url, AllowlistEntry entry, InetAddress address) {
        AddressClass addressClass = AddressClassifier.classify(address);
        if (!addressClass.allowedFor(entry.kind())) {
            throw notAllowed(url.host() + " resolves to " + address.getHostAddress() + " (" + addressClass
                    + "), not permitted for a " + entry.kind().jsonValue() + " endpoint");
        }
    }

    private static InetAddress literalAddress(EndpointUrl url) {
        String host = url.host();
        if (host.startsWith("[") || IPV4_LITERAL.matcher(host).matches()) {
            try {
                return InetAddress.getByName(url.hostForResolution()); // literal: no lookup
            } catch (UnknownHostException e) {
                throw notAllowed("invalid IP literal " + host);
            }
        }
        return null;
    }

    private static EndpointNotAllowedException notAllowed(String reason) {
        log.debug("Model endpoint refused: {}", reason);
        return new EndpointNotAllowedException(reason);
    }

}

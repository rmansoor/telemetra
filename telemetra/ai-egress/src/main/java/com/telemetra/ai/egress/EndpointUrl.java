// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;

/**
 * A normalized {@code http}/{@code https} URL used for allowlist matching: lower-case scheme and host, explicit port,
 * path without a trailing slash. URLs with user info, fragments, dot segments, encoded dots or slashes, or
 * backslashes are rejected, so that a prefix match cannot be escaped.
 */
public final class EndpointUrl {

    private final String scheme;
    private final String host;
    private final int port;
    private final String path;

    private EndpointUrl(String scheme, String host, int port, String path) {
        this.scheme = scheme;
        this.host = host;
        this.port = port;
        this.path = path;
    }

    /**
     * @throws IllegalArgumentException with a short reason when the URL is not acceptable
     */
    public static EndpointUrl parse(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL is empty");
        }
        String trimmed = url.trim();
        if (trimmed.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("URL contains a backslash");
        }
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("URL is malformed");
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("URL has no scheme");
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IllegalArgumentException("Only http and https URLs are allowed");
        }
        if (uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("URL must not contain user info");
        }
        if (uri.getRawFragment() != null) {
            throw new IllegalArgumentException("URL must not contain a fragment");
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            throw new IllegalArgumentException("URL has no valid host");
        }
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".") && !host.startsWith("[")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isEmpty()) {
            throw new IllegalArgumentException("URL has no valid host");
        }
        int port = uri.getPort();
        if (port == -1) {
            port = scheme.equals("https") ? 443 : 80;
        } else if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("URL port is out of range");
        }
        String rawPath = uri.getRawPath();
        String path = normalizePath(rawPath == null ? "" : rawPath);
        return new EndpointUrl(scheme, host, port, path);
    }

    private static String normalizePath(String rawPath) {
        String lower = rawPath.toLowerCase(Locale.ROOT);
        if (lower.contains("%2e") || lower.contains("%2f") || lower.contains("%5c") || lower.contains("%00")) {
            throw new IllegalArgumentException("URL path contains encoded dots, slashes or control characters");
        }
        StringBuilder sb = new StringBuilder();
        for (String segment : rawPath.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            if (segment.equals(".") || segment.equals("..")) {
                throw new IllegalArgumentException("URL path contains dot segments");
            }
            sb.append('/').append(segment);
        }
        return sb.toString();
    }

    /**
     * True when this URL is the same origin as {@code prefix} and its path is the prefix path or below it
     * (at a segment boundary: {@code /v1} matches {@code /v1/chat} but not {@code /v10}).
     */
    public boolean isUnder(EndpointUrl prefix) {
        if (!scheme.equals(prefix.scheme) || !host.equals(prefix.host) || port != prefix.port) {
            return false;
        }
        return prefix.path.isEmpty() || path.equals(prefix.path) || path.startsWith(prefix.path + "/");
    }

    public String scheme() {
        return scheme;
    }

    /**
     * Host as it appears in the URL, lower case; IPv6 literals keep their brackets.
     */
    public String host() {
        return host;
    }

    /**
     * Host without IPv6 brackets, suitable for name resolution.
     */
    public String hostForResolution() {
        return host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
    }

    public int port() {
        return port;
    }

    public String path() {
        return path;
    }

    @Override
    public String toString() {
        boolean defaultPort = (scheme.equals("https") && port == 443) || (scheme.equals("http") && port == 80);
        return scheme + "://" + host + (defaultPort ? "" : ":" + port) + path;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EndpointUrl that)) {
            return false;
        }
        return port == that.port && scheme.equals(that.scheme) && host.equals(that.host) && path.equals(that.path);
    }

    @Override
    public int hashCode() {
        return Objects.hash(scheme, host, port, path);
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import dev.langchain4j.exception.HttpException;
import dev.langchain4j.http.client.HttpClient;
import dev.langchain4j.http.client.HttpRequest;
import dev.langchain4j.http.client.SuccessfulHttpResponse;
import dev.langchain4j.http.client.sse.ServerSentEventListener;
import dev.langchain4j.http.client.sse.ServerSentEventParser;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.io.support.ClassicRequestBuilder;
import org.apache.hc.core5.util.Timeout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * langchain4j {@link HttpClient} that sends model requests only to allowlisted endpoints:
 * <ol>
 *     <li>every request URL is checked against the {@link EgressPolicy} (allowlist and provider);</li>
 *     <li>the host is resolved once, every address is checked, and the result is pinned for this client: the
 *     connection goes to a checked address, and a changed DNS answer later is never used (DNS rebinding);</li>
 *     <li>TLS still verifies the certificate against the host name from the URL;</li>
 *     <li>redirects are never followed, there are no automatic retries, no cookies, no proxy.</li>
 * </ol>
 * Each request uses its own short-lived connection manager, so nothing outlives the call.
 * Server-sent events are read on the calling thread.
 */
public final class PinnedHttpClient implements HttpClient {

    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(60);
    private static final int MAX_ERROR_BODY_CHARS = 2000;
    private static final Set<String> SKIPPED_REQUEST_HEADERS =
            Set.of("host", "content-length", "transfer-encoding", "connection", "content-type", "expect", "upgrade");

    private final EgressPolicy policy;
    private final String provider;
    private final ConcurrentMap<String, List<InetAddress>> pins = new ConcurrentHashMap<>();
    private final Duration connectTimeout;
    private final Duration readTimeout;
    private final long maxResponseBytes;

    PinnedHttpClient(EgressPolicy policy, String provider, List<CheckedEndpoint> pinned,
                     Duration connectTimeout, Duration readTimeout, long maxResponseBytes) {
        this.policy = policy;
        this.provider = provider;
        for (CheckedEndpoint endpoint : pinned) {
            pins.putIfAbsent(pinKey(endpoint.url()), endpoint.addresses());
        }
        this.connectTimeout = connectTimeout != null ? connectTimeout : DEFAULT_CONNECT_TIMEOUT;
        this.readTimeout = readTimeout != null ? readTimeout : DEFAULT_READ_TIMEOUT;
        this.maxResponseBytes = maxResponseBytes;
    }

    @Override
    public SuccessfulHttpResponse execute(HttpRequest request) throws HttpException {
        ClassicHttpRequest apacheRequest = prepare(request);
        try (CloseableHttpClient client = newClient()) {
            return client.execute(apacheRequest, response -> {
                checkStatus(response);
                return SuccessfulHttpResponse.builder()
                        .statusCode(response.getCode())
                        .headers(headers(response))
                        .body(readBody(response.getEntity()))
                        .build();
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void execute(HttpRequest request, ServerSentEventParser parser, ServerSentEventListener listener) {
        ClassicHttpRequest apacheRequest;
        try {
            apacheRequest = prepare(request);
        } catch (RuntimeException e) {
            listener.onError(e);
            return;
        }
        try (CloseableHttpClient client = newClient()) {
            client.execute(apacheRequest, response -> {
                checkStatus(response);
                listener.onOpen(SuccessfulHttpResponse.builder()
                        .statusCode(response.getCode())
                        .headers(headers(response))
                        .build());
                HttpEntity entity = response.getEntity();
                if (entity != null) {
                    try (InputStream in = entity.getContent()) {
                        parser.parse(in, listener);
                    }
                }
                listener.onClose();
                return null;
            });
        } catch (Exception e) {
            listener.onError(e);
        }
    }

    private ClassicHttpRequest prepare(HttpRequest request) {
        if ((request.formDataFields() != null && !request.formDataFields().isEmpty())
                || (request.formDataFiles() != null && !request.formDataFiles().isEmpty())) {
            throw new UnsupportedOperationException("Multipart requests are not supported by the model egress client");
        }
        EndpointUrl url;
        try {
            url = EndpointUrl.parse(request.url());
        } catch (IllegalArgumentException e) {
            throw new EndpointNotAllowedException("invalid request URL: " + e.getMessage());
        }
        policy.match(url, provider);
        String key = pinKey(url);
        if (!pins.containsKey(key)) {
            // Not checked beforehand: resolve and check now, then pin for the life of this client.
            pins.putIfAbsent(key, policy.resolveAndCheck(url, provider).addresses());
        }

        ClassicRequestBuilder builder = ClassicRequestBuilder.create(request.method().name()).setUri(request.url());
        String contentType = null;
        if (request.headers() != null) {
            for (Map.Entry<String, List<String>> header : request.headers().entrySet()) {
                String name = header.getKey();
                if (name == null || header.getValue() == null) {
                    continue;
                }
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.equals("content-type") && !header.getValue().isEmpty()) {
                    contentType = header.getValue().get(0);
                }
                if (SKIPPED_REQUEST_HEADERS.contains(lower)) {
                    continue;
                }
                for (String value : header.getValue()) {
                    builder.addHeader(name, value);
                }
            }
        }
        if (request.body() != null) {
            ContentType type = contentType != null ? ContentType.parse(contentType) : ContentType.APPLICATION_JSON;
            if (type.getCharset() == null) {
                type = type.withCharset(StandardCharsets.UTF_8);
            }
            builder.setEntity(new StringEntity(request.body(), type));
        }
        return builder.build();
    }

    private CloseableHttpClient newClient() {
        PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                .setDnsResolver(new PinnedDnsResolver())
                .setTlsSocketStrategy(DefaultClientTlsStrategy.createSystemDefault())
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(Timeout.of(connectTimeout))
                        .setSocketTimeout(Timeout.of(readTimeout))
                        .build())
                .setMaxConnPerRoute(1)
                .setMaxConnTotal(1)
                .build();
        return HttpClients.custom()
                .setConnectionManager(connectionManager)
                .setDefaultRequestConfig(RequestConfig.custom()
                        .setRedirectsEnabled(false)
                        .setResponseTimeout(Timeout.of(readTimeout))
                        .setConnectionRequestTimeout(Timeout.of(connectTimeout))
                        .build())
                .disableRedirectHandling()
                .disableAutomaticRetries()
                .disableCookieManagement()
                .disableAuthCaching()
                .build();
    }

    private void checkStatus(ClassicHttpResponse response) throws IOException {
        int code = response.getCode();
        if (code >= 200 && code < 300) {
            return;
        }
        if (code >= 300 && code < 400) {
            throw new HttpException(code, "The AI model endpoint answered with a redirect; redirects are not followed");
        }
        String body = readBody(response.getEntity());
        if (body != null && body.length() > MAX_ERROR_BODY_CHARS) {
            body = body.substring(0, MAX_ERROR_BODY_CHARS) + "...";
        }
        throw new HttpException(code, body);
    }

    private String readBody(HttpEntity entity) throws IOException {
        if (entity == null) {
            return null;
        }
        Charset charset = StandardCharsets.UTF_8;
        if (entity.getContentType() != null) {
            try {
                Charset declared = ContentType.parse(entity.getContentType()).getCharset();
                if (declared != null) {
                    charset = declared;
                }
            } catch (RuntimeException ignored) {
                // keep UTF-8
            }
        }
        try (InputStream in = entity.getContent()) {
            if (in == null) {
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxResponseBytes) {
                    throw new EgressException("The AI model response exceeds the size limit of " + maxResponseBytes + " bytes");
                }
                out.write(buffer, 0, read);
            }
            return out.toString(charset);
        }
    }

    private static Map<String, List<String>> headers(ClassicHttpResponse response) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Header header : response.getHeaders()) {
            result.computeIfAbsent(header.getName(), k -> new java.util.ArrayList<>()).add(header.getValue());
        }
        return result;
    }

    private static String pinKey(EndpointUrl url) {
        return url.hostForResolution().toLowerCase(Locale.ROOT);
    }

    /**
     * Answers only with addresses pinned by this client; any other host fails, so no connection can reach a host
     * that was not checked.
     */
    private final class PinnedDnsResolver implements DnsResolver {

        @Override
        public InetAddress[] resolve(String host) throws UnknownHostException {
            String key = host.toLowerCase(Locale.ROOT);
            if (key.endsWith(".")) {
                key = key.substring(0, key.length() - 1);
            }
            List<InetAddress> addresses = pins.get(key);
            if (addresses == null || addresses.isEmpty()) {
                throw new UnknownHostException("Host is not pinned by the AI egress policy");
            }
            return addresses.toArray(new InetAddress[0]);
        }

        @Override
        public String resolveCanonicalHostname(String host) {
            return host;
        }

    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import com.github.tomakehurst.wiremock.WireMockServer;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.http.client.HttpMethod;
import dev.langchain4j.http.client.HttpRequest;
import dev.langchain4j.http.client.SuccessfulHttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PinnedHttpClientTest {

    private WireMockServer model;
    private WireMockServer other;

    @BeforeEach
    void startServers() {
        model = new WireMockServer(wireMockConfig().dynamicPort().bindAddress("127.0.0.1"));
        other = new WireMockServer(wireMockConfig().dynamicPort().bindAddress("127.0.0.1"));
        model.start();
        other.start();
    }

    @AfterEach
    void stopServers() {
        model.stop();
        other.stop();
    }

    /**
     * Stub resolver whose answers change between calls; records every lookup.
     */
    private static final class ChangingResolver implements HostResolver {

        private final List<String> answers;
        private final List<String> lookups = Collections.synchronizedList(new ArrayList<>());
        private final AtomicInteger next = new AtomicInteger();

        ChangingResolver(String... answers) {
            this.answers = List.of(answers);
        }

        @Override
        public List<InetAddress> resolve(String host) throws UnknownHostException {
            lookups.add(host);
            int i = Math.min(next.getAndIncrement(), answers.size() - 1);
            return List.of(InetAddress.getByName(answers.get(i)));
        }

    }

    private static HttpRequest postTo(String url) {
        return HttpRequest.builder()
                .method(HttpMethod.POST)
                .url(url)
                .addHeader("Content-Type", "application/json")
                .body("{\"model\":\"m\"}")
                .build();
    }

    // A3-S17-C4-T1: the connection goes to the pinned, checked address although DNS now answers with metadata
    @Test
    void a3S17C4T1_dnsRebindingAfterCheckUsesThePinnedAddress() {
        model.stubFor(post(urlEqualTo("/api/chat")).willReturn(aResponse().withStatus(200).withBody("{\"ok\":true}")));
        ChangingResolver resolver = new ChangingResolver("127.0.0.1", "169.254.169.254");
        EgressPolicy policy = new EgressPolicy(
                List.of(AllowlistEntry.of("http://llm.test:" + model.port(), EndpointKind.LOCAL, Set.of("OLLAMA"))), resolver);

        CheckedEndpoint checked = policy.resolveAndCheck("http://llm.test:" + model.port(), "OLLAMA");
        assertThat(checked.addresses()).extracting(InetAddress::getHostAddress).containsExactly("127.0.0.1");

        // DNS now answers 169.254.169.254; the request must still go to the checked address
        PinnedHttpClient client = new PinnedHttpClientBuilder(policy, "OLLAMA", List.of(checked))
                .connectTimeout(Duration.ofSeconds(2)).readTimeout(Duration.ofSeconds(5)).build();
        SuccessfulHttpResponse response = client.execute(postTo("http://llm.test:" + model.port() + "/api/chat"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"ok\":true}");
        assertThat(resolver.lookups).containsExactly("llm.test"); // resolved once, at the check
        model.verify(1, postRequestedFor(urlEqualTo("/api/chat")).withHeader("Host", equalTo("llm.test:" + model.port())));
    }

    // A3-S17-C4-T1: a listed name that resolves to a metadata address is refused; nothing is contacted
    @Test
    void a3S17C4T1_listedNameResolvingToMetadataIsRefused() throws IOException {
        try (ServerSocket listener = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            ChangingResolver resolver = new ChangingResolver("169.254.169.254");
            EgressPolicy policy = new EgressPolicy(
                    List.of(AllowlistEntry.of("http://llm.test:" + listener.getLocalPort(), EndpointKind.LOCAL, Set.of())), resolver);

            assertThatThrownBy(() -> policy.resolveAndCheck("http://llm.test:" + listener.getLocalPort(), "OLLAMA"))
                    .isInstanceOf(EndpointNotAllowedException.class);

            // the client checks on its own too when nothing was pinned beforehand
            PinnedHttpClient client = new PinnedHttpClientBuilder(policy, "OLLAMA", List.of()).build();
            assertThatThrownBy(() -> client.execute(postTo("http://llm.test:" + listener.getLocalPort() + "/api/chat")))
                    .isInstanceOf(EndpointNotAllowedException.class)
                    .hasMessageContaining("endpoint not allowed");
            listener.setSoTimeout(200);
            assertThatThrownBy(listener::accept).isInstanceOf(java.net.SocketTimeoutException.class);
        }
    }

    // A3-S17-C5-T1: a redirect from an allowed endpoint to another host is not followed
    @Test
    void a3S17C5T1_redirectIsNotFollowed() {
        other.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200).withBody("secret")));
        model.stubFor(post(urlEqualTo("/v1/chat/completions")).willReturn(aResponse()
                .withStatus(302).withHeader("Location", "http://127.0.0.1:" + other.port() + "/steal")));
        EgressPolicy policy = new EgressPolicy(
                List.of(AllowlistEntry.of("http://127.0.0.1:" + model.port() + "/v1", EndpointKind.LOCAL, Set.of("OPENAI"))),
                HostResolver.SYSTEM);

        PinnedHttpClient client = new PinnedHttpClientBuilder(policy, "OPENAI", List.of()).build();
        assertThatThrownBy(() -> client.execute(postTo("http://127.0.0.1:" + model.port() + "/v1/chat/completions")))
                .isInstanceOf(HttpException.class)
                .hasMessageContaining("redirects are not followed")
                .satisfies(e -> assertThat(((HttpException) e).statusCode()).isEqualTo(302));

        model.verify(1, postRequestedFor(urlEqualTo("/v1/chat/completions")));
        assertThat(other.getAllServeEvents()).isEmpty();
    }

    @Test
    void requestOutsideTheAllowlistIsRefusedBeforeConnecting() {
        EgressPolicy policy = new EgressPolicy(
                List.of(AllowlistEntry.of("http://127.0.0.1:" + model.port() + "/v1", EndpointKind.LOCAL, Set.of())),
                HostResolver.SYSTEM);
        PinnedHttpClient client = new PinnedHttpClientBuilder(policy, "OPENAI", List.of()).build();

        assertThatThrownBy(() -> client.execute(postTo("http://127.0.0.1:" + other.port() + "/v1/chat")))
                .isInstanceOf(EndpointNotAllowedException.class);
        assertThatThrownBy(() -> client.execute(postTo("http://127.0.0.1:" + model.port() + "/admin")))
                .isInstanceOf(EndpointNotAllowedException.class);
        assertThat(model.getAllServeEvents()).isEmpty();
        assertThat(other.getAllServeEvents()).isEmpty();
    }

    @Test
    void errorStatusIsReportedWithStatusCode() {
        model.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(401).withBody("{\"error\":\"bad key\"}")));
        EgressPolicy policy = new EgressPolicy(
                List.of(AllowlistEntry.of("http://127.0.0.1:" + model.port(), EndpointKind.LOCAL, Set.of())), HostResolver.SYSTEM);
        PinnedHttpClient client = new PinnedHttpClientBuilder(policy, "OPENAI", List.of()).build();

        assertThatThrownBy(() -> client.execute(postTo("http://127.0.0.1:" + model.port() + "/v1/chat")))
                .isInstanceOf(HttpException.class)
                .satisfies(e -> assertThat(((HttpException) e).statusCode()).isEqualTo(401));
    }

    @Test
    void oversizedResponseIsRejected() {
        model.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(200).withBody("x".repeat(4096))));
        EgressPolicy policy = new EgressPolicy(
                List.of(AllowlistEntry.of("http://127.0.0.1:" + model.port(), EndpointKind.LOCAL, Set.of())), HostResolver.SYSTEM);
        PinnedHttpClient client = new PinnedHttpClientBuilder(policy, "OPENAI", List.of()).maxResponseBytes(1024).build();

        assertThatThrownBy(() -> client.execute(postTo("http://127.0.0.1:" + model.port() + "/v1/chat")))
                .isInstanceOf(EgressException.class);
    }

}

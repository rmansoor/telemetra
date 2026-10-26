// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.egress;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EgressPolicyTest {

    private static final AllowlistEntry LOCAL_OLLAMA =
            AllowlistEntry.of("http://ollama:11434", EndpointKind.LOCAL, Set.of("OLLAMA"));
    private static final AllowlistEntry OPENAI =
            AllowlistEntry.of("https://api.openai.com/v1", EndpointKind.CLOUD, Set.of("OPENAI"));

    private static HostResolver stub(Map<String, String> answers) {
        return host -> {
            String answer = answers.get(host);
            if (answer == null) {
                throw new java.net.UnknownHostException(host);
            }
            return List.of(InetAddress.getByName(answer));
        };
    }

    private final EgressPolicy policy = new EgressPolicy(List.of(LOCAL_OLLAMA, OPENAI), stub(Map.of(
            "ollama", "172.18.0.5",
            "api.openai.com", "162.159.140.245")));

    @Test
    void listedUrlsAndPathsBelowThePrefixMatch() {
        assertThat(policy.match("http://ollama:11434", "OLLAMA")).isEqualTo(LOCAL_OLLAMA);
        assertThat(policy.match("http://OLLAMA:11434/api/chat", "OLLAMA")).isEqualTo(LOCAL_OLLAMA);
        assertThat(policy.match("https://api.openai.com/v1/chat/completions", "OPENAI")).isEqualTo(OPENAI);
        assertThat(policy.match("https://api.openai.com:443/v1/", "OPENAI")).isEqualTo(OPENAI);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://api.openai.com/v10",              // not at a segment boundary
            "https://api.openai.com/",                 // above the prefix
            "https://api.openai.com/v1/../admin",      // dot segment
            "https://api.openai.com/v1/%2e%2e/admin",  // encoded dot segment
            "https://api.openai.com/v1%2fx",           // encoded slash
            "https://api.openai.com.evil.example/v1",  // suffix host
            "https://user:pass@api.openai.com/v1",     // user info
            "http://api.openai.com/v1",                // scheme differs
            "https://api.openai.com:8443/v1",          // port differs
            "ftp://api.openai.com/v1",
            "https://api.openai.com\\@evil/v1",
            "not a url"
    })
    void urlsOutsideTheListAreRefused(String url) {
        assertThatThrownBy(() -> policy.match(url, "OPENAI"))
                .isInstanceOf(EndpointNotAllowedException.class)
                .hasMessageContaining("endpoint not allowed");
    }

    @Test
    void providerRestrictionIsEnforced() {
        assertThatThrownBy(() -> policy.match("https://api.openai.com/v1", "OLLAMA"))
                .isInstanceOf(EndpointNotAllowedException.class);
        AllowlistEntry any = AllowlistEntry.of("http://llm.internal:8080", EndpointKind.LOCAL, Set.of());
        assertThat(new EgressPolicy(List.of(any), HostResolver.SYSTEM).match("http://llm.internal:8080/v1", "OPENAI")).isEqualTo(any);
    }

    @Test
    void localEntryMayResolveToPrivateAddresses() {
        CheckedEndpoint checked = policy.resolveAndCheck("http://ollama:11434/api/chat", "OLLAMA");
        assertThat(checked.addresses()).extracting(InetAddress::getHostAddress).containsExactly("172.18.0.5");
    }

    @Test
    void cloudEntryResolvingToPrivateAddressIsRefused() {
        EgressPolicy rebound = new EgressPolicy(List.of(OPENAI), stub(Map.of("api.openai.com", "10.0.0.5")));
        assertThatThrownBy(() -> rebound.resolveAndCheck("https://api.openai.com/v1", "OPENAI"))
                .isInstanceOf(EndpointNotAllowedException.class)
                .hasMessage(EndpointNotAllowedException.DEFAULT_MESSAGE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"169.254.169.254", "169.254.170.2", "168.63.129.16", "100.100.100.200",
            "169.254.10.1", "fe80::1", "fd00:ec2::254", "::ffff:169.254.169.254", "64:ff9b::a9fe:a9fe", "0.0.0.0", "224.0.0.1"})
    void metadataAndLinkLocalAreRefusedEvenForALocalListedName(String address) {
        EgressPolicy p = new EgressPolicy(List.of(LOCAL_OLLAMA), stub(Map.of("ollama", address)));
        assertThatThrownBy(() -> p.resolveAndCheck("http://ollama:11434", "OLLAMA"))
                .isInstanceOf(EndpointNotAllowedException.class);
    }

    @Test
    void metadataHostNamesAreRefusedWithoutLookup() {
        AllowlistEntry listed = AllowlistEntry.of("http://metadata.google.internal", EndpointKind.LOCAL, Set.of());
        EgressPolicy p = new EgressPolicy(List.of(listed), host -> {
            throw new AssertionError("must not resolve");
        });
        assertThatThrownBy(() -> p.match("http://metadata.google.internal/computeMetadata/v1", "OLLAMA"))
                .isInstanceOf(EndpointNotAllowedException.class);
    }

    @Test
    void ipLiteralsAreCheckedWithoutLookup() {
        AllowlistEntry metadataListed = AllowlistEntry.of("http://169.254.169.254", EndpointKind.LOCAL, Set.of());
        AllowlistEntry loopbackCloud = AllowlistEntry.of("http://127.0.0.1:8080", EndpointKind.CLOUD, Set.of());
        AllowlistEntry loopbackLocal = AllowlistEntry.of("http://[::1]:11434", EndpointKind.LOCAL, Set.of());
        EgressPolicy p = new EgressPolicy(List.of(metadataListed, loopbackCloud, loopbackLocal), host -> {
            throw new AssertionError("must not resolve");
        });
        assertThatThrownBy(() -> p.match("http://169.254.169.254/latest", "OPENAI")).isInstanceOf(EndpointNotAllowedException.class);
        assertThatThrownBy(() -> p.match("http://127.0.0.1:8080/v1", "OPENAI")).isInstanceOf(EndpointNotAllowedException.class);
        assertThat(p.resolveAndCheck("http://[::1]:11434/api/chat", "OLLAMA").addresses())
                .extracting(InetAddress::getHostAddress).containsExactly("0:0:0:0:0:0:0:1");
    }

    @Test
    void emptyAllowlistRefusesEverything() {
        EgressPolicy empty = new EgressPolicy(List.of(), HostResolver.SYSTEM);
        assertThatThrownBy(() -> empty.match("http://localhost:11434", "OLLAMA")).isInstanceOf(EndpointNotAllowedException.class);
    }

    @Test
    void invalidAllowlistEntriesAreRejected() {
        assertThatThrownBy(() -> AllowlistEntry.of("https://user:secret@llm.example", EndpointKind.CLOUD, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AllowlistEntry.of("file:///etc/passwd", EndpointKind.LOCAL, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

}

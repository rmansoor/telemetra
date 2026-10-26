// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;
import com.telemetra.ai.egress.EndpointKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AllowlistParserTest {

    @Test
    void parsesEntries() {
        List<AllowlistEntry> entries = AllowlistParser.parse("""
                [{"urlPrefix": "http://ollama:11434", "kind": "local", "providers": ["ollama"]},
                 {"urlPrefix": "https://api.openai.com/v1/", "kind": "CLOUD"}]
                """);
        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).kind()).isEqualTo(EndpointKind.LOCAL);
        assertThat(entries.get(0).providers()).containsExactly("OLLAMA");
        assertThat(entries.get(1).urlPrefix().toString()).isEqualTo("https://api.openai.com/v1");
        assertThat(entries.get(1).providers()).isEmpty();
    }

    @Test
    void emptyMeansNothingListed() {
        assertThat(AllowlistParser.parse("")).isEmpty();
        assertThat(AllowlistParser.parse(null)).isEmpty();
        assertThat(AllowlistParser.parse("[]")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "[{\"urlPrefix\": \"http://ollama:11434\"}]",
            "[{\"urlPrefix\": \"http://ollama:11434\", \"kind\": \"edge\"}]",
            "[{\"urlPrefix\": \"http://ollama:11434\", \"kind\": \"local\", \"providers\": [\"OLAMA\"]}]",
            "[{\"urlPrefix\": \"https://key:secret@llm.example\", \"kind\": \"cloud\"}]",
            "[{\"url\": \"http://ollama:11434\", \"kind\": \"local\"}]",
            "not json"
    })
    void invalidConfigurationIsRejected(String json) {
        assertThatThrownBy(() -> AllowlistParser.parse(json)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void configuredSourceAddsTheLocalEndpoint() {
        AiEndpointGuardProperties properties = new AiEndpointGuardProperties();
        properties.setLocalEndpoint("http://ollama:11434");
        ConfiguredAiEndpointAllowlistSource source = new ConfiguredAiEndpointAllowlistSource(properties);
        assertThat(source.getEntries()).singleElement().satisfies(e -> {
            assertThat(e.kind()).isEqualTo(EndpointKind.LOCAL);
            assertThat(e.providers()).containsExactlyInAnyOrder("OLLAMA", "OPENAI");
        });

        properties.setEndpointAllowlist("[{\"urlPrefix\": \"https://api.mistral.ai/v1\", \"kind\": \"cloud\"}]");
        assertThat(source.getEntries()).hasSize(2);
    }

    @Test
    void invalidConfigurationFailsAtStartup() {
        AiEndpointGuardProperties properties = new AiEndpointGuardProperties();
        properties.setEndpointAllowlist("[{\"urlPrefix\": \"gopher://x\", \"kind\": \"cloud\"}]");
        assertThatThrownBy(() -> new ConfiguredAiEndpointAllowlistSource(properties)).isInstanceOf(IllegalArgumentException.class);
    }

}

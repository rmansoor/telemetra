// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.AllowlistEntry;
import com.telemetra.ai.egress.EndpointKind;
import com.telemetra.ai.egress.EndpointNotAllowedException;
import com.telemetra.ai.egress.HostResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.thingsboard.server.common.data.ai.model.AiModelConfig;
import org.thingsboard.server.common.data.ai.provider.AiProvider;

import java.net.InetAddress;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiEndpointGuardTest {

    /** Default Community list: only the local endpoint. */
    private static final List<AllowlistEntry> LOCAL_ONLY = List.of(
            AllowlistEntry.of("http://ollama:11434", EndpointKind.LOCAL, Set.of("OLLAMA", "OPENAI")));

    /** Every provider's real host listed, so each fixture below passes when its URLs are the listed ones. */
    private static final List<AllowlistEntry> ALL_PROVIDERS = List.of(
            AllowlistEntry.of("http://ollama:11434", EndpointKind.LOCAL, Set.of("OLLAMA", "OPENAI")),
            AllowlistEntry.of("https://api.openai.com/v1", EndpointKind.CLOUD, Set.of("OPENAI")),
            AllowlistEntry.of("https://contoso.openai.azure.com", EndpointKind.CLOUD, Set.of("AZURE_OPENAI")),
            AllowlistEntry.of("https://generativelanguage.googleapis.com", EndpointKind.CLOUD, Set.of("GOOGLE_AI_GEMINI")),
            AllowlistEntry.of("https://europe-west4-aiplatform.googleapis.com", EndpointKind.CLOUD, Set.of("GOOGLE_VERTEX_AI_GEMINI")),
            AllowlistEntry.of("https://oauth2.googleapis.com/token", EndpointKind.CLOUD, Set.of("GOOGLE_VERTEX_AI_GEMINI")),
            AllowlistEntry.of("https://api.mistral.ai/v1", EndpointKind.CLOUD, Set.of("MISTRAL_AI")),
            AllowlistEntry.of("https://api.anthropic.com/v1", EndpointKind.CLOUD, Set.of("ANTHROPIC")),
            AllowlistEntry.of("https://bedrock-runtime.eu-central-1.amazonaws.com", EndpointKind.CLOUD, Set.of("AMAZON_BEDROCK")),
            AllowlistEntry.of("https://models.github.ai/inference", EndpointKind.CLOUD, Set.of("GITHUB_MODELS")));

    private static AiEndpointGuard guard(List<AllowlistEntry> entries, HostResolver resolver) {
        return new DefaultAiEndpointGuard(() -> entries, resolver, () -> false);
    }

    private static final HostResolver NO_DNS = host -> {
        throw new AssertionError("the save-time check must not resolve names");
    };

    /** A configuration per provider whose URL fields are all on {@link #ALL_PROVIDERS}. */
    static AiModelConfig allowedFixture(AiProvider provider) {
        return switch (provider) {
            case OPENAI -> ProviderConfigs.openAi("https://api.openai.com/v1");
            case AZURE_OPENAI -> ProviderConfigs.azure("https://contoso.openai.azure.com/");
            case GOOGLE_AI_GEMINI -> ProviderConfigs.gemini();
            case GOOGLE_VERTEX_AI_GEMINI -> ProviderConfigs.vertex("europe-west4", null);
            case MISTRAL_AI -> ProviderConfigs.mistral();
            case ANTHROPIC -> ProviderConfigs.anthropic();
            case AMAZON_BEDROCK -> ProviderConfigs.bedrock("eu-central-1");
            case GITHUB_MODELS -> ProviderConfigs.gitHub();
            case OLLAMA -> ProviderConfigs.ollama("http://ollama:11434");
        };
    }

    /**
     * A3-S17-C6 fixtures: for each provider and each of its URL fields, a configuration in which exactly that field
     * holds a disallowed value (the others are allowed), checked against {@link #ALL_PROVIDERS}.
     */
    static Stream<Arguments> disallowedFieldFixtures() {
        return Stream.of(
                Arguments.of(AiProvider.OPENAI, "baseUrl", ProviderConfigs.openAi("http://169.254.169.254/latest")),
                Arguments.of(AiProvider.OPENAI, "baseUrl", ProviderConfigs.openAi("https://api.openai.com.evil.example/v1")),
                Arguments.of(AiProvider.AZURE_OPENAI, "endpoint", ProviderConfigs.azure("http://10.0.0.5:8080/")),
                Arguments.of(AiProvider.GOOGLE_VERTEX_AI_GEMINI, "location", ProviderConfigs.vertex("us-central1", null)),
                Arguments.of(AiProvider.GOOGLE_VERTEX_AI_GEMINI, "location", ProviderConfigs.vertex("evil.example/x", null)),
                Arguments.of(AiProvider.GOOGLE_VERTEX_AI_GEMINI, "serviceAccountKey.token_uri",
                        ProviderConfigs.vertex("europe-west4", "http://169.254.169.254/computeMetadata/v1/token")),
                Arguments.of(AiProvider.AMAZON_BEDROCK, "region", ProviderConfigs.bedrock("us-east-1")),
                Arguments.of(AiProvider.AMAZON_BEDROCK, "region", ProviderConfigs.bedrock("x.evil.example#")),
                Arguments.of(AiProvider.OLLAMA, "baseUrl", ProviderConfigs.ollama("http://localhost:8080/")),
                Arguments.of(AiProvider.OLLAMA, "baseUrl", ProviderConfigs.ollama("http://ollama:11434.evil.example/"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(AiProvider.class)
    void a3S17C6T1_everyProviderIsRefusedWithTheDefaultLocalOnlyList(AiProvider provider) {
        AiModelConfig config = provider == AiProvider.OLLAMA
                ? ProviderConfigs.ollama("http://10.0.0.5:11434")
                : provider == AiProvider.OPENAI ? ProviderConfigs.openAi("https://api.openai.com/v1") : allowedFixture(provider);
        assertThat(config.provider()).isEqualTo(provider);

        assertThatThrownBy(() -> guard(LOCAL_ONLY, NO_DNS).checkConfig(config))
                .isInstanceOf(EndpointNotAllowedException.class)
                .hasMessageContaining("endpoint not allowed");
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(AiProvider.class)
    void a3S17C6T1_controlEveryProviderPassesWhenItsUrlsAreListed(AiProvider provider) {
        AiModelConfig config = allowedFixture(provider);
        assertThat(config.provider()).isEqualTo(provider);
        assertThatCode(() -> guard(ALL_PROVIDERS, NO_DNS).checkConfig(config)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("disallowedFieldFixtures")
    void a3S17C6T1_everyUrlFieldIsChecked(AiProvider provider, String field, AiModelConfig config) {
        assertThat(config.provider()).isEqualTo(provider);
        assertThatThrownBy(() -> guard(ALL_PROVIDERS, NO_DNS).checkConfig(config))
                .isInstanceOf(EndpointNotAllowedException.class)
                .hasMessageContaining("endpoint not allowed")
                .hasMessageContaining(field);
    }

    @Test
    void everyProviderHasAFixtureInTheFieldTests() {
        // the providers whose URL fields are user-supplied or computed each have at least one disallowed-field case;
        // the fixed-host providers are covered by the local-only test
        Set<AiProvider> covered = Set.of(AiProvider.OPENAI, AiProvider.AZURE_OPENAI, AiProvider.GOOGLE_VERTEX_AI_GEMINI,
                AiProvider.AMAZON_BEDROCK, AiProvider.OLLAMA);
        assertThat(disallowedFieldFixtures().map(a -> (AiProvider) a.get()[0]).distinct()).containsExactlyInAnyOrderElementsOf(covered);
    }

    @Test
    void providerListedForAnotherProviderIsRefused() {
        AiEndpointGuard guard = guard(ALL_PROVIDERS, NO_DNS);
        // the Ollama endpoint is listed for OLLAMA and OPENAI only
        assertThatThrownBy(() -> guard.checkConfig(ProviderConfigs.azure("http://ollama:11434")))
                .isInstanceOf(EndpointNotAllowedException.class);
    }

    @Test
    void prepareRequestPinsTheResolvedAddressesOfEveryField() throws Exception {
        HostResolver resolver = host -> switch (host) {
            case "europe-west4-aiplatform.googleapis.com" -> List.of(InetAddress.getByName("142.250.1.95"));
            case "oauth2.googleapis.com" -> List.of(InetAddress.getByName("142.250.1.84"));
            default -> throw new java.net.UnknownHostException(host);
        };
        GuardedModelEgress egress = guard(ALL_PROVIDERS, resolver)
                .prepareRequest(ProviderConfigs.vertex("europe-west4", null));
        assertThat(egress.endpoints()).hasSize(2);
        assertThat(egress.endpoints().get(0).addresses()).extracting(InetAddress::getHostAddress).containsExactly("142.250.1.95");
        assertThat(egress.httpClientBuilder()).isNotNull();
    }

    @Test
    void prepareRequestRefusesAListedCloudHostResolvingToMetadata() {
        HostResolver resolver = host -> List.of(InetAddress.getByName("169.254.169.254"));
        assertThatThrownBy(() -> guard(ALL_PROVIDERS, resolver).prepareRequest(ProviderConfigs.anthropic()))
                .isInstanceOf(EndpointNotAllowedException.class)
                .hasMessageContaining("endpoint not allowed")
                .hasMessageNotContaining("169.254");
    }

}

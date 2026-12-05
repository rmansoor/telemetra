// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.thingsboard.server.common.data.ai.model.AiModelConfig;
import org.thingsboard.server.common.data.ai.provider.AiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.AmazonBedrockProviderConfig;
import org.thingsboard.server.common.data.ai.provider.AnthropicProviderConfig;
import org.thingsboard.server.common.data.ai.provider.AzureOpenAiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.GitHubModelsProviderConfig;
import org.thingsboard.server.common.data.ai.provider.GoogleAiGeminiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.GoogleVertexAiGeminiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.MistralAiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.OllamaProviderConfig;
import org.thingsboard.server.common.data.ai.provider.OpenAiProviderConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Every URL a model configuration makes the platform contact, one per URL field: {@code baseUrl}, the Azure
 * {@code endpoint}, the fixed hosts of the hosted providers, the hosts computed from the Bedrock region and the
 * Vertex location, and the OAuth token URL inside a Vertex service account key.
 */
public final class ModelEndpoints {

    public static final String GOOGLE_AI_GEMINI_URL = "https://generativelanguage.googleapis.com";
    public static final String MISTRAL_AI_URL = "https://api.mistral.ai/v1";
    public static final String ANTHROPIC_URL = "https://api.anthropic.com/v1";
    public static final String GITHUB_MODELS_URL = "https://models.github.ai/inference";
    public static final String GOOGLE_OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token";

    /** Region and location names are host labels; anything else could change the host. */
    private static final Pattern HOST_LABEL = Pattern.compile("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$");
    private static final String INVALID = "invalid://";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * One URL field of a model configuration.
     *
     * @param field name of the field, for messages and logs
     * @param url   the URL the platform will contact; {@code invalid://} when the field cannot form a safe URL
     */
    public record ModelEndpoint(String field, String url) {
    }

    private ModelEndpoints() {
    }

    public static List<ModelEndpoint> of(AiModelConfig config) {
        AiProviderConfig providerConfig = config.providerConfig();
        List<ModelEndpoint> endpoints = new ArrayList<>(2);
        if (providerConfig instanceof OpenAiProviderConfig c) {
            endpoints.add(new ModelEndpoint("baseUrl", c.baseUrl()));
        } else if (providerConfig instanceof AzureOpenAiProviderConfig c) {
            endpoints.add(new ModelEndpoint("endpoint", c.endpoint()));
        } else if (providerConfig instanceof GoogleAiGeminiProviderConfig) {
            endpoints.add(new ModelEndpoint("provider host", GOOGLE_AI_GEMINI_URL));
        } else if (providerConfig instanceof GoogleVertexAiGeminiProviderConfig c) {
            endpoints.add(new ModelEndpoint("location", vertexUrl(c.location())));
            endpoints.add(new ModelEndpoint("serviceAccountKey.token_uri", tokenUri(c.serviceAccountKey())));
        } else if (providerConfig instanceof MistralAiProviderConfig) {
            endpoints.add(new ModelEndpoint("provider host", MISTRAL_AI_URL));
        } else if (providerConfig instanceof AnthropicProviderConfig) {
            endpoints.add(new ModelEndpoint("provider host", ANTHROPIC_URL));
        } else if (providerConfig instanceof AmazonBedrockProviderConfig c) {
            endpoints.add(new ModelEndpoint("region", bedrockUrl(c.region())));
        } else if (providerConfig instanceof GitHubModelsProviderConfig) {
            endpoints.add(new ModelEndpoint("provider host", GITHUB_MODELS_URL));
        } else if (providerConfig instanceof OllamaProviderConfig c) {
            endpoints.add(new ModelEndpoint("baseUrl", c.baseUrl()));
        } else {
            // A provider added later must be mapped here before it can be used.
            endpoints.add(new ModelEndpoint("unknown provider", INVALID));
        }
        return endpoints;
    }

    public static String vertexUrl(String location) {
        if (location == null || !HOST_LABEL.matcher(location).matches()) {
            return INVALID;
        }
        return location.equals("global")
                ? "https://aiplatform.googleapis.com"
                : "https://" + location + "-aiplatform.googleapis.com";
    }

    public static String bedrockUrl(String region) {
        if (region == null || !HOST_LABEL.matcher(region).matches()) {
            return INVALID;
        }
        return "https://bedrock-runtime." + region + ".amazonaws.com";
    }

    /**
     * The OAuth token URL the Google credentials library will call, taken from the service account key.
     */
    static String tokenUri(String serviceAccountKey) {
        if (serviceAccountKey == null || serviceAccountKey.isBlank()) {
            return GOOGLE_OAUTH_TOKEN_URL;
        }
        try {
            JsonNode key = MAPPER.readTree(serviceAccountKey);
            JsonNode tokenUri = key == null ? null : key.get("token_uri");
            if (tokenUri == null || tokenUri.isNull()) {
                return GOOGLE_OAUTH_TOKEN_URL;
            }
            return tokenUri.isTextual() ? tokenUri.asText() : INVALID;
        } catch (Exception e) {
            // An unparseable key cannot produce credentials, so no request is made with it.
            return GOOGLE_OAUTH_TOKEN_URL;
        }
    }

}

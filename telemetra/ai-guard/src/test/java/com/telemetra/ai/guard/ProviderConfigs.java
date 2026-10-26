// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import org.thingsboard.server.common.data.ai.model.AiModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.AmazonBedrockChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.AnthropicChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.AzureOpenAiChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.GitHubModelsChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.GoogleAiGeminiChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.GoogleVertexAiGeminiChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.MistralAiChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.OllamaChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.OpenAiChatModelConfig;
import org.thingsboard.server.common.data.ai.provider.AiProvider;
import org.thingsboard.server.common.data.ai.provider.AmazonBedrockProviderConfig;
import org.thingsboard.server.common.data.ai.provider.AnthropicProviderConfig;
import org.thingsboard.server.common.data.ai.provider.AzureOpenAiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.GitHubModelsProviderConfig;
import org.thingsboard.server.common.data.ai.provider.GoogleAiGeminiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.GoogleVertexAiGeminiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.MistralAiProviderConfig;
import org.thingsboard.server.common.data.ai.provider.OllamaProviderConfig;
import org.thingsboard.server.common.data.ai.provider.OpenAiProviderConfig;

/**
 * One configuration fixture per {@link AiProvider}.
 */
final class ProviderConfigs {

    private ProviderConfigs() {
    }

    static AiModelConfig openAi(String baseUrl) {
        return OpenAiChatModelConfig.builder()
                .providerConfig(OpenAiProviderConfig.builder().baseUrl(baseUrl).apiKey("sk-test").build())
                .modelId("gpt-4o").build();
    }

    static AiModelConfig azure(String endpoint) {
        return AzureOpenAiChatModelConfig.builder()
                .providerConfig(new AzureOpenAiProviderConfig(endpoint, null, "azure-key"))
                .modelId("deployment").build();
    }

    static AiModelConfig gemini() {
        return GoogleAiGeminiChatModelConfig.builder()
                .providerConfig(new GoogleAiGeminiProviderConfig("gemini-key"))
                .modelId("gemini-2.5-pro").build();
    }

    static AiModelConfig vertex(String location, String tokenUri) {
        String key = tokenUri == null
                ? "{\"type\":\"service_account\",\"project_id\":\"p\"}"
                : "{\"type\":\"service_account\",\"project_id\":\"p\",\"token_uri\":\"" + tokenUri + "\"}";
        return GoogleVertexAiGeminiChatModelConfig.builder()
                .providerConfig(new GoogleVertexAiGeminiProviderConfig("key.json", "p", location, key))
                .modelId("gemini-2.5-pro").build();
    }

    static AiModelConfig mistral() {
        return MistralAiChatModelConfig.builder()
                .providerConfig(new MistralAiProviderConfig("mistral-key"))
                .modelId("mistral-large-latest").build();
    }

    static AiModelConfig anthropic() {
        return AnthropicChatModelConfig.builder()
                .providerConfig(new AnthropicProviderConfig("anthropic-key"))
                .modelId("claude-sonnet-4-0").build();
    }

    static AiModelConfig bedrock(String region) {
        return AmazonBedrockChatModelConfig.builder()
                .providerConfig(new AmazonBedrockProviderConfig(region, "AKIA", "secret"))
                .modelId("anthropic.claude").build();
    }

    static AiModelConfig gitHub() {
        return GitHubModelsChatModelConfig.builder()
                .providerConfig(new GitHubModelsProviderConfig("ghp_token"))
                .modelId("openai/gpt-4o").build();
    }

    static AiModelConfig ollama(String baseUrl) {
        return OllamaChatModelConfig.builder()
                .providerConfig(new OllamaProviderConfig(baseUrl, new OllamaProviderConfig.OllamaAuth.None()))
                .modelId("qwen3:30b").build();
    }

}

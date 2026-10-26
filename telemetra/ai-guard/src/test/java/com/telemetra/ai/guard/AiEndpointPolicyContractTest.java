// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A3-S17-C8-T1: the endpoint policy response matches its schema and carries no credentials.
 */
class AiEndpointPolicyContractTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static JsonSchema schema() throws Exception {
        try (InputStream in = AiEndpointPolicyContractTest.class.getResourceAsStream("/schema/endpoint-policy.schema.json")) {
            return JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(in);
        }
    }

    /**
     * Shared check, also used by the platform controller test.
     */
    static void assertValidPolicyWithoutCredentials(JsonNode json) throws Exception {
        Set<ValidationMessage> errors = schema().validate(json);
        assertThat(errors).isEmpty();
        assertNoCredentialFields(json);
    }

    private static void assertNoCredentialFields(JsonNode node) {
        if (node.isObject()) {
            Iterator<String> names = node.fieldNames();
            while (names.hasNext()) {
                String name = names.next();
                String lower = name.toLowerCase(Locale.ROOT);
                assertThat(lower).doesNotContain("key", "secret", "password", "token", "credential", "auth");
                assertNoCredentialFields(node.get(name));
            }
        } else if (node.isArray()) {
            node.forEach(AiEndpointPolicyContractTest::assertNoCredentialFields);
        } else if (node.isTextual()) {
            assertThat(node.asText()).doesNotContain("@");
        }
    }

    @Test
    void a3S17C8T1_policyMatchesSchemaAndHasNoCredentials() throws Exception {
        AiEndpointGuardProperties properties = new AiEndpointGuardProperties();
        properties.setLocalEndpoint("http://ollama:11434/");
        properties.setEndpointAllowlist("""
                [{"urlPrefix": "https://api.openai.com/v1", "kind": "cloud", "providers": ["OPENAI"]},
                 {"urlPrefix": "https://LLM.example.com:8443/inference/", "kind": "cloud"}]
                """);
        AiEndpointGuard guard = new DefaultAiEndpointGuard(new ConfiguredAiEndpointAllowlistSource(properties),
                host -> { throw new AssertionError(); }, () -> false);

        JsonNode json = MAPPER.valueToTree(new AiEndpointPolicyController(guard).getEndpointPolicy());

        assertValidPolicyWithoutCredentials(json);
        assertThat(json.get("adHocChatEnabled").asBoolean()).isFalse();
        assertThat(json.get("entries")).hasSize(3);
        assertThat(json.get("entries").get(0).get("urlPrefix").asText()).isEqualTo("http://ollama:11434");
        assertThat(json.get("entries").get(0).get("kind").asText()).isEqualTo("local");
        assertThat(json.get("entries").get(2).get("urlPrefix").asText()).isEqualTo("https://llm.example.com:8443/inference");
        assertThat(json.get("entries").get(2).get("providers")).isEmpty();
    }

    @Test
    void schemaRejectsCredentialsAndExtraFields() throws Exception {
        JsonNode withUserInfo = MAPPER.readTree("""
                {"entries": [{"urlPrefix": "https://k:s@llm.example", "kind": "cloud", "providers": []}], "adHocChatEnabled": false}
                """);
        JsonNode withKey = MAPPER.readTree("""
                {"entries": [{"urlPrefix": "https://llm.example", "kind": "cloud", "providers": [], "apiKey": "x"}], "adHocChatEnabled": false}
                """);
        assertThat(schema().validate(withUserInfo)).isNotEmpty();
        assertThat(schema().validate(withKey)).isNotEmpty();
    }

}

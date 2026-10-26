// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.sun.net.httpserver.HttpServer;
import com.telemetra.ai.egress.EndpointNotAllowedException;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.thingsboard.common.util.DirectListeningExecutor;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.rule.engine.ai.TbAiNode;
import org.thingsboard.rule.engine.ai.TbAiNodeConfiguration;
import org.thingsboard.rule.engine.ai.TbResponseFormat;
import org.thingsboard.rule.engine.api.TbContext;
import org.thingsboard.rule.engine.api.TbNodeConfiguration;
import org.thingsboard.server.common.data.ai.AiModel;
import org.thingsboard.server.common.data.ai.dto.TbChatRequest;
import org.thingsboard.server.common.data.ai.dto.TbChatResponse;
import org.thingsboard.server.common.data.ai.dto.TbContent;
import org.thingsboard.server.common.data.ai.dto.TbUserMessage;
import org.thingsboard.server.common.data.ai.model.chat.AiChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.OllamaChatModelConfig;
import org.thingsboard.server.common.data.ai.model.chat.OpenAiChatModelConfig;
import org.thingsboard.server.common.data.ai.provider.OllamaProviderConfig;
import org.thingsboard.server.common.data.ai.provider.OpenAiProviderConfig;
import org.thingsboard.server.common.data.id.DeviceId;
import org.thingsboard.server.common.data.page.PageData;
import org.thingsboard.server.common.data.page.PageLink;
import org.thingsboard.server.common.data.rule.RuleNode;
import org.thingsboard.server.common.msg.TbMsg;
import org.thingsboard.server.common.msg.TbMsgMetaData;
import org.thingsboard.server.controller.AbstractControllerTest;
import org.thingsboard.server.dao.ai.AiModelService;
import org.thingsboard.server.dao.service.DaoSqlTest;
import org.thingsboard.server.service.ai.AiChatModelService;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Platform integration tests of the model endpoint allowlist (A3-S17), Community build, no licence.
 * The mock LLM is a local Ollama-compatible HTTP server; listeners count every connection.
 */
@DaoSqlTest
public class AiEndpointGuardControllerTest extends AbstractControllerTest {

    private static final String MOCK_ANSWER = "OK";

    @Autowired
    private AiEndpointGuardProperties guardProperties;
    @Autowired
    private AiChatModelService aiChatModelService;
    @Autowired
    private AiModelService aiModelService;

    private String savedAllowlist;
    private String savedLocalEndpoint;
    private boolean savedAdHocChat;

    private HttpServer mockLlm;
    private final AtomicInteger mockLlmRequests = new AtomicInteger();
    private String mockLlmUrl;

    private ServerSocket listener;
    private final AtomicInteger listenerConnections = new AtomicInteger();

    @Before
    public void setUpGuardFixtures() throws IOException {
        savedAllowlist = guardProperties.getEndpointAllowlist();
        savedLocalEndpoint = guardProperties.getLocalEndpoint();
        savedAdHocChat = guardProperties.getAdHocChat().isEnabled();

        mockLlm = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        mockLlm.createContext("/", exchange -> {
            mockLlmRequests.incrementAndGet();
            try (InputStream in = exchange.getRequestBody()) {
                in.readAllBytes();
            }
            byte[] body = ("{\"model\":\"qwen3:30b\",\"created_at\":\"2026-10-25T00:00:00Z\","
                    + "\"message\":{\"role\":\"assistant\",\"content\":\"" + MOCK_ANSWER + "\"},"
                    + "\"done\":true,\"done_reason\":\"stop\",\"prompt_eval_count\":5,\"eval_count\":1}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        mockLlm.start();
        mockLlmUrl = "http://127.0.0.1:" + mockLlm.getAddress().getPort();

        listener = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread acceptor = new Thread(() -> {
            while (!listener.isClosed()) {
                try (Socket ignored = listener.accept()) {
                    listenerConnections.incrementAndGet();
                } catch (IOException e) {
                    return;
                }
            }
        }, "a3-s17-listener");
        acceptor.setDaemon(true);
        acceptor.start();

        // Default Community list: only the local endpoint (the mock LLM stands in for it)
        guardProperties.setLocalEndpoint("");
        setAllowlist(mockLlmUrl);
        guardProperties.getAdHocChat().setEnabled(false);
    }

    @After
    public void tearDownGuardFixtures() throws IOException {
        guardProperties.setEndpointAllowlist(savedAllowlist);
        guardProperties.setLocalEndpoint(savedLocalEndpoint);
        guardProperties.getAdHocChat().setEnabled(savedAdHocChat);
        mockLlm.stop(0);
        listener.close();
    }

    private void setAllowlist(String... localPrefixes) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < localPrefixes.length; i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"urlPrefix\":\"").append(localPrefixes[i])
                    .append("\",\"kind\":\"local\",\"providers\":[\"OLLAMA\",\"OPENAI\"]}");
        }
        guardProperties.setEndpointAllowlist(json.append(']').toString());
    }

    private static OllamaChatModelConfig ollama(String baseUrl) {
        return OllamaChatModelConfig.builder()
                .providerConfig(new OllamaProviderConfig(baseUrl, new OllamaProviderConfig.OllamaAuth.None()))
                .modelId("qwen3:30b")
                .timeoutSeconds(10)
                .maxRetries(0)
                .build();
    }

    private static OpenAiChatModelConfig openAi(String baseUrl) {
        return OpenAiChatModelConfig.builder()
                .providerConfig(OpenAiProviderConfig.builder().baseUrl(baseUrl).apiKey("sk-test").build())
                .modelId("gpt-4o")
                .timeoutSeconds(10)
                .maxRetries(0)
                .build();
    }

    private AiModel saveModel(String name, AiChatModelConfig<?> config) {
        return doPost("/api/ai/model", AiModel.builder().name(name).configuration(config).build(), AiModel.class);
    }

    private long countModels() throws Exception {
        PageData<AiModel> page = doGetTypedWithPageLink("/api/ai/model?", new TypeReference<>() {}, new PageLink(1000));
        return page.getTotalElements();
    }

    private static TbChatRequest chat(AiChatModelConfig<?> config) {
        return new TbChatRequest(null, new TbUserMessage(List.of(new TbContent.TbTextContent("hi"))), config);
    }

    // A3-S17-C1-T1
    @Test
    public void a3S17C1T1_savingAModelWithAnUnlistedEndpointIsRefused() throws Exception {
        loginTenantAdmin();
        long before = countModels();

        doPost("/api/ai/model", AiModel.builder()
                .name("OpenAI cloud")
                .configuration(openAi(OpenAiProviderConfig.OPENAI_OFFICIAL_BASE_URL))
                .build())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsStringIgnoringCase("endpoint not allowed")));

        assertThat(countModels()).isEqualTo(before);
        // the listed local endpoint is accepted
        assertThat(saveModel("Local", ollama(mockLlmUrl)).getId()).isNotNull();
        assertThat(mockLlmRequests.get()).isZero();
    }

    // A3-S17-C2-T1
    @Test
    public void a3S17C2T1_adHocChatToInternalTargetsIsRefusedWithoutConnecting() throws Exception {
        loginTenantAdmin();
        List<String> targets = List.of(
                "http://169.254.169.254/",
                "http://10.0.0.5:8080/",
                "http://localhost:" + listener.getLocalPort() + "/");

        // default: ad-hoc chat is disabled
        for (String target : targets) {
            doPost("/api/ai/model/chat", chat(ollama(target))).andExpect(status().isNotFound());
            doPost("/api/ai/model/chat", chat(openAi(target))).andExpect(status().isNotFound());
        }

        // enabled by the operator: still refused by the allowlist
        guardProperties.getAdHocChat().setEnabled(true);
        for (String target : targets) {
            doPost("/api/ai/model/chat", chat(ollama(target)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsStringIgnoringCase("endpoint not allowed")));
            doPost("/api/ai/model/chat", chat(openAi(target)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsStringIgnoringCase("endpoint not allowed")));
        }

        TimeUnit.MILLISECONDS.sleep(200);
        assertThat(listenerConnections.get()).isZero();
        assertThat(mockLlmRequests.get()).isZero();
    }

    // A3-S17-C3-T1
    @Test
    public void a3S17C3T1_savedModelFailsEverywhereAfterItsEndpointIsRemoved() throws Exception {
        loginTenantAdmin();
        AiModel model = saveModel("Local model", ollama(mockLlmUrl));

        guardProperties.setEndpointAllowlist(""); // the system administrator removes the entry

        // check connection
        doPost("/api/ai/model/" + model.getUuidId() + "/check")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsStringIgnoringCase("endpoint not allowed")));

        // the AI gateway path used by the assistant: run the tenant's saved model through AiChatModelService
        AiModel stored = aiModelService.findAiModelByTenantIdAndId(tenantId, model.getId()).orElseThrow();
        ChatRequest chatRequest = ChatRequest.builder().messages(UserMessage.from("hi")).build();
        assertThatThrownBy(() -> aiChatModelService.sendChatRequestAsync((OllamaChatModelConfig) stored.getConfiguration(), chatRequest).get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(EndpointNotAllowedException.class)
                .satisfies(e -> assertThat(e.getCause()).hasMessageContaining("endpoint not allowed"));

        // the rule engine's AI request node
        TbContext ctx = mock(TbContext.class);
        RuleNode self = new RuleNode();
        self.setName("AI request");
        when(ctx.getSelf()).thenReturn(self);
        when(ctx.getTenantId()).thenReturn(tenantId);
        when(ctx.getAiModelService()).thenReturn(aiModelService);
        when(ctx.getAiChatModelService()).thenReturn(aiChatModelService);
        when(ctx.getDbCallbackExecutor()).thenReturn(DirectListeningExecutor.INSTANCE);
        TbAiNodeConfiguration nodeConfig = new TbAiNodeConfiguration().defaultConfiguration();
        nodeConfig.setModelId(model.getId());
        nodeConfig.setUserPrompt("Summarise ${temperature}");
        nodeConfig.setResponseFormat(new TbResponseFormat.TbTextResponseFormat());
        nodeConfig.setForceAck(false);
        TbAiNode node = new TbAiNode();
        node.init(ctx, new TbNodeConfiguration(JacksonUtil.valueToTree(nodeConfig)));
        TbMsg msg = TbMsg.newMsg()
                .originator(new DeviceId(UUID.randomUUID()))
                .data("{\"temperature\":42}")
                .metaData(TbMsgMetaData.EMPTY)
                .build();

        node.onMsg(ctx, msg);

        ArgumentCaptor<Throwable> failure = ArgumentCaptor.forClass(Throwable.class);
        verify(ctx, timeout(10_000)).tellFailure(any(), failure.capture());
        assertThat(failure.getValue()).isInstanceOf(EndpointNotAllowedException.class)
                .hasMessageContaining("endpoint not allowed");

        assertThat(mockLlmRequests.get()).isZero();
    }

    // A3-S17-C8-T1 (platform part; the schema contract is also unit-tested in telemetra/ai-guard)
    @Test
    public void a3S17C8T1_endpointPolicyIsPublishedToAnyAuthenticatedUserWithoutCredentials() throws Exception {
        guardProperties.setLocalEndpoint("http://ollama:11434");
        guardProperties.setEndpointAllowlist("[{\"urlPrefix\":\"https://api.openai.com/v1\",\"kind\":\"cloud\",\"providers\":[\"OPENAI\"]}]");

        JsonSchema schema;
        try (InputStream in = getClass().getResourceAsStream("/schema/endpoint-policy.schema.json")) {
            schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(in);
        }

        for (Runnable login : List.<Runnable>of(this::loginCustomerUserQuietly, this::loginTenantAdminQuietly, this::loginSysAdminQuietly)) {
            login.run();
            JsonNode policy = new ObjectMapper().readTree(doGet("/api/telemetra/ai/endpointPolicy")
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
            assertThat(schema.validate(policy)).isEmpty();
            assertNoCredentialFields(policy);
            assertThat(policy.get("adHocChatEnabled").asBoolean()).isFalse();
            assertThat(policy.get("entries")).hasSize(2);
            assertThat(policy.get("entries").get(0).get("urlPrefix").asText()).isEqualTo("http://ollama:11434");
            assertThat(policy.get("entries").get(1).get("kind").asText()).isEqualTo("cloud");
        }

        resetTokens();
        doGet("/api/telemetra/ai/endpointPolicy").andExpect(status().isUnauthorized());
    }

    // A3-S17-C9-T1
    @Test
    public void a3S17C9T1_adHocChatIsDisabledAndCheckUsesTheSavedModel() throws Exception {
        // default Community settings: the local endpoint is configured, ad-hoc chat is off
        guardProperties.setEndpointAllowlist("");
        guardProperties.setLocalEndpoint(mockLlmUrl);
        loginTenantAdmin();
        AiModel model = saveModel("Local model", ollama(mockLlmUrl));

        doPost("/api/ai/model/chat", chat(ollama(mockLlmUrl)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsStringIgnoringCase("ad-hoc chat is disabled")));
        assertThat(mockLlmRequests.get()).isZero();

        TbChatResponse response = doPostAsync("/api/ai/model/" + model.getUuidId() + "/check", Map.of(),
                TbChatResponse.class, status().isOk());
        assertThat(response).isInstanceOf(TbChatResponse.Success.class);
        assertThat(((TbChatResponse.Success) response).generatedContent()).isEqualTo(MOCK_ANSWER);
        assertThat(mockLlmRequests.get()).isEqualTo(1);
    }

    @Test
    public void checkIsLimitedToTheTenantAdministratorOfTheModel() throws Exception {
        loginTenantAdmin();
        AiModel model = saveModel("Local model", ollama(mockLlmUrl));

        loginCustomerUser();
        doPost("/api/ai/model/" + model.getUuidId() + "/check").andExpect(status().isForbidden());
        loginSysAdmin();
        doPost("/api/ai/model/" + model.getUuidId() + "/check").andExpect(status().isForbidden());
        loginDifferentTenant();
        doPost("/api/ai/model/" + model.getUuidId() + "/check").andExpect(status().isNotFound());
        assertThat(mockLlmRequests.get()).isZero();
    }

    private void loginCustomerUserQuietly() {
        try {
            loginCustomerUser();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void loginTenantAdminQuietly() {
        try {
            loginTenantAdmin();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void loginSysAdminQuietly() {
        try {
            loginSysAdmin();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void assertNoCredentialFields(JsonNode node) {
        if (node.isObject()) {
            Iterator<String> names = node.fieldNames();
            while (names.hasNext()) {
                String name = names.next();
                assertThat(name.toLowerCase(Locale.ROOT)).doesNotContain("key", "secret", "password", "token", "credential", "auth");
                assertNoCredentialFields(node.get(name));
            }
        } else if (node.isArray()) {
            node.forEach(AiEndpointGuardControllerTest::assertNoCredentialFields);
        } else if (node.isTextual()) {
            assertThat(node.asText()).doesNotContain("@");
        }
    }

}

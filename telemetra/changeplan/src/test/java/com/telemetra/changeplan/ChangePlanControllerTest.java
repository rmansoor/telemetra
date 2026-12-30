// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.telemetra.changeplan.api.ChangePlanController;
import com.telemetra.changeplan.api.ChannelProvenance;
import com.telemetra.changeplan.model.PlanOrigin;
import com.telemetra.changeplan.service.ChangePlanService;
import com.telemetra.changeplan.validation.PlanValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.server.common.data.User;
import org.thingsboard.server.common.data.id.CustomerId;
import org.thingsboard.server.common.data.id.TenantId;
import org.thingsboard.server.common.data.id.UserId;
import org.thingsboard.server.common.data.security.Authority;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChangePlanControllerTest {

    private final InMemoryChangePlanStore store = new InMemoryChangePlanStore();
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new ChangePlanController(new ChangePlanService(store, new PlanValidator(200), Clock.systemUTC()))).build();
    private final UUID tenant = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();

    @BeforeEach
    void signIn() {
        User u = new User(new UserId(user));
        u.setTenantId(TenantId.fromUUID(tenant));
        u.setCustomerId(new CustomerId(CustomerId.NULL_UUID));
        u.setAuthority(Authority.TENANT_ADMIN);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u, null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void postCreatesADraftAndIgnoresClaimedServerFields() throws Exception { // A0-S1-C1, C5
        ObjectNode body = (ObjectNode) JacksonUtil.valueToTree(Fixtures.pumpPlan());
        body.put("origin", "ASSISTANT");
        body.put("tenantId", UUID.randomUUID().toString());
        body.put("state", "APPROVED");
        MvcResult result = mvc.perform(post("/api/telemetra/changePlans").contentType(MediaType.APPLICATION_JSON)
                        .content(JacksonUtil.toString(body)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        JsonNode plan = JacksonUtil.toJsonNode(result.getResponse().getContentAsString());
        assertThat(plan.get("state").asText()).isEqualTo("DRAFT");
        assertThat(plan.get("origin").asText()).isEqualTo("REST");
        assertThat(plan.get("tenantId").asText()).isEqualTo(tenant.toString());
        assertThat(plan.get("proposedBy").asText()).isEqualTo(user.toString());
        assertThat(plan.has("customerId")).isFalse();
        assertThat(plan.get("ops").get(0).has("before")).isFalse();

        mvc.perform(get("/api/telemetra/changePlans/" + plan.get("id").asText())).andExpect(status().isOk());
    }

    @Test
    void submitQueryParameterProposesAtOnce() throws Exception {
        MvcResult result = mvc.perform(post("/api/telemetra/changePlans?submit=true").contentType(MediaType.APPLICATION_JSON)
                        .header("User-Agent", "telemetra-cli/0.3.1 (darwin)")
                        .content(JacksonUtil.toString(Fixtures.pumpPlan())))
                .andExpect(status().isCreated()).andReturn();
        JsonNode plan = JacksonUtil.toJsonNode(result.getResponse().getContentAsString());
        assertThat(plan.get("state").asText()).isEqualTo("PROPOSED");
        assertThat(plan.get("planHash").asText()).hasSize(64);
        assertThat(plan.get("origin").asText()).isEqualTo("CLI");
        assertThat(plan.get("clientVersion").asText()).isEqualTo("0.3.1");
    }

    @Test
    void userAgentDecidesOnlyBetweenRestAndCli() {
        assertThat(ChannelProvenance.fromUserAgent(null).origin()).isEqualTo(PlanOrigin.REST);
        assertThat(ChannelProvenance.fromUserAgent("Mozilla/5.0").origin()).isEqualTo(PlanOrigin.REST);
        assertThat(ChannelProvenance.fromUserAgent("telemetra-cli-fake/1").origin()).isEqualTo(PlanOrigin.REST);
        assertThat(ChannelProvenance.fromUserAgent("telemetra-cli/2.0").clientVersion()).isEqualTo("2.0");
    }

}

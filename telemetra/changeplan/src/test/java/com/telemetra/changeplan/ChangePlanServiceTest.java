// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.canonical.PlanHasher;
import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanEventType;
import com.telemetra.changeplan.model.ChangePlanRequest;
import com.telemetra.changeplan.model.ChangePlanState;
import com.telemetra.changeplan.model.PlanOrigin;
import com.telemetra.changeplan.model.PlanProvenance;
import com.telemetra.changeplan.model.ChangePlanOpRequest;
import com.telemetra.changeplan.service.ChangePlanCaller;
import com.telemetra.changeplan.service.ChangePlanService;
import com.telemetra.changeplan.validation.PlanValidator;
import org.junit.jupiter.api.Test;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.server.common.data.exception.ThingsboardErrorCode;
import org.thingsboard.server.common.data.exception.ThingsboardException;
import org.thingsboard.server.common.data.security.Authority;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChangePlanServiceTest {

    private static final UUID T1 = UUID.randomUUID();
    private static final UUID T2 = UUID.randomUUID();
    private final ChangePlanCaller t1a = new ChangePlanCaller(T1, null, UUID.randomUUID(), Authority.TENANT_ADMIN);
    private final ChangePlanCaller t1b = new ChangePlanCaller(T1, null, UUID.randomUUID(), Authority.TENANT_ADMIN);
    private final ChangePlanCaller t1c = new ChangePlanCaller(T1, UUID.randomUUID(), UUID.randomUUID(), Authority.CUSTOMER_USER);
    private final ChangePlanCaller t2a = new ChangePlanCaller(T2, null, UUID.randomUUID(), Authority.TENANT_ADMIN);
    private final ChangePlanCaller sys = new ChangePlanCaller(null, null, UUID.randomUUID(), Authority.SYS_ADMIN);

    private final InMemoryChangePlanStore store = new InMemoryChangePlanStore();
    private final ChangePlanService service = new ChangePlanService(store, new PlanValidator(200),
            Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void createStoresADraftOnly() throws Exception { // A0-S1-C1
        ChangePlan plan = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false);
        assertThat(plan.getState()).isEqualTo(ChangePlanState.DRAFT);
        assertThat(plan.getPlanHash()).isNull();
        assertThat(plan.getTenantId()).isEqualTo(T1);
        assertThat(plan.getProposedBy()).isEqualTo(t1a.userId());
        assertThat(plan.getOps()).extracting(op -> op.getSeq()).containsExactly(0, 1, 2);
        assertThat(store.findEvents(T1, plan.getId())).extracting(e -> e.getType()).containsExactly(ChangePlanEventType.CREATED);
    }

    @Test
    void submitFixesTheHashAndFreezesThePlan() throws Exception { // A0-S1-C2
        ChangePlan draft = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false);
        ChangePlan proposed = service.submit(t1a, draft.getId());
        assertThat(proposed.getState()).isEqualTo(ChangePlanState.PROPOSED);

        ChangePlan stored = service.get(t1a, draft.getId());
        assertThat(stored.getPlanHash()).isEqualTo(PlanHasher.sha256Hex(PlanHasher.canonicalJson(stored))).hasSize(64);

        assertThatThrownBy(() -> service.replace(t1a, draft.getId(), Fixtures.pumpPlan()))
                .isInstanceOf(ThingsboardException.class).hasMessageStartingWith("plan is immutable")
                .extracting(e -> ((ThingsboardException) e).getErrorCode()).isEqualTo(ThingsboardErrorCode.VERSION_CONFLICT);
        assertThatThrownBy(() -> service.submit(t1a, draft.getId())).hasMessageStartingWith("plan is immutable");
        assertThat(store.findEvents(T1, draft.getId())).extracting(e -> e.getType())
                .containsExactly(ChangePlanEventType.CREATED, ChangePlanEventType.SUBMITTED);
    }

    @Test
    void createWithSubmitIsProposedAtOnce() throws Exception {
        ChangePlan plan = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), true);
        assertThat(plan.getState()).isEqualTo(ChangePlanState.PROPOSED);
        assertThat(plan.getPlanHash()).isEqualTo(PlanHasher.hash(service.get(t1a, plan.getId())));
    }

    @Test
    void draftCanBeReplacedByItsProposer() throws Exception {
        ChangePlan draft = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false);
        ChangePlanRequest smaller = Fixtures.pumpPlan();
        smaller.getOps().remove(2);
        smaller.setTitle("Pump monitoring v2");
        ChangePlan updated = service.replace(t1a, draft.getId(), smaller);
        assertThat(updated.getVersion()).isEqualTo(2);
        assertThat(service.get(t1a, draft.getId()).getOps()).hasSize(2);

        assertThatThrownBy(() -> service.replace(t1b, draft.getId(), smaller))
                .extracting(e -> ((ThingsboardException) e).getErrorCode()).isEqualTo(ThingsboardErrorCode.PERMISSION_DENIED);
    }

    @Test
    void invalidPlanIsNotStored() { // A0-S1-C3
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.getOps().add(ChangePlanOpRequest.of("u", "CREATE", "USER", null, JacksonUtil.toJsonNode("{}")));
        assertThatThrownBy(() -> service.create(t1a, PlanProvenance.of(PlanOrigin.REST), r, false))
                .hasMessage("ops[3]: unsupported entity type 'USER'")
                .extracting(e -> ((ThingsboardException) e).getErrorCode()).isEqualTo(ThingsboardErrorCode.BAD_REQUEST_PARAMS);
        assertThat(store.plans).isEmpty();
        assertThat(store.events).isEmpty();
    }

    @Test
    void provenanceComesFromTheChannel() throws Exception { // A0-S1-C5
        UUID agentKey = UUID.randomUUID();
        PlanProvenance mcp = PlanProvenance.of(PlanOrigin.MCP).withClient("codex", "0.164.0").withAgentKeyId(agentKey);
        ChangePlanRequest r = JacksonUtil.fromString(
                JacksonUtil.toString(Fixtures.pumpPlan()).replaceFirst("\\{", "{\"origin\":\"ASSISTANT\",\"agentKeyId\":\""
                        + UUID.randomUUID() + "\",\"tenantId\":\"" + T2 + "\",\"proposedBy\":\"" + UUID.randomUUID() + "\","),
                ChangePlanRequest.class);
        ChangePlan plan = service.create(t1a, mcp, r, false);
        assertThat(plan.getOrigin()).isEqualTo(PlanOrigin.MCP);
        assertThat(plan.getAgentKeyId()).isEqualTo(agentKey);
        assertThat(plan.getTenantId()).isEqualTo(T1);
        assertThat(plan.getProposedBy()).isEqualTo(t1a.userId());
        assertThat(store.findEvents(T1, plan.getId()).get(0).getActorAgentKeyId()).isEqualTo(agentKey);
    }

    @Test
    void visibility() throws Exception {
        ChangePlan byCustomer = service.create(t1c, PlanProvenance.of(PlanOrigin.REST), dashboardOnly(), false);
        ChangePlan byAdmin = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false);

        assertThat(service.get(t1b, byCustomer.getId()).getId()).isEqualTo(byCustomer.getId()); // tenant admin sees all
        assertThat(service.get(t1c, byCustomer.getId()).getCustomerId()).isEqualTo(t1c.customerId());
        assertNotFound(() -> service.get(t1c, byAdmin.getId()));   // customer user: only their own
        assertNotFound(() -> service.get(t2a, byAdmin.getId()));   // never another tenant
    }

    @Test
    void customerUsersCannotChangeRuleChains() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("rc");
        r.getOps().add(ChangePlanOpRequest.of(null, "CREATE", "RULE_CHAIN", null,
                JacksonUtil.toJsonNode("{\"ruleChain\":{\"name\":\"x\"}}")));
        assertThatThrownBy(() -> service.create(t1c, PlanProvenance.of(PlanOrigin.REST), r, false))
                .hasMessage("ops[0]: customer users cannot change rule chains");
    }

    @Test
    void systemAdministratorsHaveNoPlans() {
        assertThatThrownBy(() -> service.create(sys, PlanProvenance.of(PlanOrigin.REST), Fixtures.pumpPlan(), false))
                .extracting(e -> ((ThingsboardException) e).getErrorCode()).isEqualTo(ThingsboardErrorCode.PERMISSION_DENIED);
    }

    @Test
    void emptyPlanCannotBeSubmitted() throws Exception {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("empty for now");
        ChangePlan draft = service.create(t1a, PlanProvenance.of(PlanOrigin.REST), r, false);
        assertThatThrownBy(() -> service.submit(t1a, draft.getId())).hasMessageContaining("at least one operation");
    }

    private static ChangePlanRequest dashboardOnly() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("my dashboard");
        r.getOps().add(ChangePlanOpRequest.of(null, "CREATE", "DASHBOARD", null, JacksonUtil.toJsonNode("{\"title\":\"Mine\"}")));
        return r;
    }

    private static void assertNotFound(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).extracting(e -> ((ThingsboardException) e).getErrorCode()).isEqualTo(ThingsboardErrorCode.ITEM_NOT_FOUND);
    }

}

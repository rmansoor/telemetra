// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.service;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.telemetra.changeplan.canonical.PlanHasher;
import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanEvent;
import com.telemetra.changeplan.model.ChangePlanEventType;
import com.telemetra.changeplan.model.ChangePlanOp;
import com.telemetra.changeplan.model.ChangePlanRequest;
import com.telemetra.changeplan.model.ChangePlanState;
import com.telemetra.changeplan.model.PlanEntityType;
import com.telemetra.changeplan.model.PlanProvenance;
import com.telemetra.changeplan.store.ChangePlanStore;
import com.telemetra.changeplan.validation.PlanValidator;
import org.thingsboard.server.common.data.exception.ThingsboardErrorCode;
import org.thingsboard.server.common.data.exception.ThingsboardException;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Creates, edits and submits change plans (A0-S1). Nothing here writes a platform entity: a plan only records what
 * should change, and applying it is a later, separately approved step (A0-S3/S4).
 * <p>
 * Tenant, proposer and provenance always come from the authenticated caller and the calling channel, never from
 * the request body (A0-S1-C5).
 */
public class ChangePlanService {

    private static final JsonNodeFactory F = JsonNodeFactory.instance;

    private final ChangePlanStore store;
    private final PlanValidator validator;
    private final Clock clock;

    public ChangePlanService(ChangePlanStore store, PlanValidator validator, Clock clock) {
        this.store = store;
        this.validator = validator;
        this.clock = clock;
    }

    public ChangePlan create(ChangePlanCaller caller, PlanProvenance provenance, ChangePlanRequest request, boolean submit)
            throws ThingsboardException {
        requireTenantUser(caller);
        if (provenance == null) {
            throw new IllegalArgumentException("provenance is required");
        }
        List<ChangePlanOp> ops = validate(request);
        requireAllowedTypes(caller, ops);
        if (submit) {
            requireOps(ops);
        }

        long now = clock.millis();
        ChangePlan plan = new ChangePlan();
        plan.setId(UUID.randomUUID());
        plan.setTenantId(caller.tenantId());
        plan.setCustomerId(caller.customerId());
        plan.setProposedBy(caller.userId());
        plan.setTitle(request.getTitle());
        plan.setSummary(request.getSummary());
        plan.setSourceRef(request.getSourceRef() == null || request.getSourceRef().isNull() ? null : request.getSourceRef());
        plan.setOrigin(provenance.origin());
        plan.setClientName(provenance.clientName());
        plan.setClientVersion(provenance.clientVersion());
        plan.setAgentKeyId(provenance.agentKeyId());
        plan.setAiModelId(provenance.aiModelId());
        plan.setConversationId(provenance.conversationId());
        plan.setApprovalRequired(provenance.approvalRequired());
        plan.setOps(ops);
        plan.setCreatedTime(now);
        plan.setUpdatedTime(now);
        plan.setVersion(1);

        ChangePlanEvent created = event(plan, ChangePlanEventType.CREATED, caller, provenance, now, details(plan));
        if (submit) {
            plan.setState(ChangePlanState.PROPOSED);
            plan.setPlanHash(PlanHasher.hash(plan));
            plan.setSubmittedTime(now);
            store.insert(plan, created, event(plan, ChangePlanEventType.SUBMITTED, caller, provenance, now, submitDetails(plan)));
        } else {
            plan.setState(ChangePlanState.DRAFT);
            store.insert(plan, created);
        }
        return plan;
    }

    public ChangePlan replace(ChangePlanCaller caller, UUID planId, ChangePlanRequest request) throws ThingsboardException {
        ChangePlan current = getForProposer(caller, planId);
        requireDraft(current);
        List<ChangePlanOp> ops = validate(request);
        requireAllowedTypes(caller, ops);

        long now = clock.millis();
        current.setTitle(request.getTitle());
        current.setSummary(request.getSummary());
        current.setSourceRef(request.getSourceRef() == null || request.getSourceRef().isNull() ? null : request.getSourceRef());
        current.setOps(ops);
        current.setUpdatedTime(now);
        long expectedVersion = current.getVersion();
        ChangePlanEvent updated = event(current, ChangePlanEventType.UPDATED, caller, null, now, details(current));
        if (!store.replaceDraft(current, expectedVersion, updated)) {
            throw changedMeanwhile(caller, planId);
        }
        current.setVersion(expectedVersion + 1);
        return current;
    }

    public ChangePlan submit(ChangePlanCaller caller, UUID planId) throws ThingsboardException {
        ChangePlan plan = getForProposer(caller, planId);
        requireDraft(plan);
        requireOps(plan.getOps());
        long now = clock.millis();
        String hash = PlanHasher.hash(plan);
        long expectedVersion = plan.getVersion();
        plan.setPlanHash(hash);
        if (!store.submitDraft(caller.tenantId(), planId, expectedVersion, hash, now,
                event(plan, ChangePlanEventType.SUBMITTED, caller, null, now, submitDetails(plan)))) {
            throw changedMeanwhile(caller, planId);
        }
        plan.setState(ChangePlanState.PROPOSED);
        plan.setSubmittedTime(now);
        plan.setUpdatedTime(now);
        plan.setVersion(expectedVersion + 1);
        return plan;
    }

    /**
     * A plan is visible to its proposer and to tenant administrators of its tenant; to anyone else it does not
     * exist (404), including every other tenant.
     */
    public ChangePlan get(ChangePlanCaller caller, UUID planId) throws ThingsboardException {
        requireTenantUser(caller);
        ChangePlan plan = store.find(caller.tenantId(), planId).orElseThrow(ChangePlanService::notFound);
        if (!caller.isTenantAdmin() && !caller.userId().equals(plan.getProposedBy())) {
            throw notFound();
        }
        return plan;
    }

    public int getMaxOpsPerPlan() {
        return validator.getMaxOpsPerPlan();
    }

    private ChangePlan getForProposer(ChangePlanCaller caller, UUID planId) throws ThingsboardException {
        ChangePlan plan = get(caller, planId);
        if (!caller.userId().equals(plan.getProposedBy())) {
            throw new ThingsboardException("Only the proposer can change or submit a draft plan", ThingsboardErrorCode.PERMISSION_DENIED);
        }
        return plan;
    }

    private List<ChangePlanOp> validate(ChangePlanRequest request) throws ThingsboardException {
        try {
            return validator.validate(request);
        } catch (PlanValidator.InvalidPlanException e) {
            throw new ThingsboardException(e.getMessage(), ThingsboardErrorCode.BAD_REQUEST_PARAMS);
        }
    }

    private static void requireTenantUser(ChangePlanCaller caller) throws ThingsboardException {
        if (caller == null || caller.tenantId() == null || !(caller.isTenantAdmin() || caller.isCustomerUser())) {
            throw new ThingsboardException("Change plans belong to a tenant; only tenant administrators and customer users can use them",
                    ThingsboardErrorCode.PERMISSION_DENIED);
        }
    }

    /** Customer users have no rule-chain permission in the platform (spec "Permissions"). */
    private static void requireAllowedTypes(ChangePlanCaller caller, List<ChangePlanOp> ops) throws ThingsboardException {
        if (!caller.isCustomerUser()) {
            return;
        }
        for (ChangePlanOp op : ops) {
            if (op.getEntityType() == PlanEntityType.RULE_CHAIN) {
                throw new ThingsboardException("ops[" + op.getSeq() + "]: customer users cannot change rule chains",
                        ThingsboardErrorCode.PERMISSION_DENIED);
            }
        }
    }

    private static void requireDraft(ChangePlan plan) throws ThingsboardException {
        if (!plan.getState().isEditable()) {
            throw new ThingsboardException("plan is immutable: it is " + plan.getState() + "; a change needs a new plan",
                    ThingsboardErrorCode.VERSION_CONFLICT);
        }
    }

    private static void requireOps(List<ChangePlanOp> ops) throws ThingsboardException {
        if (ops == null || ops.isEmpty()) {
            throw new ThingsboardException("A plan needs at least one operation before it is submitted", ThingsboardErrorCode.BAD_REQUEST_PARAMS);
        }
    }

    private ThingsboardException changedMeanwhile(ChangePlanCaller caller, UUID planId) {
        ChangePlanState state = store.find(caller.tenantId(), planId).map(ChangePlan::getState).orElse(null);
        if (state != null && !state.isEditable()) {
            return new ThingsboardException("plan is immutable: it is " + state + "; a change needs a new plan",
                    ThingsboardErrorCode.VERSION_CONFLICT);
        }
        return new ThingsboardException("The plan was changed by another request; reload it and try again",
                ThingsboardErrorCode.VERSION_CONFLICT);
    }

    private static ThingsboardException notFound() {
        return new ThingsboardException("Change plan not found", ThingsboardErrorCode.ITEM_NOT_FOUND);
    }

    private static ChangePlanEvent event(ChangePlan plan, ChangePlanEventType type, ChangePlanCaller caller, PlanProvenance provenance,
                                         long time, ObjectNode details) {
        return new ChangePlanEvent(0, plan.getId(), plan.getTenantId(), type, time, caller.userId(),
                provenance == null ? null : provenance.agentKeyId(), details);
    }

    private static ObjectNode details(ChangePlan plan) {
        ObjectNode d = F.objectNode();
        d.put("opCount", plan.getOps().size());
        if (plan.getOrigin() != null) {
            d.put("origin", plan.getOrigin().name());
        }
        return d;
    }

    private static ObjectNode submitDetails(ChangePlan plan) {
        ObjectNode d = details(plan);
        d.put("planHash", plan.getPlanHash());
        return d;
    }

}

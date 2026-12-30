// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanEvent;
import com.telemetra.changeplan.model.ChangePlanState;
import com.telemetra.changeplan.store.ChangePlanStore;
import org.thingsboard.common.util.JacksonUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Same contract as the JDBC store, kept in memory; copies on the way in and out like a database would. */
class InMemoryChangePlanStore implements ChangePlanStore {

    final Map<UUID, ChangePlan> plans = new HashMap<>();
    final List<ChangePlanEvent> events = new ArrayList<>();

    @Override
    public synchronized void insert(ChangePlan plan, ChangePlanEvent... newEvents) {
        plans.put(plan.getId(), copy(plan));
        events.addAll(List.of(newEvents));
    }

    @Override
    public synchronized Optional<ChangePlan> find(UUID tenantId, UUID planId) {
        ChangePlan p = plans.get(planId);
        return p == null || !p.getTenantId().equals(tenantId) ? Optional.empty() : Optional.of(copy(p));
    }

    @Override
    public synchronized boolean replaceDraft(ChangePlan plan, long expectedVersion, ChangePlanEvent event) {
        ChangePlan p = plans.get(plan.getId());
        if (p == null || !p.getTenantId().equals(plan.getTenantId()) || p.getState() != ChangePlanState.DRAFT
                || p.getVersion() != expectedVersion) {
            return false;
        }
        ChangePlan stored = copy(plan);
        stored.setVersion(expectedVersion + 1);
        plans.put(plan.getId(), stored);
        events.add(event);
        return true;
    }

    @Override
    public synchronized boolean submitDraft(UUID tenantId, UUID planId, long expectedVersion, String planHash, long submittedTime,
                                            ChangePlanEvent event) {
        ChangePlan p = plans.get(planId);
        if (p == null || !p.getTenantId().equals(tenantId) || p.getState() != ChangePlanState.DRAFT || p.getVersion() != expectedVersion) {
            return false;
        }
        p.setState(ChangePlanState.PROPOSED);
        p.setPlanHash(planHash);
        p.setSubmittedTime(submittedTime);
        p.setUpdatedTime(submittedTime);
        p.setVersion(expectedVersion + 1);
        events.add(event);
        return true;
    }

    @Override
    public synchronized List<ChangePlanEvent> findEvents(UUID tenantId, UUID planId) {
        return events.stream().filter(e -> e.getPlanId().equals(planId) && e.getTenantId().equals(tenantId)).toList();
    }

    private static ChangePlan copy(ChangePlan p) {
        return JacksonUtil.fromString(JacksonUtil.toString(p), ChangePlan.class);
    }

}

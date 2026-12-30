// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.store;

import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage of change plans, their operations and their append-only history. Every read and write is scoped by
 * tenant. State changes are compare-and-set on {@code (id, state, version)}, so two nodes or two requests cannot both
 * win (spec "Cluster").
 */
public interface ChangePlanStore {

    /** Inserts a new plan with its operations and first events, atomically. */
    void insert(ChangePlan plan, ChangePlanEvent... events);

    /** The plan with its operations, or empty when it does not exist in this tenant. */
    Optional<ChangePlan> find(UUID tenantId, UUID planId);

    /**
     * Replaces title, summary, source reference and operations of a {@code DRAFT} whose stored version is
     * {@code expectedVersion}, then bumps the version and appends the event.
     *
     * @return false when the plan is no longer that draft version; nothing changed
     */
    boolean replaceDraft(ChangePlan plan, long expectedVersion, ChangePlanEvent event);

    /**
     * {@code DRAFT} → {@code PROPOSED}: fixes {@code planHash} and the submit time, bumps the version and appends
     * the event.
     *
     * @return false when the plan is no longer that draft version; nothing changed
     */
    boolean submitDraft(UUID tenantId, UUID planId, long expectedVersion, String planHash, long submittedTime, ChangePlanEvent event);

    /** The plan's history in order. */
    List<ChangePlanEvent> findEvents(UUID tenantId, UUID planId);

}

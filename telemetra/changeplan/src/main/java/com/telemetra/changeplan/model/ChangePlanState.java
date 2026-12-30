// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

/**
 * Lifecycle of a change plan (spec "Lifecycle"). A0-S1 implements {@link #DRAFT} and {@link #PROPOSED}; the other
 * states are defined now so that stored plans and API clients use one vocabulary from the start.
 */
public enum ChangePlanState {

    /** Editable; the channel may still be building it. */
    DRAFT,
    /** Submitted and immutable; waits for approval. {@code planHash} is fixed. */
    PROPOSED,
    APPROVED,
    APPLYING,
    APPLIED,
    FAILED,
    REJECTED,
    WITHDRAWN,
    EXPIRED,
    CONFLICTED,
    SUPERSEDED,
    ROLLED_BACK;

    public boolean isEditable() {
        return this == DRAFT;
    }

}

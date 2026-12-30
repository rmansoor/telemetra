// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

/**
 * Types of the append-only plan events. A0-S1 records {@link #CREATED}, {@link #UPDATED} and {@link #SUBMITTED}.
 */
public enum ChangePlanEventType {
    CREATED,
    UPDATED,
    SUBMITTED,
    DENIED,
    APPROVED,
    REJECTED,
    WITHDRAWN,
    EXPIRED,
    APPLY_STARTED,
    APPLIED,
    FAILED,
    CONFLICTED,
    REBASED,
    ROLLBACK_REQUESTED,
    RECOVERY,
    NOTIFY_FAILED
}

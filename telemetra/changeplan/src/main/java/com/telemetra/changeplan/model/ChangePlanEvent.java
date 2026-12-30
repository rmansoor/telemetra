// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * One entry of a plan's append-only history.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChangePlanEvent {

    /** Database sequence; orders events of a plan. */
    private long seq;
    private UUID planId;
    private UUID tenantId;
    private ChangePlanEventType type;
    private long createdTime;
    /** User who caused the event; null for system events such as expiry. */
    private UUID actorUserId;
    private UUID actorAgentKeyId;
    /** Event details; never contains desired JSON or secrets. */
    private JsonNode details;

}

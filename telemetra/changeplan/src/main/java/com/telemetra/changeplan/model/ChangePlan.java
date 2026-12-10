// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A change plan: an ordered list of operations on one tenant's configuration that a person (or a tenant policy)
 * approves before it is applied (spec "What a change plan is").
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "A change plan (apiVersion telemetra/changeplan/v1)")
public class ChangePlan {

    public static final String API_VERSION = "telemetra/changeplan/v1";

    private String apiVersion = API_VERSION;
    private UUID id;
    @Schema(description = "Owning tenant, taken from the proposer", accessMode = Schema.AccessMode.READ_ONLY)
    private UUID tenantId;
    @Schema(description = "Customer of the proposer when a customer user proposed the plan", accessMode = Schema.AccessMode.READ_ONLY)
    private UUID customerId;
    private String title;
    private String summary;
    @Schema(description = "Calling channel, set by the server", accessMode = Schema.AccessMode.READ_ONLY)
    private PlanOrigin origin;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private String clientName;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private String clientVersion;
    @Schema(description = "API key the plan was proposed with, if any", accessMode = Schema.AccessMode.READ_ONLY)
    private UUID agentKeyId;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private String aiModelId;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private String conversationId;
    @Schema(description = "CLI plan name, plan-file hash and git commit when supplied")
    private JsonNode sourceRef;
    @Schema(description = "User whose credential created the plan", accessMode = Schema.AccessMode.READ_ONLY)
    private UUID proposedBy;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private ChangePlanState state;
    @Schema(description = "SHA-256 (hex) of the RFC 8785 canonical JSON of title and operations, fixed at submit",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String planHash;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private RiskClass risk;
    @Schema(description = "Set by the server for proposal kinds that a person must always approve", accessMode = Schema.AccessMode.READ_ONLY)
    private boolean approvalRequired;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private ChangesMade changesMade;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private UUID appliedBy;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private Long appliedAt;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private UUID rollbackOf;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private UUID rolledBackBy;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private long createdTime;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private long updatedTime;
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private Long submittedTime;
    @Schema(description = "Optimistic-lock version of the plan row", accessMode = Schema.AccessMode.READ_ONLY)
    private long version;
    private List<ChangePlanOp> ops = new ArrayList<>();

}

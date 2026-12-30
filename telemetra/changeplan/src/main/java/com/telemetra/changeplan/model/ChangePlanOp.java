// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One operation of a change plan (spec "Operation fields").
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "One operation of a change plan: create, update or delete one configuration entity")
public class ChangePlanOp {

    @Schema(description = "Position in the plan, starting at 0", accessMode = Schema.AccessMode.READ_ONLY)
    private int seq;
    @Schema(description = "Local name, unique in the plan; other operations bind to it before it has an ID", example = "pump-profile")
    private String ref;
    private OpAction action;
    private PlanEntityType entityType;
    @Schema(description = "Target of UPDATE/DELETE for types addressed by ID; empty for CREATE")
    private UUID entityId;
    @Schema(description = "For UPDATE/DELETE: the version (and later the fingerprint) read when the plan was made")
    private JsonNode expected;
    @Schema(description = "Full desired entity JSON for CREATE/UPDATE, validated strictly against the platform classes")
    private JsonNode desired;
    @Schema(description = "JSON Pointer in desired -> ref of another operation, filled with that operation's ID at apply time",
            example = "{\"/entityId/id\": \"pump-profile\"}")
    private Map<String, String> refBindings = new LinkedHashMap<>();
    @Schema(description = "RFC 6902 patch from live to desired (computed by the server, A0-S2)", accessMode = Schema.AccessMode.READ_ONLY)
    private JsonNode patch;
    @Schema(description = "Live JSON captured at apply time, used for rollback. Never returned by the API", hidden = true)
    @JsonIgnore
    private JsonNode before;
    @Schema(description = "Entity ID and version after apply, or the error (A0-S4)", accessMode = Schema.AccessMode.READ_ONLY)
    private JsonNode result;

}

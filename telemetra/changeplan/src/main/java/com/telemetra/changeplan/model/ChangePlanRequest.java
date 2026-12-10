// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Body of {@code POST /api/telemetra/changePlans} and {@code PUT /api/telemetra/changePlans/{id}}.
 * <p>
 * Server-set fields that a client may echo back or try to claim ({@code origin}, {@code agentKeyId},
 * {@code proposedBy}, {@code tenantId}, {@code state}, {@code planHash}, ...) are ignored.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "A change plan to create, or the new content of a DRAFT")
public class ChangePlanRequest {

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Pump monitoring")
    private String title;
    private String summary;
    @Schema(description = "CLI plan name, plan-file hash and git commit")
    private JsonNode sourceRef;
    private List<ChangePlanOpRequest> ops = new ArrayList<>();

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One operation as sent by a client. {@code action} and {@code entityType} are plain strings so that an unsupported
 * value is reported with the operation index instead of a generic parse error.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChangePlanOpRequest {

    private String ref;
    @Schema(allowableValues = {"CREATE", "UPDATE", "DELETE"})
    private String action;
    @Schema(allowableValues = {"DEVICE_PROFILE", "ASSET_PROFILE", "RULE_CHAIN", "CALCULATED_FIELD", "ALARM_RULE", "DASHBOARD",
            "DEVICE", "ASSET", "CUSTOMER", "RELATION", "ATTRIBUTES", "DASHBOARD_ASSIGNMENT"})
    private String entityType;
    private String entityId;
    private JsonNode expected;
    private JsonNode desired;
    private Map<String, String> refBindings = new LinkedHashMap<>();

    public static ChangePlanOpRequest of(String ref, String action, String entityType, String entityId, JsonNode desired) {
        ChangePlanOpRequest r = new ChangePlanOpRequest();
        r.setRef(ref);
        r.setAction(action);
        r.setEntityType(entityType);
        r.setEntityId(entityId);
        r.setDesired(desired);
        return r;
    }

}

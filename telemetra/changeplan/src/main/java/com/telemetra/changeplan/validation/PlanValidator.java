// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.telemetra.changeplan.model.ChangePlanOp;
import com.telemetra.changeplan.model.ChangePlanOpRequest;
import com.telemetra.changeplan.model.ChangePlanRequest;
import com.telemetra.changeplan.model.OpAction;
import com.telemetra.changeplan.model.PlanEntityType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Turns a client's {@link ChangePlanRequest} into validated operations (A0-S1-C3, C4 and "Limits and errors").
 * Every error names the operation index; nothing is stored when validation fails.
 */
public final class PlanValidator {

    public static final int MAX_TITLE_LENGTH = 255;
    public static final int MAX_SUMMARY_LENGTH = 4096;
    private static final Set<String> ATTRIBUTE_SCOPES = Set.of("SERVER_SCOPE", "SHARED_SCOPE");

    private final int maxOpsPerPlan;

    public PlanValidator(int maxOpsPerPlan) {
        this.maxOpsPerPlan = maxOpsPerPlan;
    }

    public int getMaxOpsPerPlan() {
        return maxOpsPerPlan;
    }

    /**
     * @return the operations numbered from 0 in request order
     * @throws InvalidPlanException with a reason naming the operation
     */
    public List<ChangePlanOp> validate(ChangePlanRequest request) {
        if (request == null) {
            throw new InvalidPlanException("Request body is required");
        }
        String title = request.getTitle();
        if (title == null || title.isBlank()) {
            throw new InvalidPlanException("title is required");
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new InvalidPlanException("title is longer than " + MAX_TITLE_LENGTH + " characters");
        }
        if (request.getSummary() != null && request.getSummary().length() > MAX_SUMMARY_LENGTH) {
            throw new InvalidPlanException("summary is longer than " + MAX_SUMMARY_LENGTH + " characters");
        }
        if (request.getSourceRef() != null && !request.getSourceRef().isNull() && !request.getSourceRef().isObject()) {
            throw new InvalidPlanException("sourceRef must be a JSON object");
        }
        List<ChangePlanOpRequest> in = request.getOps() == null ? List.of() : request.getOps();
        if (in.size() > maxOpsPerPlan) {
            throw new InvalidPlanException("A plan may have at most " + maxOpsPerPlan + " operations; this one has " + in.size());
        }
        List<ChangePlanOp> ops = new ArrayList<>(in.size());
        for (int i = 0; i < in.size(); i++) {
            ops.add(validateOp(i, in.get(i)));
        }
        try {
            RefGraph.validate(ops);
        } catch (RefGraph.InvalidRefException e) {
            throw new InvalidPlanException(e.getMessage());
        }
        return ops;
    }

    private static ChangePlanOp validateOp(int i, ChangePlanOpRequest r) {
        String at = "ops[" + i + "]";
        if (r == null) {
            throw new InvalidPlanException(at + ": operation is null");
        }
        OpAction action = parseAction(r.getAction());
        if (action == null) {
            throw new InvalidPlanException(at + ": unsupported action '" + r.getAction() + "' (CREATE, UPDATE or DELETE)");
        }
        PlanEntityType type = PlanEntityType.parse(r.getEntityType());
        if (type == null) {
            throw new InvalidPlanException(at + ": unsupported entity type '" + r.getEntityType() + "'");
        }
        if (!type.supports(action)) {
            throw new InvalidPlanException(at + ": " + type + " does not support " + action + " (allowed: " + type.getActions() + ")");
        }

        UUID entityId = null;
        boolean hasEntityId = r.getEntityId() != null && !r.getEntityId().isBlank();
        if (type.isAddressedById() && action != OpAction.CREATE) {
            if (!hasEntityId) {
                throw new InvalidPlanException(at + ": entityId is required for " + action + " of " + type);
            }
            try {
                entityId = UUID.fromString(r.getEntityId());
            } catch (IllegalArgumentException e) {
                throw new InvalidPlanException(at + ": entityId '" + r.getEntityId() + "' is not a UUID");
            }
        } else if (hasEntityId) {
            throw new InvalidPlanException(at + ": entityId must be empty for " + action + " of " + type
                    + (type.isAddressedById() ? "" : "; describe the target in desired"));
        }

        JsonNode expected = present(r.getExpected());
        if (expected != null) {
            if (action == OpAction.CREATE) {
                throw new InvalidPlanException(at + ": expected must be empty for CREATE");
            }
            if (!expected.isObject()) {
                throw new InvalidPlanException(at + ": expected must be a JSON object");
            }
        }
        if (type.isAddressedById() && action != OpAction.CREATE) {
            JsonNode version = expected == null ? null : expected.get("version");
            if (version == null || !version.canConvertToLong() || !version.isIntegralNumber()) {
                throw new InvalidPlanException(at + ": expected.version (the version read when the plan was made) is required for "
                        + action + " of " + type);
            }
        }

        JsonNode desired = present(r.getDesired());
        boolean desiredNeeded = action != OpAction.DELETE || !type.isAddressedById();
        if (desiredNeeded) {
            if (desired == null) {
                throw new InvalidPlanException(at + ": desired is required for " + action + " of " + type);
            }
            if (!desired.isObject()) {
                throw new InvalidPlanException(at + ": desired must be a JSON object");
            }
            try {
                StrictDesiredReader.read(type, desired);
            } catch (StrictDesiredReader.InvalidDesiredException e) {
                throw new InvalidPlanException(at + ": desired " + type + ": " + e.getMessage());
            }
            if (type == PlanEntityType.ATTRIBUTES) {
                validateAttributes(at, action, desired);
            }
        } else if (desired != null) {
            throw new InvalidPlanException(at + ": desired must be empty for DELETE of " + type);
        }
        if (r.getRefBindings() != null && !r.getRefBindings().isEmpty() && desired == null) {
            throw new InvalidPlanException(at + ": refBindings need a desired document to fill");
        }

        ChangePlanOp op = new ChangePlanOp();
        op.setSeq(i);
        op.setRef(r.getRef() == null || r.getRef().isEmpty() ? null : r.getRef());
        op.setAction(action);
        op.setEntityType(type);
        op.setEntityId(entityId);
        op.setExpected(expected);
        op.setDesired(desired);
        op.setRefBindings(r.getRefBindings() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(r.getRefBindings()));
        return op;
    }

    private static void validateAttributes(String at, OpAction action, JsonNode desired) {
        String scope = desired.path("scope").asText(null);
        if (scope == null || !ATTRIBUTE_SCOPES.contains(scope)) {
            throw new InvalidPlanException(at + ": desired.scope must be SERVER_SCOPE or SHARED_SCOPE");
        }
        if (desired.path("entityId").isMissingNode() || desired.path("entityId").isNull()) {
            throw new InvalidPlanException(at + ": desired.entityId is required for ATTRIBUTES");
        }
        if (action == OpAction.UPDATE && (!desired.path("values").isObject() || desired.path("values").isEmpty())) {
            throw new InvalidPlanException(at + ": desired.values must name at least one attribute");
        }
        if (action == OpAction.DELETE && (!desired.path("keys").isArray() || desired.path("keys").isEmpty())) {
            throw new InvalidPlanException(at + ": desired.keys must name at least one attribute");
        }
    }

    private static OpAction parseAction(String name) {
        if (name == null) {
            return null;
        }
        for (OpAction a : OpAction.values()) {
            if (a.name().equals(name)) {
                return a;
            }
        }
        return null;
    }

    private static JsonNode present(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? null : node;
    }

    public static class InvalidPlanException extends RuntimeException {
        public InvalidPlanException(String message) {
            super(message);
        }
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.model.ChangePlanOp;
import com.telemetra.changeplan.model.ChangePlanOpRequest;
import com.telemetra.changeplan.model.ChangePlanRequest;
import com.telemetra.changeplan.model.OpAction;
import com.telemetra.changeplan.model.PlanEntityType;
import com.telemetra.changeplan.validation.PlanValidator;
import com.telemetra.changeplan.validation.PlanValidator.InvalidPlanException;
import org.junit.jupiter.api.Test;
import org.thingsboard.common.util.JacksonUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlanValidatorTest {

    private final PlanValidator validator = new PlanValidator(200);

    @Test
    void numbersOperationsInOrder() {
        List<ChangePlanOp> ops = validator.validate(Fixtures.pumpPlan());
        assertThat(ops).extracting(ChangePlanOp::getSeq).containsExactly(0, 1, 2);
        assertThat(ops).extracting(ChangePlanOp::getEntityType)
                .containsExactly(PlanEntityType.DEVICE_PROFILE, PlanEntityType.ALARM_RULE, PlanEntityType.DASHBOARD);
        assertThat(ops.get(1).getRefBindings()).containsEntry("/entityId/id", "pump-profile");
    }

    @Test
    void unsupportedTypeNamesTheOperation() { // A0-S1-C3
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.getOps().add(ChangePlanOpRequest.of("u", "CREATE", "USER", null, JacksonUtil.toJsonNode("{\"email\":\"a@b.c\"}")));
        assertThatThrownBy(() -> validator.validate(r)).isInstanceOf(InvalidPlanException.class)
                .hasMessage("ops[3]: unsupported entity type 'USER'");
    }

    @Test
    void unknownDesiredFieldNamesTheOperationAndPath() { // A0-S1-C3
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.getOps().get(2).setDesired(JacksonUtil.toJsonNode("{\"title\":\"Pump overview\",\"colour\":\"red\"}"));
        assertThatThrownBy(() -> validator.validate(r)).isInstanceOf(InvalidPlanException.class)
                .hasMessageStartingWith("ops[2]: desired DASHBOARD: unknown field 'colour'");
    }

    @Test
    void unknownRefIsRejected() { // A0-S1-C4
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.getOps().get(1).setRefBindings(new LinkedHashMap<>(Map.of("/entityId/id", "no-such-op")));
        assertThatThrownBy(() -> validator.validate(r)).hasMessageContaining("unknown ref 'no-such-op'");
    }

    @Test
    void duplicateRefIsRejected() { // A0-S1-C4
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.getOps().get(2).setRef("pump-profile");
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("Duplicate ref 'pump-profile' in ops[0] and ops[2]");
    }

    @Test
    void referenceCycleIsRejected() { // A0-S1-C4
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.getOps().get(0).setDesired(JacksonUtil.toJsonNode("{\"name\":\"pump\",\"type\":\"DEFAULT\",\"transportType\":\"DEFAULT\","
                + "\"defaultDashboardId\":{\"entityType\":\"DASHBOARD\",\"id\":\"" + Fixtures.NULL_UUID + "\"}}"));
        r.getOps().get(0).setRefBindings(new LinkedHashMap<>(Map.of("/defaultDashboardId/id", "pump-dashboard")));
        r.getOps().get(2).setDesired(JacksonUtil.toJsonNode("{\"title\":\"Pump overview\",\"configuration\":{\"profile\":\"\"}}"));
        r.getOps().get(2).setRefBindings(new LinkedHashMap<>(Map.of("/configuration/profile", "pump-profile")));
        assertThatThrownBy(() -> validator.validate(r)).hasMessageStartingWith("Reference cycle: ");
    }

    @Test
    void tooManyOperations() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("big");
        List<ChangePlanOpRequest> ops = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ops.add(ChangePlanOpRequest.of("d" + i, "CREATE", "DASHBOARD", null, JacksonUtil.toJsonNode("{\"title\":\"d\"}")));
        }
        r.setOps(ops);
        assertThatThrownBy(() -> new PlanValidator(2).validate(r)).hasMessage("A plan may have at most 2 operations; this one has 3");
    }

    @Test
    void titleIsRequired() {
        ChangePlanRequest r = Fixtures.pumpPlan();
        r.setTitle(" ");
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("title is required");
    }

    @Test
    void updateNeedsTargetAndExpectedVersion() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("rename");
        ChangePlanOpRequest op = ChangePlanOpRequest.of(null, "UPDATE", "DASHBOARD", null, JacksonUtil.toJsonNode("{\"title\":\"x\"}"));
        r.setOps(new ArrayList<>(List.of(op)));
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("ops[0]: entityId is required for UPDATE of DASHBOARD");

        op.setEntityId("not-a-uuid");
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("ops[0]: entityId 'not-a-uuid' is not a UUID");

        op.setEntityId("5f0f6ae0-8a2a-11ef-9b0d-0d1f2a3b4c5d");
        assertThatThrownBy(() -> validator.validate(r)).hasMessageStartingWith("ops[0]: expected.version");

        op.setExpected(JacksonUtil.toJsonNode("{\"version\":3}"));
        assertThat(validator.validate(r).get(0).getAction()).isEqualTo(OpAction.UPDATE);
    }

    @Test
    void createMustNotNameATarget() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("t");
        r.setOps(new ArrayList<>(List.of(ChangePlanOpRequest.of(null, "CREATE", "DASHBOARD", "5f0f6ae0-8a2a-11ef-9b0d-0d1f2a3b4c5d",
                JacksonUtil.toJsonNode("{\"title\":\"x\"}")))));
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("ops[0]: entityId must be empty for CREATE of DASHBOARD");
    }

    @Test
    void deleteByIdHasNoDesired() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("t");
        ChangePlanOpRequest op = ChangePlanOpRequest.of(null, "DELETE", "DASHBOARD", "5f0f6ae0-8a2a-11ef-9b0d-0d1f2a3b4c5d",
                JacksonUtil.toJsonNode("{\"title\":\"x\"}"));
        op.setExpected(JacksonUtil.toJsonNode("{\"version\":1}"));
        r.setOps(new ArrayList<>(List.of(op)));
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("ops[0]: desired must be empty for DELETE of DASHBOARD");
        op.setDesired(null);
        assertThat(validator.validate(r)).hasSize(1);
    }

    @Test
    void actionMustSuitTheType() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("t");
        r.setOps(new ArrayList<>(List.of(ChangePlanOpRequest.of(null, "UPDATE", "RELATION", null, JacksonUtil.toJsonNode("{}")))));
        assertThatThrownBy(() -> validator.validate(r)).hasMessageStartingWith("ops[0]: RELATION does not support UPDATE");
        r.getOps().get(0).setAction("PATCH");
        assertThatThrownBy(() -> validator.validate(r)).hasMessageStartingWith("ops[0]: unsupported action 'PATCH'");
    }

    @Test
    void attributesOnlyInServerAndSharedScope() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("t");
        String target = "{\"entityType\":\"DEVICE\",\"id\":\"5f0f6ae0-8a2a-11ef-9b0d-0d1f2a3b4c5d\"}";
        r.setOps(new ArrayList<>(List.of(ChangePlanOpRequest.of(null, "UPDATE", "ATTRIBUTES", null,
                JacksonUtil.toJsonNode("{\"entityId\":" + target + ",\"scope\":\"CLIENT_SCOPE\",\"values\":{\"a\":1}}")))));
        assertThatThrownBy(() -> validator.validate(r)).hasMessage("ops[0]: desired.scope must be SERVER_SCOPE or SHARED_SCOPE");
        r.getOps().get(0).setDesired(JacksonUtil.toJsonNode("{\"entityId\":" + target + ",\"scope\":\"SHARED_SCOPE\",\"values\":{\"a\":1}}"));
        assertThat(validator.validate(r)).hasSize(1);
    }

}

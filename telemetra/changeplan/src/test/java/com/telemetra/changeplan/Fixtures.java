// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.model.ChangePlanOpRequest;
import com.telemetra.changeplan.model.ChangePlanRequest;
import org.thingsboard.common.util.JacksonUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The plan of A0-S1-C1: create profile {@code pump}, an alarm rule bound to it and a dashboard.
 */
public final class Fixtures {

    public static final String NULL_UUID = "13814000-1dd2-11b2-8080-808080808080";

    private Fixtures() {
    }

    public static ChangePlanRequest pumpPlan() {
        ChangePlanRequest r = new ChangePlanRequest();
        r.setTitle("Pump monitoring");
        r.setSummary("Profile, overheating alarm and dashboard for pumps");
        List<ChangePlanOpRequest> ops = new ArrayList<>();
        ops.add(ChangePlanOpRequest.of("pump-profile", "CREATE", "DEVICE_PROFILE", null,
                JacksonUtil.toJsonNode("{\"name\":\"pump\",\"type\":\"DEFAULT\",\"transportType\":\"DEFAULT\"}")));
        ChangePlanOpRequest alarm = ChangePlanOpRequest.of("pump-overheating", "CREATE", "ALARM_RULE", null,
                JacksonUtil.toJsonNode("{\"name\":\"Pump overheating\",\"entityId\":{\"entityType\":\"DEVICE_PROFILE\",\"id\":\""
                        + NULL_UUID + "\"}}"));
        alarm.setRefBindings(new java.util.LinkedHashMap<>(Map.of("/entityId/id", "pump-profile")));
        ops.add(alarm);
        ops.add(ChangePlanOpRequest.of("pump-dashboard", "CREATE", "DASHBOARD", null,
                JacksonUtil.toJsonNode("{\"title\":\"Pump overview\"}")));
        r.setOps(ops);
        return r;
    }

}

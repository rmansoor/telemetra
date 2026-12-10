// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.changeplan.canonical.JsonCanonicalizer;
import com.telemetra.changeplan.canonical.PlanHasher;
import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.validation.PlanValidator;
import org.junit.jupiter.api.Test;
import org.thingsboard.common.util.JacksonUtil;

import static org.assertj.core.api.Assertions.assertThat;

class PlanHasherTest {

    @Test
    void canonicalFormSortsMembersAndFormatsNumbersLikeEcmaScript() {
        assertThat(JsonCanonicalizer.canonicalize(JacksonUtil.toJsonNode("{\"b\":1.0,\"a\":[1e21,0.000001,1e-7,\"\\u0007\"]}")))
                .isEqualTo("{\"a\":[1e+21,0.000001,1e-7,\"\\u0007\"],\"b\":1}");
    }

    @Test
    void hashIgnoresMemberOrderAndSummaryButNotContent() {
        ChangePlan a = plan("{\"title\":\"Pump overview\",\"configuration\":{\"x\":1,\"y\":2}}");
        ChangePlan b = plan("{\"configuration\":{\"y\":2,\"x\":1},\"title\":\"Pump overview\"}");
        b.setSummary("different summary");
        ChangePlan c = plan("{\"title\":\"Pump overview\",\"configuration\":{\"x\":1,\"y\":3}}");
        assertThat(PlanHasher.hash(a)).isEqualTo(PlanHasher.hash(b)).isNotEqualTo(PlanHasher.hash(c));
    }

    private static ChangePlan plan(String dashboard) {
        var r = Fixtures.pumpPlan();
        r.getOps().get(2).setDesired(JacksonUtil.toJsonNode(dashboard));
        ChangePlan p = new ChangePlan();
        p.setTitle(r.getTitle());
        p.setSummary(r.getSummary());
        p.setOps(new PlanValidator(200).validate(r));
        return p;
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.hook;

import com.telemetra.edition.CommunityEditionGate;
import com.telemetra.edition.EditionGate;
import com.telemetra.platform.schema.ModuleSchemaMigrator;
import com.telemetra.testfixture.HookProbeComponent;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.thingsboard.server.controller.AbstractControllerTest;
import org.thingsboard.server.dao.service.DaoSqlTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The extension hook inside the real platform context, without telemetra-ext on the classpath
 * (a-track-overview.md, "Dependencies"; A0-S15-C1 and A0-S15-C2 for the Community gate and the 403 shape).
 */
@DaoSqlTest
public class TelemetraExtensionHookTest extends AbstractControllerTest {

    @Autowired
    private ApplicationContext context;

    @Test
    public void comTelemetraBeansAreLoaded() {
        assertThat(context.getBeansOfType(HookProbeComponent.class)).hasSize(1);
        assertThat(context.getBeansOfType(ModuleSchemaMigrator.class)).hasSize(1);
    }

    @Test
    public void a0S15C1_communityGateIsActiveWithoutTelemetraExt() {
        assertThat(context.getBeansOfType(EditionGate.class)).hasSize(1);
        assertThat(context.getBean(EditionGate.class)).isInstanceOf(CommunityEditionGate.class);
    }

    @Test
    public void a0S15C2_paidCapabilityReturns403EditionRequired() throws Exception {
        loginTenantAdmin();
        for (String url : new String[]{"/api/telemetra/test/editionProbe", "/api/telemetra/test/editionProbeBase"}) {
            doGet(url)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status", is(403)))
                    .andExpect(jsonPath("$.errorCode", is("EDITION_REQUIRED")))
                    .andExpect(jsonPath("$.message", is("The probe needs Telemetra Standard or Enterprise")))
                    .andExpect(jsonPath("$.capability", is("test.probe")))
                    .andExpect(jsonPath("$.requiredEdition", is("STANDARD")));
        }
    }

}

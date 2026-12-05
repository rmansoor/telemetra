// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.hook;

import com.telemetra.platform.TelemetraModulesConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.thingsboard.server.ThingsboardInstallApplication;
import org.thingsboard.server.ThingsboardServerApplication;
import org.thingsboard.server.controller.AbstractControllerTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every platform entry point keeps the Telemetra extension hook (guards against losing it in an upstream merge).
 */
class TelemetraEntryPointsTest {

    @Test
    void serverAndControllerTestsImportTheModulesConfiguration() {
        assertThat(ThingsboardServerApplication.class.getAnnotation(Import.class).value())
                .contains(TelemetraModulesConfiguration.class);
        assertThat(AbstractControllerTest.class.getAnnotation(Import.class).value())
                .contains(TelemetraModulesConfiguration.class);
    }

    @Test
    void installerScansModuleSchemaMigrations() {
        assertThat(ThingsboardInstallApplication.class.getAnnotation(ComponentScan.class).value())
                .contains("com.telemetra.platform.schema");
    }

}

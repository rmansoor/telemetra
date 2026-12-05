// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform;

import com.telemetra.platform.schema.ModuleSchemaMigrator;
import com.telemetra.platform.schema.ModuleSchemaStartupMigration;
import com.telemetra.platform.testfixture.ProbeAutoConfiguration;
import com.telemetra.platform.testfixture.ProbeComponent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Extension-loading hook for Java beans (a-track-decisions.md, overview decision 4;
 * a-track-overview.md, "Dependencies": loads com.telemetra.* and telemetra-ext).
 */
class TelemetraModulesConfigurationTest {

    private final DataSource dataSource = mock(DataSource.class);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TelemetraModulesConfiguration.class)
            .withBean(DataSource.class, () -> dataSource);

    @Test
    void beansUnderComTelemetraAreLoaded() {
        runner.run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx).hasSingleBean(ProbeComponent.class);
            assertThat(ctx).hasSingleBean(ModuleSchemaMigrator.class);
            assertThat(ctx).hasSingleBean(ModuleSchemaStartupMigration.class);
            // No module ships SQL on this classpath, so the startup run must not touch the database.
            verifyNoInteractions(dataSource);
        });
    }

    @Test
    void autoConfigurationsAreLeftToTheAutoConfigurationPhase() {
        runner.run(ctx -> {
            assertThat(ctx).doesNotHaveBean(ProbeAutoConfiguration.class);
            assertThat(ctx).doesNotHaveBean("probeFromAutoConfiguration");
        });
        runner.withConfiguration(AutoConfigurations.of(ProbeAutoConfiguration.class)).run(ctx -> {
            assertThat(ctx).hasSingleBean(ProbeAutoConfiguration.class);
            assertThat(ctx).hasBean("probeFromAutoConfiguration");
        });
    }

    @Test
    void startupMigrationCanBeSwitchedOffAndIsOffInTheInstaller() {
        runner.withPropertyValues("telemetra.schema.migrate_on_startup=false").run(ctx -> {
            assertThat(ctx).doesNotHaveBean(ModuleSchemaStartupMigration.class);
            assertThat(ctx).hasSingleBean(ModuleSchemaMigrator.class);
        });
        runner.withPropertyValues("spring.profiles.active=install").run(ctx ->
                assertThat(ctx).doesNotHaveBean(ModuleSchemaStartupMigration.class));
    }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Community gate is active only when no other EditionGate bean exists (a-track-overview.md, "Dependencies").
 */
class EditionAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(EditionAutoConfiguration.class));

    @Test
    void a0S15C1_withoutTelemetraExtTheCommunityGateIsUsed() {
        runner.run(ctx -> {
            assertThat(ctx).hasSingleBean(EditionGate.class);
            assertThat(ctx.getBean(EditionGate.class)).isInstanceOf(CommunityEditionGate.class);
        });
    }

    @Test
    void aLicensedGateReplacesTheCommunityGate() {
        runner.withUserConfiguration(LicensedGateConfig.class).run(ctx -> {
            assertThat(ctx).hasSingleBean(EditionGate.class);
            assertThat(ctx.getBean(EditionGate.class).getEdition()).isEqualTo(Edition.ENTERPRISE);
        });
    }

    @Test
    void autoConfigurationIsRegistered() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(EditionAutoConfiguration.class.getName());
    }

    @Configuration(proxyBeanMethods = false)
    static class LicensedGateConfig {
        @Bean
        EditionGate licensedEditionGate() {
            return new TestEditionGate(Edition.ENTERPRISE, LicenceState.VALID, "changeplan.export");
        }
    }

}

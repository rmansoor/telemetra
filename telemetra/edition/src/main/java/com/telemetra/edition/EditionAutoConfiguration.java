// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Registers {@link CommunityEditionGate} unless another {@link EditionGate} bean exists.
 * <p>
 * It is an auto-configuration (listed in {@code META-INF/spring/...AutoConfiguration.imports}) so that Spring
 * evaluates it after every component-scanned bean, including the licensed gate from {@code telemetra-ext};
 * {@code @ConditionalOnMissingBean} is only reliable there.
 */
@AutoConfiguration
public class EditionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(EditionGate.class)
    public EditionGate communityEditionGate() {
        return new CommunityEditionGate();
    }

}

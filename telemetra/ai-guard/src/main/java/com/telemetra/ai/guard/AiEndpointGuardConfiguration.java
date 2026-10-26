// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import com.telemetra.ai.egress.HostResolver;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Beans of the model endpoint guard. Every bean except the properties can be replaced by defining a bean of the
 * same type (for example a UI-managed {@link AiEndpointAllowlistSource}).
 * <p>
 * Importing this class and also component-scanning {@code com.telemetra} is safe: Spring registers a class that is
 * both scanned and imported once.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiEndpointGuardProperties.class)
@Import(AiEndpointPolicyController.class)
public class AiEndpointGuardConfiguration {

    @Bean
    @ConditionalOnMissingBean(AiEndpointAllowlistSource.class)
    public AiEndpointAllowlistSource aiEndpointAllowlistSource(AiEndpointGuardProperties properties) {
        return new ConfiguredAiEndpointAllowlistSource(properties);
    }

    @Bean
    @ConditionalOnMissingBean(name = "aiEndpointHostResolver")
    public HostResolver aiEndpointHostResolver() {
        return HostResolver.SYSTEM;
    }

    @Bean
    @ConditionalOnMissingBean(AiEndpointGuard.class)
    public AiEndpointGuard aiEndpointGuard(AiEndpointAllowlistSource source, HostResolver aiEndpointHostResolver,
                                           AiEndpointGuardProperties properties) {
        return new DefaultAiEndpointGuard(source, aiEndpointHostResolver, () -> properties.getAdHocChat().isEnabled());
    }

}

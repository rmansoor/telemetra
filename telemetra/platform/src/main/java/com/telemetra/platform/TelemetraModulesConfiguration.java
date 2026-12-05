// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform;

import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/**
 * The extension-loading hook for Java beans.
 * <p>
 * The platform imports this class ({@code ThingsboardServerApplication} and the controller test base), which
 * component-scans {@value #BASE_PACKAGE}. That loads every Community module ({@code com.telemetra.changeplan},
 * {@code com.telemetra.mcp}, ...) and, when its jar is on the classpath, {@code telemetra-ext}
 * ({@code com.telemetra.ext.*}). Without {@code telemetra-ext} nothing else changes.
 * <p>
 * Auto-configuration classes under {@value #BASE_PACKAGE} are skipped by the scan, as Spring Boot's own
 * {@code @SpringBootApplication} does: they are loaded later through
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}, which is where
 * Community defaults with {@code @ConditionalOnMissingBean} belong.
 * <p>
 * This class is deliberately not a {@code @Configuration}, so the scan does not find it again.
 * See {@code docs/platform/extension-hook.md}.
 */
@ComponentScan(basePackages = TelemetraModulesConfiguration.BASE_PACKAGE,
        excludeFilters = {
                @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
                @ComponentScan.Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class)
        })
public class TelemetraModulesConfiguration {

    public static final String BASE_PACKAGE = "com.telemetra";

}

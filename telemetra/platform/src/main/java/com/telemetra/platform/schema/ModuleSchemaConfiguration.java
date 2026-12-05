// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

import javax.sql.DataSource;

/**
 * Provides {@link ModuleSchemaMigrator}. Loaded by the platform's scan of {@code com.telemetra} and, in the
 * installer, by its scan of this package.
 */
@Configuration(proxyBeanMethods = false)
public class ModuleSchemaConfiguration {

    @Bean
    public ModuleSchemaMigrator moduleSchemaMigrator(DataSource dataSource, ResourceLoader resourceLoader) {
        ClassLoader classLoader = resourceLoader.getClassLoader();
        return new ModuleSchemaMigrator(ModuleSchemaMigrator.discover(classLoader),
                new ModuleMigrationLoader(classLoader), new JdbcModuleMigrationStore(dataSource));
    }

}

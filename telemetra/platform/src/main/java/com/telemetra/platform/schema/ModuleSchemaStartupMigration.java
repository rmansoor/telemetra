// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Applies pending module migrations when the platform starts, so a Telemetra patch release or a newly added
 * {@code telemetra-ext} jar gets its tables without running the upgrade script. It runs while the application
 * context starts; a bean that reads module tables during its own initialisation should declare
 * {@code @DependsOn(ModuleSchemaStartupMigration.BEAN_NAME)}.
 * <p>
 * Off in the installer (which calls the migrator itself) and when
 * {@code telemetra.schema.migrate_on_startup=false}.
 */
@Component(ModuleSchemaStartupMigration.BEAN_NAME)
@Profile("!install")
@ConditionalOnProperty(prefix = "telemetra.schema", name = "migrate_on_startup", havingValue = "true", matchIfMissing = true)
public class ModuleSchemaStartupMigration implements InitializingBean {

    public static final String BEAN_NAME = "moduleSchemaStartupMigration";

    private final ModuleSchemaMigrator migrator;

    public ModuleSchemaStartupMigration(ModuleSchemaMigrator migrator) {
        this.migrator = migrator;
    }

    @Override
    public void afterPropertiesSet() {
        migrator.migrate();
    }

}

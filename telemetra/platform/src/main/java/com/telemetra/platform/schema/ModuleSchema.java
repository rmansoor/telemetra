// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

/**
 * Declares that a module ships its own SQL migrations.
 * <p>
 * Register an implementation with {@link java.util.ServiceLoader}: list its class name in
 * {@code META-INF/services/com.telemetra.platform.schema.ModuleSchema} of the module jar. ServiceLoader is used
 * instead of a Spring bean because the installer does not start the module beans.
 * <p>
 * Migrations are files named {@code V<version>__<description>.sql} in {@link #getLocation()} on the classpath,
 * PostgreSQL only. Each runs once, in its own transaction, and is recorded in {@code telemetra_module_migration}.
 * Do not edit a file once it has been released; add a new version instead.
 */
public interface ModuleSchema {

    int DEFAULT_ORDER = 1000;

    /**
     * Module ID, unique across all modules, lower case, e.g. {@code changeplan}.
     */
    String getModule();

    /**
     * Modules with a lower order are migrated first; a module that references another module's tables must
     * have a higher order. Community modules use 100-499, {@code telemetra-ext} modules 500-899.
     */
    default int getOrder() {
        return DEFAULT_ORDER;
    }

    /**
     * Classpath directory holding the migration files.
     */
    default String getLocation() {
        return "telemetra/schema/" + getModule();
    }

}

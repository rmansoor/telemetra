// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

/**
 * Registered through a META-INF/services file that ModuleSchemaMigratorTest writes to a temporary directory.
 */
public class ServiceLoadedTestSchema implements ModuleSchema {

    @Override
    public String getModule() {
        return "serviceloaded";
    }

}

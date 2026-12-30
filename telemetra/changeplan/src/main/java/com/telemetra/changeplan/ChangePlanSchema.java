// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan;

import com.telemetra.platform.schema.ModuleSchema;

/**
 * Registers the change-plan tables ({@code telemetra/schema/changeplan}) with the shared module migrator.
 */
public class ChangePlanSchema implements ModuleSchema {

    public static final String MODULE = "changeplan";

    @Override
    public String getModule() {
        return MODULE;
    }

    @Override
    public int getOrder() {
        return 100;
    }

}

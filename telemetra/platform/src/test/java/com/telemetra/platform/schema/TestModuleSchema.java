// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

record TestModuleSchema(String module, int order, String location) implements ModuleSchema {

    static TestModuleSchema of(String module, int order) {
        return new TestModuleSchema(module, order, "telemetra-test/schema/" + module);
    }

    @Override
    public String getModule() {
        return module;
    }

    @Override
    public int getOrder() {
        return order;
    }

    @Override
    public String getLocation() {
        return location;
    }

}

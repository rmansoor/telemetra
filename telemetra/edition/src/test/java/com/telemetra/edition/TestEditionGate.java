// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import java.util.Set;

/**
 * Edition stub for tests, standing in for the licensed gate from telemetra-ext.
 */
record TestEditionGate(Edition edition, LicenceState state, Set<String> capabilities) implements EditionGate {

    TestEditionGate(Edition edition, LicenceState state, String... capabilities) {
        this(edition, state, Set.of(capabilities));
    }

    @Override
    public Edition getEdition() {
        return edition;
    }

    @Override
    public LicenceState getLicenceState() {
        return state;
    }

    @Override
    public Set<String> getCapabilities() {
        return capabilities;
    }

}

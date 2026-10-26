// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import java.util.Set;

/**
 * The default gate: Community edition, no licence, no paid capabilities.
 */
public class CommunityEditionGate implements EditionGate {

    @Override
    public Edition getEdition() {
        return Edition.COMMUNITY;
    }

    @Override
    public LicenceState getLicenceState() {
        return LicenceState.NONE;
    }

    @Override
    public Set<String> getCapabilities() {
        return Set.of();
    }

}

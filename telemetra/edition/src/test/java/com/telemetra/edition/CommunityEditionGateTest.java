// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Community default of the edition gate (a0-change-plans.md, "Editions"; A0-S15).
 */
class CommunityEditionGateTest {

    private static final Capability AUTO_APPLY =
            Capability.of("changeplan.autoApply", Edition.STANDARD, "Auto-apply rules need Telemetra Standard or Enterprise");
    private static final Capability EXPORT = Capability.of("changeplan.export", Edition.ENTERPRISE);

    private final EditionGate gate = new CommunityEditionGate();

    @Test
    void a0S15C1_communityHasNoLicenceAndNoPaidCapabilities() {
        assertThat(gate.getEdition()).isEqualTo(Edition.COMMUNITY);
        assertThat(gate.getLicenceState()).isEqualTo(LicenceState.NONE);
        assertThat(gate.getCapabilities()).isEmpty();
        assertThat(gate.isEnabled(AUTO_APPLY)).isFalse();
        assertThat(gate.isEnabled("mcp.proposals")).isFalse();
    }

    @Test
    void a0S15C2_requireRefusesPaidCapabilityNamingCapabilityAndEdition() {
        assertThatThrownBy(() -> gate.require(AUTO_APPLY))
                .isInstanceOf(EditionRequiredException.class)
                .hasMessage("Auto-apply rules need Telemetra Standard or Enterprise")
                .satisfies(e -> {
                    Capability c = ((EditionRequiredException) e).getCapability();
                    assertThat(c.id()).isEqualTo("changeplan.autoApply");
                    assertThat(c.edition()).isEqualTo(Edition.STANDARD);
                });
    }

    @Test
    void defaultMessageNamesTheEditionsThatIncludeTheCapability() {
        assertThat(EXPORT.message()).isEqualTo("This feature needs Telemetra Enterprise");
        assertThat(Capability.of("x", Edition.STANDARD).message()).isEqualTo("This feature needs Telemetra Standard or Enterprise");
        assertThat(Edition.COMMUNITY.andHigher()).isEqualTo("Community, Standard or Enterprise");
    }

    @Test
    void licensedGateIncludesItsCapabilities() {
        EditionGate standard = new TestEditionGate(Edition.STANDARD, LicenceState.VALID, "changeplan.autoApply");
        assertThatCode(() -> standard.require(AUTO_APPLY)).doesNotThrowAnyException();
        // A0-S15-C3: Standard does not include an Enterprise capability.
        assertThatThrownBy(() -> standard.require(EXPORT))
                .isInstanceOf(EditionRequiredException.class)
                .hasMessageContaining("Enterprise");
    }

    @Test
    void editionOrdering() {
        assertThat(Edition.ENTERPRISE.includes(Edition.STANDARD)).isTrue();
        assertThat(Edition.STANDARD.includes(Edition.ENTERPRISE)).isFalse();
        assertThat(Edition.COMMUNITY.includes(Edition.COMMUNITY)).isTrue();
    }

}

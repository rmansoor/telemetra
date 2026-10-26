// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.testfixture;

import com.telemetra.edition.Capability;
import com.telemetra.edition.Edition;
import com.telemetra.edition.EditionGate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only endpoint guarded by a paid capability, written like a Community module controller that does not
 * extend the platform's BaseController.
 */
@RestController
public class EditionProbeController {

    public static final Capability PROBE = Capability.of("test.probe", Edition.STANDARD, "The probe needs Telemetra Standard or Enterprise");

    private final EditionGate editionGate;

    public EditionProbeController(EditionGate editionGate) {
        this.editionGate = editionGate;
    }

    @GetMapping("/api/telemetra/test/editionProbe")
    public String probe() {
        editionGate.require(PROBE);
        return "included";
    }

}

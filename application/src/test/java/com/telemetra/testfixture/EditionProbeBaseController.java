// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.testfixture;

import com.telemetra.edition.EditionGate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.thingsboard.server.controller.BaseController;

/**
 * Same as {@link EditionProbeController} but extends BaseController, whose own exception handler runs first.
 */
@RestController
public class EditionProbeBaseController extends BaseController {

    private final EditionGate editionGate;

    public EditionProbeBaseController(EditionGate editionGate) {
        this.editionGate = editionGate;
    }

    @GetMapping("/api/telemetra/test/editionProbeBase")
    public String probe() {
        editionGate.require(EditionProbeController.PROBE);
        return "included";
    }

}

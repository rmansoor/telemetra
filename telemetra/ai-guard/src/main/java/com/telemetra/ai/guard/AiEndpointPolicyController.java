// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.ai.guard;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Publishes the model endpoint allowlist to any authenticated user (A3-S17-C8). Clients such as the solution
 * builder CLI treat it as authoritative. Editing the list is not part of the Community edition.
 */
@RestController
@ConditionalOnExpression("'${service.type:null}'=='monolith' || '${service.type:null}'=='tb-core'")
@RequestMapping("/api/telemetra/ai")
public class AiEndpointPolicyController {

    private final AiEndpointGuard guard;

    public AiEndpointPolicyController(AiEndpointGuard guard) {
        this.guard = guard;
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/endpointPolicy")
    public AiEndpointPolicy getEndpointPolicy() {
        return AiEndpointPolicy.of(guard);
    }

}

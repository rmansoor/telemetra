// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shape of the 403 EDITION_REQUIRED body (a0-change-plans.md, "When a paid capability is not included"; A0-S15-C2).
 */
class EditionRequiredErrorResponseTest {

    @Test
    void a0S15C2_bodyNamesErrorCodeCapabilityAndEdition() throws Exception {
        Capability capability = Capability.of("changeplan.autoApply", Edition.STANDARD,
                "Auto-apply rules need Telemetra Standard or Enterprise");
        EditionRequiredErrorResponse body = EditionRequiredErrorResponse.of(new EditionRequiredException(capability));

        JsonNode json = new ObjectMapper().valueToTree(body);

        assertThat(json.get("status").asInt()).isEqualTo(403);
        assertThat(json.get("errorCode").asText()).isEqualTo("EDITION_REQUIRED");
        assertThat(json.get("message").asText()).isEqualTo("Auto-apply rules need Telemetra Standard or Enterprise");
        assertThat(json.get("capability").asText()).isEqualTo("changeplan.autoApply");
        assertThat(json.get("requiredEdition").asText()).isEqualTo("STANDARD");
        assertThat(json.get("timestamp").asLong()).isPositive();
        assertThat(json.size()).isEqualTo(6);
    }

}

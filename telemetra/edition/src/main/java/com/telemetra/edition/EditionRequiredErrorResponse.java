// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.edition;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * Body of the HTTP 403 response for {@link EditionRequiredException}. It has the same fields as the platform's
 * usual error response ({@code status}, {@code message}, {@code errorCode}, {@code timestamp}) plus the capability
 * and the edition that includes it:
 * <pre>
 * {"status":403,"message":"Auto-apply rules need Telemetra Standard or Enterprise","errorCode":"EDITION_REQUIRED",
 *  "capability":"changeplan.autoApply","requiredEdition":"STANDARD","timestamp":1761350400000}
 * </pre>
 */
@JsonPropertyOrder({"status", "message", "errorCode", "capability", "requiredEdition", "timestamp"})
public class EditionRequiredErrorResponse {

    public static final int STATUS = 403;
    public static final String ERROR_CODE = "EDITION_REQUIRED";

    private final String message;
    private final String capability;
    private final Edition requiredEdition;
    private final long timestamp;

    private EditionRequiredErrorResponse(String message, String capability, Edition requiredEdition, long timestamp) {
        this.message = message;
        this.capability = capability;
        this.requiredEdition = requiredEdition;
        this.timestamp = timestamp;
    }

    public static EditionRequiredErrorResponse of(EditionRequiredException e) {
        Capability c = e.getCapability();
        return new EditionRequiredErrorResponse(c.message(), c.id(), c.edition(), System.currentTimeMillis());
    }

    public int getStatus() {
        return STATUS;
    }

    public String getMessage() {
        return message;
    }

    public String getErrorCode() {
        return ERROR_CODE;
    }

    public String getCapability() {
        return capability;
    }

    public Edition getRequiredEdition() {
        return requiredEdition;
    }

    public long getTimestamp() {
        return timestamp;
    }

}

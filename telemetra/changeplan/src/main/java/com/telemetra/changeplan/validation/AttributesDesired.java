// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.validation;

import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.Data;
import org.thingsboard.server.common.data.id.EntityId;

import java.util.List;

/**
 * {@code desired} of an {@code ATTRIBUTES} operation: {@code UPDATE} sets {@code values}, {@code DELETE} removes
 * {@code keys}. Only {@code SERVER_SCOPE} and {@code SHARED_SCOPE} are allowed.
 */
@Data
public class AttributesDesired {

    private EntityId entityId;
    private String scope;
    private ObjectNode values;
    private List<String> keys;

}

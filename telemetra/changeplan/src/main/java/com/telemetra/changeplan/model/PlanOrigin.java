// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.model;

/**
 * Channel a plan came through. Always set by the server from the calling channel, never from the request body.
 */
public enum PlanOrigin {
    MCP,
    CLI,
    ASSISTANT,
    REST,
    UI
}

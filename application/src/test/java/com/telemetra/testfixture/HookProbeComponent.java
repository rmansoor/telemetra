// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.testfixture;

import org.springframework.stereotype.Component;

/**
 * Only reachable through the Telemetra extension hook (scan of com.telemetra); proves the hook is active in tb-core.
 */
@Component
public class HookProbeComponent {
}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
import { TelemetraFeature } from '../telemetra-feature.models';

/**
 * Slot for telemetra-ext. The Apache build ships it empty. The telemetra-ext UI build swaps this file for its own
 * (Angular "fileReplacements") that exports its features in the same shape; nothing else in ui-ngx changes.
 */
export const telemetraExtFeatures: TelemetraFeature[] = [];

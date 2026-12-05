// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
import { TelemetraFeature } from './telemetra-feature.models';
import { telemetraExtFeatures } from './ext/telemetra-ext-features';

/**
 * Community (Apache 2.0) features. Add one entry per feature module in this directory, for example:
 *
 *   {
 *     id: 'change-plans',
 *     path: 'change-plans',
 *     loadChildren: () => import('./change-plans/change-plans.module').then(m => m.ChangePlansModule),
 *     menu: [{
 *       authorities: [Authority.TENANT_ADMIN],
 *       afterId: MenuId.audit_log,
 *       section: { id: 'telemetra_change_plans', name: 'telemetra.change-plans', type: 'link',
 *                  path: '/change-plans', icon: 'mdi:clipboard-check-outline' }
 *     }]
 *   }
 */
const telemetraCommunityFeatures: TelemetraFeature[] = [];

/**
 * All Telemetra features: Community first, then telemetra-ext (empty in the Apache build).
 */
export const telemetraFeatures: TelemetraFeature[] = [...telemetraCommunityFeatures, ...telemetraExtFeatures];

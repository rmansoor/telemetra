// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
import { NgModule } from '@angular/core';
import { RouterModule } from '@angular/router';
import { telemetraFeatureRoutes } from './telemetra-feature.models';
import { telemetraFeatures } from './telemetra-features';

/**
 * Registers one lazily loaded route per Telemetra feature under the home page (next to the platform pages, inside
 * the home layout and its auth guard). Imported once by HomePagesModule.
 */
@NgModule({
  imports: [RouterModule.forChild(telemetraFeatureRoutes(telemetraFeatures))],
  exports: [RouterModule]
})
export class TelemetraRoutingModule { }

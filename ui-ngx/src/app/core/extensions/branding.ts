// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
import { InjectionToken } from '@angular/core';
import { Observable, of } from 'rxjs';
import type { AuthState } from '@core/auth/auth.models';
import type { MenuSection } from '@core/services/menu.models';

/** Optional extension output. Empty fields inherit the deployment brand. */
export interface ApplicationBranding {
  displayName?: string;
  logoDataUrl?: string;
  primaryColor?: string;
  foregroundColor?: string;
}

export const APPLICATION_BRANDING = new InjectionToken<Observable<ApplicationBranding>>('APPLICATION_BRANDING', {
  providedIn: 'root', factory: () => of({})
});

export const EXTENSION_MENU = new InjectionToken<(auth: AuthState) => MenuSection[]>('EXTENSION_MENU', {
  providedIn: 'root', factory: () => () => []
});

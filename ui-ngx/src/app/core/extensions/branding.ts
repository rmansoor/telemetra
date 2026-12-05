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

export interface LoginAction {
  label: string;
  path: string;
}

export interface LoginBrandingState {
  status: 'default' | 'loading' | 'ready' | 'unavailable';
  branding: ApplicationBranding;
  actions?: LoginAction[];
}

export const LOGIN_BRANDING = new InjectionToken<Observable<LoginBrandingState>>('LOGIN_BRANDING', {
  providedIn: 'root', factory: () => of({status: 'default', branding: {}})
});

export const APPLICATION_BRANDING = new InjectionToken<Observable<ApplicationBranding>>('APPLICATION_BRANDING', {
  providedIn: 'root', factory: () => of({})
});

export const EXTENSION_MENU = new InjectionToken<(auth: AuthState) => MenuSection[]>('EXTENSION_MENU', {
  providedIn: 'root', factory: () => () => []
});

/** Optional server-selected workspace; default leaves baseline navigation/menu unchanged. */
export interface ExtensionWorkspace { path: string; menu: MenuSection[]; }
export const EXTENSION_WORKSPACE = new InjectionToken<(auth: AuthState) => Observable<ExtensionWorkspace | null>>('EXTENSION_WORKSPACE', {
  providedIn: 'root', factory: () => () => of(null)
});

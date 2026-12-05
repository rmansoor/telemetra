// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0

// SPDX-FileContributor: Modified by Telemetra, see MODIFICATIONS.md
import { Inject, Injectable } from '@angular/core';
import { EXTENSION_MENU, EXTENSION_WORKSPACE, ExtensionWorkspace } from '@core/extensions/branding';
import { select, Store } from '@ngrx/store';
import { AppState } from '../core.state';
import { getCurrentOpenedMenuSections, selectAuth, selectIsAuthenticated } from '../auth/auth.selectors';
import { filter, map, take, switchMap } from 'rxjs/operators';
import { buildUserHome, buildUserMenu, HomeSection, MenuId, MenuSection } from '@core/services/menu.models';
import { Observable, ReplaySubject, Subject, Subscription } from 'rxjs';
import { AuthState } from '@core/auth/auth.models';
import { NavigationEnd, Router } from '@angular/router';
import { addTelemetraMenuSections } from '@modules/telemetra/telemetra-feature.models';
import { telemetraFeatures } from '@modules/telemetra/telemetra-features';

@Injectable({
  providedIn: 'root'
})
export class MenuService {

  private menuBuild?: Subscription;
  private currentMenuSections: Array<MenuSection>;
  private menuSections$: Subject<Array<MenuSection>> = new ReplaySubject<Array<MenuSection>>(1);
  private homeSections$: Subject<Array<HomeSection>> = new ReplaySubject<Array<HomeSection>>(1);
  private availableMenuSections$: Subject<Array<MenuSection>> = new ReplaySubject<Array<MenuSection>>(1);
  private availableMenuLinks$ = this.menuSections$.pipe(
    map((items) => this.allMenuLinks(items))
  );

  constructor(private store: Store<AppState>,
              private router: Router,
              @Inject(EXTENSION_MENU) private extensionMenu: (auth: AuthState) => MenuSection[],
              @Inject(EXTENSION_WORKSPACE) private workspace: (auth: AuthState) => Observable<ExtensionWorkspace | null>) {
    this.store.pipe(select(selectIsAuthenticated)).subscribe(
      (authenticated: boolean) => {
        if (authenticated) {
          this.buildMenu();
        } else {
          this.menuBuild?.unsubscribe();
          this.currentMenuSections = [];
          this.menuSections$.next([]);
        }
      }
    );
    this.router.events.pipe(filter(event => event instanceof NavigationEnd)).subscribe(
      () => {
        this.updateOpenedMenuSections();
      }
    );
  }

  private buildMenu() {
    this.menuBuild?.unsubscribe();
    this.menuBuild = this.store.pipe(select(selectAuth), take(1),
      switchMap(authState => this.workspace(authState).pipe(map(workspace => ({authState, workspace}))))).subscribe(
      ({authState, workspace}) => {
        if (authState.authUser) {
          // Telemetra: an extension workspace (restricted operators) replaces the menu entirely;
          // otherwise the standard menu gets Telemetra feature entries (docs/platform/extension-hook.md).
          this.currentMenuSections = workspace ? workspace.menu
            : addTelemetraMenuSections(buildUserMenu(authState), authState.authUser.authority, telemetraFeatures);
          const extensionSections = this.extensionMenu(authState);
          if (!workspace && extensionSections.length) {
            const settingsIndex = this.currentMenuSections.findIndex(section => section.id === MenuId.settings);
            this.currentMenuSections.splice(settingsIndex < 0 ? this.currentMenuSections.length : settingsIndex,
              0, ...extensionSections);
          }
          this.updateOpenedMenuSections();
          this.menuSections$.next(this.currentMenuSections);
          const availableMenuSections = this.allMenuSections(this.currentMenuSections);
          this.availableMenuSections$.next(availableMenuSections);
          const homeSections = workspace ? [] : buildUserHome(authState, availableMenuSections);
          this.homeSections$.next(homeSections);
        }
      }
    );
  }

  private updateOpenedMenuSections() {
    const url = this.router.url;
    const openedMenuSections = getCurrentOpenedMenuSections(this.store);
    if (this.currentMenuSections?.length) {
      this.currentMenuSections.filter(section => section.type === 'toggle' &&
        (url.startsWith(section.path) || openedMenuSections.includes(section.path))).forEach(
        section => section.opened = true
      );
    }
  }

  private allMenuLinks(sections: Array<MenuSection>): Array<MenuSection> {
    const result: Array<MenuSection> = [];
    for (const section of sections) {
      if (section.type === 'link') {
        result.push(section);
      }
      if (section.pages && section.pages.length) {
        result.push(...this.allMenuLinks(section.pages));
      }
    }
    return result;
  }

  private allMenuSections(sections: Array<MenuSection>): Array<MenuSection> {
    const result: Array<MenuSection> = [];
    for (const section of sections) {
      result.push(section);
      if (section.pages && section.pages.length) {
        result.push(...this.allMenuSections(section.pages));
      }
    }
    return result;
  }

  public menuSections(): Observable<Array<MenuSection>> {
    return this.menuSections$;
  }

  public homeSections(): Observable<Array<HomeSection>> {
    return this.homeSections$;
  }

  public availableMenuLinks(): Observable<Array<MenuSection>> {
    return this.availableMenuLinks$;
  }

  public availableMenuSections(): Observable<Array<MenuSection>> {
    return this.availableMenuSections$;
  }

  public menuLinkById(id: MenuId | string): Observable<MenuSection | undefined> {
    return this.availableMenuLinks$.pipe(
      map((links) => links.find(link => link.id === id))
    );
  }

  public menuLinksByIds(ids: string[]): Observable<Array<MenuSection>> {
    return this.availableMenuLinks$.pipe(
      map((links) => links.filter(link => ids.includes(link.id)).sort((a, b) => {
        const i1 = ids.indexOf(a.id);
        const i2 = ids.indexOf(b.id);
        return i1 - i2;
      }))
    );
  }

}

// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
import { LoadChildrenCallback, Route } from '@angular/router';
import { Authority } from '@shared/models/authority.enum';
import { MenuId, MenuSection } from '@core/services/menu.models';
import { deepClone } from '@core/utils';

/**
 * A menu entry contributed by a Telemetra feature. See docs/platform/extension-hook.md.
 */
export interface TelemetraMenuEntry {
  /** The entry itself. Use ids starting with 'telemetra_' so they never clash with platform menu ids. */
  section: MenuSection;
  /** Users who see the entry. */
  authorities: Authority[];
  /** Add the entry under this existing 'toggle' section (e.g. MenuId.settings) instead of at the top level.
   * If that section is hidden for the user, the entry is hidden too. */
  parentId?: MenuId | string;
  /** Place the entry right after this sibling; appended at the end when absent or not found. */
  afterId?: MenuId | string;
}

/**
 * A lazily loaded Telemetra feature: its module is only downloaded when one of its routes is opened.
 */
export interface TelemetraFeature {
  /** Unique id, e.g. 'change-plans'. */
  id: string;
  /** Route path under the home page, e.g. 'change-plans' for /change-plans. Must not clash with platform routes. */
  path: string;
  /** e.g. () => import('./change-plans/change-plans.module').then(m => m.ChangePlansModule) */
  loadChildren: LoadChildrenCallback;
  /** Menu entries; their paths should start with '/' + path. */
  menu?: TelemetraMenuEntry[];
}

export const telemetraFeatureRoutes = (features: TelemetraFeature[]): Route[] =>
  features.map(feature => ({
    path: feature.path,
    loadChildren: feature.loadChildren
  }));

/**
 * Adds the menu entries of the given features that the user's authority may see. Modifies and returns sections.
 */
export const addTelemetraMenuSections = (sections: Array<MenuSection>, authority: Authority,
                                         features: TelemetraFeature[]): Array<MenuSection> => {
  for (const feature of features) {
    for (const entry of (feature.menu || [])) {
      if (!entry.authorities.includes(authority)) {
        continue;
      }
      const section = deepClone(entry.section);
      if (entry.parentId) {
        const parent = findMenuSection(sections, entry.parentId);
        if (parent) {
          parent.pages = parent.pages || [];
          insertMenuSection(parent.pages, section, entry.afterId);
        }
      } else {
        insertMenuSection(sections, section, entry.afterId);
      }
    }
  }
  return sections;
};

const findMenuSection = (sections: Array<MenuSection>, id: MenuId | string): MenuSection | undefined => {
  for (const section of sections) {
    if (section.id === id) {
      return section;
    }
    const found = section.pages?.length ? findMenuSection(section.pages, id) : undefined;
    if (found) {
      return found;
    }
  }
  return undefined;
};

const insertMenuSection = (siblings: Array<MenuSection>, section: MenuSection, afterId?: MenuId | string): void => {
  const index = afterId ? siblings.findIndex(s => s.id === afterId) : -1;
  if (index > -1) {
    siblings.splice(index + 1, 0, section);
  } else {
    siblings.push(section);
  }
};

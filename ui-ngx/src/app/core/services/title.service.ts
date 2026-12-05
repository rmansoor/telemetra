// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0

// SPDX-FileContributor: Modified by Telemetra, see MODIFICATIONS.md
import { Title } from '@angular/platform-browser';
import { Inject, Injectable } from '@angular/core';
import { ActivatedRouteSnapshot } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { BehaviorSubject, combineLatest, Observable, Subscription } from 'rxjs';
import { APPLICATION_BRANDING, ApplicationBranding } from '@core/extensions/branding';
import { BRAND } from '@shared/models/brand.models';

@Injectable({
  providedIn: 'root'
})
export class TitleService {
  private readonly pageTitle = new BehaviorSubject<string>('');
  private translation: Subscription;

  constructor(
    private translate: TranslateService,
    private title: Title,
    @Inject(APPLICATION_BRANDING) branding$: Observable<ApplicationBranding>
  ) {
    combineLatest([branding$, this.pageTitle]).subscribe(([branding, pageTitle]) => {
      const name = branding.displayName || BRAND.name;
      this.title.setTitle(pageTitle ? `${name} | ${pageTitle}` : name);
    });
  }

  setTitle(
    snapshot: ActivatedRouteSnapshot,
    lazyTranslate?: TranslateService
  ) {
    let lastChild = snapshot;
    while (lastChild.children.length) {
      lastChild = lastChild.children[0];
    }
    const { title } = lastChild.data;
    const translate = lazyTranslate || this.translate;
    this.translation?.unsubscribe();
    if (title) {
      this.translation = translate
        .get(title)
        .subscribe(translatedTitle =>
          this.pageTitle.next(translatedTitle || title)
        );
    } else {
      this.pageTitle.next('');
    }
  }
}

// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0

// SPDX-FileContributor: Modified by Telemetra, see MODIFICATIONS.md
import { Component } from '@angular/core';
import { BRAND } from '@shared/models/brand.models';

@Component({
    selector: 'tb-footer',
    templateUrl: './footer.component.html',
    styleUrls: ['./footer.component.scss'],
    standalone: false
})
export class FooterComponent {

  year = new Date().getFullYear();

  company = BRAND.company;

}

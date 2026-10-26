// SPDX-FileCopyrightText: Copyright The Thingsboard Authors
// SPDX-License-Identifier: Apache-2.0

// SPDX-FileContributor: Modified by Telemetra, see MODIFICATIONS.md
import { Component, Inject } from '@angular/core';
import { DialogComponent } from '@shared/components/dialog.component';
import { Store } from '@ngrx/store';
import { AppState } from '@core/core.state';
import { Router } from '@angular/router';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { AiModel } from '@shared/models/ai-model.models';
import { AiModelService } from '@core/http/ai-model.service';

export interface AIModelDialogData {
  AIModel?: AiModel;
}

@Component({
    selector: 'tb-check-connectivity-dialog',
    templateUrl: './check-connectivity-dialog.component.html',
    styleUrls: ['./check-connectivity-dialog.component.scss'],
    standalone: false
})
export class CheckConnectivityDialogComponent extends DialogComponent<CheckConnectivityDialogComponent> {

  showCheckSuccess = false;
  checkErrMsg = '';

  constructor(protected store: Store<AppState>,
              protected router: Router,
              protected dialogRef: MatDialogRef<CheckConnectivityDialogComponent>,
              @Inject(MAT_DIALOG_DATA) public data: AIModelDialogData,
              private aiModelService: AiModelService) {
    super(store, router, dialogRef);

    // TELEMETRA: the model is saved first and checked by ID with its stored configuration (A3-S17)
    if (this.data.AIModel?.id?.id) {
      this.aiModelService.checkSavedAiModel(this.data.AIModel.id.id, {
        ignoreErrors: true,
        ignoreLoading: true
      }).subscribe({
        next: (result) => {
          if (result.status === 'SUCCESS') {
            this.showCheckSuccess = true;
          } else {
            try {
              this.checkErrMsg = JSON.parse(result.errorDetails);
            } catch (e) {
              this.checkErrMsg = result.errorDetails;
            }
          }
        },
        error: err => this.checkErrMsg = err.error.message
      });
    }
  }

  cancel(): void {
    this.dialogRef.close(null);
  }
}

import { Component, input, model, output } from '@angular/core';
import { DialogModule } from 'primeng/dialog';
import { ButtonModule } from 'primeng/button';

@Component({
  selector: 'app-modal',
  imports: [DialogModule, ButtonModule],
  template: `
    <p-dialog
      [header]="title()"
      [visible]="visible()"
      (visibleChange)="visible.set($event)"
      (onHide)="closed.emit()"
      [modal]="true"
      [draggable]="false"
      [resizable]="false"
      [blockScroll]="true"
      [style]="{ width: width(), maxWidth: '95vw' }"
    >
      <ng-content />

      <ng-template #footer>
        <div class="modal-footer">
          <button pButton type="button" text severity="secondary"
                  class="modal-close" (click)="visible.set(false)">
            Zatvori
          </button>

          <ng-content select="[modalFooter]" />
        </div>
      </ng-template>
    </p-dialog>
  `,
  styles: `
    .modal-footer {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      width: 100%;
    }

    .modal-close {
      margin-inline-end: auto;
    }
  `
})
export class Modal {
  title = input('');
  width = input('50rem');
  visible = model(false);
  closed = output<void>();
}

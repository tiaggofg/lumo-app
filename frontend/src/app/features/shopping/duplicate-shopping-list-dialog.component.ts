import { Component, effect, input, model, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DuplicateShoppingListPayload } from '../../core/models/shopping.models';
import {
  ZButtonComponent,
  ZCheckboxComponent,
  ZDialogComponent,
  ZInputDirective,
} from '../../shared/ui';
import { MAX_LIST_TITLE_LENGTH, buildDuplicateTitle } from './shopping-list.utils';

@Component({
  selector: 'app-duplicate-shopping-list-dialog',
  standalone: true,
  imports: [FormsModule, ZDialogComponent, ZButtonComponent, ZInputDirective, ZCheckboxComponent],
  template: `
    <z-dialog
      header="Duplicar lista"
      [(visible)]="visible"
      widthClass="max-w-md"
    >
      <form class="space-y-4" (ngSubmit)="onSubmit()">
        <div class="space-y-1.5">
          <label
            for="duplicate-list-title"
            class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
          >
            Título da nova lista <span class="text-rose-500">*</span>
          </label>
          <input
            id="duplicate-list-title"
            name="title"
            type="text"
            zInput
            [attr.maxlength]="maxTitleLength"
            [ngModel]="title()"
            (ngModelChange)="title.set($event); errorMessage.set('')"
            (keydown.enter)="$event.preventDefault(); onSubmit()"
            data-testid="duplicate-list-title-input"
          />
          <p class="text-xs text-slate-500 dark:text-slate-400 text-right tabular-nums">
            {{ title().length }}/{{ maxTitleLength }}
          </p>
        </div>

        <label
          for="duplicate-keep-prices"
          class="flex items-start gap-3 p-3 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50/70 dark:bg-slate-950/40 cursor-pointer"
        >
          <z-checkbox
            inputId="duplicate-keep-prices"
            name="keepPrices"
            [ngModel]="keepPrices()"
            (ngModelChange)="keepPrices.set($event)"
            data-testid="duplicate-keep-prices-checkbox"
          />
          <span class="space-y-0.5 text-sm">
            <span class="block font-semibold text-slate-800 dark:text-slate-100">
              Manter preços
            </span>
            <span class="block text-xs text-slate-500 dark:text-slate-400">
              Todos os itens serão copiados desmarcados em uma nova lista ativa.
            </span>
          </span>
        </label>

        @if (errorMessage()) {
          <p
            class="text-sm font-medium text-rose-600 dark:text-rose-400"
            role="alert"
            data-testid="duplicate-list-form-error"
          >
            {{ errorMessage() }}
          </p>
        }
      </form>

      <div zDialogFooter class="flex items-center justify-end gap-2.5">
        <z-button
          label="Cancelar"
          variant="outline"
          [disabled]="submitting()"
          (buttonClick)="close()"
        />
        <z-button
          label="Duplicar"
          [loading]="submitting()"
          [disabled]="submitting()"
          data-testid="duplicate-list-submit-btn"
          (buttonClick)="onSubmit()"
        />
      </div>
    </z-dialog>
  `,
})
export class DuplicateShoppingListDialogComponent {
  readonly visible = model<boolean>(false);
  readonly sourceTitle = input<string>('');
  readonly submitting = input<boolean>(false);
  readonly submitted = output<DuplicateShoppingListPayload>();

  readonly title = signal<string>('');
  readonly keepPrices = signal<boolean>(true);
  readonly errorMessage = signal<string>('');

  readonly maxTitleLength = MAX_LIST_TITLE_LENGTH;

  constructor() {
    effect(() => {
      if (this.visible()) {
        this.title.set(buildDuplicateTitle(this.sourceTitle()));
        this.keepPrices.set(true);
        this.errorMessage.set('');
      }
    });
  }

  onSubmit(): void {
    const trimmedTitle = this.title().trim();
    if (!trimmedTitle) {
      this.errorMessage.set('Informe um título para a nova lista.');
      return;
    }
    if (trimmedTitle.length > this.maxTitleLength) {
      this.errorMessage.set(`O título deve ter no máximo ${this.maxTitleLength} caracteres.`);
      return;
    }
    this.errorMessage.set('');
    this.submitted.emit({
      title: trimmedTitle,
      keepPrices: this.keepPrices(),
    });
  }

  close(): void {
    this.visible.set(false);
  }
}

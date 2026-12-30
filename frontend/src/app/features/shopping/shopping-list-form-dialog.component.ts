import {
  Component,
  ElementRef,
  computed,
  effect,
  input,
  model,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ShoppingListPayload, ShoppingListSummary } from '../../core/models/shopping.models';
import {
  ZButtonComponent,
  ZDialogComponent,
  ZInputDirective,
  ZTextareaDirective,
} from '../../shared/ui';
import { MAX_LIST_NOTES_LENGTH, MAX_LIST_TITLE_LENGTH } from './shopping-list.utils';

@Component({
  selector: 'app-shopping-list-form-dialog',
  standalone: true,
  imports: [FormsModule, ZDialogComponent, ZButtonComponent, ZInputDirective, ZTextareaDirective],
  template: `
    <z-dialog
      [header]="header()"
      [(visible)]="visible"
      widthClass="max-w-md"
      mobileLayout="center"
    >
      <form class="space-y-3.5" autocomplete="off" (ngSubmit)="onSubmit()">
        <div class="space-y-1.5">
          <div class="flex items-baseline justify-between gap-2">
            <label
              for="shopping-list-title"
              class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Título da lista <span class="text-rose-500" aria-hidden="true">*</span>
            </label>
            <span class="text-xs text-slate-500 dark:text-slate-400 [font-variant-numeric:tabular-nums]">
              {{ title().length }}/{{ maxTitleLength }}
            </span>
          </div>
          <input
            #titleInput
            id="shopping-list-title"
            name="title"
            type="text"
            zInput
            autocomplete="off"
            autocapitalize="sentences"
            enterkeyhint="done"
            [attr.maxlength]="maxTitleLength"
            [attr.aria-required]="true"
            [attr.aria-invalid]="!!errorMessage()"
            [attr.aria-describedby]="errorMessage() ? 'shopping-list-form-error' : null"
            placeholder="Ex.: Mercado da semana, Casa nova…"
            [ngModel]="title()"
            (ngModelChange)="title.set($event); errorMessage.set('')"
            (keydown.enter)="$event.preventDefault(); onSubmit()"
            data-testid="shopping-list-title-input"
          />
        </div>

        <div class="space-y-1.5">
          <div class="flex items-baseline justify-between gap-2">
            <label
              for="shopping-list-notes"
              class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Observações <span class="text-slate-500 dark:text-slate-400 font-normal">(opcional)</span>
            </label>
            <span class="text-xs text-slate-500 dark:text-slate-400 [font-variant-numeric:tabular-nums]">
              {{ notes().length }}/{{ maxNotesLength }}
            </span>
          </div>
          <textarea
            id="shopping-list-notes"
            name="notes"
            rows="3"
            zTextarea
            autocomplete="off"
            autocapitalize="sentences"
            enterkeyhint="done"
            class="min-h-[80px] sm:min-h-[88px]"
            [attr.maxlength]="maxNotesLength"
            placeholder="Anotações gerais sobre a compra"
            [ngModel]="notes()"
            (ngModelChange)="notes.set($event); errorMessage.set('')"
            data-testid="shopping-list-notes-input"
          ></textarea>
        </div>

        @if (errorMessage()) {
          <p
            id="shopping-list-form-error"
            class="text-sm font-medium text-rose-600 dark:text-rose-400"
            role="alert"
            data-testid="shopping-list-form-error"
          >
            {{ errorMessage() }}
          </p>
        }
      </form>

      <div zDialogFooter class="flex items-center justify-end gap-2.5">
        <z-button
          label="Cancelar"
          variant="ghost"
          [disabled]="submitting()"
          (buttonClick)="close()"
        />
        <z-button
          [label]="submitLabel()"
          [loading]="submitting()"
          [disabled]="submitting()"
          data-testid="shopping-list-submit-btn"
          (buttonClick)="onSubmit()"
        />
      </div>
    </z-dialog>
  `,
})
export class ShoppingListFormDialogComponent {
  readonly visible = model<boolean>(false);
  readonly initialList = input<ShoppingListSummary | null>(null);
  readonly submitting = input<boolean>(false);
  readonly submitted = output<ShoppingListPayload>();

  private readonly titleInput = viewChild<ElementRef<HTMLInputElement>>('titleInput');

  readonly title = signal<string>('');
  readonly notes = signal<string>('');
  readonly errorMessage = signal<string>('');

  readonly maxTitleLength = MAX_LIST_TITLE_LENGTH;
  readonly maxNotesLength = MAX_LIST_NOTES_LENGTH;

  readonly header = computed(() => (this.initialList() ? 'Editar lista' : 'Nova lista'));
  readonly submitLabel = computed(() => (this.initialList() ? 'Salvar' : 'Criar lista'));

  constructor() {
    effect(() => {
      if (this.visible()) {
        const current = this.initialList();
        this.title.set(current?.title ?? '');
        this.notes.set(current?.notes ?? '');
        this.errorMessage.set('');
      }
    });
  }

  onSubmit(): void {
    const trimmedTitle = this.title().trim();
    const trimmedNotes = this.notes().trim();

    if (!trimmedTitle) {
      this.errorMessage.set('Informe um título para a lista.');
      this.titleInput()?.nativeElement.focus();
      return;
    }
    if (trimmedTitle.length > this.maxTitleLength) {
      this.errorMessage.set(`O título deve ter no máximo ${this.maxTitleLength} caracteres.`);
      return;
    }
    if (trimmedNotes.length > this.maxNotesLength) {
      this.errorMessage.set(
        `As observações devem ter no máximo ${this.maxNotesLength} caracteres.`
      );
      return;
    }

    this.errorMessage.set('');
    this.submitted.emit({
      title: trimmedTitle,
      notes: trimmedNotes ? trimmedNotes : null,
    });
  }

  close(): void {
    this.visible.set(false);
  }
}

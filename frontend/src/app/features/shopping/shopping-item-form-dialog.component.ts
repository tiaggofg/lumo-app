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
import {
  ShoppingItemPayload,
  ShoppingItemUnit,
  ShoppingListItem,
} from '../../core/models/shopping.models';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZButtonComponent,
  ZDialogComponent,
  ZInputDirective,
  ZInputNumberComponent,
  ZSelectComponent,
  ZTextareaDirective,
} from '../../shared/ui';
import {
  DEFAULT_SECTION_SUGGESTIONS,
  MAX_ITEM_NAME_LENGTH,
  MAX_ITEM_NOTES_LENGTH,
  MAX_ITEM_QUANTITY,
  MAX_ITEM_SECTION_LENGTH,
  MAX_ITEM_UNIT_PRICE,
  UNIT_OPTIONS,
  computeItemSubtotal,
  normalizeSectionKey,
} from './shopping-list.utils';

@Component({
  selector: 'app-shopping-item-form-dialog',
  standalone: true,
  imports: [
    FormsModule,
    BrlCurrencyPipe,
    ZDialogComponent,
    ZButtonComponent,
    ZInputDirective,
    ZInputNumberComponent,
    ZSelectComponent,
    ZTextareaDirective,
  ],
  template: `
    <z-dialog
      [header]="header()"
      [(visible)]="visible"
      widthClass="max-w-lg"
      mobileLayout="center"
    >
      <form class="space-y-3 sm:space-y-4" autocomplete="off" (ngSubmit)="onSubmit()">
        <div class="space-y-1">
          <label
            for="shopping-item-name"
            class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
          >
            Item <span class="text-rose-500" aria-hidden="true">*</span>
          </label>
          <input
            #nameInput
            id="shopping-item-name"
            name="name"
            type="text"
            zInput
            autocomplete="off"
            autocapitalize="sentences"
            enterkeyhint="done"
            [attr.maxlength]="maxNameLength"
            [attr.aria-required]="true"
            [attr.aria-invalid]="!!errorMessage()"
            [attr.aria-describedby]="errorMessage() ? 'shopping-item-form-error' : null"
            placeholder="Ex.: Queijo prato, Detergente…"
            [ngModel]="name()"
            (ngModelChange)="name.set($event); errorMessage.set('')"
            (keydown.enter)="$event.preventDefault(); onSubmit()"
            data-testid="item-name-input"
          />
        </div>

        <div class="grid grid-cols-12 gap-2.5 sm:gap-3">
          <div class="col-span-7 sm:col-span-4 space-y-1">
            <label
              for="shopping-item-quantity"
              class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Quantidade <span class="text-rose-500" aria-hidden="true">*</span>
            </label>
            <z-input-number
              inputId="shopping-item-quantity"
              name="quantity"
              mode="decimal"
              placeholder="1"
              [ngModel]="quantity()"
              (ngModelChange)="quantity.set($event); errorMessage.set('')"
              data-testid="item-quantity-input"
            />
          </div>

          <div class="col-span-5 sm:col-span-3 space-y-1">
            <label
              for="shopping-item-unit"
              class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Unidade
            </label>
            <z-select
              inputId="shopping-item-unit"
              name="unit"
              [options]="unitOptions"
              optionLabel="label"
              optionValue="value"
              [ngModel]="unit()"
              (ngModelChange)="unit.set($event)"
              data-testid="item-unit-select"
            />
          </div>

          <div class="col-span-7 sm:col-span-5 space-y-1">
            <label
              for="shopping-item-unit-price"
              class="block text-sm font-semibold text-slate-700 dark:text-slate-200 whitespace-nowrap"
            >
              Preço un. <span class="text-xs font-normal text-slate-500 dark:text-slate-400">(opcional)</span>
            </label>
            <z-input-number
              inputId="shopping-item-unit-price"
              name="unitPrice"
              mode="currency"
              [min]="0"
              [max]="maxUnitPrice"
              placeholder="0,00"
              [ngModel]="unitPrice()"
              (ngModelChange)="unitPrice.set($event); errorMessage.set('')"
              data-testid="item-unit-price-input"
            />
          </div>

          <div
            class="col-span-5 sm:col-span-12 flex flex-col sm:flex-row sm:items-center sm:justify-between justify-center px-3 py-1.5 sm:py-2 rounded-xl bg-indigo-50/70 dark:bg-indigo-950/40 border border-indigo-200/70 dark:border-indigo-900/60 min-h-[46px] self-end"
            data-testid="item-subtotal-preview"
          >
            <span class="text-[11px] sm:text-sm font-medium text-indigo-900/80 dark:text-indigo-200/80 leading-tight">
              Subtotal
            </span>
            <span class="text-sm sm:text-base font-bold font-mono tabular-nums text-indigo-700 dark:text-indigo-300 leading-tight truncate">
              @if (liveSubtotal(); as sub) {
                {{ sub | brlCurrency }}
              } @else if (liveSubtotal() === 0) {
                {{ 0 | brlCurrency }}
              } @else {
                —
              }
            </span>
          </div>
        </div>

        <div class="space-y-1.5">
          <label
            for="shopping-item-section"
            class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
          >
            Seção / Grupo <span class="text-slate-500 dark:text-slate-400 font-normal">(opcional)</span>
          </label>
          <div class="relative flex items-center">
            <input
              id="shopping-item-section"
              name="section"
              type="text"
              zInput
              autocomplete="off"
              autocapitalize="sentences"
              enterkeyhint="done"
              [attr.maxlength]="maxSectionLength"
              placeholder="Ex.: Hortifruti, Quarto, Viagem…"
              class="pr-11"
              [ngModel]="section()"
              (ngModelChange)="section.set($event); errorMessage.set('')"
              data-testid="item-section-input"
            />
            @if (section().trim()) {
              <button
                type="button"
                (click)="clearSection()"
                aria-label="Limpar seção"
                data-testid="item-section-clear"
                class="absolute right-1 min-w-10 min-h-10 flex items-center justify-center rounded-lg text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-200/60 dark:hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 cursor-pointer"
              >
                <i class="pi pi-times text-xs" aria-hidden="true"></i>
              </button>
            }
          </div>

          <div
            class="flex flex-nowrap sm:flex-wrap overflow-x-auto sm:overflow-visible gap-2 py-0.5 -mx-4 px-4 sm:mx-0 sm:px-0 snap-x scroll-px-4 sm:scroll-px-0 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
            aria-label="Sugestões de seção"
            data-testid="item-section-chips"
          >
            @for (suggestion of sectionSuggestions(); track suggestion) {
              <button
                type="button"
                (click)="selectSection(suggestion)"
                [attr.aria-pressed]="isSectionSelected(suggestion)"
                [attr.data-testid]="'section-chip-' + suggestion"
                [class]="
                  isSectionSelected(suggestion)
                    ? 'bg-indigo-600 text-white border-indigo-600 shadow-xs'
                    : 'bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-200 border-slate-200 dark:border-slate-700 hover:border-indigo-400 dark:hover:border-indigo-500'
                "
                class="snap-start shrink-0 whitespace-nowrap min-h-9 sm:min-h-0 px-3 sm:px-2.5 py-1.5 sm:py-1 rounded-full text-xs font-semibold border transition-colors cursor-pointer focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40"
              >
                {{ suggestion }}
              </button>
            }
          </div>
        </div>

        <div class="space-y-1">
          <div class="flex items-baseline justify-between gap-2">
            <label
              for="shopping-item-notes"
              class="block text-sm font-semibold text-slate-700 dark:text-slate-200"
            >
              Observação <span class="text-slate-500 dark:text-slate-400 font-normal">(opcional)</span>
            </label>
            <span class="text-xs text-slate-500 dark:text-slate-400 [font-variant-numeric:tabular-nums]">
              {{ notes().length }}/{{ maxNotesLength }}
            </span>
          </div>
          <textarea
            id="shopping-item-notes"
            name="notes"
            rows="2"
            zTextarea
            autocomplete="off"
            autocapitalize="sentences"
            enterkeyhint="done"
            class="min-h-[64px]"
            [attr.maxlength]="maxNotesLength"
            placeholder="Marca preferida, tamanho, maturação…"
            [ngModel]="notes()"
            (ngModelChange)="notes.set($event); errorMessage.set('')"
            data-testid="item-notes-input"
          ></textarea>
        </div>

        @if (errorMessage()) {
          <p
            id="shopping-item-form-error"
            class="text-sm font-medium text-rose-600 dark:text-rose-400"
            role="alert"
            data-testid="item-form-error"
          >
            {{ errorMessage() }}
          </p>
        }

        @if (item(); as currentItem) {
          <div class="pt-2 border-t border-slate-100 dark:border-slate-800 flex justify-start">
            <z-button
              label="Excluir item"
              icon="pi pi-trash"
              variant="destructive-ghost"
              size="sm"
              styleClass="min-h-10 sm:min-h-0 px-2.5"
              [disabled]="submitting()"
              data-testid="item-delete-btn"
              (buttonClick)="onDelete(currentItem)"
            />
          </div>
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
          label="Salvar"
          [loading]="submitting()"
          [disabled]="submitting()"
          data-testid="item-save-btn"
          (buttonClick)="onSubmit()"
        />
      </div>
    </z-dialog>
  `,
})
export class ShoppingItemFormDialogComponent {
  readonly visible = model<boolean>(false);
  readonly item = input<ShoppingListItem | null>(null);
  readonly sectionSuggestions = input<readonly string[]>(DEFAULT_SECTION_SUGGESTIONS);
  readonly submitting = input<boolean>(false);

  readonly saved = output<ShoppingItemPayload>();
  readonly deleted = output<ShoppingListItem>();

  private readonly nameInput = viewChild<ElementRef<HTMLInputElement>>('nameInput');

  readonly name = signal<string>('');
  readonly quantity = signal<number | null>(1);
  readonly unit = signal<ShoppingItemUnit>('UN');
  readonly section = signal<string>('');
  readonly unitPrice = signal<number | null>(null);
  readonly notes = signal<string>('');
  readonly errorMessage = signal<string>('');

  readonly unitOptions = UNIT_OPTIONS;
  readonly maxNameLength = MAX_ITEM_NAME_LENGTH;
  readonly maxSectionLength = MAX_ITEM_SECTION_LENGTH;
  readonly maxNotesLength = MAX_ITEM_NOTES_LENGTH;
  readonly maxQuantity = MAX_ITEM_QUANTITY;
  readonly maxUnitPrice = MAX_ITEM_UNIT_PRICE;

  readonly header = computed(() => (this.item() ? 'Editar item' : 'Novo item'));

  readonly liveSubtotal = computed<number | null>(() => {
    const qty = this.quantity();
    const price = this.unitPrice();
    if (
      qty === null ||
      !Number.isFinite(qty) ||
      qty <= 0 ||
      price === null ||
      !Number.isFinite(price) ||
      price < 0
    ) {
      return null;
    }
    return computeItemSubtotal(qty, price);
  });

  constructor() {
    effect(() => {
      if (this.visible()) {
        const current = this.item();
        this.name.set(current?.name ?? '');
        this.quantity.set(current?.quantity ?? 1);
        this.unit.set(current?.unit ?? 'UN');
        this.section.set(current?.section ?? '');
        this.unitPrice.set(current?.unitPrice ?? null);
        this.notes.set(current?.notes ?? '');
        this.errorMessage.set('');
      }
    });
  }

  selectSection(suggestion: string): void {
    this.section.set(suggestion);
    this.errorMessage.set('');
  }

  clearSection(): void {
    this.section.set('');
    this.errorMessage.set('');
  }

  isSectionSelected(suggestion: string): boolean {
    const current = this.section().trim();
    if (!current) {
      return false;
    }
    return normalizeSectionKey(current) === normalizeSectionKey(suggestion);
  }

  onSubmit(): void {
    const trimmedName = this.name().trim();
    const qty = this.quantity();
    const trimmedSection = this.section().trim();
    const price = this.unitPrice();
    const trimmedNotes = this.notes().trim();

    if (!trimmedName) {
      this.errorMessage.set('Informe o nome do item.');
      this.nameInput()?.nativeElement.focus();
      return;
    }
    if (trimmedName.length > this.maxNameLength) {
      this.errorMessage.set(`O nome deve ter no máximo ${this.maxNameLength} caracteres.`);
      return;
    }
    if (qty === null || !Number.isFinite(qty) || qty <= 0 || qty > this.maxQuantity) {
      this.errorMessage.set(`Informe uma quantidade entre 0,001 e ${this.maxQuantity}.`);
      return;
    }
    if (!hasAtMostDecimals(qty, 3)) {
      this.errorMessage.set('A quantidade permite no máximo 3 casas decimais.');
      return;
    }
    if (trimmedSection.length > this.maxSectionLength) {
      this.errorMessage.set(`A seção deve ter no máximo ${this.maxSectionLength} caracteres.`);
      return;
    }
    if (price !== null && (!Number.isFinite(price) || price < 0 || price > this.maxUnitPrice)) {
      this.errorMessage.set('Informe um preço unitário válido.');
      return;
    }
    if (price !== null && !hasAtMostDecimals(price, 2)) {
      this.errorMessage.set('O preço unitário permite no máximo 2 casas decimais.');
      return;
    }
    if (trimmedNotes.length > this.maxNotesLength) {
      this.errorMessage.set(`A observação deve ter no máximo ${this.maxNotesLength} caracteres.`);
      return;
    }

    this.errorMessage.set('');
    this.saved.emit({
      name: trimmedName,
      quantity: qty,
      unit: this.unit(),
      section: trimmedSection ? trimmedSection : null,
      unitPrice: price,
      notes: trimmedNotes ? trimmedNotes : null,
    });
  }

  onDelete(currentItem: ShoppingListItem): void {
    this.deleted.emit(currentItem);
  }

  close(): void {
    this.visible.set(false);
  }
}

function hasAtMostDecimals(value: number, maxDecimals: number): boolean {
  const text = value.toString().toLowerCase();
  if (text.includes('e')) {
    const scaled = Math.abs(value) * 10 ** maxDecimals;
    return Math.abs(scaled - Math.round(scaled)) < 1e-9;
  }
  const dotIndex = text.indexOf('.');
  return dotIndex === -1 || text.length - dotIndex - 1 <= maxDecimals;
}

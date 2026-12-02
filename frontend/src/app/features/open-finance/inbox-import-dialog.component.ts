import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ZButtonComponent,
  ZDatePickerComponent,
  ZDialogComponent,
  ZInputDirective,
  ZInputNumberComponent,
  ZMonthPickerComponent,
  ZSelectComponent,
} from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { InboxItemView, TransactionStatus, TransactionType } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

@Component({
  selector: 'app-inbox-import-dialog',
  standalone: true,
  imports: [
    FormsModule,
    ZButtonComponent,
    ZDatePickerComponent,
    ZDialogComponent,
    ZInputDirective,
    ZInputNumberComponent,
    ZMonthPickerComponent,
    ZSelectComponent,
  ],
  template: `
    <z-dialog
      header="Importar para o Orçamento"
      [visible]="item() !== null"
      (visibleChange)="onVisibleChange($event)"
      widthClass="max-w-lg"
    >
      @if (item(); as current) {
        <form class="space-y-4" (ngSubmit)="submit()" data-testid="inbox-import-dialog">
          @if (!current.targetBudgetExists) {
            <div
              data-testid="auto-budget-notice"
              class="rounded-xl border border-indigo-200 dark:border-indigo-900 bg-indigo-50/70 dark:bg-indigo-950/40 p-3 text-xs text-indigo-800 dark:text-indigo-200 flex items-start gap-2"
            >
              <i class="pi pi-info-circle mt-0.5 shrink-0" aria-hidden="true"></i>
              <span>
                O orçamento mensal de <strong>{{ formCompetenceMonth }}</strong> ainda não existe e será criado automaticamente (com suas recorrências elegíveis) ao confirmar.
              </span>
            </div>
          }

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label for="imp-month" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Mês de competência *
              </label>
              <z-month-picker
                inputId="imp-month"
                name="competenceMonth"
                [(ngModel)]="formCompetenceMonth"
              />
            </div>

            <div>
              <label for="imp-type" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Tipo *
              </label>
              <z-select
                inputId="imp-type"
                name="type"
                [options]="typeOptions"
                [ngModel]="formType()"
                (ngModelChange)="onTypeChange($event)"
              />
            </div>
          </div>

          <div>
            <label for="imp-desc" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Descrição *
            </label>
            <input
              id="imp-desc"
              zInput
              type="text"
              name="description"
              maxlength="140"
              [(ngModel)]="formDescription"
              required
            />
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label for="imp-amount" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Valor *
              </label>
              <z-input-number
                inputId="imp-amount"
                name="amount"
                mode="currency"
                currency="BRL"
                locale="pt-BR"
                [min]="0.01"
                [(ngModel)]="formAmount"
              />
            </div>

            <div>
              <label for="imp-status" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Status *
              </label>
              <z-select
                inputId="imp-status"
                name="status"
                [options]="statusOptions()"
                [ngModel]="formStatus()"
                (ngModelChange)="formStatus.set($event)"
              />
            </div>
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label for="imp-due-date" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Data / Vencimento
              </label>
              <z-date-picker inputId="imp-due-date" name="dueDate" [(ngModel)]="formDueDate" />
            </div>

            @if (formStatus() === 'SETTLED') {
              <div>
                <label for="imp-payment-date" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                  Data de pagamento
                </label>
                <z-date-picker inputId="imp-payment-date" name="paymentDate" [(ngModel)]="formPaymentDate" />
              </div>
            }
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label for="imp-category" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Categoria
              </label>
              <z-select
                inputId="imp-category"
                name="categoryId"
                [options]="categoryOptions()"
                [searchable]="true"
                [showClear]="true"
                placeholder="Sem categoria"
                [(ngModel)]="formCategoryId"
              />
            </div>

            <div>
              <label for="imp-beneficiary" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Beneficiário
              </label>
              <z-select
                inputId="imp-beneficiary"
                name="beneficiaryId"
                [options]="beneficiaryOptions()"
                [showClear]="true"
                placeholder="Sem beneficiário"
                [(ngModel)]="formBeneficiaryId"
              />
            </div>
          </div>

          @if (formType() === 'INCOME') {
            <div data-testid="import-origin-field">
              <label for="imp-origin" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
                Origem (opcional)
              </label>
              <z-select
                inputId="imp-origin"
                name="originId"
                [options]="beneficiaryOptions()"
                [showClear]="true"
                placeholder="De quem veio esta receita?"
                [(ngModel)]="formOriginId"
              />
            </div>
          }

          <div class="flex justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
            <z-button label="Cancelar" variant="outline" (buttonClick)="closed.emit()" />
            <z-button
              type="submit"
              label="Confirmar importação"
              [loading]="submitting()"
              data-testid="confirm-import-btn"
            />
          </div>
        </form>
      }
    </z-dialog>
  `,
})
export class InboxImportDialogComponent {
  private readonly store = inject(OpenFinanceStoreService);
  private readonly catalogStore = inject(CatalogStoreService);

  readonly item = input<InboxItemView | null>(null);
  readonly closed = output<void>();
  readonly imported = output<void>();

  readonly submitting = signal(false);
  readonly formType = signal<TransactionType>('EXPENSE');
  readonly formStatus = signal<TransactionStatus>('SETTLED');

  formCompetenceMonth = '';
  formDescription = '';
  formAmount: number | null = null;
  formDueDate: string | null = null;
  formPaymentDate: string | null = null;
  formCategoryId: string | null = null;
  formBeneficiaryId: string | null = null;
  formOriginId: string | null = null;

  readonly typeOptions = [
    { label: 'Despesa', value: 'EXPENSE' },
    { label: 'Receita', value: 'INCOME' },
  ];

  readonly statusOptions = computed(() => [
    { label: 'Estimado', value: 'ESTIMATED' },
    { label: 'Pendente', value: 'PENDING' },
    { label: this.formType() === 'INCOME' ? 'Recebido' : 'Pago', value: 'SETTLED' },
  ]);

  readonly categoryOptions = computed(() =>
    this.catalogStore
      .categories()
      .filter((c) => c.active && c.type === this.formType())
      .map((c) => ({ label: c.name, value: c.id }))
  );

  readonly beneficiaryOptions = computed(() =>
    this.catalogStore
      .beneficiaries()
      .filter((b) => b.active)
      .map((b) => ({ label: b.name, value: b.id }))
  );

  constructor() {
    effect(() => {
      const current = this.item();
      if (!current) {
        return;
      }
      if (this.catalogStore.categories().length === 0) {
        void this.catalogStore.loadAll();
      }
      this.formCompetenceMonth = current.competenceMonth;
      this.formType.set(current.transactionType);
      this.formDescription = current.suggestedDescription;
      this.formAmount = current.amount;
      this.formStatus.set(current.suggestedStatus);
      this.formDueDate = current.referenceDate;
      this.formPaymentDate = current.suggestedStatus === 'SETTLED' ? current.referenceDate : null;
      this.formCategoryId = current.suggestedCategoryId;
      this.formBeneficiaryId = current.suggestedBeneficiaryId;
      this.formOriginId = null;
    });
  }

  onTypeChange(type: TransactionType): void {
    this.formType.set(type);
    if (type !== 'INCOME') {
      this.formOriginId = null;
    }
    this.formCategoryId = null;
  }

  onVisibleChange(visible: boolean): void {
    if (!visible) {
      this.closed.emit();
    }
  }

  async submit(): Promise<void> {
    const current = this.item();
    if (!current || !this.formDescription.trim() || !this.formAmount || this.formAmount <= 0) {
      return;
    }
    this.submitting.set(true);
    try {
      await this.store.importInboxItem(current.sourceType, current.id, {
        competenceMonth: this.formCompetenceMonth,
        type: this.formType(),
        description: this.formDescription.trim(),
        amount: this.formAmount,
        status: this.formStatus(),
        dueDate: this.formDueDate,
        paymentDate: this.formStatus() === 'SETTLED' ? this.formPaymentDate : null,
        categoryId: this.formCategoryId,
        beneficiaryId: this.formBeneficiaryId,
        originId: this.formType() === 'INCOME' ? this.formOriginId : null,
        notes: null,
      });
      this.imported.emit();
      this.closed.emit();
    } catch {
      // Error toast shown by store
    } finally {
      this.submitting.set(false);
    }
  }
}

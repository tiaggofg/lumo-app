import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  Transaction,
  TransactionPayload,
  TransactionStatus,
  TransactionType,
} from '../../core/models/api.models';
import {
  ZButtonComponent,
  ZDatePickerComponent,
  ZDialogComponent,
  ZInputDirective,
  ZInputNumberComponent,
  ZSelectComponent,
  ZTextareaDirective,
} from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';

@Component({
  selector: 'app-transaction-form-drawer',
  standalone: true,
  imports: [
    FormsModule,
    ZButtonComponent,
    ZDatePickerComponent,
    ZDialogComponent,
    ZInputNumberComponent,
    ZInputDirective,
    ZSelectComponent,
    ZTextareaDirective,
  ],
  template: `
    <z-dialog
      [header]="transaction() ? 'Editar Lançamento' : 'Novo Lançamento'"
      [visible]="visible()"
      (visibleChange)="visibleChange.emit($event)"
      widthClass="max-w-lg"
    >
      <div class="space-y-4 pt-1">
        <div class="grid grid-cols-2 gap-3">
          <div class="flex flex-col gap-1.5">
            <label for="txn-type" class="text-sm font-medium">Tipo</label>
            <z-select
              inputId="txn-type"
              [(ngModel)]="form.type"
              (ngModelChange)="onTypeChange($event)"
              [options]="typeOptions"
              optionLabel="label"
              optionValue="value"
              styleClass="w-full"
            />
          </div>

          <div class="flex flex-col gap-1.5">
            <label for="txn-status" class="text-sm font-medium">Status</label>
            <z-select
              inputId="txn-status"
              [(ngModel)]="form.status"
              [options]="statusOptions()"
              optionLabel="label"
              optionValue="value"
              styleClass="w-full"
            />
          </div>
        </div>

        <div class="flex flex-col gap-1.5">
          <label for="txn-desc" class="text-sm font-medium">Descrição</label>
          <input
            id="txn-desc"
            data-testid="txn-description-input"
            zInput
            [(ngModel)]="form.description"
            maxlength="140"
            placeholder="Ex.: Aluguel, Salário, Cartão Nubank"
          />
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div class="flex flex-col gap-1.5">
            <label for="txn-amount" class="text-sm font-medium">Valor (R$)</label>
            <z-input-number
              inputId="txn-amount"
              data-testid="txn-amount-input"
              [(ngModel)]="form.amount"
              mode="currency"
              currency="BRL"
              locale="pt-BR"
              [min]="0.01"
              styleClass="w-full"
            />
          </div>

          <div class="flex flex-col gap-1.5">
            <label for="txn-due" class="text-sm font-medium">Vencimento (opcional)</label>
            <z-date-picker
              inputId="txn-due"
              data-testid="txn-due-date-picker"
              [(ngModel)]="form.dueDate"
              placeholder="Selecione uma data"
              [showClear]="true"
              styleClass="w-full"
            />
          </div>
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div class="flex flex-col gap-1.5">
            <label for="txn-category" class="text-sm font-medium">Categoria</label>
            <z-select
              inputId="txn-category"
              [(ngModel)]="form.categoryId"
              [options]="availableCategories()"
              optionLabel="name"
              optionValue="id"
              placeholder="Selecione"
              [showClear]="true"
              [searchable]="true"
              searchPlaceholder="Buscar categoria..."
              styleClass="w-full"
            />
          </div>

          <div class="flex flex-col gap-1.5">
            <label for="txn-beneficiary" class="text-sm font-medium" data-testid="txn-beneficiary-label">
              Beneficiário
            </label>
            <z-select
              inputId="txn-beneficiary"
              [(ngModel)]="form.beneficiaryId"
              [options]="availableBeneficiaries()"
              optionLabel="name"
              optionValue="id"
              [placeholder]="beneficiaryPlaceholder()"
              [showClear]="true"
              [searchable]="true"
              searchPlaceholder="Buscar beneficiário..."
              styleClass="w-full"
            />
          </div>
        </div>

        @if (selectedType() === 'INCOME') {
          <div class="flex flex-col gap-1.5" data-testid="txn-origin-field">
            <label for="txn-origin" class="text-sm font-medium" data-testid="txn-origin-label">
              Origem
            </label>
            <z-select
              inputId="txn-origin"
              [(ngModel)]="form.originId"
              [options]="availableOrigins()"
              optionLabel="name"
              optionValue="id"
              placeholder="De quem / de onde vem?"
              [showClear]="true"
              [searchable]="true"
              searchPlaceholder="Buscar origem..."
              styleClass="w-full"
            />
          </div>
        }

        <div class="flex flex-col gap-1.5">
          <label for="txn-notes" class="text-sm font-medium">Observações</label>
          <textarea
            id="txn-notes"
            zTextarea
            [(ngModel)]="form.notes"
            rows="2"
            maxlength="500"
            placeholder="Anotações livres (ex.: detalhes da fatura)"
          ></textarea>
        </div>
      </div>

      <ng-template #footer>
        <div class="flex justify-end gap-2">
          <z-button label="Cancelar" variant="ghost" (buttonClick)="visibleChange.emit(false)" />
          <z-button
            label="Salvar"
            data-testid="txn-save-btn"
            [disabled]="!isValid()"
            (buttonClick)="submit()"
          />
        </div>
      </ng-template>
    </z-dialog>
  `,
})
export class TransactionFormDrawerComponent {
  private readonly catalogStore = inject(CatalogStoreService);

  readonly visible = input<boolean>(false);
  readonly transaction = input<Transaction | null>(null);

  readonly visibleChange = output<boolean>();
  readonly saved = output<TransactionPayload>();

  form: {
    type: TransactionType;
    description: string;
    amount: number | null;
    status: TransactionStatus;
    dueDate: string;
    notes: string;
    categoryId: string | null;
    beneficiaryId: string | null;
    originId: string | null;
  } = this.emptyForm();

  readonly selectedType = signal<TransactionType>('EXPENSE');

  readonly typeOptions = [
    { label: 'Despesa', value: 'EXPENSE' as TransactionType },
    { label: 'Receita', value: 'INCOME' as TransactionType },
  ];

  readonly beneficiaryPlaceholder = computed(() =>
    this.selectedType() === 'INCOME' ? 'Quem recebe?' : 'Selecione'
  );

  readonly availableCategories = computed(() => {
    const type = this.selectedType();
    const base =
      type === 'INCOME'
        ? this.catalogStore.activeIncomeCategories()
        : this.catalogStore.activeExpenseCategories();
    const editing = this.transaction();
    if (editing?.categoryId && !base.some((c) => c.id === editing.categoryId)) {
      const existing = this.catalogStore.categories().find((c) => c.id === editing.categoryId);
      if (existing && existing.type === type) {
        return [existing, ...base];
      }
    }
    return base;
  });

  readonly availableBeneficiaries = computed(() => {
    const base = this.catalogStore.activeBeneficiaries();
    const editing = this.transaction();
    if (editing?.beneficiaryId && !base.some((b) => b.id === editing.beneficiaryId)) {
      const existing = this.catalogStore
        .beneficiaries()
        .find((b) => b.id === editing.beneficiaryId);
      if (existing) {
        return [existing, ...base];
      }
    }
    return base;
  });

  readonly availableOrigins = computed(() => {
    const base = this.catalogStore.activeBeneficiaries();
    const editing = this.transaction();
    if (editing?.originId && !base.some((b) => b.id === editing.originId)) {
      const existing = this.catalogStore
        .beneficiaries()
        .find((b) => b.id === editing.originId);
      if (existing) {
        return [existing, ...base];
      }
    }
    return base;
  });

  readonly statusOptions = computed(() => [
    { label: 'Estimado', value: 'ESTIMATED' as TransactionStatus },
    { label: 'Pendente', value: 'PENDING' as TransactionStatus },
    {
      label: this.selectedType() === 'INCOME' ? 'Recebido' : 'Pago',
      value: 'SETTLED' as TransactionStatus,
    },
  ]);

  constructor() {
    effect(() => {
      if (!this.visible()) return;
      const txn = this.transaction();
      if (txn) {
        this.form = {
          type: txn.type,
          description: txn.description,
          amount: txn.amount,
          status: txn.status,
          dueDate: txn.dueDate ?? '',
          notes: txn.notes ?? '',
          categoryId: txn.categoryId,
          beneficiaryId: txn.beneficiaryId,
          originId: txn.type === 'INCOME' ? (txn.originId ?? null) : null,
        };
      } else {
        this.form = this.emptyForm();
      }
      this.selectedType.set(this.form.type);
    });
  }

  onTypeChange(nextType?: TransactionType): void {
    if (nextType) {
      this.form.type = nextType;
    }
    this.selectedType.set(this.form.type);
    this.form.categoryId = null;
    if (this.form.type !== 'INCOME') {
      this.form.originId = null;
    }
  }

  isValid(): boolean {
    return this.form.description.trim().length > 0 && this.form.amount !== null && this.form.amount > 0;
  }

  submit(): void {
    if (!this.isValid() || this.form.amount === null) return;
    this.saved.emit({
      type: this.form.type,
      description: this.form.description.trim(),
      amount: this.form.amount,
      status: this.form.status,
      dueDate: this.form.dueDate || null,
      notes: this.form.notes.trim() || null,
      categoryId: this.form.categoryId,
      beneficiaryId: this.form.beneficiaryId,
      originId: this.form.type === 'INCOME' ? this.form.originId : null,
    });
  }

  private emptyForm() {
    return {
      type: 'EXPENSE' as TransactionType,
      description: '',
      amount: null as number | null,
      status: 'PENDING' as TransactionStatus,
      dueDate: '',
      notes: '',
      categoryId: null as string | null,
      beneficiaryId: null as string | null,
      originId: null as string | null,
    };
  }
}

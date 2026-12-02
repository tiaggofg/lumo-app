import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZDialogComponent,
  ZInputDirective,
  ZSelectComponent,
} from '../../shared/ui';
import { CreditCardBillStatus } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

@Component({
  selector: 'app-credit-card-detail-drawer',
  standalone: true,
  imports: [
    BrlCurrencyPipe,
    DatePipe,
    FormsModule,
    RouterLink,
    ZBadgeComponent,
    ZButtonComponent,
    ZDialogComponent,
    ZInputDirective,
    ZSelectComponent,
  ],
  template: `
    <z-dialog
      [header]="dialogTitle()"
      [visible]="accountId() !== null"
      (visibleChange)="onVisibleChange($event)"
      widthClass="max-w-3xl"
    >
      <div class="space-y-4" data-testid="credit-card-detail-drawer">
        @if (store.loadingCardDetail() && !store.selectedCardDetail()) {
          <div class="py-10 text-center text-slate-500">
            <i class="pi pi-spin pi-spinner text-2xl mb-2" aria-hidden="true"></i>
            <p class="text-sm">Carregando faturas e compras...</p>
          </div>
        } @else if (store.cardDetailError()) {
          <div class="rounded-xl border border-rose-200 dark:border-rose-900 bg-rose-50/70 dark:bg-rose-950/30 p-4 flex items-center justify-between gap-3">
            <span class="text-sm text-rose-700 dark:text-rose-300">{{ store.cardDetailError() }}</span>
            <z-button label="Tentar novamente" variant="outline" size="sm" (buttonClick)="reload()" />
          </div>
        } @else if (store.selectedCardDetail(); as detail) {
          <!-- Bill selector + search -->
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label for="card-bill-select" class="block text-xs font-semibold uppercase tracking-wide text-slate-500 mb-1">
                Fatura
              </label>
              <z-select
                inputId="card-bill-select"
                [options]="billOptions()"
                [ngModel]="selectedBillId()"
                (ngModelChange)="onBillChange($event)"
                placeholder="Selecione uma fatura"
              />
            </div>

            <div>
              <label for="card-purchase-search" class="block text-xs font-semibold uppercase tracking-wide text-slate-500 mb-1">
                Buscar compra
              </label>
              <input
                id="card-purchase-search"
                zInput
                type="search"
                placeholder="Descrição ou estabelecimento..."
                data-testid="card-purchase-search-input"
                [ngModel]="searchTerm()"
                (ngModelChange)="onSearchChange($event)"
              />
            </div>
          </div>

          <!-- Selected Bill Summary -->
          @if (detail.selectedBill; as bill) {
            <div class="rounded-xl bg-slate-50 dark:bg-slate-950/60 border border-slate-200/80 dark:border-slate-800 p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
              <div class="space-y-1">
                <div class="flex flex-wrap items-center gap-2">
                  <z-badge [label]="billStatusLabel(bill.status)" [variant]="billStatusVariant(bill.status)" />
                  <span class="text-xs text-slate-500 dark:text-slate-400">
                    Vencimento: {{ bill.dueDate | date: 'dd/MM/yyyy' }}
                  </span>
                </div>
                <p class="text-xl font-extrabold font-mono text-slate-900 dark:text-slate-100">
                  {{ bill.totalAmount | brlCurrency }}
                </p>
              </div>

              <div class="flex flex-col sm:items-end gap-1.5">
                <span class="text-xs text-slate-500 dark:text-slate-400">
                  Total filtrado:
                  <strong class="font-mono text-slate-900 dark:text-slate-100" data-testid="card-filtered-total">
                    {{ detail.filteredPurchasesTotal | brlCurrency }}
                  </strong>
                </span>
                @if (bill.linkedBudgetId) {
                  <a
                    [routerLink]="['/budgets', bill.linkedBudgetId]"
                    (click)="closed.emit()"
                    class="inline-flex items-center gap-1.5 text-xs font-semibold text-indigo-600 dark:text-indigo-400 hover:underline"
                  >
                    <i class="pi pi-external-link text-[11px]" aria-hidden="true"></i>
                    Ver no orçamento {{ bill.linkedCompetenceMonth }}
                  </a>
                }
              </div>
            </div>

            <!-- Purchases List (Desktop Table / Mobile Cards) -->
            @if (detail.purchases.length === 0) {
              <p class="py-6 text-center text-sm text-slate-500 dark:text-slate-400">
                Nenhuma compra encontrada para esta fatura.
              </p>
            } @else {
              <div class="hidden sm:block overflow-x-auto rounded-xl border border-slate-200/80 dark:border-slate-800">
                <table class="w-full text-left border-collapse">
                  <thead class="bg-slate-50 dark:bg-slate-950/60 text-xs uppercase text-slate-500">
                    <tr>
                      <th class="px-3.5 py-2.5 font-semibold">Data</th>
                      <th class="px-3.5 py-2.5 font-semibold">Descrição</th>
                      <th class="px-3.5 py-2.5 font-semibold">Categoria</th>
                      <th class="px-3.5 py-2.5 font-semibold text-right">Valor</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-slate-100 dark:divide-slate-800 text-sm">
                    @for (p of detail.purchases; track p.id) {
                      <tr>
                        <td class="px-3.5 py-2.5 whitespace-nowrap text-slate-500">
                          {{ p.transactionDate | date: 'dd/MM/yyyy' }}
                        </td>
                        <td class="px-3.5 py-2.5">
                          <div class="font-medium text-slate-900 dark:text-slate-100">{{ p.description }}</div>
                          @if (p.installmentNumber && p.totalInstallments) {
                            <z-badge
                              [label]="p.installmentNumber + '/' + p.totalInstallments"
                              variant="default"
                              styleClass="mt-1"
                            />
                          }
                        </td>
                        <td class="px-3.5 py-2.5 text-xs text-slate-500">
                          {{ p.pluggyCategoryName || '—' }}
                        </td>
                        <td class="px-3.5 py-2.5 text-right font-mono font-semibold whitespace-nowrap text-slate-900 dark:text-slate-100">
                          {{ p.amount | brlCurrency }}
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>

              <div class="sm:hidden space-y-2.5">
                @for (p of detail.purchases; track p.id) {
                  <div class="rounded-xl border border-slate-200/80 dark:border-slate-800 p-3 space-y-1">
                    <div class="flex items-start justify-between gap-2">
                      <span class="font-medium text-sm text-slate-900 dark:text-slate-100">{{ p.description }}</span>
                      <span class="font-mono font-semibold text-sm shrink-0">
                        {{ p.amount | brlCurrency }}
                      </span>
                    </div>
                    <div class="flex flex-wrap items-center gap-2 text-xs text-slate-500">
                      <span>{{ p.transactionDate | date: 'dd/MM/yyyy' }}</span>
                      @if (p.pluggyCategoryName) {
                        <span>· {{ p.pluggyCategoryName }}</span>
                      }
                      @if (p.installmentNumber && p.totalInstallments) {
                        <z-badge [label]="p.installmentNumber + '/' + p.totalInstallments" variant="default" />
                      }
                    </div>
                  </div>
                }
              </div>
            }
          } @else {
            <p class="py-6 text-center text-sm text-slate-500">Nenhuma fatura sincronizada para este cartão.</p>
          }
        }
      </div>
    </z-dialog>
  `,
})
export class CreditCardDetailDrawerComponent {
  readonly store = inject(OpenFinanceStoreService);

  readonly accountId = input<string | null>(null);
  readonly closed = output<void>();

  readonly selectedBillId = signal<string | null>(null);
  readonly searchTerm = signal('');

  readonly dialogTitle = computed(() => {
    const card = this.store.selectedCardDetail()?.card;
    return card ? `${card.institutionName} · ${card.displayName}` : 'Faturas do Cartão';
  });

  readonly billOptions = computed(() =>
    (this.store.selectedCardDetail()?.bills ?? []).map((b) => ({
      label: `${this.billStatusLabel(b.status)} · Venc. ${b.dueDate} (${b.totalAmount.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' })})`,
      value: b.id,
    }))
  );

  constructor() {
    effect(() => {
      const detail = this.store.selectedCardDetail();
      if (detail?.selectedBill) {
        this.selectedBillId.set(detail.selectedBill.id);
      }
    });
  }

  onVisibleChange(visible: boolean): void {
    if (!visible) {
      this.searchTerm.set('');
      this.selectedBillId.set(null);
      this.closed.emit();
    }
  }

  onBillChange(billId: string | null): void {
    this.selectedBillId.set(billId);
    this.reload();
  }

  onSearchChange(value: string): void {
    this.searchTerm.set(value);
    this.reload();
  }

  reload(): void {
    const accId = this.accountId();
    if (!accId) {
      return;
    }
    void this.store.loadCreditCardDetail(accId, this.selectedBillId(), this.searchTerm());
  }

  billStatusLabel(status: CreditCardBillStatus): string {
    switch (status) {
      case 'OPEN':
        return 'Aberta';
      case 'CLOSED':
        return 'Fechada';
      case 'PAID':
        return 'Paga';
    }
  }

  billStatusVariant(status: CreditCardBillStatus): 'amber' | 'default' | 'sky' {
    switch (status) {
      case 'OPEN':
        return 'amber';
      case 'CLOSED':
        return 'default';
      case 'PAID':
        return 'sky';
    }
  }
}

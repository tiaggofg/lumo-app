import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZCheckboxComponent,
  ZInputDirective,
  ZMonthPickerComponent,
  ZSelectComponent,
} from '../../shared/ui';
import { InboxImportDialogComponent } from './inbox-import-dialog.component';
import { InboxReconcileDialogComponent } from './inbox-reconcile-dialog.component';
import {
  BatchItemRef,
  InboxItemView,
  InboxSourceType,
  InboxStatus,
} from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

@Component({
  selector: 'app-open-finance-inbox-tab',
  standalone: true,
  imports: [
    BrlCurrencyPipe,
    DatePipe,
    FormsModule,
    RouterLink,
    ZBadgeComponent,
    ZButtonComponent,
    ZCheckboxComponent,
    ZInputDirective,
    ZMonthPickerComponent,
    ZSelectComponent,
    InboxImportDialogComponent,
    InboxReconcileDialogComponent,
  ],
  template: `
    <section class="space-y-5" data-testid="open-finance-inbox-tab">
      <!-- Filter bar -->
      <div class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-4 shadow-xs space-y-3">
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
          <z-select
            [options]="statusOptions"
            [ngModel]="statusFilter()"
            (ngModelChange)="onStatusFilterChange($event)"
            placeholder="Status"
          />

          <z-select
            [options]="sourceOptions"
            [showClear]="true"
            [ngModel]="sourceFilter()"
            (ngModelChange)="onSourceFilterChange($event)"
            placeholder="Todas as origens"
          />

          <z-select
            [options]="accountOptions()"
            [showClear]="true"
            [ngModel]="accountFilter()"
            (ngModelChange)="onAccountFilterChange($event)"
            placeholder="Todas as contas"
          />

          <z-month-picker
            [ngModel]="monthFilter()"
            (ngModelChange)="onMonthFilterChange($event)"
          />

          <input
            zInput
            type="search"
            placeholder="Buscar descrição..."
            data-testid="inbox-search-input"
            [ngModel]="searchFilter()"
            (ngModelChange)="onSearchFilterChange($event)"
          />
        </div>

        @if (selectedKeys().size > 0) {
          <div
            data-testid="inbox-batch-toolbar"
            class="flex flex-wrap items-center justify-between gap-2 pt-3 border-t border-slate-100 dark:border-slate-800"
          >
            <span class="text-sm font-medium text-indigo-700 dark:text-indigo-300">
              {{ selectedKeys().size }} item(ns) selecionado(s)
            </span>
            <div class="flex flex-wrap items-center gap-2">
              <z-button
                label="Importar selecionados"
                icon="pi pi-check"
                size="sm"
                data-testid="batch-import-btn"
                (buttonClick)="batchImportSelected()"
              />
              <z-button
                label="Ignorar selecionados"
                icon="pi pi-eye-slash"
                variant="outline"
                size="sm"
                data-testid="batch-ignore-btn"
                (buttonClick)="batchIgnoreSelected()"
              />
              <z-button label="Limpar" variant="ghost" size="sm" (buttonClick)="clearSelection()" />
            </div>
          </div>
        }
      </div>

      <!-- Content -->
      @if (store.loadingInbox() && store.inboxItems().length === 0) {
        <div class="rounded-2xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-slate-900 p-8 text-center text-slate-500">
          <i class="pi pi-spin pi-spinner text-2xl mb-2" aria-hidden="true"></i>
          <p class="text-sm">Carregando Caixa de Entrada...</p>
        </div>
      } @else if (store.inboxError()) {
        <div class="rounded-2xl border border-rose-200 dark:border-rose-900/60 bg-rose-50/70 dark:bg-rose-950/30 p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <p class="text-sm text-rose-700 dark:text-rose-300">{{ store.inboxError() }}</p>
          <z-button label="Tentar novamente" variant="outline" size="sm" (buttonClick)="store.loadInbox()" />
        </div>
      } @else if (store.inboxItems().length === 0) {
        <div
          data-testid="inbox-empty-state"
          class="rounded-2xl border border-dashed border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 p-8 text-center space-y-2"
        >
          <i class="pi pi-inbox text-2xl text-slate-400" aria-hidden="true"></i>
          <p class="text-sm font-medium text-slate-700 dark:text-slate-300">
            Nenhum item encontrado nesta visualização.
          </p>
          <p class="text-xs text-slate-500 dark:text-slate-400">
            Altere os filtros ou sincronize seus bancos para buscar novas movimentações e faturas.
          </p>
        </div>
      } @else {
        <!-- Desktop Table -->
        <div class="hidden lg:block overflow-x-auto rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-xs">
          <table class="w-full text-left border-collapse">
            <thead class="bg-slate-50 dark:bg-slate-950/60 text-xs uppercase text-slate-500 border-b border-slate-200/80 dark:border-slate-800">
              <tr>
                <th class="px-4 py-3 w-10">
                  @if (statusFilter() === 'PENDING_REVIEW') {
                    <z-checkbox
                      [ngModel]="allPendingSelected()"
                      (ngModelChange)="toggleSelectAll($event)"
                    />
                  }
                </th>
                <th class="px-4 py-3 font-semibold">Data</th>
                <th class="px-4 py-3 font-semibold">Descrição & Contexto</th>
                <th class="px-4 py-3 font-semibold">Conta</th>
                <th class="px-4 py-3 font-semibold">Sugestão</th>
                <th class="px-4 py-3 font-semibold text-right">Valor</th>
                <th class="px-4 py-3 font-semibold text-right">Ações</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100 dark:divide-slate-800 text-sm">
              @for (item of store.inboxItems(); track itemKey(item)) {
                <tr [attr.data-testid]="'inbox-row-' + item.id" class="hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                  <td class="px-4 py-3.5 align-top">
                    @if (item.inboxStatus === 'PENDING_REVIEW') {
                      <z-checkbox
                        [ngModel]="isSelected(item)"
                        (ngModelChange)="toggleSelect(item, $event)"
                      />
                    }
                  </td>
                  <td class="px-4 py-3.5 whitespace-nowrap text-slate-500 align-top">
                    <div>{{ item.referenceDate | date: 'dd/MM/yyyy' }}</div>
                    <div class="text-xs font-mono text-slate-400">{{ item.competenceMonth }}</div>
                  </td>
                  <td class="px-4 py-3.5 align-top max-w-md">
                    <div class="font-semibold text-slate-900 dark:text-slate-100">{{ item.suggestedDescription }}</div>
                    <div class="mt-1 flex flex-wrap items-center gap-1.5">
                      @if (item.sourceType === 'CREDIT_CARD_BILL') {
                        <z-badge
                          [label]="item.billStatus === 'OPEN' ? 'Fatura Aberta' : 'Fatura de Cartão'"
                          [variant]="item.billStatus === 'OPEN' ? 'amber' : 'default'"
                        />
                      }
                      @if (item.bankStatus === 'PENDING') {
                        <z-badge label="Pendente no banco" variant="amber" />
                      }
                      @if (item.heuristicHint === 'POSSIBLE_BILL_PAYMENT') {
                        <z-badge label="Possível pagamento de fatura" variant="rose" icon="pi pi-exclamation-circle" />
                      }
                      @if (item.heuristicHint === 'POSSIBLE_INTERNAL_TRANSFER') {
                        <z-badge label="Possível transferência interna" variant="amber" icon="pi pi-arrows-h" />
                      }
                    </div>
                  </td>
                  <td class="px-4 py-3.5 align-top">
                    <div class="font-medium text-slate-800 dark:text-slate-200">{{ item.accountDisplayName }}</div>
                    <div class="text-xs text-slate-500">{{ item.institutionName }}</div>
                  </td>
                  <td class="px-4 py-3.5 align-top text-xs space-y-1">
                    <div class="text-slate-700 dark:text-slate-300">
                      {{ item.suggestedCategoryName || item.pluggyCategoryName || 'Sem categoria' }}
                    </div>
                    @if (item.suggestedBeneficiaryName) {
                      <div class="text-slate-500">{{ item.suggestedBeneficiaryName }}</div>
                    }
                  </td>
                  <td
                    [class]="
                      'px-4 py-3.5 text-right font-mono font-bold whitespace-nowrap align-top ' +
                      (item.transactionType === 'INCOME' ? 'text-sky-600 dark:text-sky-400' : 'text-slate-900 dark:text-slate-100')
                    "
                  >
                    {{ item.transactionType === 'INCOME' ? '+' : '-' }}
                    {{ item.amount | brlCurrency }}
                  </td>
                  <td class="px-4 py-3.5 text-right whitespace-nowrap align-top">
                    <div class="inline-flex items-center gap-1.5">
                      @if (item.inboxStatus === 'PENDING_REVIEW') {
                        <z-button
                          label="Importar"
                          size="sm"
                          [attr.data-testid]="'import-btn-' + item.id"
                          (buttonClick)="importTarget.set(item)"
                        />
                        <z-button
                          label="Conciliar"
                          variant="outline"
                          size="sm"
                          [attr.data-testid]="'reconcile-btn-' + item.id"
                          (buttonClick)="reconcileTarget.set(item)"
                        />
                        <z-button
                          icon="pi pi-eye-slash"
                          variant="ghost"
                          size="icon"
                          aria-label="Ignorar item"
                          [attr.data-testid]="'ignore-btn-' + item.id"
                          (buttonClick)="store.ignoreInboxItem(item.sourceType, item.id)"
                        />
                      } @else if (item.inboxStatus === 'IGNORED') {
                        <z-button
                          label="Restaurar"
                          icon="pi pi-undo"
                          variant="outline"
                          size="sm"
                          [attr.data-testid]="'restore-btn-' + item.id"
                          (buttonClick)="store.restoreInboxItem(item.sourceType, item.id)"
                        />
                      } @else if (item.linkedBudgetId) {
                        <a
                          [routerLink]="['/budgets', item.linkedBudgetId]"
                          class="text-xs font-semibold text-indigo-600 dark:text-indigo-400 hover:underline"
                        >
                          Ver no orçamento
                        </a>
                      }
                    </div>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <!-- Mobile Cards -->
        <div class="lg:hidden space-y-3">
          @for (item of store.inboxItems(); track itemKey(item)) {
            <article
              [attr.data-testid]="'inbox-card-' + item.id"
              class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-4 shadow-xs space-y-3"
            >
              <div class="flex items-start justify-between gap-2">
                <div class="flex items-start gap-2.5 min-w-0">
                  @if (item.inboxStatus === 'PENDING_REVIEW') {
                    <z-checkbox
                      [ngModel]="isSelected(item)"
                      (ngModelChange)="toggleSelect(item, $event)"
                    />
                  }
                  <div class="min-w-0">
                    <h4 class="font-semibold text-sm text-slate-900 dark:text-slate-100">
                      {{ item.suggestedDescription }}
                    </h4>
                    <p class="text-xs text-slate-500">
                      {{ item.accountDisplayName }} · {{ item.referenceDate | date: 'dd/MM/yyyy' }}
                    </p>
                  </div>
                </div>
                <span
                  [class]="
                    'font-mono font-bold text-sm shrink-0 ' +
                    (item.transactionType === 'INCOME' ? 'text-sky-600 dark:text-sky-400' : 'text-slate-900 dark:text-slate-100')
                  "
                >
                  {{ item.transactionType === 'INCOME' ? '+' : '-' }}
                  {{ item.amount | brlCurrency }}
                </span>
              </div>

              <div class="flex flex-wrap items-center gap-1.5">
                @if (item.suggestedCategoryName) {
                  <z-badge [label]="item.suggestedCategoryName" variant="slate" />
                }
                @if (item.suggestedBeneficiaryName) {
                  <z-badge [label]="item.suggestedBeneficiaryName" variant="sky" />
                }
                @if (item.billStatus === 'OPEN') {
                  <z-badge label="Fatura Aberta" variant="amber" />
                }
                @if (item.bankStatus === 'PENDING') {
                  <z-badge label="Pendente no banco" variant="amber" />
                }
                @if (item.heuristicHint === 'POSSIBLE_BILL_PAYMENT') {
                  <z-badge label="Possível pagamento de fatura" variant="rose" />
                }
                @if (item.heuristicHint === 'POSSIBLE_INTERNAL_TRANSFER') {
                  <z-badge label="Possível transferência interna" variant="amber" />
                }
              </div>

              <div class="flex flex-wrap items-center gap-2 pt-2 border-t border-slate-100 dark:border-slate-800">
                @if (item.inboxStatus === 'PENDING_REVIEW') {
                  <z-button label="Importar" size="sm" (buttonClick)="importTarget.set(item)" />
                  <z-button label="Conciliar" variant="outline" size="sm" (buttonClick)="reconcileTarget.set(item)" />
                  <z-button
                    label="Ignorar"
                    variant="ghost"
                    size="sm"
                    (buttonClick)="store.ignoreInboxItem(item.sourceType, item.id)"
                  />
                } @else if (item.inboxStatus === 'IGNORED') {
                  <z-button
                    label="Restaurar"
                    variant="outline"
                    size="sm"
                    (buttonClick)="store.restoreInboxItem(item.sourceType, item.id)"
                  />
                } @else if (item.linkedBudgetId) {
                  <a
                    [routerLink]="['/budgets', item.linkedBudgetId]"
                    class="text-xs font-semibold text-indigo-600 dark:text-indigo-400 hover:underline"
                  >
                    Ver no orçamento
                  </a>
                }
              </div>
            </article>
          }
        </div>
      }

      <!-- Dialogs -->
      <app-inbox-import-dialog
        [item]="importTarget()"
        (closed)="importTarget.set(null)"
        (imported)="clearSelection()"
      />

      <app-inbox-reconcile-dialog
        [item]="reconcileTarget()"
        (closed)="reconcileTarget.set(null)"
        (reconciled)="clearSelection()"
      />
    </section>
  `,
})
export class OpenFinanceInboxTabComponent implements OnInit {
  readonly store = inject(OpenFinanceStoreService);

  readonly statusFilter = signal<InboxStatus>('PENDING_REVIEW');
  readonly sourceFilter = signal<InboxSourceType | null>(null);
  readonly accountFilter = signal<string | null>(null);
  readonly monthFilter = signal<string | null>(null);
  readonly searchFilter = signal('');
  readonly selectedKeys = signal<Set<string>>(new Set());

  readonly importTarget = signal<InboxItemView | null>(null);
  readonly reconcileTarget = signal<InboxItemView | null>(null);

  readonly statusOptions = [
    { label: 'Pendentes', value: 'PENDING_REVIEW' },
    { label: 'Importados', value: 'IMPORTED' },
    { label: 'Conciliados', value: 'RECONCILED' },
    { label: 'Ignorados', value: 'IGNORED' },
  ];

  readonly sourceOptions = [
    { label: 'Conta Bancária', value: 'BANK_TRANSACTION' },
    { label: 'Fatura de Cartão', value: 'CREDIT_CARD_BILL' },
  ];

  readonly accountOptions = computed(() => {
    const ov = this.store.overview();
    if (!ov) return [];
    return [
      ...ov.bankAccounts.map((a) => ({ label: `${a.institutionName} · ${a.displayName}`, value: a.id })),
      ...ov.creditCards.map((c) => ({ label: `${c.institutionName} · ${c.displayName}`, value: c.id })),
    ];
  });

  readonly allPendingSelected = computed(() => {
    const pending = this.store.inboxItems().filter((i) => i.inboxStatus === 'PENDING_REVIEW');
    return pending.length > 0 && pending.every((i) => this.selectedKeys().has(this.itemKey(i)));
  });

  ngOnInit(): void {
    void this.store.loadOverview();
    void this.applyFilters();
  }

  onStatusFilterChange(status: InboxStatus): void {
    this.statusFilter.set(status);
    this.clearSelection();
    void this.applyFilters();
  }

  onSourceFilterChange(source: InboxSourceType | null): void {
    this.sourceFilter.set(source);
    this.clearSelection();
    void this.applyFilters();
  }

  onAccountFilterChange(accountId: string | null): void {
    this.accountFilter.set(accountId);
    this.clearSelection();
    void this.applyFilters();
  }

  onMonthFilterChange(month: string | null): void {
    this.monthFilter.set(month);
    this.clearSelection();
    void this.applyFilters();
  }

  onSearchFilterChange(search: string): void {
    this.searchFilter.set(search);
    void this.applyFilters();
  }

  applyFilters(): Promise<void> {
    return this.store.loadInbox({
      status: this.statusFilter(),
      sourceType: this.sourceFilter(),
      accountId: this.accountFilter(),
      competenceMonth: this.monthFilter(),
      search: this.searchFilter(),
    });
  }

  itemKey(item: InboxItemView): string {
    return `${item.sourceType}:${item.id}`;
  }

  isSelected(item: InboxItemView): boolean {
    return this.selectedKeys().has(this.itemKey(item));
  }

  toggleSelect(item: InboxItemView, checked: boolean): void {
    this.selectedKeys.update((set) => {
      const next = new Set(set);
      if (checked) {
        next.add(this.itemKey(item));
      } else {
        next.delete(this.itemKey(item));
      }
      return next;
    });
  }

  toggleSelectAll(checked: boolean): void {
    if (!checked) {
      this.clearSelection();
      return;
    }
    const keys = this.store
      .inboxItems()
      .filter((i) => i.inboxStatus === 'PENDING_REVIEW')
      .map((i) => this.itemKey(i));
    this.selectedKeys.set(new Set(keys));
  }

  clearSelection(): void {
    this.selectedKeys.set(new Set());
  }

  async batchImportSelected(): Promise<void> {
    const refs = this.selectedBatchRefs();
    if (refs.length === 0) return;
    await this.store.batchImportInbox(refs);
    this.clearSelection();
  }

  async batchIgnoreSelected(): Promise<void> {
    const refs = this.selectedBatchRefs();
    if (refs.length === 0) return;
    await this.store.batchIgnoreInbox(refs);
    this.clearSelection();
  }

  private selectedBatchRefs(): BatchItemRef[] {
    const keys = this.selectedKeys();
    return this.store
      .inboxItems()
      .filter((i) => keys.has(this.itemKey(i)))
      .map((i) => ({ sourceType: i.sourceType, id: i.id }));
  }
}

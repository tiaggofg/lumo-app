import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZCheckboxComponent,
  ZDialogComponent,
  ZInputDirective,
  ZSelectComponent,
} from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { CreditCardDetailDrawerComponent } from './credit-card-detail-drawer.component';
import { AccountSummaryView, CreditCardSummaryView } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

type EditableAccount = {
  id: string;
  name: string;
  customName: string | null;
  defaultBeneficiaryId: string | null;
  syncToInbox: boolean;
};

@Component({
  selector: 'app-open-finance-accounts-tab',
  standalone: true,
  imports: [
    BrlCurrencyPipe,
    DatePipe,
    FormsModule,
    ZBadgeComponent,
    ZButtonComponent,
    ZCheckboxComponent,
    ZDialogComponent,
    ZInputDirective,
    ZSelectComponent,
    CreditCardDetailDrawerComponent,
  ],
  template: `
    <section class="space-y-6" data-testid="open-finance-accounts-tab">
      @if (store.loadingOverview() && !store.overview()) {
        <div class="rounded-2xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-slate-900 p-8 text-center text-slate-500">
          <i class="pi pi-spin pi-spinner text-2xl mb-2" aria-hidden="true"></i>
          <p class="text-sm">Carregando contas e cartões...</p>
        </div>
      } @else if (store.overviewError()) {
        <div class="rounded-2xl border border-rose-200 dark:border-rose-900/60 bg-rose-50/70 dark:bg-rose-950/30 p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <p class="text-sm text-rose-700 dark:text-rose-300">{{ store.overviewError() }}</p>
          <z-button label="Tentar novamente" variant="outline" size="sm" (buttonClick)="store.loadOverview()" />
        </div>
      } @else if (!store.hasConnections()) {
        <div
          data-testid="accounts-empty-state"
          class="rounded-2xl border border-dashed border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 p-8 text-center space-y-3"
        >
          <div class="w-12 h-12 rounded-2xl bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 mx-auto flex items-center justify-center">
            <i class="pi pi-building-columns text-xl" aria-hidden="true"></i>
          </div>
          <h3 class="text-base font-bold text-slate-900 dark:text-slate-100">Conecte seus bancos pelo Meu Pluggy</h3>
          <p class="text-sm text-slate-500 dark:text-slate-400 max-w-lg mx-auto">
            Cadastre suas credenciais do Meu Pluggy para acompanhar saldos bancários, limites de cartões e revisar movimentações direto na Caixa de Entrada.
          </p>
          <z-button
            label="Ir para Conexões"
            icon="pi pi-arrow-right"
            data-testid="go-to-connections-btn"
            (buttonClick)="navigateToConnections.emit()"
          />
        </div>
      } @else {
        <!-- Consolidated KPI -->
        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 shadow-xs">
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Saldo consolidado em contas bancárias
            </p>
            <p
              data-testid="consolidated-bank-balance"
              class="mt-2 text-3xl font-extrabold font-mono tracking-tight text-slate-900 dark:text-slate-100"
            >
              {{ store.overview()?.totalBankBalance ?? 0 | brlCurrency }}
            </p>
            <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
              {{ store.overview()?.bankAccounts?.length ?? 0 }} conta(s) ativa(s)
            </p>
          </div>

          <div class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 shadow-xs">
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Cartões de crédito monitorados
            </p>
            <p class="mt-2 text-3xl font-extrabold font-mono tracking-tight text-indigo-600 dark:text-indigo-400">
              {{ store.overview()?.creditCards?.length ?? 0 }}
            </p>
            <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
              Clique em um cartão para inspecionar faturas e compras detalhadas
            </p>
          </div>
        </div>

        <!-- Bank Accounts -->
        <div class="space-y-3">
          <h3 class="text-base font-bold text-slate-900 dark:text-slate-100">Contas Correntes e Poupança</h3>
          @if ((store.overview()?.bankAccounts?.length ?? 0) === 0) {
            <p class="text-sm text-slate-500 dark:text-slate-400">Nenhuma conta bancária sincronizada ainda.</p>
          } @else {
            <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
              @for (acc of store.overview()?.bankAccounts ?? []; track acc.id) {
                <article
                  [attr.data-testid]="'bank-account-card-' + acc.id"
                  class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 shadow-xs flex flex-col justify-between gap-4"
                >
                  <div class="flex items-start justify-between gap-2">
                    <div class="min-w-0">
                      <p class="text-xs font-semibold uppercase tracking-wide text-indigo-600 dark:text-indigo-400 truncate">
                        {{ acc.institutionName }}
                      </p>
                      <h4 class="text-base font-bold text-slate-900 dark:text-slate-100 truncate">
                        {{ acc.displayName }}
                      </h4>
                      <p class="text-xs text-slate-500 dark:text-slate-400">
                        {{ subtypeLabel(acc.subtype) }}
                        @if (acc.numberMask) {
                          · •••• {{ acc.numberMask }}
                        }
                      </p>
                    </div>
                    <z-button
                      icon="pi pi-sliders-h"
                      variant="ghost"
                      size="icon"
                      aria-label="Configurar conta"
                      (buttonClick)="openAccountConfig(acc)"
                    />
                  </div>

                  <div>
                    <p class="text-2xl font-extrabold font-mono text-slate-900 dark:text-slate-100">
                      {{ acc.balance | brlCurrency }}
                    </p>
                    <div class="mt-2 flex flex-wrap items-center gap-1.5">
                      @if (acc.defaultBeneficiaryName) {
                        <z-badge [label]="acc.defaultBeneficiaryName" variant="sky" icon="pi pi-user" />
                      }
                      <z-badge
                        [label]="acc.syncToInbox ? 'Inbox ativa' : 'Fora da Inbox'"
                        [variant]="acc.syncToInbox ? 'default' : 'slate'"
                      />
                    </div>
                    @if (acc.lastSyncedAt) {
                      <p class="mt-2 text-xs text-slate-400">
                        Atualizado em {{ acc.lastSyncedAt | date: 'dd/MM HH:mm' }}
                      </p>
                    }
                  </div>
                </article>
              }
            </div>
          }
        </div>

        <!-- Credit Cards -->
        <div class="space-y-3">
          <h3 class="text-base font-bold text-slate-900 dark:text-slate-100">Cartões de Crédito</h3>
          @if ((store.overview()?.creditCards?.length ?? 0) === 0) {
            <p class="text-sm text-slate-500 dark:text-slate-400">Nenhum cartão de crédito sincronizado ainda.</p>
          } @else {
            <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
              @for (card of store.overview()?.creditCards ?? []; track card.id) {
                <article
                  [attr.data-testid]="'credit-card-item-' + card.id"
                  class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 shadow-xs flex flex-col justify-between gap-4"
                >
                  <div class="flex items-start justify-between gap-2">
                    <div class="min-w-0">
                      <p class="text-xs font-semibold uppercase tracking-wide text-sky-600 dark:text-sky-400 truncate">
                        {{ card.institutionName }}
                      </p>
                      <h4 class="text-base font-bold text-slate-900 dark:text-slate-100 truncate">
                        {{ card.displayName }}
                      </h4>
                      @if (card.numberMask) {
                        <p class="text-xs text-slate-500 dark:text-slate-400">Final {{ card.numberMask }}</p>
                      }
                    </div>
                    <z-button
                      icon="pi pi-sliders-h"
                      variant="ghost"
                      size="icon"
                      aria-label="Configurar cartão"
                      (buttonClick)="openAccountConfig(card)"
                    />
                  </div>

                  <div class="space-y-2">
                    <div>
                      <span class="text-xs text-slate-500 dark:text-slate-400 block">Fatura atual</span>
                      <span class="text-2xl font-extrabold font-mono text-slate-900 dark:text-slate-100">
                        {{ card.currentBillAmount | brlCurrency }}
                      </span>
                    </div>

                    <div class="grid grid-cols-2 gap-2 text-xs text-slate-600 dark:text-slate-400">
                      @if (card.creditLimit !== null) {
                        <div>
                          <span class="block text-slate-400">Limite total</span>
                          <span class="font-mono font-semibold">
                            {{ card.creditLimit | brlCurrency }}
                          </span>
                        </div>
                      }
                      @if (card.availableCreditLimit !== null) {
                        <div>
                          <span class="block text-slate-400">Disponível</span>
                          <span class="font-mono font-semibold">
                            {{ card.availableCreditLimit | brlCurrency }}
                          </span>
                        </div>
                      }
                      @if (card.balanceCloseDate) {
                        <div>
                          <span class="block text-slate-400">Fechamento</span>
                          <span>{{ card.balanceCloseDate | date: 'dd/MM/yyyy' }}</span>
                        </div>
                      }
                      @if (card.balanceDueDate) {
                        <div>
                          <span class="block text-slate-400">Vencimento</span>
                          <span>{{ card.balanceDueDate | date: 'dd/MM/yyyy' }}</span>
                        </div>
                      }
                    </div>
                  </div>

                  <div class="pt-3 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between gap-2">
                    <div class="flex flex-wrap items-center gap-1.5 min-w-0">
                      @if (card.defaultBeneficiaryName) {
                        <z-badge [label]="card.defaultBeneficiaryName" variant="sky" />
                      }
                    </div>
                    <z-button
                      label="Ver faturas"
                      icon="pi pi-list"
                      variant="outline"
                      size="sm"
                      [attr.data-testid]="'open-card-detail-btn-' + card.id"
                      (buttonClick)="openCardDetail(card)"
                    />
                  </div>
                </article>
              }
            </div>
          }
        </div>
      }

      <!-- Account Configuration Dialog -->
      <z-dialog header="Configurar conta" [(visible)]="configDialogVisible" widthClass="max-w-md">
        <form class="space-y-4" (ngSubmit)="saveAccountConfig()">
          <div>
            <label for="acc-custom-name" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Apelido (opcional)
            </label>
            <input
              id="acc-custom-name"
              zInput
              type="text"
              name="customName"
              maxlength="80"
              [placeholder]="editingAccount()?.name ?? ''"
              [(ngModel)]="formCustomName"
            />
          </div>

          <div>
            <label for="acc-beneficiary" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Beneficiário padrão na Inbox
            </label>
            <z-select
              inputId="acc-beneficiary"
              name="defaultBeneficiaryId"
              [options]="beneficiaryOptions()"
              placeholder="Usar padrão da conexão"
              [showClear]="true"
              [(ngModel)]="formBeneficiaryId"
            />
          </div>

          <label class="flex items-center gap-2.5 cursor-pointer select-none">
            <z-checkbox inputId="acc-sync-inbox" name="syncToInbox" [(ngModel)]="formSyncToInbox" />
            <span class="text-sm text-slate-700 dark:text-slate-300">
              Incluir movimentações/faturas desta conta na Caixa de Entrada
            </span>
          </label>

          <div class="flex justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
            <z-button label="Cancelar" variant="outline" (buttonClick)="configDialogVisible.set(false)" />
            <z-button type="submit" label="Salvar" [loading]="savingConfig()" data-testid="save-account-config-btn" />
          </div>
        </form>
      </z-dialog>

      <!-- Credit Card Detail Drawer/Dialog -->
      <app-credit-card-detail-drawer
        [accountId]="selectedCardId()"
        (closed)="closeCardDetail()"
      />
    </section>
  `,
})
export class OpenFinanceAccountsTabComponent implements OnInit {
  readonly store = inject(OpenFinanceStoreService);
  private readonly catalogStore = inject(CatalogStoreService);

  readonly navigateToConnections = output<void>();

  readonly configDialogVisible = signal(false);
  readonly editingAccount = signal<EditableAccount | null>(null);
  readonly savingConfig = signal(false);
  readonly selectedCardId = signal<string | null>(null);

  formCustomName = '';
  formBeneficiaryId: string | null = null;
  formSyncToInbox = true;

  readonly beneficiaryOptions = computed(() =>
    this.catalogStore
      .beneficiaries()
      .filter((b) => b.active)
      .map((b) => ({ label: b.name, value: b.id }))
  );

  ngOnInit(): void {
    void this.store.loadOverview();
    if (this.catalogStore.beneficiaries().length === 0) {
      void this.catalogStore.loadAll();
    }
  }

  openAccountConfig(account: AccountSummaryView | CreditCardSummaryView): void {
    this.editingAccount.set({
      id: account.id,
      name: account.name,
      customName: account.customName,
      defaultBeneficiaryId: account.defaultBeneficiaryId,
      syncToInbox: account.syncToInbox,
    });
    this.formCustomName = account.customName ?? '';
    this.formBeneficiaryId = account.defaultBeneficiaryId;
    this.formSyncToInbox = account.syncToInbox;
    this.configDialogVisible.set(true);
  }

  async saveAccountConfig(): Promise<void> {
    const editing = this.editingAccount();
    if (!editing) {
      return;
    }
    this.savingConfig.set(true);
    try {
      await this.store.updateAccountConfig(editing.id, {
        customName: this.formCustomName.trim() || null,
        defaultBeneficiaryId: this.formBeneficiaryId,
        syncToInbox: this.formSyncToInbox,
      });
      this.configDialogVisible.set(false);
    } catch {
      // Handled in store
    } finally {
      this.savingConfig.set(false);
    }
  }

  openCardDetail(card: CreditCardSummaryView): void {
    this.selectedCardId.set(card.id);
    void this.store.loadCreditCardDetail(card.id);
  }

  closeCardDetail(): void {
    this.selectedCardId.set(null);
    this.store.clearCardDetail();
  }

  subtypeLabel(subtype: AccountSummaryView['subtype']): string {
    switch (subtype) {
      case 'SAVINGS_ACCOUNT':
        return 'Poupança';
      case 'CREDIT_CARD':
        return 'Cartão de Crédito';
      default:
        return 'Conta Corrente';
    }
  }
}

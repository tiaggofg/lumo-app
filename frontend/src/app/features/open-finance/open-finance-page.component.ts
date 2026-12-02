import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ZBadgeComponent, ZButtonComponent } from '../../shared/ui';
import { OpenFinanceAccountsTabComponent } from './open-finance-accounts-tab.component';
import { OpenFinanceCategoriesTabComponent } from './open-finance-categories-tab.component';
import { OpenFinanceConnectionsTabComponent } from './open-finance-connections-tab.component';
import { OpenFinanceInboxTabComponent } from './open-finance-inbox-tab.component';
import { OpenFinanceStoreService } from './open-finance-store.service';

export type OpenFinanceTab = 'accounts' | 'inbox' | 'categories' | 'connections';

@Component({
  selector: 'app-open-finance-page',
  standalone: true,
  imports: [
    ZBadgeComponent,
    ZButtonComponent,
    OpenFinanceAccountsTabComponent,
    OpenFinanceInboxTabComponent,
    OpenFinanceCategoriesTabComponent,
    OpenFinanceConnectionsTabComponent,
  ],
  template: `
    <div class="w-full space-y-6" data-testid="open-finance-page">
      <!-- Page Header -->
      <header class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 class="text-2xl sm:text-3xl font-extrabold tracking-tight text-slate-900 dark:text-slate-100">
            Open Finance
          </h1>
          <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
            Conecte suas contas e cartões via Meu Pluggy, revise lançamentos na Caixa de Entrada e concilie com seus orçamentos.
          </p>
        </div>

        <z-button
          label="Sincronizar tudo"
          icon="pi pi-refresh"
          variant="outline"
          data-testid="sync-all-btn"
          [loading]="store.syncing()"
          [disabled]="!store.hasConnections()"
          (buttonClick)="store.syncAll(false)"
        />
      </header>

      <!-- Encryption key warning banner (when missing in prod) -->
      @if (!store.encryptionConfigured()) {
        <div
          data-testid="encryption-warning-banner"
          class="rounded-2xl border border-amber-300 dark:border-amber-800 bg-amber-50 dark:bg-amber-950/40 p-4 flex items-start gap-3 text-sm text-amber-900 dark:text-amber-200"
        >
          <i class="pi pi-exclamation-triangle mt-0.5 text-amber-600 dark:text-amber-400 shrink-0" aria-hidden="true"></i>
          <div>
            <p class="font-semibold">Chave de criptografia Open Finance não configurada</p>
            <p class="text-xs mt-0.5">
              Defina a variável de ambiente <code class="font-mono">LUMO_OPEN_FINANCE_ENCRYPTION_KEY</code> (mínimo 32 caracteres) no servidor backend para habilitar o cadastro de credenciais Pluggy.
            </p>
          </div>
        </div>
      }

      <!-- Tabs Bar -->
      <nav
        aria-label="Seções do Open Finance"
        class="flex items-center gap-1.5 overflow-x-auto pb-1 border-b border-slate-200 dark:border-slate-800"
      >
        @for (tab of tabs; track tab.id) {
          <button
            type="button"
            [attr.data-testid]="'open-finance-tab-' + tab.id"
            (click)="selectTab(tab.id)"
            [class]="
              'inline-flex items-center gap-2 px-4 py-2.5 rounded-t-xl text-sm font-semibold whitespace-nowrap transition-colors cursor-pointer border-b-2 -mb-px ' +
              (activeTab() === tab.id
                ? 'border-indigo-600 text-indigo-600 dark:text-indigo-400 bg-white dark:bg-slate-900'
                : 'border-transparent text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-200')
            "
          >
            <i [class]="tab.icon + ' text-xs'" aria-hidden="true"></i>
            <span>{{ tab.label }}</span>
            @if (tab.id === 'inbox' && store.pendingInboxCount() > 0) {
              <z-badge
                [label]="String(store.pendingInboxCount())"
                variant="default"
                data-testid="inbox-pending-badge"
              />
            }
          </button>
        }
      </nav>

      <!-- Active Tab Content -->
      <div>
        @switch (activeTab()) {
          @case ('accounts') {
            <app-open-finance-accounts-tab (navigateToConnections)="selectTab('connections')" />
          }
          @case ('inbox') {
            <app-open-finance-inbox-tab />
          }
          @case ('categories') {
            <app-open-finance-categories-tab />
          }
          @case ('connections') {
            <app-open-finance-connections-tab />
          }
        }
      </div>
    </div>
  `,
})
export class OpenFinancePageComponent implements OnInit {
  readonly store = inject(OpenFinanceStoreService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly String = String;
  readonly activeTab = signal<OpenFinanceTab>('accounts');

  readonly tabs: { id: OpenFinanceTab; label: string; icon: string }[] = [
    { id: 'accounts', label: 'Contas e Cartões', icon: 'pi pi-credit-card' },
    { id: 'inbox', label: 'Caixa de Entrada', icon: 'pi pi-inbox' },
    { id: 'categories', label: 'Categorias Pluggy', icon: 'pi pi-sitemap' },
    { id: 'connections', label: 'Conexões', icon: 'pi pi-link' },
  ];

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      const raw = params.get('tab');
      if (raw === 'accounts' || raw === 'inbox' || raw === 'categories' || raw === 'connections') {
        this.activeTab.set(raw);
      }
    });
    void Promise.all([this.store.loadOverview(), this.store.loadConnections()]);
  }

  selectTab(tab: OpenFinanceTab): void {
    this.activeTab.set(tab);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab },
      queryParamsHandling: 'merge',
    });
  }
}

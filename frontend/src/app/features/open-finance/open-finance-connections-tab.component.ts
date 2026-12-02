import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZConfirmService,
  ZDialogComponent,
  ZInputDirective,
  ZSelectComponent,
  ZToastService,
} from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { BankItemView, PluggyConnectionView } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';
import { PluggyConnectWidgetService } from './pluggy-connect-widget.service';

@Component({
  selector: 'app-open-finance-connections-tab',
  standalone: true,
  imports: [
    DatePipe,
    FormsModule,
    ZBadgeComponent,
    ZButtonComponent,
    ZDialogComponent,
    ZInputDirective,
    ZSelectComponent,
  ],
  template: `
    <section class="space-y-6" data-testid="open-finance-connections-tab">
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h2 class="text-lg font-bold text-slate-900 dark:text-slate-100">Conexões Pluggy / Meu Pluggy</h2>
          <p class="text-sm text-slate-500 dark:text-slate-400">
            Cadastre suas aplicações do Meu Pluggy e vincule seus bancos via Pluggy Connect ou itemId manual.
          </p>
        </div>
        <z-button
          label="Nova Conexão Pluggy"
          icon="pi pi-plus"
          data-testid="new-connection-btn"
          [disabled]="!store.encryptionConfigured()"
          (buttonClick)="openCreateConnection()"
        />
      </div>

      @if (store.loadingConnections() && store.connections().length === 0) {
        <div class="rounded-2xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-slate-900 p-8 text-center text-slate-500">
          <i class="pi pi-spin pi-spinner text-2xl mb-2" aria-hidden="true"></i>
          <p class="text-sm">Carregando conexões...</p>
        </div>
      } @else if (store.connectionsError()) {
        <div class="rounded-2xl border border-rose-200 dark:border-rose-900/60 bg-rose-50/70 dark:bg-rose-950/30 p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <p class="text-sm text-rose-700 dark:text-rose-300">{{ store.connectionsError() }}</p>
          <z-button label="Tentar novamente" variant="outline" size="sm" (buttonClick)="store.loadConnections()" />
        </div>
      } @else if (store.connections().length === 0) {
        <div
          data-testid="connections-empty-state"
          class="rounded-2xl border border-dashed border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 p-8 text-center space-y-3"
        >
          <div class="w-12 h-12 rounded-2xl bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 mx-auto flex items-center justify-center">
            <i class="pi pi-link text-xl" aria-hidden="true"></i>
          </div>
          <h3 class="text-base font-bold text-slate-900 dark:text-slate-100">Nenhuma aplicação Pluggy cadastrada</h3>
          <p class="text-sm text-slate-500 dark:text-slate-400 max-w-lg mx-auto">
            Crie sua conta pessoal gratuita em meu.pluggy.ai, copie seu Client ID e Client Secret e cadastre aqui para conectar até 5 bancos por conta.
          </p>
          <z-button
            label="Cadastrar primeira conexão"
            icon="pi pi-plus"
            [disabled]="!store.encryptionConfigured()"
            (buttonClick)="openCreateConnection()"
          />
        </div>
      } @else {
        <div class="space-y-4">
          @for (conn of store.connections(); track conn.id) {
            <article
              [attr.data-testid]="'connection-card-' + conn.id"
              class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 shadow-xs space-y-4"
            >
              <div class="flex flex-col lg:flex-row lg:items-start lg:justify-between gap-4">
                <div class="space-y-1.5 min-w-0">
                  <div class="flex flex-wrap items-center gap-2">
                    <h3 class="text-base font-bold text-slate-900 dark:text-slate-100 truncate">{{ conn.label }}</h3>
                    <z-badge label="Ativa" variant="sky" />
                    @if (conn.hasWebhookSecret) {
                      <z-badge label="Webhook protegido" variant="default" icon="pi pi-shield" />
                    } @else {
                      <z-badge label="Webhook sem segredo" variant="amber" icon="pi pi-exclamation-triangle" />
                    }
                  </div>
                  <p class="text-xs font-mono text-slate-500 dark:text-slate-400 break-all">
                    Client ID: {{ conn.clientId }}
                  </p>
                </div>

                <div class="flex flex-wrap items-center gap-2 shrink-0">
                  <z-button
                    label="Conectar via Pluggy Connect"
                    icon="pi pi-bolt"
                    size="sm"
                    [attr.data-testid]="'widget-connect-btn-' + conn.id"
                    [loading]="widgetBusyConnectionId() === conn.id"
                    (buttonClick)="connectViaWidget(conn)"
                  />
                  <z-button
                    label="Vincular Item por ID"
                    icon="pi pi-hashtag"
                    variant="outline"
                    size="sm"
                    [attr.data-testid]="'manual-link-btn-' + conn.id"
                    (buttonClick)="openLinkItemDialog(conn)"
                  />
                  <z-button
                    icon="pi pi-pencil"
                    variant="ghost"
                    size="icon"
                    aria-label="Editar conexão"
                    (buttonClick)="openEditConnection(conn)"
                  />
                  <z-button
                    icon="pi pi-trash"
                    variant="ghost"
                    size="icon"
                    aria-label="Remover conexão"
                    (buttonClick)="confirmDeleteConnection(conn)"
                  />
                </div>
              </div>

              <!-- Webhook URL bar -->
              <div class="rounded-xl bg-slate-50 dark:bg-slate-950/60 border border-slate-200/80 dark:border-slate-800 p-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                <div class="min-w-0">
                  <span class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400 block">
                    URL do Webhook Pluggy
                  </span>
                  <code class="text-xs font-mono text-slate-700 dark:text-slate-300 break-all">
                    {{ conn.webhookUrl }}
                  </code>
                </div>
                <z-button
                  label="Copiar URL"
                  icon="pi pi-copy"
                  variant="outline"
                  size="sm"
                  data-testid="copy-webhook-url-btn"
                  (buttonClick)="copyWebhookUrl(conn.webhookUrl)"
                />
              </div>

              <!-- Linked Bank Items -->
              <div class="space-y-2.5">
                <div class="flex items-center justify-between">
                  <h4 class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                    Bancos vinculados ({{ conn.items.length }})
                  </h4>
                </div>

                @if (conn.items.length === 0) {
                  <p class="text-sm text-slate-500 dark:text-slate-400 italic">
                    Nenhum banco vinculado ainda. Use "Conectar via Pluggy Connect" ou "Vincular Item por ID".
                  </p>
                } @else {
                  <div class="divide-y divide-slate-100 dark:divide-slate-800 rounded-xl border border-slate-200/80 dark:border-slate-800">
                    @for (item of conn.items; track item.id) {
                      <div
                        [attr.data-testid]="'bank-item-row-' + item.id"
                        class="p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                      >
                        <div class="min-w-0 space-y-1">
                          <div class="flex flex-wrap items-center gap-2">
                            <span class="font-semibold text-sm text-slate-900 dark:text-slate-100">
                              {{ item.connectorName }}
                            </span>
                            <z-badge
                              [label]="statusLabel(item.executionStatus)"
                              [variant]="statusVariant(item.executionStatus)"
                            />
                          </div>
                          <p class="text-xs font-mono text-slate-500 dark:text-slate-400 break-all">
                            Item ID: {{ item.externalItemId }}
                          </p>
                          @if (item.lastSyncedAt) {
                            <p class="text-xs text-slate-500 dark:text-slate-400">
                              Última sincronização: {{ item.lastSyncedAt | date: 'dd/MM/yyyy HH:mm' }}
                            </p>
                          }
                          @if (item.lastErrorMessage) {
                            <p class="text-xs text-rose-600 dark:text-rose-400">
                              {{ item.lastErrorMessage }}
                            </p>
                          }
                        </div>

                        <div class="flex flex-wrap items-center gap-2 shrink-0">
                          @if (item.needsReauthentication) {
                            <z-button
                              label="Reautenticar"
                              icon="pi pi-key"
                              variant="warn"
                              size="sm"
                              (buttonClick)="reauthenticateItem(conn, item)"
                            />
                          }
                          <z-button
                            label="Sincronizar agora"
                            icon="pi pi-refresh"
                            variant="outline"
                            size="sm"
                            [loading]="store.syncing()"
                            (buttonClick)="store.syncItem(item.id, true)"
                          />
                          <z-button
                            icon="pi pi-trash"
                            variant="ghost"
                            size="icon"
                            aria-label="Remover banco"
                            (buttonClick)="confirmUnlinkItem(item)"
                          />
                        </div>
                      </div>
                    }
                  </div>
                }
              </div>
            </article>
          }
        </div>
      }

      <!-- Connection Create/Edit Dialog -->
      <z-dialog
        [header]="editingConnection() ? 'Editar Conexão Pluggy' : 'Nova Conexão Pluggy'"
        [(visible)]="connectionDialogVisible"
        widthClass="max-w-lg"
      >
        <form class="space-y-4" (ngSubmit)="submitConnection()">
          <div>
            <label for="conn-label" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Nome da conexão *
            </label>
            <input
              id="conn-label"
              zInput
              type="text"
              name="label"
              maxlength="80"
              placeholder="Ex.: Meu Pluggy Família"
              [(ngModel)]="formLabel"
              required
            />
          </div>

          <div>
            <label for="conn-client-id" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Client ID (UUID) *
            </label>
            <input
              id="conn-client-id"
              zInput
              type="text"
              name="clientId"
              placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
              [(ngModel)]="formClientId"
              required
            />
          </div>

          <div>
            <label for="conn-client-secret" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Client Secret {{ editingConnection() ? '(deixe em branco para manter o atual)' : '*' }}
            </label>
            <input
              id="conn-client-secret"
              zInput
              type="password"
              name="clientSecret"
              autocomplete="new-password"
              placeholder="Cole seu Client Secret da Pluggy"
              [(ngModel)]="formClientSecret"
              [required]="!editingConnection()"
            />
          </div>

          <div>
            <label for="conn-webhook-secret" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Webhook Secret (opcional)
            </label>
            <input
              id="conn-webhook-secret"
              zInput
              type="password"
              name="webhookSecret"
              autocomplete="new-password"
              [placeholder]="editingConnection()?.hasWebhookSecret ? 'Deixe em branco para manter o atual' : 'Segredo HMAC configurado na Pluggy'"
              [(ngModel)]="formWebhookSecret"
            />
          </div>

          <div>
            <label for="conn-beneficiary" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Beneficiário padrão (opcional)
            </label>
            <z-select
              inputId="conn-beneficiary"
              name="defaultBeneficiaryId"
              [options]="beneficiaryOptions()"
              placeholder="Nenhum beneficiário padrão"
              [showClear]="true"
              [(ngModel)]="formDefaultBeneficiaryId"
            />
          </div>

          <div class="flex justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
            <z-button label="Cancelar" variant="outline" (buttonClick)="connectionDialogVisible.set(false)" />
            <z-button
              type="submit"
              [label]="editingConnection() ? 'Salvar alterações' : 'Validar e salvar'"
              [loading]="savingConnection()"
              data-testid="save-connection-btn"
            />
          </div>
        </form>
      </z-dialog>

      <!-- Manual Link Item Dialog -->
      <z-dialog header="Vincular Item por ID" [(visible)]="linkItemDialogVisible" widthClass="max-w-md">
        <form class="space-y-4" (ngSubmit)="submitLinkItem()">
          <p class="text-sm text-slate-600 dark:text-slate-400">
            Informe o <code class="font-mono text-xs">itemId</code> (UUID) copiado do painel Meu Pluggy para sincronizar suas contas e cartões.
          </p>
          <div>
            <label for="manual-item-id" class="block text-sm font-medium text-slate-700 dark:text-slate-300 mb-1">
              Item ID (UUID) *
            </label>
            <input
              id="manual-item-id"
              zInput
              type="text"
              name="manualItemId"
              placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
              [(ngModel)]="manualItemId"
              required
            />
          </div>
          <div class="flex justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
            <z-button label="Cancelar" variant="outline" (buttonClick)="linkItemDialogVisible.set(false)" />
            <z-button
              type="submit"
              label="Vincular e sincronizar"
              [loading]="store.syncing()"
              data-testid="confirm-link-item-btn"
            />
          </div>
        </form>
      </z-dialog>
    </section>
  `,
})
export class OpenFinanceConnectionsTabComponent implements OnInit {
  readonly store = inject(OpenFinanceStoreService);
  private readonly catalogStore = inject(CatalogStoreService);
  private readonly widgetService = inject(PluggyConnectWidgetService);
  private readonly confirmService = inject(ZConfirmService);
  private readonly toast = inject(ZToastService);

  readonly connectionDialogVisible = signal(false);
  readonly linkItemDialogVisible = signal(false);
  readonly editingConnection = signal<PluggyConnectionView | null>(null);
  readonly linkingConnection = signal<PluggyConnectionView | null>(null);
  readonly savingConnection = signal(false);
  readonly widgetBusyConnectionId = signal<string | null>(null);

  formLabel = '';
  formClientId = '';
  formClientSecret = '';
  formWebhookSecret = '';
  formDefaultBeneficiaryId: string | null = null;
  manualItemId = '';

  readonly beneficiaryOptions = computed(() =>
    this.catalogStore
      .beneficiaries()
      .filter((b) => b.active)
      .map((b) => ({ label: b.name, value: b.id }))
  );

  ngOnInit(): void {
    void this.store.loadConnections();
    if (this.catalogStore.beneficiaries().length === 0) {
      void this.catalogStore.loadAll();
    }
  }

  openCreateConnection(): void {
    this.editingConnection.set(null);
    this.formLabel = '';
    this.formClientId = '';
    this.formClientSecret = '';
    this.formWebhookSecret = '';
    this.formDefaultBeneficiaryId = null;
    this.connectionDialogVisible.set(true);
  }

  openEditConnection(conn: PluggyConnectionView): void {
    this.editingConnection.set(conn);
    this.formLabel = conn.label;
    this.formClientId = conn.clientId;
    this.formClientSecret = '';
    this.formWebhookSecret = '';
    this.formDefaultBeneficiaryId = conn.defaultBeneficiaryId;
    this.connectionDialogVisible.set(true);
  }

  async submitConnection(): Promise<void> {
    if (!this.formLabel.trim() || !this.formClientId.trim()) {
      return;
    }
    this.savingConnection.set(true);
    try {
      const editing = this.editingConnection();
      if (editing) {
        await this.store.updateConnection(editing.id, {
          label: this.formLabel.trim(),
          clientId: this.formClientId.trim(),
          clientSecret: this.formClientSecret.trim() || null,
          webhookSecret: this.formWebhookSecret.trim() || null,
          clearWebhookSecret: false,
          defaultBeneficiaryId: this.formDefaultBeneficiaryId,
        });
      } else {
        await this.store.createConnection({
          label: this.formLabel.trim(),
          clientId: this.formClientId.trim(),
          clientSecret: this.formClientSecret.trim(),
          webhookSecret: this.formWebhookSecret.trim() || null,
          defaultBeneficiaryId: this.formDefaultBeneficiaryId,
        });
      }
      this.connectionDialogVisible.set(false);
    } catch {
      // Error toast already handled in store
    } finally {
      this.savingConnection.set(false);
    }
  }

  openLinkItemDialog(conn: PluggyConnectionView): void {
    this.linkingConnection.set(conn);
    this.manualItemId = '';
    this.linkItemDialogVisible.set(true);
  }

  async submitLinkItem(): Promise<void> {
    const conn = this.linkingConnection();
    if (!conn || !this.manualItemId.trim()) {
      return;
    }
    try {
      await this.store.linkItem(conn.id, this.manualItemId.trim());
      this.linkItemDialogVisible.set(false);
    } catch {
      // Handled in store
    }
  }

  async connectViaWidget(conn: PluggyConnectionView): Promise<void> {
    this.widgetBusyConnectionId.set(conn.id);
    try {
      const connectToken = await this.store.createConnectToken(conn.id);
      const result = await this.widgetService.open({ connectToken });
      if (result.status === 'success') {
        await this.store.linkItem(conn.id, result.itemId);
      } else if (result.status === 'closed') {
        this.toast.add({
          severity: 'info',
          summary: 'Conexão cancelada',
          detail: 'Nenhum banco foi vinculado.',
        });
      } else {
        this.toast.add({
          severity: 'error',
          summary: 'Erro no Pluggy Connect',
          detail: result.message,
        });
      }
    } catch {
      // Error toast already shown
    } finally {
      this.widgetBusyConnectionId.set(null);
    }
  }

  async reauthenticateItem(conn: PluggyConnectionView, item: BankItemView): Promise<void> {
    this.widgetBusyConnectionId.set(conn.id);
    try {
      const connectToken = await this.store.createConnectToken(conn.id, item.id);
      const result = await this.widgetService.open({
        connectToken,
        updateItem: item.externalItemId,
      });
      if (result.status === 'success') {
        await this.store.syncItem(item.id, false);
      } else if (result.status === 'error') {
        this.toast.add({
          severity: 'error',
          summary: 'Erro ao reautenticar',
          detail: result.message,
        });
      }
    } catch {
      // Handled in store
    } finally {
      this.widgetBusyConnectionId.set(null);
    }
  }

  confirmDeleteConnection(conn: PluggyConnectionView): void {
    this.confirmService.confirm({
      header: 'Remover conexão Pluggy?',
      message: `A conexão "${conn.label}" e os espelhos bancários serão removidos. Todos os lançamentos já importados ou conciliados nos seus orçamentos serão mantidos intactos.`,
      acceptLabel: 'Remover conexão',
      accept: () => {
        void this.store.deleteConnection(conn.id);
      },
    });
  }

  confirmUnlinkItem(item: BankItemView): void {
    this.confirmService.confirm({
      header: 'Desconectar banco?',
      message: `O vínculo com "${item.connectorName}" será removido. Todos os lançamentos já importados ou conciliados nos seus orçamentos serão mantidos intactos.`,
      acceptLabel: 'Remover banco',
      accept: () => {
        void this.store.unlinkItem(item.id);
      },
    });
  }

  async copyWebhookUrl(url: string): Promise<void> {
    try {
      if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(url);
      }
      this.toast.add({
        severity: 'success',
        summary: 'URL copiada',
        detail: 'Cole esta URL no painel de Webhooks da Pluggy.',
      });
    } catch {
      this.toast.add({
        severity: 'info',
        summary: 'URL do Webhook',
        detail: url,
      });
    }
  }

  statusLabel(status: BankItemView['executionStatus']): string {
    switch (status) {
      case 'UPDATED':
        return 'Atualizado';
      case 'UPDATING':
        return 'Atualizando';
      case 'LOGIN_ERROR':
        return 'Erro de login';
      case 'OUTDATED':
        return 'Desatualizado';
      case 'WAITING_USER_INPUT':
        return 'Aguardando ação';
      case 'ERROR':
        return 'Erro';
      default:
        return 'Criado';
    }
  }

  statusVariant(status: BankItemView['executionStatus']): 'default' | 'sky' | 'rose' | 'amber' | 'slate' {
    switch (status) {
      case 'UPDATED':
        return 'sky';
      case 'UPDATING':
        return 'default';
      case 'LOGIN_ERROR':
      case 'ERROR':
        return 'rose';
      case 'OUTDATED':
      case 'WAITING_USER_INPUT':
        return 'amber';
      default:
        return 'slate';
    }
  }
}

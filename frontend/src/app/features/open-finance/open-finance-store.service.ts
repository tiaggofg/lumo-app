import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ZToastService } from '../../shared/ui';
import { BudgetsStoreService } from '../budgets/budgets-store.service';
import { OpenFinanceApiService } from './open-finance-api.service';
import {
  BatchItemRef,
  BatchResult,
  CandidatesResult,
  CategoryMappingView,
  CreateConnectionRequest,
  CreditCardDetailView,
  ImportInboxRequest,
  ImportResult,
  InboxFilter,
  InboxItemView,
  InboxSourceType,
  LinkItemResult,
  OpenFinanceOverviewView,
  PluggyConnectionView,
  ReconcileResult,
  SyncAllResult,
  SyncSummary,
  UpdateAccountConfigRequest,
  UpdateConnectionRequest,
} from './open-finance.models';

@Injectable({ providedIn: 'root' })
export class OpenFinanceStoreService {
  private readonly api = inject(OpenFinanceApiService);
  private readonly toast = inject(ZToastService);
  private readonly budgetsStore = inject(BudgetsStoreService);

  readonly loadingOverview = signal(false);
  readonly loadingConnections = signal(false);
  readonly loadingInbox = signal(false);
  readonly loadingCardDetail = signal(false);
  readonly loadingCategories = signal(false);
  readonly syncing = signal(false);

  readonly overviewError = signal<string | null>(null);
  readonly connectionsError = signal<string | null>(null);
  readonly inboxError = signal<string | null>(null);
  readonly cardDetailError = signal<string | null>(null);

  readonly overview = signal<OpenFinanceOverviewView | null>(null);
  readonly connections = signal<PluggyConnectionView[]>([]);
  readonly encryptionConfigured = signal<boolean>(true);
  readonly inboxItems = signal<InboxItemView[]>([]);
  readonly pendingInboxCount = signal<number>(0);
  readonly inboxFilter = signal<InboxFilter>({ status: 'PENDING_REVIEW' });
  readonly selectedCardDetail = signal<CreditCardDetailView | null>(null);
  readonly categoryMappings = signal<CategoryMappingView[]>([]);

  readonly hasConnections = computed(() => {
    const ov = this.overview();
    if (ov) {
      return ov.hasConnections;
    }
    return this.connections().length > 0;
  });

  async loadOverview(): Promise<void> {
    this.loadingOverview.set(true);
    this.overviewError.set(null);
    try {
      const data = await firstValueFrom(this.api.getOverview());
      this.overview.set(data);
      this.pendingInboxCount.set(data.pendingInboxCount);
    } catch (err) {
      this.overviewError.set(this.extractErrorMessage(err, 'Erro ao carregar contas e cartões.'));
    } finally {
      this.loadingOverview.set(false);
    }
  }

  async loadConnections(): Promise<void> {
    this.loadingConnections.set(true);
    this.connectionsError.set(null);
    try {
      const data = await firstValueFrom(this.api.listConnections());
      this.encryptionConfigured.set(data.encryptionConfigured);
      this.connections.set(data.connections);
    } catch (err) {
      this.connectionsError.set(this.extractErrorMessage(err, 'Erro ao carregar conexões Pluggy.'));
    } finally {
      this.loadingConnections.set(false);
    }
  }

  async createConnection(payload: CreateConnectionRequest): Promise<PluggyConnectionView> {
    try {
      const created = await firstValueFrom(this.api.createConnection(payload));
      this.toast.add({
        severity: 'success',
        summary: 'Conexão cadastrada',
        detail: `Aplicação "${created.label}" validada e salva com segurança.`,
      });
      await Promise.all([this.loadConnections(), this.loadOverview()]);
      return created;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao cadastrar conexão',
        detail: this.extractErrorMessage(err, 'Verifique clientId e clientSecret.'),
      });
      throw err;
    }
  }

  async updateConnection(id: string, payload: UpdateConnectionRequest): Promise<PluggyConnectionView> {
    try {
      const updated = await firstValueFrom(this.api.updateConnection(id, payload));
      this.toast.add({
        severity: 'success',
        summary: 'Conexão atualizada',
        detail: `Alterações em "${updated.label}" salvas.`,
      });
      await this.loadConnections();
      return updated;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao atualizar conexão',
        detail: this.extractErrorMessage(err, 'Não foi possível salvar as alterações.'),
      });
      throw err;
    }
  }

  async deleteConnection(id: string): Promise<void> {
    try {
      await firstValueFrom(this.api.deleteConnection(id));
      this.toast.add({
        severity: 'success',
        summary: 'Conexão removida',
        detail: 'Lançamentos já importados no orçamento foram preservados.',
      });
      await Promise.all([this.loadConnections(), this.loadOverview(), this.loadInbox()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao remover conexão',
        detail: this.extractErrorMessage(err, 'Não foi possível remover a conexão.'),
      });
      throw err;
    }
  }

  async createConnectToken(connectionId: string, bankItemId?: string | null): Promise<string> {
    try {
      const res = await firstValueFrom(this.api.createConnectToken(connectionId, bankItemId));
      return res.accessToken;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao iniciar Pluggy Connect',
        detail: this.extractErrorMessage(err, 'Não foi possível gerar o connectToken.'),
      });
      throw err;
    }
  }

  async linkItem(connectionId: string, itemId: string): Promise<LinkItemResult> {
    this.syncing.set(true);
    try {
      const res = await firstValueFrom(this.api.linkItem(connectionId, itemId));
      this.toast.add({
        severity: 'success',
        summary: 'Banco vinculado',
        detail: `${res.item.connectorName}: ${res.initialSync.accountsSynced} conta(s) sincronizada(s).`,
      });
      await Promise.all([this.loadConnections(), this.loadOverview(), this.loadInbox()]);
      return res;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao vincular banco',
        detail: this.extractErrorMessage(err, 'Verifique o itemId informado.'),
      });
      throw err;
    } finally {
      this.syncing.set(false);
    }
  }

  async unlinkItem(itemId: string): Promise<void> {
    try {
      await firstValueFrom(this.api.unlinkItem(itemId));
      this.toast.add({
        severity: 'success',
        summary: 'Banco desconectado',
        detail: 'Os lançamentos já presentes nos orçamentos foram mantidos.',
      });
      await Promise.all([this.loadConnections(), this.loadOverview(), this.loadInbox()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao remover banco',
        detail: this.extractErrorMessage(err, 'Não foi possível remover o item.'),
      });
      throw err;
    }
  }

  async syncItem(itemId: string, remoteRefresh = true): Promise<SyncSummary> {
    this.syncing.set(true);
    try {
      const summary = await firstValueFrom(this.api.syncItem(itemId, remoteRefresh));
      this.toast.add({
        severity: 'success',
        summary: `Sincronização concluída (${summary.connectorName})`,
        detail: `${summary.transactionsAdded} nova(s), ${summary.transactionsUpdated} atualizada(s), ${summary.billsSynced} fatura(s).`,
      });
      await Promise.all([this.loadConnections(), this.loadOverview(), this.loadInbox()]);
      return summary;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao sincronizar banco',
        detail: this.extractErrorMessage(err, 'Falha na sincronização com a Pluggy.'),
      });
      throw err;
    } finally {
      this.syncing.set(false);
    }
  }

  async syncAll(remoteRefresh = false): Promise<SyncAllResult> {
    this.syncing.set(true);
    try {
      const result = await firstValueFrom(this.api.syncAll(remoteRefresh));
      const severity = result.failedCount > 0 ? 'warn' : 'success';
      this.toast.add({
        severity,
        summary: 'Sincronização geral concluída',
        detail: `${result.succeededCount} de ${result.totalItems} banco(s) atualizado(s).`,
      });
      await Promise.all([this.loadConnections(), this.loadOverview(), this.loadInbox()]);
      return result;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro na sincronização geral',
        detail: this.extractErrorMessage(err, 'Falha ao sincronizar bancos.'),
      });
      throw err;
    } finally {
      this.syncing.set(false);
    }
  }

  async updateAccountConfig(accountId: string, payload: UpdateAccountConfigRequest): Promise<void> {
    try {
      await firstValueFrom(this.api.updateAccountConfig(accountId, payload));
      this.toast.add({
        severity: 'success',
        summary: 'Conta atualizada',
        detail: 'Preferências da conta aplicadas imediatamente à Caixa de Entrada.',
      });
      await Promise.all([this.loadOverview(), this.loadInbox()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao atualizar conta',
        detail: this.extractErrorMessage(err, 'Não foi possível salvar a configuração da conta.'),
      });
      throw err;
    }
  }

  async loadCreditCardDetail(
    accountId: string,
    billId?: string | null,
    search?: string | null
  ): Promise<void> {
    this.loadingCardDetail.set(true);
    this.cardDetailError.set(null);
    try {
      const detail = await firstValueFrom(this.api.getCreditCardDetail(accountId, billId, search));
      this.selectedCardDetail.set(detail);
    } catch (err) {
      this.cardDetailError.set(this.extractErrorMessage(err, 'Erro ao carregar fatura do cartão.'));
    } finally {
      this.loadingCardDetail.set(false);
    }
  }

  clearCardDetail(): void {
    this.selectedCardDetail.set(null);
    this.cardDetailError.set(null);
  }

  async loadInbox(partialFilter?: Partial<InboxFilter>): Promise<void> {
    const nextFilter = partialFilter ? { ...this.inboxFilter(), ...partialFilter } : this.inboxFilter();
    this.inboxFilter.set(nextFilter);
    this.loadingInbox.set(true);
    this.inboxError.set(null);
    try {
      const page = await firstValueFrom(this.api.listInbox(nextFilter));
      this.inboxItems.set(page.items);
      this.pendingInboxCount.set(page.pendingCount);
    } catch (err) {
      this.inboxError.set(this.extractErrorMessage(err, 'Erro ao carregar Caixa de Entrada.'));
    } finally {
      this.loadingInbox.set(false);
    }
  }

  async findCandidates(
    sourceType: InboxSourceType,
    id: string,
    competenceMonth?: string | null
  ): Promise<CandidatesResult> {
    return firstValueFrom(this.api.findCandidates(sourceType, id, competenceMonth));
  }

  async importInboxItem(
    sourceType: InboxSourceType,
    id: string,
    payload: ImportInboxRequest
  ): Promise<ImportResult> {
    try {
      const result = await firstValueFrom(this.api.importInboxItem(sourceType, id, payload));
      this.toast.add({
        severity: 'success',
        summary: 'Lançamento importado',
        detail: result.budgetCreated
          ? `Orçamento ${result.competenceMonth} criado automaticamente e lançamento gravado.`
          : `Lançamento gravado no orçamento ${result.competenceMonth}.`,
      });
      await Promise.all([this.loadInbox(), this.loadOverview(), this.budgetsStore.loadBudgets().catch(() => undefined)]);
      return result;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao importar item',
        detail: this.extractErrorMessage(err, 'Não foi possível importar o lançamento.'),
      });
      throw err;
    }
  }

  async batchImportInbox(items: BatchItemRef[]): Promise<BatchResult> {
    try {
      const result = await firstValueFrom(this.api.batchImportInbox(items));
      this.toast.add({
        severity: result.failedCount > 0 ? 'warn' : 'success',
        summary: 'Importação em lote concluída',
        detail: `${result.succeededCount} importado(s)${result.failedCount > 0 ? `, ${result.failedCount} com erro` : ''}.`,
      });
      await Promise.all([this.loadInbox(), this.loadOverview(), this.budgetsStore.loadBudgets().catch(() => undefined)]);
      return result;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro na importação em lote',
        detail: this.extractErrorMessage(err, 'Falha ao importar itens selecionados.'),
      });
      throw err;
    }
  }

  async reconcileInboxItem(
    sourceType: InboxSourceType,
    id: string,
    transactionId: string
  ): Promise<ReconcileResult> {
    try {
      const result = await firstValueFrom(this.api.reconcileInboxItem(sourceType, id, transactionId));
      this.toast.add({
        severity: 'success',
        summary: 'Lançamento conciliado',
        detail: 'Valor e status atualizados no orçamento mensal.',
      });
      await Promise.all([this.loadInbox(), this.loadOverview(), this.budgetsStore.loadBudgets().catch(() => undefined)]);
      return result;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao conciliar item',
        detail: this.extractErrorMessage(err, 'Não foi possível conciliar o lançamento.'),
      });
      throw err;
    }
  }

  async ignoreInboxItem(sourceType: InboxSourceType, id: string): Promise<void> {
    try {
      await firstValueFrom(this.api.ignoreInboxItem(sourceType, id));
      this.toast.add({
        severity: 'info',
        summary: 'Item ignorado',
        detail: 'Você pode restaurá-lo a qualquer momento na aba Ignorados.',
      });
      await Promise.all([this.loadInbox(), this.loadOverview()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao ignorar item',
        detail: this.extractErrorMessage(err, 'Não foi possível ignorar o item.'),
      });
      throw err;
    }
  }

  async batchIgnoreInbox(items: BatchItemRef[]): Promise<BatchResult> {
    try {
      const result = await firstValueFrom(this.api.batchIgnoreInbox(items));
      this.toast.add({
        severity: result.failedCount > 0 ? 'warn' : 'info',
        summary: 'Itens ignorados em lote',
        detail: `${result.succeededCount} ignorado(s).`,
      });
      await Promise.all([this.loadInbox(), this.loadOverview()]);
      return result;
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao ignorar itens',
        detail: this.extractErrorMessage(err, 'Não foi possível ignorar os itens selecionados.'),
      });
      throw err;
    }
  }

  async restoreInboxItem(sourceType: InboxSourceType, id: string): Promise<void> {
    try {
      await firstValueFrom(this.api.restoreInboxItem(sourceType, id));
      this.toast.add({
        severity: 'success',
        summary: 'Item restaurado',
        detail: 'Movido novamente para Pendentes na Caixa de Entrada.',
      });
      await Promise.all([this.loadInbox(), this.loadOverview()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao restaurar item',
        detail: this.extractErrorMessage(err, 'Não foi possível restaurar o item.'),
      });
      throw err;
    }
  }

  async loadCategoryMappings(search?: string | null): Promise<void> {
    this.loadingCategories.set(true);
    try {
      const list = await firstValueFrom(this.api.listCategoryMappings(search));
      this.categoryMappings.set(list);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao carregar categorias Pluggy',
        detail: this.extractErrorMessage(err, 'Tente novamente.'),
      });
    } finally {
      this.loadingCategories.set(false);
    }
  }

  async syncPluggyCategories(): Promise<void> {
    this.loadingCategories.set(true);
    try {
      const res = await firstValueFrom(this.api.syncPluggyCategories());
      this.toast.add({
        severity: 'success',
        summary: 'Catálogo Pluggy atualizado',
        detail: `${res.syncedCount} categorias sincronizadas.`,
      });
      await this.loadCategoryMappings();
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao atualizar categorias Pluggy',
        detail: this.extractErrorMessage(err, 'Cadastre uma conexão Pluggy ativa primeiro.'),
      });
      this.loadingCategories.set(false);
    }
  }

  async upsertCategoryMapping(pluggyCategoryId: string, lumoCategoryId: string): Promise<void> {
    try {
      await firstValueFrom(this.api.upsertCategoryMapping(pluggyCategoryId, lumoCategoryId));
      this.toast.add({
        severity: 'success',
        summary: 'Mapeamento salvo',
        detail: 'Sugestão atualizada para itens pendentes na Caixa de Entrada.',
      });
      await Promise.all([this.loadCategoryMappings(), this.loadInbox()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao salvar mapeamento',
        detail: this.extractErrorMessage(err, 'Não foi possível atualizar o mapeamento.'),
      });
      throw err;
    }
  }

  async deleteCategoryMapping(pluggyCategoryId: string): Promise<void> {
    try {
      await firstValueFrom(this.api.deleteCategoryMapping(pluggyCategoryId));
      this.toast.add({
        severity: 'info',
        summary: 'Mapeamento removido',
        detail: 'A categoria Pluggy não sugerirá mais uma categoria Lumo.',
      });
      await Promise.all([this.loadCategoryMappings(), this.loadInbox()]);
    } catch (err) {
      this.toast.add({
        severity: 'error',
        summary: 'Erro ao remover mapeamento',
        detail: this.extractErrorMessage(err, 'Não foi possível remover o mapeamento.'),
      });
      throw err;
    }
  }

  extractErrorMessage(err: unknown, fallback: string): string {
    if (err instanceof HttpErrorResponse) {
      const body = err.error;
      if (body && typeof body === 'object' && typeof body.detail === 'string' && body.detail.trim()) {
        return body.detail;
      }
      if (typeof body === 'string' && body.trim()) {
        return body;
      }
    }
    if (err instanceof Error && err.message) {
      return err.message;
    }
    return fallback;
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  BatchItemRef,
  BatchResult,
  CandidatesResult,
  CategoryMappingView,
  ConnectTokenResult,
  ConnectionsListView,
  CreateConnectionRequest,
  CreditCardDetailView,
  ImportInboxRequest,
  ImportResult,
  InboxFilter,
  InboxPageView,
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
export class OpenFinanceApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/open-finance';

  listConnections(): Observable<ConnectionsListView> {
    return this.http.get<ConnectionsListView>(`${this.baseUrl}/connections`);
  }

  createConnection(payload: CreateConnectionRequest): Observable<PluggyConnectionView> {
    return this.http.post<PluggyConnectionView>(`${this.baseUrl}/connections`, payload);
  }

  updateConnection(id: string, payload: UpdateConnectionRequest): Observable<PluggyConnectionView> {
    return this.http.put<PluggyConnectionView>(`${this.baseUrl}/connections/${id}`, payload);
  }

  deleteConnection(id: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/connections/${id}`);
  }

  createConnectToken(connectionId: string, bankItemId?: string | null): Observable<ConnectTokenResult> {
    let params = new HttpParams();
    if (bankItemId) {
      params = params.set('itemId', bankItemId);
    }
    return this.http.post<ConnectTokenResult>(
      `${this.baseUrl}/connections/${connectionId}/connect-token`,
      {},
      { params }
    );
  }

  linkItem(connectionId: string, itemId: string): Observable<LinkItemResult> {
    return this.http.post<LinkItemResult>(`${this.baseUrl}/connections/${connectionId}/items`, {
      itemId,
    });
  }

  unlinkItem(itemId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/items/${itemId}`);
  }

  syncItem(itemId: string, remoteRefresh = true): Observable<SyncSummary> {
    const params = new HttpParams().set('remoteRefresh', String(remoteRefresh));
    return this.http.post<SyncSummary>(`${this.baseUrl}/items/${itemId}/sync`, {}, { params });
  }

  syncAll(remoteRefresh = false): Observable<SyncAllResult> {
    const params = new HttpParams().set('remoteRefresh', String(remoteRefresh));
    return this.http.post<SyncAllResult>(`${this.baseUrl}/sync`, {}, { params });
  }

  getOverview(): Observable<OpenFinanceOverviewView> {
    return this.http.get<OpenFinanceOverviewView>(`${this.baseUrl}/overview`);
  }

  updateAccountConfig(accountId: string, payload: UpdateAccountConfigRequest): Observable<unknown> {
    return this.http.patch(`${this.baseUrl}/accounts/${accountId}`, payload);
  }

  getCreditCardDetail(
    accountId: string,
    billId?: string | null,
    search?: string | null
  ): Observable<CreditCardDetailView> {
    let params = new HttpParams();
    if (billId) {
      params = params.set('billId', billId);
    }
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }
    return this.http.get<CreditCardDetailView>(
      `${this.baseUrl}/accounts/${accountId}/credit-card`,
      { params }
    );
  }

  listInbox(filter: InboxFilter): Observable<InboxPageView> {
    let params = new HttpParams();
    if (filter.status) {
      params = params.set('status', filter.status);
    }
    if (filter.accountId) {
      params = params.set('accountId', filter.accountId);
    }
    if (filter.sourceType) {
      params = params.set('sourceType', filter.sourceType);
    }
    if (filter.competenceMonth) {
      params = params.set('competenceMonth', filter.competenceMonth);
    }
    if (filter.search && filter.search.trim()) {
      params = params.set('search', filter.search.trim());
    }
    return this.http.get<InboxPageView>(`${this.baseUrl}/inbox`, { params });
  }

  findCandidates(
    sourceType: InboxSourceType,
    id: string,
    competenceMonth?: string | null
  ): Observable<CandidatesResult> {
    let params = new HttpParams();
    if (competenceMonth) {
      params = params.set('competenceMonth', competenceMonth);
    }
    return this.http.get<CandidatesResult>(
      `${this.baseUrl}/inbox/${sourceType}/${id}/candidates`,
      { params }
    );
  }

  importInboxItem(
    sourceType: InboxSourceType,
    id: string,
    payload: ImportInboxRequest
  ): Observable<ImportResult> {
    return this.http.post<ImportResult>(
      `${this.baseUrl}/inbox/${sourceType}/${id}/import`,
      payload
    );
  }

  batchImportInbox(items: BatchItemRef[]): Observable<BatchResult> {
    return this.http.post<BatchResult>(`${this.baseUrl}/inbox/batch-import`, { items });
  }

  reconcileInboxItem(
    sourceType: InboxSourceType,
    id: string,
    transactionId: string
  ): Observable<ReconcileResult> {
    return this.http.post<ReconcileResult>(
      `${this.baseUrl}/inbox/${sourceType}/${id}/reconcile`,
      { transactionId }
    );
  }

  ignoreInboxItem(sourceType: InboxSourceType, id: string): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/inbox/${sourceType}/${id}/ignore`, {});
  }

  batchIgnoreInbox(items: BatchItemRef[]): Observable<BatchResult> {
    return this.http.post<BatchResult>(`${this.baseUrl}/inbox/batch-ignore`, { items });
  }

  restoreInboxItem(sourceType: InboxSourceType, id: string): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/inbox/${sourceType}/${id}/restore`, {});
  }

  listCategoryMappings(search?: string | null): Observable<CategoryMappingView[]> {
    let params = new HttpParams();
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }
    return this.http.get<CategoryMappingView[]>(`${this.baseUrl}/category-mappings`, { params });
  }

  syncPluggyCategories(): Observable<{ syncedCount: number }> {
    return this.http.post<{ syncedCount: number }>(`${this.baseUrl}/categories/sync`, {});
  }

  upsertCategoryMapping(pluggyCategoryId: string, lumoCategoryId: string): Observable<unknown> {
    return this.http.put(`${this.baseUrl}/category-mappings/${pluggyCategoryId}`, {
      lumoCategoryId,
    });
  }

  deleteCategoryMapping(pluggyCategoryId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/category-mappings/${pluggyCategoryId}`);
  }
}

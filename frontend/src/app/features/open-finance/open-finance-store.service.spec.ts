import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ZToastService } from '../../shared/ui';
import { BudgetsStoreService } from '../budgets/budgets-store.service';
import { OpenFinanceApiService } from './open-finance-api.service';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('OpenFinanceStoreService', () => {
  let store: OpenFinanceStoreService;
  let apiMock: Record<string, ReturnType<typeof vi.fn>>;
  let toastMock: { add: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    apiMock = {
      getOverview: vi.fn().mockReturnValue(
        of({
          hasConnections: true,
          totalBankBalance: 1500,
          pendingInboxCount: 3,
          bankAccounts: [],
          creditCards: [],
        })
      ),
      listConnections: vi.fn().mockReturnValue(
        of({ encryptionConfigured: true, connections: [] })
      ),
      createConnection: vi.fn().mockReturnValue(of({ id: 'c1', label: 'Família' })),
      updateConnection: vi.fn().mockReturnValue(of({ id: 'c1', label: 'Atualizada' })),
      deleteConnection: vi.fn().mockReturnValue(of(undefined)),
      createConnectToken: vi.fn().mockReturnValue(of({ accessToken: 'tok-1', externalItemId: null })),
      linkItem: vi.fn().mockReturnValue(
        of({
          item: { id: 'i1', connectorName: 'Nubank' },
          initialSync: { accountsSynced: 2, transactionsAdded: 4, transactionsUpdated: 0, billsSynced: 1 },
        })
      ),
      unlinkItem: vi.fn().mockReturnValue(of(undefined)),
      syncItem: vi.fn().mockReturnValue(
        of({ bankItemId: 'i1', connectorName: 'Nubank', transactionsAdded: 1, transactionsUpdated: 2, billsSynced: 1 })
      ),
      syncAll: vi.fn().mockReturnValue(of({ totalItems: 1, succeededCount: 1, failedCount: 0, outcomes: [] })),
      updateAccountConfig: vi.fn().mockReturnValue(of({})),
      getCreditCardDetail: vi.fn().mockReturnValue(of({ card: { id: 'cc1' }, bills: [], selectedBill: null, filteredPurchasesTotal: 0, purchases: [] })),
      listInbox: vi.fn().mockReturnValue(of({ pendingCount: 2, items: [] })),
      importInboxItem: vi.fn().mockReturnValue(of({ budgetCreated: true, competenceMonth: '2026-12' })),
      batchImportInbox: vi.fn().mockReturnValue(of({ totalRequested: 2, succeededCount: 2, failedCount: 0, errors: [] })),
      reconcileInboxItem: vi.fn().mockReturnValue(of({ updatedAmount: 100, updatedStatus: 'SETTLED' })),
      ignoreInboxItem: vi.fn().mockReturnValue(of(undefined)),
      batchIgnoreInbox: vi.fn().mockReturnValue(of({ totalRequested: 1, succeededCount: 1, failedCount: 0, errors: [] })),
      restoreInboxItem: vi.fn().mockReturnValue(of(undefined)),
      listCategoryMappings: vi.fn().mockReturnValue(of([])),
      syncPluggyCategories: vi.fn().mockReturnValue(of({ syncedCount: 15 })),
      upsertCategoryMapping: vi.fn().mockReturnValue(of({})),
      deleteCategoryMapping: vi.fn().mockReturnValue(of(undefined)),
    };
    toastMock = { add: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        { provide: OpenFinanceApiService, useValue: apiMock },
        { provide: ZToastService, useValue: toastMock },
        { provide: BudgetsStoreService, useValue: { loadBudgets: vi.fn().mockResolvedValue(undefined) } },
      ],
    });
    store = TestBed.inject(OpenFinanceStoreService);
  });

  it('should load overview and update pendingInboxCount', async () => {
    await store.loadOverview();
    expect(store.overview()?.totalBankBalance).toBe(1500);
    expect(store.pendingInboxCount()).toBe(3);
  });

  it('should capture RFC 9457 error message on overview failure', async () => {
    apiMock['getOverview'].mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 500, error: { detail: 'Falha no banco' } }))
    );
    await store.loadOverview();
    expect(store.overviewError()).toBe('Falha no banco');
  });

  it('should load connections and encryptionConfigured flag', async () => {
    apiMock['listConnections'].mockReturnValueOnce(
      of({ encryptionConfigured: false, connections: [] })
    );
    await store.loadConnections();
    expect(store.encryptionConfigured()).toBe(false);
  });

  it('should create connection and show success toast', async () => {
    await store.createConnection({ label: 'Família', clientId: 'u1', clientSecret: 's1' });
    expect(toastMock.add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'success' }));
  });

  it('should show error toast and rethrow when createConnection fails', async () => {
    apiMock['createConnection'].mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 422, error: { detail: 'Credenciais inválidas' } }))
    );
    await expect(
      store.createConnection({ label: 'Bad', clientId: 'u1', clientSecret: 'bad' })
    ).rejects.toBeTruthy();
    expect(toastMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ severity: 'error', detail: 'Credenciais inválidas' })
    );
  });

  it('should link item and sync all updating state', async () => {
    await store.linkItem('c1', 'ext-1');
    await store.syncAll();
    expect(apiMock['linkItem']).toHaveBeenCalledWith('c1', 'ext-1');
    expect(apiMock['syncAll']).toHaveBeenCalled();
  });

  it('should import and reconcile inbox items reloading budgets', async () => {
    await store.importInboxItem('BANK_TRANSACTION', 'tx-1', {
      competenceMonth: '2026-12',
      type: 'EXPENSE',
      description: 'Mercado',
      amount: 100,
      status: 'SETTLED',
      dueDate: '2026-12-01',
      paymentDate: '2026-12-01',
      categoryId: null,
      beneficiaryId: null,
      originId: null,
      notes: null,
    });
    await store.reconcileInboxItem('BANK_TRANSACTION', 'tx-2', 'btx-1');
    expect(apiMock['importInboxItem']).toHaveBeenCalled();
    expect(apiMock['reconcileInboxItem']).toHaveBeenCalled();
  });

  it('should ignore, restore and run batch actions', async () => {
    await store.ignoreInboxItem('BANK_TRANSACTION', 'tx-1');
    await store.restoreInboxItem('BANK_TRANSACTION', 'tx-1');
    await store.batchImportInbox([{ sourceType: 'BANK_TRANSACTION', id: 'tx-1' }]);
    await store.batchIgnoreInbox([{ sourceType: 'BANK_TRANSACTION', id: 'tx-2' }]);
    expect(apiMock['batchImportInbox']).toHaveBeenCalled();
    expect(apiMock['batchIgnoreInbox']).toHaveBeenCalled();
  });

  it('should manage category mappings and sync Pluggy categories', async () => {
    await store.syncPluggyCategories();
    await store.upsertCategoryMapping('10010000', 'cat-1');
    await store.deleteCategoryMapping('10010000');
    expect(apiMock['syncPluggyCategories']).toHaveBeenCalled();
    expect(apiMock['upsertCategoryMapping']).toHaveBeenCalledWith('10010000', 'cat-1');
    expect(apiMock['deleteCategoryMapping']).toHaveBeenCalledWith('10010000');
  });

  it('should load and clear credit card detail', async () => {
    await store.loadCreditCardDetail('cc-1', null, 'uber');
    expect(store.selectedCardDetail()?.card.id).toBe('cc1');
    store.clearCardDetail();
    expect(store.selectedCardDetail()).toBeNull();
  });
});

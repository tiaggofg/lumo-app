import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Transaction } from '../../core/models/api.models';
import { BudgetsStoreService } from './budgets-store.service';

describe('BudgetsStoreService', () => {
  let store: BudgetsStoreService;
  let httpMock: HttpTestingController;

  const emptyDetail = {
    id: 'b-1',
    competenceMonth: '2026-11',
    summary: {
      plannedIncome: 0,
      realizedIncome: 0,
      plannedExpense: 100,
      realizedExpense: 100,
      plannedBalance: -100,
      realizedBalance: -100,
    },
    statusCounts: { estimated: 0, pending: 0, settled: 1 },
    expensesByCategory: [],
    expensesByBeneficiary: [],
    createdAt: '',
    updatedAt: '',
  };

  const makeTxn = (overrides: Partial<Transaction>): Transaction => ({
    id: 't-default',
    monthlyBudgetId: 'b-1',
    type: 'EXPENSE',
    description: 'Item',
    amount: 100,
    status: 'PENDING',
    dueDate: '2026-11-10',
    paymentDate: null,
    notes: null,
    categoryId: null,
    categoryName: null,
    categoryColor: null,
    beneficiaryId: null,
    beneficiaryName: null,
    sourceRecurringTransactionId: null,
    installmentCurrent: null,
    installmentTotal: null,
    createdAt: '',
    updatedAt: '',
    ...overrides,
  });

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    store = TestBed.inject(BudgetsStoreService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should send filter query params, consume grouped response and reset filters', async () => {
    const inc = makeTxn({ id: 'i-1', type: 'INCOME', description: 'Salário', amount: 5000 });
    const exp = makeTxn({ id: 'e-1', type: 'EXPENSE', description: 'Água', amount: 180 });

    const promise = store.updateFilters('b-1', {
      type: 'EXPENSE',
      status: 'ESTIMATED',
      categoryId: 'c1',
      beneficiaryId: 'ben1',
      search: 'água',
    });
    expect(store.loadingTransactions()).toBe(true);

    const req = httpMock.expectOne(
      (r) =>
        r.url === '/api/v1/budgets/b-1/transactions' &&
        r.params.get('type') === 'EXPENSE' &&
        r.params.get('status') === 'ESTIMATED' &&
        r.params.get('categoryId') === 'c1' &&
        r.params.get('beneficiaryId') === 'ben1' &&
        r.params.get('search') === 'água'
    );
    req.flush({ incomes: [inc], expenses: [exp] });
    await promise;

    expect(store.loadingTransactions()).toBe(false);
    expect(store.incomes()).toEqual([inc]);
    expect(store.expenses()).toEqual([exp]);
    expect(store.transactions()).toEqual([inc, exp]);

    const resetPromise = store.resetFilters('b-1');
    expect(store.loadingTransactions()).toBe(true);
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ incomes: [], expenses: [] });
    await resetPromise;
    expect(store.loadingTransactions()).toBe(false);
    expect(store.filters().search).toBe('');
    expect(store.transactions()).toEqual([]);
  });

  it('should ignore stale out-of-order transaction responses and keep loading until latest completes', async () => {
    const staleTxn = makeTxn({ id: 'e-stale', description: 'Stale', amount: 50 });
    const freshTxn = makeTxn({ id: 'e-fresh', description: 'Fresh', amount: 900 });

    const first = store.updateFilters('b-1', { search: 'first' });
    const firstReq = httpMock.expectOne((r) => r.params.get('search') === 'first');

    const second = store.updateFilters('b-1', { search: 'second' });
    const secondReq = httpMock.expectOne((r) => r.params.get('search') === 'second');

    expect(store.loadingTransactions()).toBe(true);

    // Older request finishes first — must NOT overwrite state or clear loadingTransactions
    firstReq.flush({ incomes: [], expenses: [staleTxn] });
    await first;
    expect(store.transactions()).toEqual([]);
    expect(store.loadingTransactions()).toBe(true);

    // Latest request finishes — updates state and clears loadingTransactions
    secondReq.flush({ incomes: [], expenses: [freshTxn] });
    await second;
    expect(store.transactions()).toEqual([freshTxn]);
    expect(store.loadingTransactions()).toBe(false);
  });

  it('should clear stale data when switching budgetId and ignore late response from previous budget', async () => {
    const inc1 = makeTxn({ id: 'i-1', monthlyBudgetId: 'b-1', type: 'INCOME', description: 'B1 Inc' });
    store.currentDetail.set(emptyDetail);
    store.incomes.set([inc1]);

    const firstLoad = store.loadBudgetDetail('b-1');
    const b1DetailReq = httpMock.expectOne('/api/v1/budgets/b-1');
    const b1TxnsReq = httpMock.expectOne('/api/v1/budgets/b-1/transactions');

    const secondLoad = store.loadBudgetDetail('b-2');
    // Immediately cleared because budgetId changed
    expect(store.currentDetail()).toBeNull();
    expect(store.incomes()).toEqual([]);
    expect(store.expenses()).toEqual([]);
    expect(store.loadingDetail()).toBe(true);

    const b2DetailReq = httpMock.expectOne('/api/v1/budgets/b-2');
    const b2TxnsReq = httpMock.expectOne('/api/v1/budgets/b-2/transactions');

    const b2Detail = { ...emptyDetail, id: 'b-2', competenceMonth: '2026-12' };
    const b2Exp = makeTxn({ id: 'e-2', monthlyBudgetId: 'b-2', description: 'B2 Exp' });

    // Stale b-1 resolves first and must be ignored
    b1DetailReq.flush(emptyDetail);
    b1TxnsReq.flush({ incomes: [inc1], expenses: [] });
    await firstLoad;
    expect(store.currentDetail()).toBeNull();
    expect(store.transactions()).toEqual([]);
    expect(store.loadingDetail()).toBe(true);

    // Active b-2 resolves
    b2DetailReq.flush(b2Detail);
    b2TxnsReq.flush({ incomes: [], expenses: [b2Exp] });
    await secondLoad;
    expect(store.currentDetail()?.id).toBe('b-2');
    expect(store.transactions()).toEqual([b2Exp]);
    expect(store.loadingDetail()).toBe(false);
  });

  it('should clear loadingDetail and loadingTransactions on HTTP errors', async () => {
    const detailPromise = store.loadBudgetDetail('b-err');
    expect(store.loadingDetail()).toBe(true);
    httpMock.expectOne('/api/v1/budgets/b-err').flush({ detail: 'fail' }, { status: 500, statusText: 'Error' });
    httpMock.expectOne('/api/v1/budgets/b-err/transactions').flush({ incomes: [], expenses: [] });
    await expect(detailPromise).rejects.toBeTruthy();
    expect(store.loadingDetail()).toBe(false);

    const filterPromise = store.updateFilters('b-err', { search: 'x' });
    expect(store.loadingTransactions()).toBe(true);
    httpMock
      .expectOne((r) => r.url === '/api/v1/budgets/b-err/transactions')
      .flush({ detail: 'fail' }, { status: 500, statusText: 'Error' });
    await expect(filterPromise).rejects.toBeTruthy();
    expect(store.loadingTransactions()).toBe(false);
  });

  it('should support budget and transaction mutations refreshing detail', async () => {
    const createB = store.createBudget('2026-11');
    httpMock.expectOne('/api/v1/budgets').flush({ id: 'b-1' });
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets').flush([]);
    await createB;

    const delB = store.deleteBudget('b-1');
    httpMock.expectOne('/api/v1/budgets/b-1').flush(null);
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets').flush([]);
    await delB;

    const createT = store.createTransaction('b-1', {
      type: 'EXPENSE',
      description: 'Aluguel',
      amount: 800,
      status: 'PENDING',
    });
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ id: 't-1' });
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets/b-1').flush(emptyDetail);
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ incomes: [], expenses: [] });
    await createT;

    const updateT = store.updateTransaction('b-1', 't-1', {
      type: 'EXPENSE',
      description: 'Aluguel 2',
      amount: 850,
      status: 'PENDING',
    });
    httpMock.expectOne('/api/v1/transactions/t-1').flush({ id: 't-1' });
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets/b-1').flush(emptyDetail);
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ incomes: [], expenses: [] });
    await updateT;

    const statusT = store.changeTransactionStatus('b-1', 't-1', 'SETTLED');
    httpMock.expectOne('/api/v1/transactions/t-1/status').flush({ id: 't-1', status: 'SETTLED' });
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets/b-1').flush(emptyDetail);
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ incomes: [], expenses: [] });
    await statusT;

    const estT = store.confirmEstimate('b-1', 't-1', { amount: 195.64, targetStatus: 'PENDING' });
    httpMock.expectOne('/api/v1/transactions/t-1/confirm-estimate').flush({ id: 't-1' });
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets/b-1').flush(emptyDetail);
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ incomes: [], expenses: [] });
    await estT;

    const delT = store.deleteTransaction('b-1', 't-1');
    httpMock.expectOne('/api/v1/transactions/t-1').flush(null);
    await Promise.resolve();
    httpMock.expectOne('/api/v1/budgets/b-1').flush(emptyDetail);
    httpMock.expectOne('/api/v1/budgets/b-1/transactions').flush({ incomes: [], expenses: [] });
    await delT;

    expect(store.currentDetail()?.summary.realizedExpense).toBe(100);
  });
});

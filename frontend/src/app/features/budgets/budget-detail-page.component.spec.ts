import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Transaction } from '../../core/models/api.models';
import { ZConfirmService } from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { BudgetDetailPageComponent } from './budget-detail-page.component';
import { BudgetsStoreService } from './budgets-store.service';

describe('BudgetDetailPageComponent', () => {
  let fixture: import('@angular/core/testing').ComponentFixture<BudgetDetailPageComponent>;
  let component: BudgetDetailPageComponent;
  let store: BudgetsStoreService;
  let catalogStore: CatalogStoreService;
  let confirmService: ZConfirmService;

  const sampleTxn: Transaction = {
    id: 't1',
    monthlyBudgetId: 'b1',
    type: 'EXPENSE',
    description: 'Água',
    amount: 180,
    status: 'ESTIMATED',
    dueDate: '2026-11-20',
    paymentDate: null,
    notes: 'conta mensal',
    categoryId: 'c1',
    categoryName: 'Contas Básicas',
    categoryColor: '#0EA5E9',
    beneficiaryId: 'ben1',
    beneficiaryName: 'Família',
    sourceRecurringTransactionId: 'r1',
    installmentCurrent: 4,
    installmentTotal: 6,
    createdAt: '',
    updatedAt: '',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [BudgetDetailPageComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    fixture = TestBed.createComponent(BudgetDetailPageComponent);
    fixture.componentRef.setInput('id', 'b1');
    component = fixture.componentInstance;
    store = TestBed.inject(BudgetsStoreService);
    catalogStore = TestBed.inject(CatalogStoreService);
    confirmService = TestBed.inject(ZConfirmService);
  });

  it('should render summary, transactions and delegate actions to store', async () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    fixture.detectChanges();

    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 6362.29,
        realizedIncome: 6362.29,
        plannedExpense: 1000,
        realizedExpense: 500,
        plannedBalance: 5362.29,
        realizedBalance: 5862.29,
      },
      statusCounts: { estimated: 1, pending: 0, settled: 1 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });
    store.incomes.set([]);
    store.expenses.set([sampleTxn]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Novembro 2026');
    expect(fixture.nativeElement.textContent).toContain('Água');
    expect(component.expensePaidPercent()).toBe(50);

    const filterSpy = vi.spyOn(store, 'updateFilters').mockResolvedValue();
    const resetSpy = vi.spyOn(store, 'resetFilters').mockResolvedValue();
    component.setTypeTab('EXPENSE');
    component.onFilterChange({ search: 'água' });
    component.clearFilters();
    expect(filterSpy).toHaveBeenCalledTimes(2);
    expect(resetSpy).toHaveBeenCalledWith('b1');

    const statusSpy = vi.spyOn(store, 'changeTransactionStatus').mockResolvedValue(sampleTxn);
    await component.toggleSettle(sampleTxn);
    expect(statusSpy).toHaveBeenCalledWith('b1', 't1', 'SETTLED');

    const createSpy = vi.spyOn(store, 'createTransaction').mockResolvedValue(sampleTxn);
    component.openCreateDrawer();
    fixture.detectChanges();
    await component.onTransactionSaved({
      type: 'EXPENSE',
      description: 'Aluguel',
      amount: 800,
      status: 'PENDING',
    });
    expect(createSpy).toHaveBeenCalled();

    const updateSpy = vi.spyOn(store, 'updateTransaction').mockResolvedValue(sampleTxn);
    component.openEditDrawer(sampleTxn);
    fixture.detectChanges();
    await component.onTransactionSaved({
      type: 'EXPENSE',
      description: 'Água Edit',
      amount: 190,
      status: 'PENDING',
    });
    expect(updateSpy).toHaveBeenCalled();

    const confirmEstSpy = vi.spyOn(store, 'confirmEstimate').mockResolvedValue(sampleTxn);
    component.openConfirmEstimate(sampleTxn);
    fixture.detectChanges();
    await component.onEstimateConfirmed({ amount: 195.64, targetStatus: 'PENDING' });
    expect(confirmEstSpy).toHaveBeenCalled();

    const confirmSpy = vi.spyOn(confirmService, 'confirm');
    component.confirmDeleteTransaction(sampleTxn);
    expect(confirmSpy).toHaveBeenCalled();
  });

  it('should not render embedded charts, provide shortcut to /dashboard, and render Status header and row tooltips without emerald classes', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    fixture.detectChanges();

    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 6362.29,
        realizedIncome: 6362.29,
        plannedExpense: 1000,
        realizedExpense: 500,
        plannedBalance: 5362.29,
        realizedBalance: 5862.29,
      },
      statusCounts: { estimated: 1, pending: 0, settled: 1 },
      expensesByCategory: [
        { id: 'c1', name: 'Contas Básicas', color: '#0284C7', plannedAmount: 180, realizedAmount: 0, count: 1 },
      ],
      expensesByBeneficiary: [
        { id: 'ben1', name: 'Família', color: null, plannedAmount: 180, realizedAmount: 0, count: 1 },
      ],
      createdAt: '',
      updatedAt: '',
    });

    const settledIncomeTxn: Transaction = {
      ...sampleTxn,
      id: 't2',
      type: 'INCOME',
      description: 'Salário',
      amount: 6362.29,
      status: 'SETTLED',
    };
    const pendingIncomeTxn: Transaction = {
      ...sampleTxn,
      id: 't3',
      type: 'INCOME',
      description: 'Bônus',
      amount: 500,
      status: 'PENDING',
    };

    store.incomes.set([settledIncomeTxn, pendingIncomeTxn]);
    store.expenses.set([sampleTxn]);
    fixture.detectChanges();

    const hostEl: HTMLElement = fixture.nativeElement;

    // 1. Embedded <app-budget-charts> must not be present
    expect(hostEl.querySelector('app-budget-charts')).toBeNull();

    // 2. Shortcut button to /dashboard must be present
    const dashboardBtn: HTMLElement | null = hostEl.querySelector('[data-testid="open-dashboard-charts-btn"]');
    expect(dashboardBtn).toBeTruthy();
    expect(dashboardBtn?.textContent).toContain('Ver gráficos');

    // 3. Status column header must render "Status" with info icon and tooltip, not "Status (1-clique)"
    expect(hostEl.textContent).not.toContain('Status (1-clique)');
    const statusHeader: HTMLElement | null = hostEl.querySelector('[data-testid="status-column-header"]');
    expect(statusHeader).toBeTruthy();
    expect(statusHeader?.textContent?.trim()).toBe('Status');
    expect(statusHeader?.querySelector('.pi-info-circle')).toBeTruthy();
    expect(statusHeader?.getAttribute('data-tooltip')).toContain(
      'Clique no status de qualquer lançamento para alternar'
    );

    // 4. Contextual tooltip on each row's status toggle button
    const toggleAgua: HTMLElement | null = hostEl.querySelector('[data-testid="toggle-status-Água"]');
    const toggleSalario: HTMLElement | null = hostEl.querySelector('[data-testid="toggle-status-Salário"]');
    const toggleBonus: HTMLElement | null = hostEl.querySelector('[data-testid="toggle-status-Bônus"]');

    expect(toggleAgua?.getAttribute('data-tooltip')).toBe('Clique para marcar como Pago');
    expect(toggleSalario?.getAttribute('data-tooltip')).toBe('Clique para reverter para Pendente');
    expect(toggleBonus?.getAttribute('data-tooltip')).toBe('Clique para marcar como Recebido');

    // 5. Table header uses bg-slate-100/80 for visual depth and zero emerald-* classes
    expect(hostEl.innerHTML).toContain('bg-slate-100/80');
    expect(hostEl.innerHTML).not.toContain('emerald-');
  });

  it('should place expense paid progress above KPI footer, anchor all three KPI footers with mt-auto, and enable search on category/beneficiary filters', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();

    catalogStore.categories.set([
      { id: 'c1', name: 'Moradia', type: 'EXPENSE', color: '#4F46E5', icon: null, active: true, createdAt: '', updatedAt: '' },
      { id: 'c2', name: 'Alimentação', type: 'EXPENSE', color: '#0284C7', icon: null, active: true, createdAt: '', updatedAt: '' },
    ]);
    catalogStore.beneficiaries.set([
      { id: 'b1', name: 'Família', active: true, createdAt: '', updatedAt: '' },
      { id: 'b2', name: 'Cônjuge', active: true, createdAt: '', updatedAt: '' },
    ]);

    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 6000,
        realizedIncome: 6000,
        plannedExpense: 2000,
        realizedExpense: 1500,
        plannedBalance: 4000,
        realizedBalance: 4500,
      },
      statusCounts: { estimated: 0, pending: 1, settled: 2 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });
    fixture.detectChanges();

    const hostEl: HTMLElement = fixture.nativeElement;

    const incomeFooter = hostEl.querySelector('[data-testid="kpi-footer-income"]') as HTMLElement;
    const expenseFooter = hostEl.querySelector('[data-testid="kpi-footer-expense"]') as HTMLElement;
    const balanceFooter = hostEl.querySelector('[data-testid="kpi-footer-balance"]') as HTMLElement;
    const progressEl = hostEl.querySelector('[data-testid="expense-paid-progress"]') as HTMLElement;

    expect(incomeFooter).toBeTruthy();
    expect(expenseFooter).toBeTruthy();
    expect(balanceFooter).toBeTruthy();
    expect(progressEl).toBeTruthy();

    expect(incomeFooter.className).toContain('mt-auto');
    expect(expenseFooter.className).toContain('mt-auto');
    expect(balanceFooter.className).toContain('mt-auto');

    // Progress bar must precede the expense footer in DOM order and render inline with percentage
    const relPos = progressEl.compareDocumentPosition(expenseFooter);
    expect(relPos & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(progressEl.className).toContain('flex');
    expect(progressEl.className).toContain('items-center');
    expect(progressEl.textContent).toContain('75% pago');

    // Status filter has no search input
    const statusTrigger = hostEl.querySelector('#filter-status') as HTMLButtonElement;
    statusTrigger.click();
    fixture.detectChanges();
    expect(hostEl.querySelector('[data-testid="z-select-search"]')).toBeNull();
    statusTrigger.click();
    fixture.detectChanges();

    // Category filter has search input and filters without accents
    const catTrigger = hostEl.querySelector('#filter-category') as HTMLButtonElement;
    catTrigger.click();
    fixture.detectChanges();
    const catSearch = hostEl.querySelector('[data-testid="z-select-search"]') as HTMLInputElement;
    expect(catSearch).toBeTruthy();
    catSearch.value = 'alimentacao';
    catSearch.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(hostEl.querySelectorAll('[role="option"]')).toHaveLength(1);
    catTrigger.click();
    fixture.detectChanges();

    // Beneficiary filter has search input
    const benTrigger = hostEl.querySelector('#filter-beneficiary') as HTMLButtonElement;
    benTrigger.click();
    fixture.detectChanges();
    expect(hostEl.querySelector('[data-testid="z-select-search"]')).toBeTruthy();
  });

  it('should place back link inside budget-title-row at top-left and keep main actions in budget-header-actions', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    fixture.detectChanges();

    const titleRow = fixture.nativeElement.querySelector(
      '[data-testid="budget-title-row"]'
    ) as HTMLElement;
    const actions = fixture.nativeElement.querySelector(
      '[data-testid="budget-header-actions"]'
    ) as HTMLElement;
    const newBtn = actions.querySelector(
      '[data-testid="new-transaction-btn"]'
    ) as HTMLElement;
    const backBtn = titleRow.querySelector(
      '[data-testid="budget-back-btn"]'
    ) as HTMLElement;

    expect(titleRow).toBeTruthy();
    expect(backBtn).toBeTruthy();
    expect(actions.querySelector('[data-testid="budget-back-btn"]')).toBeNull();
    expect(newBtn).toBeTruthy();
    expect(backBtn.getAttribute('aria-label')).toBe('Voltar para orçamentos');
    expect(backBtn.textContent).toContain('Orçamentos');
  });

  it('should render single-row responsive header actions with concise labels', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 5000,
        realizedIncome: 5000,
        plannedExpense: 2000,
        realizedExpense: 1000,
        plannedBalance: 3000,
        realizedBalance: 4000,
      },
      statusCounts: { estimated: 0, pending: 1, settled: 1 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });
    fixture.detectChanges();

    const actions = fixture.nativeElement.querySelector(
      '[data-testid="budget-header-actions"]'
    ) as HTMLElement;
    const chartsBtn = fixture.nativeElement.querySelector(
      '[data-testid="open-dashboard-charts-btn"]'
    ) as HTMLElement;
    const newBtn = fixture.nativeElement.querySelector(
      '[data-testid="new-transaction-btn"]'
    ) as HTMLElement;
    const backBtn = fixture.nativeElement.querySelector(
      '[data-testid="budget-back-btn"]'
    ) as HTMLElement;

    expect(actions.className).toContain('flex');
    expect(actions.className).toContain('items-center');
    expect(chartsBtn.textContent).toContain('Gráficos');
    expect(chartsBtn.textContent).toContain('Ver gráficos');
    expect(newBtn.textContent).toContain('Novo');
    expect(newBtn.textContent).toContain('Novo Lançamento');
    expect(backBtn).toBeTruthy();
  });

  it('should render collapsible mobile filters behind Filtros toggle with proportional inline lg:contents layout and accessible controls', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const filtersGrid = host.querySelector('[data-testid="budget-filters-grid"]') as HTMLElement;
    const toggleBtn = host.querySelector('[data-testid="budget-filters-toggle"]') as HTMLButtonElement;
    const advancedPanel = host.querySelector('[data-testid="budget-advanced-filters"]') as HTMLElement;
    const searchInput = host.querySelector('[data-testid="filter-search"]') as HTMLElement;
    const tablist = host.querySelector('[role="tablist"]') as HTMLElement;
    const tabs = Array.from(tablist.querySelectorAll('[role="tab"]'));

    expect(tablist).toBeTruthy();
    expect(tabs).toHaveLength(3);
    expect(tabs[0].getAttribute('aria-selected')).toBe('true');
    expect(tabs[1].getAttribute('aria-selected')).toBe('false');
    expect(searchInput.getAttribute('aria-label')).toBe('Buscar lançamento por descrição ou observação');
    expect(searchInput.getAttribute('autocomplete')).toBe('off');
    expect(filtersGrid.className).toContain('lg:grid');
    expect(filtersGrid.className).toContain('lg:grid-cols-[minmax(190px,1.5fr)_repeat(4,minmax(0,1fr))_auto]');
    expect(searchInput.className).toContain('flex-1');
    expect(toggleBtn).toBeTruthy();
    expect(toggleBtn.getAttribute('aria-expanded')).toBe('false');
    expect(toggleBtn.textContent).toContain('Filtros');
    expect(advancedPanel.className).toContain('hidden');
    expect(advancedPanel.className).toContain('lg:contents');

    toggleBtn.click();
    fixture.detectChanges();

    expect(toggleBtn.getAttribute('aria-expanded')).toBe('true');
    expect(advancedPanel.className).toContain('grid-cols-2');
    expect(advancedPanel.className).toContain('lg:contents');
    expect(advancedPanel.className).not.toContain('hidden');
  });

  it('should render Recebido and Pago labels without parentheses and planned tooltip indicators on KPI cards', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 6000,
        realizedIncome: 4000,
        plannedExpense: 2500,
        realizedExpense: 1000,
        plannedBalance: 3500,
        realizedBalance: 3000,
      },
      statusCounts: { estimated: 1, pending: 1, settled: 1 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });
    fixture.detectChanges();

    const cards = fixture.nativeElement.querySelector(
      '[data-testid="budget-summary-cards"]'
    ) as HTMLElement;
    expect(cards.textContent).toContain('Recebido');
    expect(cards.textContent).toContain('Pago');
    expect(cards.textContent).not.toContain('Realizado (Recebido)');
    expect(cards.textContent).not.toContain('Realizado (Pago)');

    const incomeInfo = cards.querySelector('[data-testid="budget-kpi-planned-info-income"]');
    const expenseInfo = cards.querySelector('[data-testid="budget-kpi-planned-info-expense"]');
    const balanceInfo = cards.querySelector('[data-testid="budget-kpi-planned-info-balance"]');
    expect(incomeInfo?.getAttribute('data-tooltip')).toContain('previsto do mês');
    expect(expenseInfo?.getAttribute('data-tooltip')).toContain('previsto do mês');
    expect(balanceInfo?.getAttribute('data-tooltip')).toContain('previsto do mês');
  });

  it('should filter category options by active tab, clear incompatible categoryId/originId, and show Origem column/filter only for ALL and INCOME', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();
    const updateFiltersSpy = vi.spyOn(store, 'updateFilters').mockResolvedValue();

    catalogStore.categories.set([
      { id: 'c-exp', name: 'Moradia', type: 'EXPENSE', color: '#4F46E5', icon: null, active: true, createdAt: '', updatedAt: '' },
      { id: 'c-inc', name: 'Reembolso / Rateio', type: 'INCOME', color: '#0EA5E9', icon: null, active: true, createdAt: '', updatedAt: '' },
    ]);

    fixture.detectChanges();

    // ALL tab: Origem filter visible
    store.filters.set({ type: null, status: null, categoryId: null, beneficiaryId: null, originId: 'b-hellen', search: '' });
    fixture.detectChanges();
    expect(component.filteredCategoryOptions().map((c) => c.id)).toEqual(['c-exp', 'c-inc']);
    expect(component.showOriginColumn()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="filter-origin"]')).toBeTruthy();

    // Switch to EXPENSE tab -> clears originId
    component.setTypeTab('EXPENSE');
    expect(updateFiltersSpy).toHaveBeenCalledWith('b1', { type: 'EXPENSE', originId: null });

    store.filters.set({ type: 'EXPENSE', status: null, categoryId: 'c-exp', beneficiaryId: null, originId: null, search: '' });
    fixture.detectChanges();
    expect(component.filteredCategoryOptions().map((c) => c.id)).toEqual(['c-exp']);
    expect(component.showOriginColumn()).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-testid="filter-origin"]')).toBeNull();

    // Switch to INCOME tab -> clears incompatible expense categoryId
    component.setTypeTab('INCOME');
    expect(updateFiltersSpy).toHaveBeenCalledWith('b1', { type: 'INCOME', categoryId: null });

    store.filters.set({ type: 'INCOME', status: null, categoryId: null, beneficiaryId: null, originId: null, search: '' });
    fixture.detectChanges();
    expect(component.filteredCategoryOptions().map((c) => c.id)).toEqual(['c-inc']);
    expect(component.showOriginColumn()).toBe(true);
  });

  it('should render separated Categoria, Beneficiário and Origem columns in desktop table and labeled chips in mobile cards', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();

    const incomeTxn: Transaction = {
      ...sampleTxn,
      id: 't-inc-origin',
      type: 'INCOME',
      description: 'Rateio Netflix',
      amount: 27.95,
      status: 'PENDING',
      categoryName: 'Reembolso / Rateio',
      beneficiaryId: 'b-tiago',
      beneficiaryName: 'Tiago',
      originId: 'b-hellen',
      originName: 'Hellen',
    };

    store.incomes.set([incomeTxn]);
    store.expenses.set([sampleTxn]);
    fixture.detectChanges();

    const table = fixture.nativeElement.querySelector('[data-testid="transactions-table"]') as HTMLElement;
    const mobileCards = fixture.nativeElement.querySelector('[data-testid="transactions-mobile-cards"]') as HTMLElement;

    expect(table.querySelector('[data-testid="category-column-header"]')?.textContent?.trim()).toBe('Categoria');
    expect(table.querySelector('[data-testid="beneficiary-column-header"]')?.textContent?.trim()).toBe('Beneficiário');
    expect(table.querySelector('[data-testid="origin-column-header"]')?.textContent?.trim()).toBe('Origem');

    const incomeRow = table.querySelector('[data-testid="txn-row-Rateio Netflix"]') as HTMLElement;
    expect(incomeRow.querySelector('[data-testid="txn-beneficiary-cell"]')?.textContent?.trim()).toBe('Tiago');
    expect(incomeRow.querySelector('[data-testid="txn-origin-cell"]')?.textContent?.trim()).toBe('Hellen');

    const mobileBenChip = mobileCards.querySelector('[data-testid="mobile-txn-beneficiary"]') as HTMLElement;
    expect(mobileBenChip.textContent?.trim()).toBe('Tiago');
    expect(mobileBenChip.getAttribute('aria-label')).toBe('Beneficiário: Tiago');
    expect(mobileCards.querySelector('[data-testid="mobile-txn-origin"]')?.textContent).toContain('Origem: Hellen');
    expect(mobileCards.querySelector('[data-testid="mobile-txn-due-date"]')?.textContent).toContain('20/11');
    expect(mobileCards.querySelector('[data-testid="mobile-txn-notes"]')?.textContent).toContain('conta mensal');
  });

  it('should render consolidated mobile KPI card, align tabs order, group incomes and expenses on Todas tab, and update advanced filter badge', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();

    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 6500,
        realizedIncome: 5000,
        plannedExpense: 2000,
        realizedExpense: 1000,
        plannedBalance: 4500,
        realizedBalance: 4000,
      },
      statusCounts: { estimated: 0, pending: 1, settled: 1 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });

    const incHigh: Transaction = { ...sampleTxn, id: 'i1', type: 'INCOME', description: 'Salário', amount: 6500 };
    const incLow: Transaction = { ...sampleTxn, id: 'i2', type: 'INCOME', description: 'Bônus', amount: 500 };
    const expHigh: Transaction = { ...sampleTxn, id: 'e1', type: 'EXPENSE', description: 'Aluguel', amount: 1800 };
    const expLow: Transaction = { ...sampleTxn, id: 'e2', type: 'EXPENSE', description: 'Internet', amount: 150 };
    store.incomes.set([incHigh, incLow]);
    store.expenses.set([expHigh, expLow]);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;

    // Tab order: Todas, Receitas, Despesas
    const tabLabels = Array.from(host.querySelectorAll('[data-testid^="tab-type-"]')).map((el) =>
      el.textContent?.trim()
    );
    expect(tabLabels).toEqual(['Todas', 'Receitas', 'Despesas']);

    // Mobile single Cartesian 2x2 KPI card & compact desktop 3-card grid classes
    const mobileGrid = host.querySelector('[data-testid="budget-summary-mobile-grid"]') as HTMLElement;
    const desktopCards = host.querySelector('[data-testid="budget-summary-cards"]') as HTMLElement;
    expect(mobileGrid).toBeTruthy();
    expect(mobileGrid.className).toContain('md:hidden');
    expect(mobileGrid.className).toContain('rounded-2xl');
    expect(mobileGrid.className).toContain('grid-cols-2');
    const qIncome = mobileGrid.querySelector('[data-testid="mobile-kpi-card-income"]') as HTMLElement;
    const qExpense = mobileGrid.querySelector('[data-testid="mobile-kpi-card-expense"]') as HTMLElement;
    const qBalance = mobileGrid.querySelector('[data-testid="mobile-kpi-card-balance"]') as HTMLElement;
    const qProgress = mobileGrid.querySelector('[data-testid="mobile-kpi-card-progress"]') as HTMLElement;
    expect(qIncome.className).toContain('border-r');
    expect(qIncome.className).toContain('border-b');
    expect(qExpense.className).toContain('border-b');
    expect(qBalance.className).toContain('border-r');
    expect(qProgress).toBeTruthy();
    expect(mobileGrid.querySelector('[data-testid="mobile-summary-planned-balance"]')?.textContent).toContain('4.500,00');
    expect(mobileGrid.querySelector('[data-testid="mobile-summary-realized-balance"]')?.textContent).toContain('4.000,00');
    expect(mobileGrid.querySelector('[data-testid="mobile-summary-planned-income"]')?.textContent).toContain('6.500,00');
    expect(mobileGrid.querySelector('[data-testid="mobile-summary-planned-expense"]')?.textContent).toContain('2.000,00');
    expect(mobileGrid.querySelector('[data-testid="mobile-expense-paid-progress"]')?.textContent).toContain('50% pago');
    expect(mobileGrid.querySelector('[data-testid="mobile-summary-remaining-expense"]')?.textContent).toContain('1.000,00');
    expect(mobileGrid.querySelector('[data-testid="mobile-kpi-planned-info-balance"]')?.getAttribute('data-tooltip')).toContain('previsto');
    expect(desktopCards.className).toContain('hidden');
    expect(desktopCards.className).toContain('md:grid');
    expect(desktopCards.querySelector('.p-4')).toBeTruthy();
    expect(desktopCards.querySelector('[data-testid="summary-planned-income"]')?.className).toContain('text-2xl');

    // Grouped headers on Todas tab: incomes first, then expenses
    expect(host.querySelector('[data-testid="txn-group-header-INCOME"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="txn-group-header-EXPENSE"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="mobile-txn-group-header-INCOME"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="mobile-txn-group-header-EXPENSE"]')).toBeTruthy();

    const desktopRows = Array.from(
      host.querySelectorAll('[data-testid="transactions-table"] tbody tr[data-testid^="txn-row-"]')
    ).map((r) => r.getAttribute('data-testid'));
    expect(desktopRows).toEqual([
      'txn-row-Salário',
      'txn-row-Bônus',
      'txn-row-Aluguel',
      'txn-row-Internet',
    ]);

    const mobileText = host.querySelector('[data-testid="transactions-mobile-cards"]')?.textContent ?? '';
    expect(mobileText.indexOf('Salário')).toBeLessThan(mobileText.indexOf('Bônus'));
    expect(mobileText.indexOf('Bônus')).toBeLessThan(mobileText.indexOf('Aluguel'));
    expect(mobileText.indexOf('Aluguel')).toBeLessThan(mobileText.indexOf('Internet'));

    // Badge count & clearing originId on EXPENSE tab (also hides group headers)
    expect(host.querySelector('[data-testid="budget-filters-badge"]')).toBeNull();
    store.filters.set({
      type: null,
      status: 'PENDING',
      categoryId: null,
      beneficiaryId: null,
      originId: 'b-hellen',
      search: '',
    });
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="budget-filters-badge"]')?.textContent?.trim()).toBe('2');

    // Switch to EXPENSE -> originId ignored/cleared, badge decrements, and group headers hidden
    const updateSpy = vi.spyOn(store, 'updateFilters').mockImplementation(async (_id, partial) => {
      store.filters.update((f) => ({ ...f, ...partial }));
    });
    component.setTypeTab('EXPENSE');
    fixture.detectChanges();
    expect(updateSpy).toHaveBeenCalledWith('b1', { type: 'EXPENSE', originId: null });
    expect(host.querySelector('[data-testid="budget-filters-badge"]')?.textContent?.trim()).toBe('1');
    expect(host.querySelector('[data-testid="txn-group-header-INCOME"]')).toBeNull();
    expect(host.querySelector('[data-testid="txn-group-header-EXPENSE"]')).toBeNull();
  });

  it('should render initial/switch skeletons without stale data or empty state, and list-only skeleton on filter reload', () => {
    vi.spyOn(catalogStore, 'loadAll').mockResolvedValue();
    vi.spyOn(store, 'loadBudgetDetail').mockResolvedValue();

    // Switching to b1 while store holds stale b-other detail
    store.currentDetail.set({
      id: 'b-other',
      competenceMonth: '2026-09',
      summary: {
        plannedIncome: 100,
        realizedIncome: 0,
        plannedExpense: 0,
        realizedExpense: 0,
        plannedBalance: 100,
        realizedBalance: 0,
      },
      statusCounts: { estimated: 0, pending: 1, settled: 0 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });
    store.loadingDetail.set(true);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect(host.querySelector('[data-testid="budget-title-skeleton"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="budget-kpi-skeleton"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="budget-transactions-skeleton"]')).toBeTruthy();
    expect(host.textContent).not.toContain('Setembro 2026');
    expect(host.textContent).not.toContain('Nenhum lançamento encontrado');

    // Loaded matching detail, then filter reload shows ONLY transactions skeleton
    store.currentDetail.set({
      id: 'b1',
      competenceMonth: '2026-11',
      summary: {
        plannedIncome: 5000,
        realizedIncome: 5000,
        plannedExpense: 1000,
        realizedExpense: 500,
        plannedBalance: 4000,
        realizedBalance: 4500,
      },
      statusCounts: { estimated: 0, pending: 1, settled: 1 },
      expensesByCategory: [],
      expensesByBeneficiary: [],
      createdAt: '',
      updatedAt: '',
    });
    store.loadingDetail.set(false);
    store.loadingTransactions.set(true);
    fixture.detectChanges();

    expect(host.querySelector('[data-testid="budget-title-skeleton"]')).toBeNull();
    expect(host.querySelector('[data-testid="budget-kpi-skeleton"]')).toBeNull();
    expect(host.querySelector('[data-testid="budget-summary-cards"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="budget-transactions-skeleton"]')).toBeTruthy();
    expect(host.textContent).not.toContain('Nenhum lançamento encontrado');

    // Error/completion clears skeleton
    store.loadingTransactions.set(false);
    store.incomes.set([]);
    store.expenses.set([]);
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="budget-transactions-skeleton"]')).toBeNull();
    expect(host.textContent).toContain('Nenhum lançamento encontrado');
  });
});

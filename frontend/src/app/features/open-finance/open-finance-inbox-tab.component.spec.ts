import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { InboxItemView } from './open-finance.models';
import { OpenFinanceInboxTabComponent } from './open-finance-inbox-tab.component';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('OpenFinanceInboxTabComponent', () => {
  const sampleItems: InboxItemView[] = [
    {
      sourceType: 'BANK_TRANSACTION',
      id: 'tx-1',
      bankAccountId: 'acc-1',
      accountDisplayName: 'Conta Nubank',
      institutionName: 'Nubank',
      transactionType: 'EXPENSE',
      description: 'Pagamento de fatura Nubank',
      suggestedDescription: 'Pagamento de fatura Nubank',
      amount: 650,
      referenceDate: '2026-12-05',
      competenceMonth: '2026-12',
      inboxStatus: 'PENDING_REVIEW',
      suggestedStatus: 'SETTLED',
      bankStatus: 'POSTED',
      billStatus: null,
      heuristicHint: 'POSSIBLE_BILL_PAYMENT',
      pluggyCategoryId: '05070000',
      pluggyCategoryName: 'Pagamento de cartão',
      suggestedCategoryId: 'cat-1',
      suggestedCategoryName: 'Cartão de Crédito',
      suggestedBeneficiaryId: 'ben-1',
      suggestedBeneficiaryName: 'Família',
      linkedTransactionId: null,
      linkedBudgetId: null,
      targetBudgetExists: true,
      deletedAtProvider: false,
    },
    {
      sourceType: 'CREDIT_CARD_BILL',
      id: 'bill-1',
      bankAccountId: 'cc-1',
      accountDisplayName: 'Ultravioleta',
      institutionName: 'Nubank',
      transactionType: 'EXPENSE',
      description: 'Fatura Ultravioleta (2026-12)',
      suggestedDescription: 'Fatura Ultravioleta (2026-12)',
      amount: 650,
      referenceDate: '2026-12-12',
      competenceMonth: '2026-12',
      inboxStatus: 'PENDING_REVIEW',
      suggestedStatus: 'ESTIMATED',
      bankStatus: null,
      billStatus: 'OPEN',
      heuristicHint: 'NONE',
      pluggyCategoryId: '05070000',
      pluggyCategoryName: 'Fatura de Cartão',
      suggestedCategoryId: 'cat-1',
      suggestedCategoryName: 'Cartão de Crédito',
      suggestedBeneficiaryId: 'ben-1',
      suggestedBeneficiaryName: 'Família',
      linkedTransactionId: null,
      linkedBudgetId: null,
      targetBudgetExists: false,
      deletedAtProvider: false,
    },
  ];

  let storeMock: Record<string, unknown>;

  beforeEach(() => {
    storeMock = {
      inboxItems: signal<InboxItemView[]>(sampleItems),
      loadingInbox: signal(false),
      inboxError: signal<string | null>(null),
      overview: signal({ hasConnections: true, totalBankBalance: 0, pendingInboxCount: 2, bankAccounts: [], creditCards: [] }),
      loadOverview: vi.fn().mockResolvedValue(undefined),
      loadInbox: vi.fn().mockResolvedValue(undefined),
      ignoreInboxItem: vi.fn().mockResolvedValue(undefined),
      restoreInboxItem: vi.fn().mockResolvedValue(undefined),
      batchImportInbox: vi.fn().mockResolvedValue({ totalRequested: 2, succeededCount: 2, failedCount: 0, errors: [] }),
      batchIgnoreInbox: vi.fn().mockResolvedValue({ totalRequested: 1, succeededCount: 1, failedCount: 0, errors: [] }),
      findCandidates: vi.fn().mockResolvedValue({ competenceMonth: '2026-12', candidates: [] }),
      importInboxItem: vi.fn().mockResolvedValue({}),
      reconcileInboxItem: vi.fn().mockResolvedValue({}),
    };

    TestBed.configureTestingModule({
      imports: [OpenFinanceInboxTabComponent],
      providers: [
        provideRouter([]),
        { provide: OpenFinanceStoreService, useValue: storeMock },
        {
          provide: CatalogStoreService,
          useValue: { categories: signal([]), beneficiaries: signal([]), loadAll: vi.fn().mockResolvedValue(undefined) },
        },
      ],
    });
  });

  it('should render inbox items with heuristic and open bill badges', () => {
    const fixture = TestBed.createComponent(OpenFinanceInboxTabComponent);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Pagamento de fatura Nubank');
    expect(text).toContain('Possível pagamento de fatura');
    expect(text).toContain('Fatura Aberta');
  });

  it('should dispatch backend query when filters change', () => {
    const fixture = TestBed.createComponent(OpenFinanceInboxTabComponent);
    fixture.detectChanges();

    const cmp = fixture.componentInstance;
    cmp.onStatusFilterChange('IGNORED');
    expect(storeMock['loadInbox']).toHaveBeenCalledWith(expect.objectContaining({ status: 'IGNORED' }));

    cmp.onSourceFilterChange('CREDIT_CARD_BILL');
    expect(storeMock['loadInbox']).toHaveBeenCalledWith(
      expect.objectContaining({ sourceType: 'CREDIT_CARD_BILL' })
    );

    cmp.onSearchFilterChange('fatura');
    expect(storeMock['loadInbox']).toHaveBeenCalledWith(expect.objectContaining({ search: 'fatura' }));
  });

  it('should support multi-selection and batch import/ignore actions', async () => {
    const fixture = TestBed.createComponent(OpenFinanceInboxTabComponent);
    fixture.detectChanges();

    const cmp = fixture.componentInstance;
    cmp.toggleSelectAll(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="inbox-batch-toolbar"]')).toBeTruthy();

    await cmp.batchImportSelected();
    expect(storeMock['batchImportInbox']).toHaveBeenCalledWith([
      { sourceType: 'BANK_TRANSACTION', id: 'tx-1' },
      { sourceType: 'CREDIT_CARD_BILL', id: 'bill-1' },
    ]);

    cmp.toggleSelect(sampleItems[0], true);
    await cmp.batchIgnoreSelected();
    expect(storeMock['batchIgnoreInbox']).toHaveBeenCalledWith([
      { sourceType: 'BANK_TRANSACTION', id: 'tx-1' },
    ]);
  });

  it('should render restore action for IGNORED items', () => {
    (storeMock['inboxItems'] as ReturnType<typeof signal<InboxItemView[]>>).set([
      { ...sampleItems[0], inboxStatus: 'IGNORED' },
    ]);
    const fixture = TestBed.createComponent(OpenFinanceInboxTabComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Restaurar');
  });
});

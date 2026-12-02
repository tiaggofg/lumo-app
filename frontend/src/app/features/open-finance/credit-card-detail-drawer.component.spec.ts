import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CreditCardDetailDrawerComponent } from './credit-card-detail-drawer.component';
import { CreditCardDetailView } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('CreditCardDetailDrawerComponent', () => {
  const sampleDetail: CreditCardDetailView = {
    card: {
      id: 'cc-1',
      bankItemId: 'item-1',
      institutionName: 'Nubank',
      itemStatus: 'UPDATED',
      name: 'Ultravioleta',
      customName: null,
      displayName: 'Ultravioleta',
      numberMask: '4321',
      currencyCode: 'BRL',
      currentBillAmount: 650,
      creditLimit: 10000,
      availableCreditLimit: 9350,
      balanceCloseDate: '2026-12-05',
      balanceDueDate: '2026-12-12',
      defaultBeneficiaryId: null,
      defaultBeneficiaryName: null,
      syncToInbox: true,
      lastSyncedAt: null,
    },
    bills: [
      {
        id: 'bill-open',
        externalBillId: 'OPEN:2026-12-12',
        status: 'OPEN',
        dueDate: '2026-12-12',
        closeDate: '2026-12-05',
        totalAmount: 650,
        inboxStatus: 'IMPORTED',
        linkedTransactionId: 'tx-1',
        linkedBudgetId: 'budget-1',
        linkedCompetenceMonth: '2026-12',
      },
      {
        id: 'bill-closed',
        externalBillId: 'bill-nov',
        status: 'CLOSED',
        dueDate: '2026-11-12',
        closeDate: '2026-11-05',
        totalAmount: 400,
        inboxStatus: 'PENDING_REVIEW',
        linkedTransactionId: null,
        linkedBudgetId: null,
        linkedCompetenceMonth: null,
      },
    ],
    selectedBill: {
      id: 'bill-open',
      externalBillId: 'OPEN:2026-12-12',
      status: 'OPEN',
      dueDate: '2026-12-12',
      closeDate: '2026-12-05',
      totalAmount: 650,
      inboxStatus: 'IMPORTED',
      linkedTransactionId: 'tx-1',
      linkedBudgetId: 'budget-1',
      linkedCompetenceMonth: '2026-12',
    },
    filteredPurchasesTotal: 150,
    purchases: [
      {
        id: 'p1',
        transactionDate: '2026-12-02',
        description: 'Farmácia São Paulo',
        merchantName: 'Drogasil',
        amount: 150,
        pluggyCategoryId: '12010000',
        pluggyCategoryName: 'Farmácia',
        installmentNumber: 1,
        totalInstallments: 3,
        bankStatus: 'POSTED',
      },
    ],
  };

  let storeMock: Record<string, unknown>;

  beforeEach(() => {
    storeMock = {
      selectedCardDetail: signal<CreditCardDetailView | null>(sampleDetail),
      loadingCardDetail: signal(false),
      cardDetailError: signal<string | null>(null),
      loadCreditCardDetail: vi.fn().mockResolvedValue(undefined),
    };

    TestBed.configureTestingModule({
      imports: [CreditCardDetailDrawerComponent],
      providers: [provideRouter([]), { provide: OpenFinanceStoreService, useValue: storeMock }],
    });
  });

  it('should render selected bill summary, linked budget link, purchase and installment badge', () => {
    const fixture = TestBed.createComponent(CreditCardDetailDrawerComponent);
    fixture.componentRef.setInput('accountId', 'cc-1');
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Aberta');
    expect(text).toContain('Ver no orçamento 2026-12');
    expect(text).toContain('Farmácia São Paulo');
    expect(text).toContain('1/3');
  });

  it('should trigger backend reload when changing bill or search term', () => {
    const fixture = TestBed.createComponent(CreditCardDetailDrawerComponent);
    fixture.componentRef.setInput('accountId', 'cc-1');
    fixture.detectChanges();

    fixture.componentInstance.onBillChange('bill-closed');
    expect(storeMock['loadCreditCardDetail']).toHaveBeenCalledWith('cc-1', 'bill-closed', '');

    fixture.componentInstance.onSearchChange('farmacia');
    expect(storeMock['loadCreditCardDetail']).toHaveBeenCalledWith('cc-1', 'bill-closed', 'farmacia');
  });

  it('should render error state with retry button when cardDetailError is set', () => {
    (storeMock['selectedCardDetail'] as ReturnType<typeof signal<CreditCardDetailView | null>>).set(null);
    (storeMock['cardDetailError'] as ReturnType<typeof signal<string | null>>).set('Falha ao buscar');
    const fixture = TestBed.createComponent(CreditCardDetailDrawerComponent);
    fixture.componentRef.setInput('accountId', 'cc-1');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Falha ao buscar');
    expect(fixture.nativeElement.textContent).toContain('Tentar novamente');
  });
});

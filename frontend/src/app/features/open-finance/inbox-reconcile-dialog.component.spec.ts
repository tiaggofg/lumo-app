import { TestBed } from '@angular/core/testing';
import { InboxReconcileDialogComponent } from './inbox-reconcile-dialog.component';
import { InboxItemView } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('InboxReconcileDialogComponent', () => {
  const sampleItem: InboxItemView = {
    sourceType: 'BANK_TRANSACTION',
    id: 'tx-1',
    bankAccountId: 'acc-1',
    accountDisplayName: 'Conta',
    institutionName: 'Nubank',
    transactionType: 'EXPENSE',
    description: 'Luz',
    suggestedDescription: 'Luz',
    amount: 185,
    referenceDate: '2026-12-05',
    competenceMonth: '2026-12',
    inboxStatus: 'PENDING_REVIEW',
    suggestedStatus: 'SETTLED',
    bankStatus: 'POSTED',
    billStatus: null,
    heuristicHint: 'NONE',
    pluggyCategoryId: null,
    pluggyCategoryName: null,
    suggestedCategoryId: null,
    suggestedCategoryName: null,
    suggestedBeneficiaryId: null,
    suggestedBeneficiaryName: null,
    linkedTransactionId: null,
    linkedBudgetId: null,
    targetBudgetExists: true,
    deletedAtProvider: false,
  };

  let storeMock: {
    findCandidates: ReturnType<typeof vi.fn>;
    reconcileInboxItem: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    storeMock = {
      findCandidates: vi.fn().mockResolvedValue({
        competenceMonth: '2026-12',
        candidates: [
          {
            score: 125,
            candidate: {
              transactionId: 'btx-1',
              monthlyBudgetId: 'b-1',
              type: 'EXPENSE',
              description: 'Conta de Luz',
              amount: 180,
              status: 'ESTIMATED',
              dueDate: '2026-12-05',
              categoryId: null,
              beneficiaryId: null,
              fromRecurrence: true,
            },
          },
        ],
      }),
      reconcileInboxItem: vi.fn().mockResolvedValue({}),
    };

    TestBed.configureTestingModule({
      imports: [InboxReconcileDialogComponent],
      providers: [{ provide: OpenFinanceStoreService, useValue: storeMock }],
    });
  });

  it('should load ranked candidates and pre-select top suggestion', async () => {
    const fixture = TestBed.createComponent(InboxReconcileDialogComponent);
    fixture.componentRef.setInput('item', sampleItem);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(storeMock.findCandidates).toHaveBeenCalledWith('BANK_TRANSACTION', 'tx-1', '2026-12');
    expect(fixture.componentInstance.selectedTransactionId()).toBe('btx-1');
    expect(fixture.nativeElement.textContent).toContain('Conta de Luz');
    expect(fixture.nativeElement.textContent).toContain('Melhor sugestão');
  });

  it('should render empty candidates state when month has no transactions', async () => {
    storeMock.findCandidates.mockResolvedValueOnce({ competenceMonth: '2026-12', candidates: [] });
    const fixture = TestBed.createComponent(InboxReconcileDialogComponent);
    fixture.componentRef.setInput('item', sampleItem);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="reconcile-empty-candidates"]')).toBeTruthy();
  });

  it('should reconcile selected candidate and emit reconciled/closed', async () => {
    const fixture = TestBed.createComponent(InboxReconcileDialogComponent);
    fixture.componentRef.setInput('item', sampleItem);
    fixture.detectChanges();
    await fixture.whenStable();

    const reconciledSpy = vi.spyOn(fixture.componentInstance.reconciled, 'emit');
    await fixture.componentInstance.confirm();

    expect(storeMock.reconcileInboxItem).toHaveBeenCalledWith('BANK_TRANSACTION', 'tx-1', 'btx-1');
    expect(reconciledSpy).toHaveBeenCalled();
  });
});

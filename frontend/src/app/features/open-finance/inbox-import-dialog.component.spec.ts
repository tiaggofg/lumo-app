import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { InboxImportDialogComponent } from './inbox-import-dialog.component';
import { InboxItemView } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('InboxImportDialogComponent', () => {
  const expenseItem: InboxItemView = {
    sourceType: 'CREDIT_CARD_BILL',
    id: 'bill-1',
    bankAccountId: 'cc-1',
    accountDisplayName: 'Ultravioleta',
    institutionName: 'Nubank',
    transactionType: 'EXPENSE',
    description: 'Fatura Ultravioleta (2026-12)',
    suggestedDescription: 'Fatura Ultravioleta (2026-12)',
    amount: 950,
    referenceDate: '2026-12-12',
    competenceMonth: '2026-12',
    inboxStatus: 'PENDING_REVIEW',
    suggestedStatus: 'ESTIMATED',
    bankStatus: null,
    billStatus: 'OPEN',
    heuristicHint: 'NONE',
    pluggyCategoryId: '05070000',
    pluggyCategoryName: 'Fatura',
    suggestedCategoryId: 'cat-cc',
    suggestedCategoryName: 'Cartão de Crédito',
    suggestedBeneficiaryId: 'ben-1',
    suggestedBeneficiaryName: 'Família',
    linkedTransactionId: null,
    linkedBudgetId: null,
    targetBudgetExists: false,
    deletedAtProvider: false,
  };

  let storeMock: { importInboxItem: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    storeMock = {
      importInboxItem: vi.fn().mockResolvedValue({ budgetCreated: true }),
    };

    TestBed.configureTestingModule({
      imports: [InboxImportDialogComponent],
      providers: [
        { provide: OpenFinanceStoreService, useValue: storeMock },
        {
          provide: CatalogStoreService,
          useValue: {
            categories: signal([
              { id: 'cat-cc', name: 'Cartão de Crédito', type: 'EXPENSE', active: true },
              { id: 'cat-sal', name: 'Salário', type: 'INCOME', active: true },
            ]),
            beneficiaries: signal([{ id: 'ben-1', name: 'Família', active: true }]),
            loadAll: vi.fn().mockResolvedValue(undefined),
          },
        },
      ],
    });
  });

  it('should pre-fill fields and display auto-budget creation notice when targetBudgetExists is false', () => {
    const fixture = TestBed.createComponent(InboxImportDialogComponent);
    fixture.componentRef.setInput('item', expenseItem);
    fixture.detectChanges();

    expect(fixture.componentInstance.formDescription).toBe('Fatura Ultravioleta (2026-12)');
    expect(fixture.componentInstance.formAmount).toBe(950);
    expect(fixture.componentInstance.formStatus()).toBe('ESTIMATED');
    expect(fixture.nativeElement.querySelector('[data-testid="auto-budget-notice"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="import-origin-field"]')).toBeNull();
  });

  it('should display origin field only when type is INCOME', () => {
    const fixture = TestBed.createComponent(InboxImportDialogComponent);
    fixture.componentRef.setInput('item', {
      ...expenseItem,
      sourceType: 'BANK_TRANSACTION',
      transactionType: 'INCOME',
      suggestedStatus: 'SETTLED',
      targetBudgetExists: true,
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="auto-budget-notice"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="import-origin-field"]')).toBeTruthy();
  });

  it('should submit payload to store and emit imported/closed', async () => {
    const fixture = TestBed.createComponent(InboxImportDialogComponent);
    fixture.componentRef.setInput('item', expenseItem);
    fixture.detectChanges();

    const importedSpy = vi.spyOn(fixture.componentInstance.imported, 'emit');
    const closedSpy = vi.spyOn(fixture.componentInstance.closed, 'emit');

    await fixture.componentInstance.submit();

    expect(storeMock.importInboxItem).toHaveBeenCalledWith(
      'CREDIT_CARD_BILL',
      'bill-1',
      expect.objectContaining({
        competenceMonth: '2026-12',
        amount: 950,
        status: 'ESTIMATED',
        categoryId: 'cat-cc',
        beneficiaryId: 'ben-1',
      })
    );
    expect(importedSpy).toHaveBeenCalled();
    expect(closedSpy).toHaveBeenCalled();
  });
});

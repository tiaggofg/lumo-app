import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Transaction } from '../../core/models/api.models';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { TransactionFormDrawerComponent } from './transaction-form-drawer.component';

describe('TransactionFormDrawerComponent', () => {
  let catalogStore: CatalogStoreService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [TransactionFormDrawerComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    catalogStore = TestBed.inject(CatalogStoreService);
    catalogStore.categories.set([
      { id: 'c-exp', name: 'Moradia', type: 'EXPENSE', color: '#6366F1', icon: null, active: true, createdAt: '', updatedAt: '' },
      { id: 'c-inc', name: 'Salário', type: 'INCOME', color: '#22C55E', icon: null, active: true, createdAt: '', updatedAt: '' },
      { id: 'c-reimb', name: 'Reembolso / Rateio', type: 'INCOME', color: '#0EA5E9', icon: 'pi pi-users', active: true, createdAt: '', updatedAt: '' },
      { id: 'c-old', name: 'Antiga', type: 'EXPENSE', color: null, icon: null, active: false, createdAt: '', updatedAt: '' },
      { id: 'c-inc-old', name: 'Receita Antiga', type: 'INCOME', color: null, icon: null, active: false, createdAt: '', updatedAt: '' },
    ]);
    catalogStore.beneficiaries.set([
      { id: 'b-act', name: 'Família', active: true, createdAt: '', updatedAt: '' },
      { id: 'b-old', name: 'Antigo', active: false, createdAt: '', updatedAt: '' },
    ]);
  });

  it('should filter categories by type, validate amount > 0 and emit payload', () => {
    const fixture = TestBed.createComponent(TransactionFormDrawerComponent);
    const component = fixture.componentInstance;
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('transaction', null);
    fixture.detectChanges();

    expect(component.isValid()).toBe(false);
    expect(component.availableCategories().map((c) => c.id)).toEqual(['c-exp']);

    component.form.type = 'INCOME';
    component.onTypeChange();
    expect(component.form.categoryId).toBeNull();

    component.form.description = 'Salário';
    component.form.amount = 6362.29;
    component.form.categoryId = 'c-inc';
    expect(component.isValid()).toBe(true);

    const emitted: unknown[] = [];
    component.saved.subscribe((p) => emitted.push(p));
    component.submit();
    expect(emitted).toHaveLength(1);
  });

  it('should retain inactive category/beneficiary when editing existing transaction', () => {
    const fixture = TestBed.createComponent(TransactionFormDrawerComponent);
    const component = fixture.componentInstance;
    const existing: Transaction = {
      id: 't1',
      monthlyBudgetId: 'b1',
      type: 'EXPENSE',
      description: 'Antigo',
      amount: 100,
      status: 'PENDING',
      dueDate: '2026-11-10',
      paymentDate: null,
      notes: 'obs',
      categoryId: 'c-old',
      categoryName: 'Antiga',
      categoryColor: null,
      beneficiaryId: 'b-old',
      beneficiaryName: 'Antigo',
      sourceRecurringTransactionId: null,
      installmentCurrent: null,
      installmentTotal: null,
      createdAt: '',
      updatedAt: '',
    };
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('transaction', existing);
    fixture.detectChanges();

    expect(component.availableCategories().map((c) => c.id)).toContain('c-old');
    expect(component.availableBeneficiaries().map((b) => b.id)).toContain('b-old');
  });

  it('should enable search on category and beneficiary selects while keeping type and status non-searchable', () => {
    catalogStore.categories.set([
      { id: 'c-1', name: 'Moradia', type: 'EXPENSE', color: '#6366F1', icon: null, active: true, createdAt: '', updatedAt: '' },
      { id: 'c-2', name: 'Alimentação', type: 'EXPENSE', color: '#0284C7', icon: null, active: true, createdAt: '', updatedAt: '' },
    ]);
    catalogStore.beneficiaries.set([
      { id: 'b-1', name: 'Família', active: true, createdAt: '', updatedAt: '' },
      { id: 'b-2', name: 'Cônjuge', active: true, createdAt: '', updatedAt: '' },
    ]);

    const fixture = TestBed.createComponent(TransactionFormDrawerComponent);
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('transaction', null);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;

    // Type select: non-searchable
    const typeTrigger = host.querySelector('#txn-type') as HTMLButtonElement;
    typeTrigger.click();
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="z-select-search"]')).toBeNull();
    typeTrigger.click();
    fixture.detectChanges();

    // Status select: non-searchable
    const statusTrigger = host.querySelector('#txn-status') as HTMLButtonElement;
    statusTrigger.click();
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="z-select-search"]')).toBeNull();
    statusTrigger.click();
    fixture.detectChanges();

    // Category select: searchable + accent-insensitive filter
    const catTrigger = host.querySelector('#txn-category') as HTMLButtonElement;
    catTrigger.click();
    fixture.detectChanges();
    const catSearch = host.querySelector('[data-testid="z-select-search"]') as HTMLInputElement;
    expect(catSearch).toBeTruthy();
    catSearch.value = 'alimentacao';
    catSearch.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    const catItems = host.querySelectorAll('[role="option"]');
    expect(catItems).toHaveLength(1);
    expect(catItems[0].textContent).toContain('Alimentação');
    catTrigger.click();
    fixture.detectChanges();

    // Beneficiary select: searchable + accent-insensitive filter
    const benTrigger = host.querySelector('#txn-beneficiary') as HTMLButtonElement;
    benTrigger.click();
    fixture.detectChanges();
    const benSearch = host.querySelector('[data-testid="z-select-search"]') as HTMLInputElement;
    expect(benSearch).toBeTruthy();
    benSearch.value = 'conjuge';
    benSearch.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    const benItems = host.querySelectorAll('[role="option"]');
    expect(benItems).toHaveLength(1);
    expect(benItems[0].textContent).toContain('Cônjuge');
  });

  it('should reactively update categories, status label, and show dedicated Origem field only for INCOME', () => {
    const fixture = TestBed.createComponent(TransactionFormDrawerComponent);
    const component = fixture.componentInstance;
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('transaction', null);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;

    // Initial EXPENSE state: Beneficiary visible, Origem hidden
    expect(component.availableCategories().map((c) => c.id)).toEqual(['c-exp']);
    expect(component.statusOptions().find((s) => s.value === 'SETTLED')?.label).toBe('Pago');
    expect(host.querySelector('[data-testid="txn-beneficiary-label"]')?.textContent?.trim()).toBe('Beneficiário');
    expect(component.beneficiaryPlaceholder()).toBe('Selecione');
    expect(host.querySelector('[data-testid="txn-origin-field"]')).toBeNull();

    // Switch EXPENSE -> INCOME: both Beneficiário ("Quem recebe?") and Origem visible
    component.form.categoryId = 'c-exp';
    component.onTypeChange('INCOME');
    fixture.detectChanges();

    expect(component.form.categoryId).toBeNull();
    expect(component.availableCategories().map((c) => c.id)).toEqual(['c-inc', 'c-reimb']);
    expect(component.statusOptions().find((s) => s.value === 'SETTLED')?.label).toBe('Recebido');
    expect(host.querySelector('[data-testid="txn-beneficiary-label"]')?.textContent?.trim()).toBe('Beneficiário');
    expect(component.beneficiaryPlaceholder()).toBe('Quem recebe?');
    expect(host.querySelector('[data-testid="txn-origin-field"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="txn-origin-label"]')?.textContent?.trim()).toBe('Origem');

    // Fill both beneficiaryId and originId, then switch back to EXPENSE -> clears originId and hides field
    component.form.categoryId = 'c-reimb';
    component.form.beneficiaryId = 'b-act';
    component.form.originId = 'b-act';
    component.onTypeChange('EXPENSE');
    fixture.detectChanges();

    expect(component.form.categoryId).toBeNull();
    expect(component.form.originId).toBeNull();
    expect(component.availableCategories().map((c) => c.id)).toEqual(['c-exp']);
    expect(component.statusOptions().find((s) => s.value === 'SETTLED')?.label).toBe('Pago');
    expect(host.querySelector('[data-testid="txn-origin-field"]')).toBeNull();
  });

  it('should retain inactive INCOME category while type stays INCOME and remove it when switching to EXPENSE', () => {
    const fixture = TestBed.createComponent(TransactionFormDrawerComponent);
    const component = fixture.componentInstance;
    const existingIncome: Transaction = {
      id: 't-inc-old',
      monthlyBudgetId: 'b1',
      type: 'INCOME',
      description: 'Receita Histórica',
      amount: 250,
      status: 'SETTLED',
      dueDate: null,
      paymentDate: '2026-11-05',
      notes: null,
      categoryId: 'c-inc-old',
      categoryName: 'Receita Antiga',
      categoryColor: null,
      beneficiaryId: null,
      beneficiaryName: null,
      sourceRecurringTransactionId: null,
      installmentCurrent: null,
      installmentTotal: null,
      createdAt: '',
      updatedAt: '',
    };

    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('transaction', existingIncome);
    fixture.detectChanges();

    expect(component.availableCategories().map((c) => c.id)).toContain('c-inc-old');

    component.onTypeChange('EXPENSE');
    fixture.detectChanges();
    expect(component.availableCategories().map((c) => c.id)).not.toContain('c-inc-old');
  });

  it('should render z-date-picker without native date input and emit null dueDate when cleared', async () => {
    const fixture = TestBed.createComponent(TransactionFormDrawerComponent);
    const component = fixture.componentInstance;
    const existing: Transaction = {
      id: 't-date',
      monthlyBudgetId: 'b1',
      type: 'INCOME',
      description: 'Rateio Netflix',
      amount: 27.95,
      status: 'PENDING',
      dueDate: '2026-11-15',
      paymentDate: null,
      notes: null,
      categoryId: 'c-reimb',
      categoryName: 'Reembolso / Rateio',
      categoryColor: '#0EA5E9',
      beneficiaryId: 'b-act',
      beneficiaryName: 'Família',
      sourceRecurringTransactionId: null,
      installmentCurrent: null,
      installmentTotal: null,
      createdAt: '',
      updatedAt: '',
    };

    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('transaction', existing);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect(host.querySelector('input[type="date"]')).toBeNull();
    expect(host.querySelector('[data-testid="txn-due-date-picker"]')).toBeTruthy();

    const clearBtn = host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-clear"]');
    expect(clearBtn).toBeTruthy();
    clearBtn?.click();
    fixture.detectChanges();

    const emitted: unknown[] = [];
    component.saved.subscribe((p) => emitted.push(p));
    component.submit();
    expect(emitted).toHaveLength(1);
    expect((emitted[0] as { dueDate: string | null }).dueDate).toBeNull();
  });
});

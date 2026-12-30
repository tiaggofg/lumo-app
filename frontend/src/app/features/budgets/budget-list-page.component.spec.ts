import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ZConfirmService } from '../../shared/ui';
import { BudgetListPageComponent } from './budget-list-page.component';
import { BudgetsStoreService } from './budgets-store.service';

describe('BudgetListPageComponent', () => {
  let fixture: import('@angular/core/testing').ComponentFixture<BudgetListPageComponent>;
  let component: BudgetListPageComponent;
  let store: BudgetsStoreService;
  let router: Router;
  let httpMock: HttpTestingController;
  let confirmService: ZConfirmService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [BudgetListPageComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    fixture = TestBed.createComponent(BudgetListPageComponent);
    component = fixture.componentInstance;
    store = TestBed.inject(BudgetsStoreService);
    router = TestBed.inject(Router);
    httpMock = TestBed.inject(HttpTestingController);
    confirmService = TestBed.inject(ZConfirmService);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should render empty state, budget cards, dialog and navigate on create', async () => {
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/budgets').flush([]);
    await Promise.resolve();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Nenhum orçamento mensal criado');

    const mockItem = {
      id: 'b-1',
      competenceMonth: '2026-11',
      transactionCount: 2,
      summary: {
        plannedIncome: 1000,
        realizedIncome: 1000,
        plannedExpense: 500,
        realizedExpense: 250,
        plannedBalance: 500,
        realizedBalance: 750,
      },
      createdAt: '',
      updatedAt: '',
    };
    store.budgets.set([mockItem]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Novembro 2026');

    component.openCreateDialog();
    fixture.detectChanges();
    component.newCompetenceMonth = 'invalid';
    expect(component.isValidCompetenceMonth()).toBe(false);

    component.newCompetenceMonth = '2026-11';
    expect(component.isValidCompetenceMonth()).toBe(true);

    const createSpy = vi.spyOn(store, 'createBudget').mockResolvedValue({
      id: 'b-1',
      competenceMonth: '2026-11',
      materializedCount: 3,
      summary: mockItem.summary,
      createdAt: '',
      updatedAt: '',
    });
    const navSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    await component.createBudget();
    expect(createSpy).toHaveBeenCalledWith('2026-11');
    expect(navSpy).toHaveBeenCalledWith(['/budgets', 'b-1']);

    expect(component.expenseProgress(mockItem)).toBe(50);

    component.openBudget('b-1');
    expect(navSpy).toHaveBeenCalledTimes(2);

    const confirmSpy = vi.spyOn(confirmService, 'confirm');
    component.confirmDelete(new MouseEvent('click'), mockItem);
    expect(confirmSpy).toHaveBeenCalled();

    expect(fixture.nativeElement.innerHTML).not.toContain('emerald-');
    expect(fixture.nativeElement.innerHTML).toContain('2xl:grid-cols-4');
  });

  it('should render z-month-picker without native month input in create budget dialog', async () => {
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/budgets').flush([]);
    await Promise.resolve();

    component.openCreateDialog();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect(host.querySelector('input[type="month"]')).toBeNull();
    expect(host.querySelector('z-month-picker[data-testid="competence-month-input"]')).toBeTruthy();
  });

  it('should select a competence month via z-month-picker and submit YYYY-MM to store', async () => {
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/budgets').flush([]);
    await Promise.resolve();

    component.openCreateDialog();
    component.newCompetenceMonth = '2026-11';
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const trigger = host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-trigger"]');
    trigger?.click();
    fixture.detectChanges();

    host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-month-08"]')?.click();
    fixture.detectChanges();

    expect(component.newCompetenceMonth).toBe('2026-08');
    expect(component.isValidCompetenceMonth()).toBe(true);

    const createSpy = vi.spyOn(store, 'createBudget').mockResolvedValue({
      id: 'b-aug',
      competenceMonth: '2026-08',
      materializedCount: 0,
      summary: {
        plannedIncome: 0,
        realizedIncome: 0,
        plannedExpense: 0,
        realizedExpense: 0,
        plannedBalance: 0,
        realizedBalance: 0,
      },
      createdAt: '',
      updatedAt: '',
    });
    vi.spyOn(router, 'navigate').mockResolvedValue(true);

    await component.createBudget();
    expect(createSpy).toHaveBeenCalledWith('2026-08');
  });

  it('should disable submit when competence month is empty or invalid', async () => {
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/budgets').flush([]);
    await Promise.resolve();

    component.openCreateDialog();
    component.newCompetenceMonth = '';
    fixture.detectChanges();

    expect(component.isValidCompetenceMonth()).toBe(false);
    const submitBtn = fixture.nativeElement.querySelector(
      '[data-testid="confirm-create-budget-btn"] button'
    ) as HTMLButtonElement | null;
    expect(submitBtn?.disabled).toBe(true);
  });

  it('should display structured budgets-list-skeleton while loading and clear on success or HTTP error', async () => {
    fixture.detectChanges();
    const host: HTMLElement = fixture.nativeElement;

    const req = httpMock.expectOne('/api/v1/budgets');
    expect(host.querySelector('[data-testid="budgets-list-skeleton"]')).toBeTruthy();
    expect(host.querySelector('[data-testid="budgets-list-skeleton"] z-skeleton')).toBeTruthy();
    expect(host.querySelector('[data-testid="budgets-empty-state"]')).toBeNull();

    req.flush({ detail: 'server error' }, { status: 500, statusText: 'Error' });
    await Promise.resolve();
    await Promise.resolve();
    fixture.detectChanges();

    expect(store.loadingList()).toBe(false);
    expect(host.querySelector('[data-testid="budgets-list-skeleton"]')).toBeNull();
  });
});

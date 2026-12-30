import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { ShoppingListStatus, ShoppingListSummary } from '../../core/models/shopping.models';
import { ZConfirmService, ZToastService } from '../../shared/ui';
import { ShoppingListsPageComponent } from './shopping-lists-page.component';
import { ShoppingListsStoreService } from './shopping-lists-store.service';

function makeSummary(overrides: Partial<ShoppingListSummary> = {}): ShoppingListSummary {
  return {
    id: overrides.id ?? 'list-1',
    title: overrides.title ?? 'Mercado da Semana',
    notes: overrides.notes ?? null,
    status: overrides.status ?? 'ACTIVE',
    totalItemsCount: overrides.totalItemsCount ?? 4,
    purchasedItemsCount: overrides.purchasedItemsCount ?? 1,
    pricedItemsCount: overrides.pricedItemsCount ?? 2,
    cartTotal: overrides.cartTotal ?? 19.95,
    estimatedTotal: overrides.estimatedTotal ?? 49.85,
    completedAt: overrides.completedAt ?? null,
    createdAt: overrides.createdAt ?? '2026-12-30T10:00:00Z',
    updatedAt: overrides.updatedAt ?? '2026-12-30T10:00:00Z',
  };
}

describe('ShoppingListsPageComponent', () => {
  let listsSignal: ReturnType<typeof signal<ShoppingListSummary[]>>;
  let activeTabSignal: ReturnType<typeof signal<ShoppingListStatus>>;
  let loadingSignal: ReturnType<typeof signal<boolean>>;
  let submittingSignal: ReturnType<typeof signal<boolean>>;
  let mockStore: {
    lists: typeof listsSignal;
    activeTab: typeof activeTabSignal;
    loadingList: typeof loadingSignal;
    submitting: typeof submittingSignal;
    loadLists: ReturnType<typeof vi.fn>;
    setActiveTab: ReturnType<typeof vi.fn>;
    createList: ReturnType<typeof vi.fn>;
    duplicateList: ReturnType<typeof vi.fn>;
    deleteList: ReturnType<typeof vi.fn>;
  };
  let confirmService: ZConfirmService;
  let router: Router;

  beforeEach(() => {
    listsSignal = signal<ShoppingListSummary[]>([makeSummary()]);
    activeTabSignal = signal<ShoppingListStatus>('ACTIVE');
    loadingSignal = signal<boolean>(false);
    submittingSignal = signal<boolean>(false);

    mockStore = {
      lists: listsSignal,
      activeTab: activeTabSignal,
      loadingList: loadingSignal,
      submitting: submittingSignal,
      loadLists: vi.fn().mockResolvedValue(undefined),
      setActiveTab: vi.fn().mockImplementation(async (status: ShoppingListStatus) => {
        activeTabSignal.set(status);
      }),
      createList: vi.fn().mockResolvedValue(makeSummary({ id: 'created-1', title: 'Casa Nova' })),
      duplicateList: vi.fn().mockResolvedValue(makeSummary({ id: 'dup-1', title: 'Mercado (cópia)' })),
      deleteList: vi.fn().mockResolvedValue(undefined),
    };

    TestBed.configureTestingModule({
      imports: [ShoppingListsPageComponent],
      providers: [
        provideRouter([]),
        ZConfirmService,
        ZToastService,
        { provide: ShoppingListsStoreService, useValue: mockStore },
      ],
    });

    confirmService = TestBed.inject(ZConfirmService);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  it('should switch tabs create list redirect and confirm delete', async () => {
    const fixture = TestBed.createComponent(ShoppingListsPageComponent);
    fixture.detectChanges();

    expect(mockStore.loadLists).toHaveBeenCalledWith('ACTIVE');
    const activeTab = fixture.nativeElement.querySelector(
      '[data-testid="tab-active"]'
    ) as HTMLButtonElement;
    const completedTab = fixture.nativeElement.querySelector(
      '[data-testid="tab-completed"]'
    ) as HTMLButtonElement;
    expect(activeTab.textContent).toContain('Ativas');
    expect(completedTab.textContent).toContain('Concluídas');

    const cardText = fixture.nativeElement
      .querySelector('[data-testid="shopping-list-card"]')
      .textContent.replace(/\s+/g, ' ');
    expect(cardText).toContain('Mercado da Semana');
    expect(cardText).toContain('1 de 4 comprados');
    expect(cardText).toContain('No carrinho');
    expect(cardText).toContain('Total da lista');
    expect(cardText).toContain('R$ 19,95');
    expect(cardText).toContain('R$ 49,85');

    completedTab.click();
    fixture.detectChanges();
    expect(mockStore.setActiveTab).toHaveBeenCalledWith('COMPLETED');

    const newBtn = fixture.nativeElement.querySelector(
      '[data-testid="new-shopping-list-btn"] button'
    ) as HTMLButtonElement;
    newBtn.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const titleInput = fixture.nativeElement.querySelector(
      '[data-testid="shopping-list-title-input"]'
    ) as HTMLInputElement;
    titleInput.value = 'Casa Nova';
    titleInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const submitBtn = fixture.nativeElement.querySelector(
      '[data-testid="shopping-list-submit-btn"] button'
    ) as HTMLButtonElement;
    submitBtn.click();
    await fixture.whenStable();
    await Promise.resolve();
    fixture.detectChanges();

    expect(mockStore.createList).toHaveBeenCalledWith({ title: 'Casa Nova', notes: null });
    expect(router.navigate).toHaveBeenCalledWith(['/shopping-lists', 'created-1']);

    const deleteBtn = fixture.nativeElement.querySelector(
      '[data-testid="delete-list-btn"] button'
    ) as HTMLButtonElement;
    deleteBtn.click();
    fixture.detectChanges();

    expect(confirmService.activeConfirmation()?.header).toBe('Excluir lista');
    expect(mockStore.deleteList).not.toHaveBeenCalled();

    confirmService.accept();
    await Promise.resolve();
    expect(mockStore.deleteList).toHaveBeenCalledWith('list-1');
  });

  it('should render skeleton cards while loading', () => {
    loadingSignal.set(true);
    const fixture = TestBed.createComponent(ShoppingListsPageComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="shopping-lists-skeleton"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="shopping-list-card"]')).toBeNull();
  });

  it('should render tailored empty states for ACTIVE and COMPLETED tabs', () => {
    listsSignal.set([]);
    activeTabSignal.set('ACTIVE');
    const fixture = TestBed.createComponent(ShoppingListsPageComponent);
    fixture.detectChanges();

    const emptyActive = fixture.nativeElement.querySelector('[data-testid="shopping-lists-empty"]');
    expect(emptyActive.textContent).toContain('Nenhuma lista ativa');
    expect(emptyActive.querySelector('[data-testid="empty-create-shopping-list-btn"]')).toBeTruthy();

    activeTabSignal.set('COMPLETED');
    fixture.detectChanges();
    const emptyCompleted = fixture.nativeElement.querySelector('[data-testid="shopping-lists-empty"]');
    expect(emptyCompleted.textContent).toContain('Nenhuma lista concluída');
    expect(emptyCompleted.querySelector('[data-testid="empty-create-shopping-list-btn"]')).toBeNull();
  });

  it('should open duplicate dialog and redirect to duplicated list', async () => {
    const fixture = TestBed.createComponent(ShoppingListsPageComponent);
    fixture.detectChanges();

    const dupBtn = fixture.nativeElement.querySelector(
      '[data-testid="duplicate-list-btn"] button'
    ) as HTMLButtonElement;
    dupBtn.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.duplicateDialogVisible()).toBe(true);
    await fixture.componentInstance.onDuplicateList({
      title: 'Mercado da Semana (cópia)',
      keepPrices: true,
    });

    expect(mockStore.duplicateList).toHaveBeenCalledWith('list-1', {
      title: 'Mercado da Semana (cópia)',
      keepPrices: true,
    });
    expect(router.navigate).toHaveBeenCalledWith(['/shopping-lists', 'dup-1']);
  });

  it('should keep dialog open and avoid redirecting when createList fails', async () => {
    mockStore.createList.mockRejectedValueOnce(new Error('HTTP 500'));
    const fixture = TestBed.createComponent(ShoppingListsPageComponent);
    fixture.detectChanges();

    fixture.componentInstance.createDialogVisible.set(true);
    await fixture.componentInstance.onCreateList({ title: 'Falha', notes: null });

    expect(fixture.componentInstance.createDialogVisible()).toBe(true);
    expect(router.navigate).not.toHaveBeenCalled();
    expect(fixture.nativeElement.innerHTML).not.toContain('emerald-');
    expect(fixture.nativeElement.innerHTML).not.toContain('green-');
  });
});

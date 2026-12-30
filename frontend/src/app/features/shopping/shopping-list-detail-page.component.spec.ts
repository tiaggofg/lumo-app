import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { ShoppingListDetail, ShoppingListItem } from '../../core/models/shopping.models';
import { ZConfirmService, ZToastService } from '../../shared/ui';
import { ShoppingListDetailPageComponent } from './shopping-list-detail-page.component';
import { ShoppingListsStoreService } from './shopping-lists-store.service';

function makeItem(overrides: Partial<ShoppingListItem> = {}): ShoppingListItem {
  return {
    id: overrides.id ?? 'item-1',
    shoppingListId: overrides.shoppingListId ?? 'list-1',
    name: overrides.name ?? 'Queijo',
    quantity: overrides.quantity ?? 1,
    unit: overrides.unit ?? 'UN',
    section: overrides.section ?? null,
    unitPrice: overrides.unitPrice ?? null,
    subtotal: overrides.subtotal ?? null,
    purchased: overrides.purchased ?? false,
    notes: overrides.notes ?? null,
    createdAt: overrides.createdAt ?? '2026-12-30T10:00:00Z',
    updatedAt: overrides.updatedAt ?? '2026-12-30T10:00:00Z',
  };
}

function makeDetail(overrides: Partial<ShoppingListDetail> = {}): ShoppingListDetail {
  const items = overrides.items ?? [
    makeItem({
      id: 'item-1',
      name: 'Queijo',
      quantity: 0.333,
      unit: 'KG',
      unitPrice: 29.9,
      subtotal: 9.96,
      purchased: false,
      createdAt: '2026-12-30T10:00:00Z',
    }),
    makeItem({
      id: 'item-2',
      name: 'Pão',
      quantity: 1,
      unit: 'UN',
      unitPrice: 5,
      subtotal: 5,
      purchased: true,
      createdAt: '2026-12-30T10:01:00Z',
    }),
  ];
  return {
    id: overrides.id ?? 'list-1',
    title: overrides.title ?? 'Mercado',
    notes: overrides.notes ?? null,
    status: overrides.status ?? 'ACTIVE',
    totalItemsCount: overrides.totalItemsCount ?? items.length,
    purchasedItemsCount:
      overrides.purchasedItemsCount ?? items.filter((item) => item.purchased).length,
    pricedItemsCount:
      overrides.pricedItemsCount ?? items.filter((item) => item.unitPrice !== null).length,
    cartTotal: overrides.cartTotal ?? 5,
    estimatedTotal: overrides.estimatedTotal ?? 14.96,
    completedAt: overrides.completedAt ?? null,
    createdAt: overrides.createdAt ?? '2026-12-30T10:00:00Z',
    updatedAt: overrides.updatedAt ?? '2026-12-30T10:00:00Z',
    items,
  };
}

describe('ShoppingListDetailPageComponent', () => {
  let paramMap$: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let detailSignal: ReturnType<typeof signal<ShoppingListDetail | null>>;
  let loadingSignal: ReturnType<typeof signal<boolean>>;
  let submittingSignal: ReturnType<typeof signal<boolean>>;
  let notFoundSignal: ReturnType<typeof signal<boolean>>;
  let mockStore: {
    currentDetail: typeof detailSignal;
    loadingDetail: typeof loadingSignal;
    submitting: typeof submittingSignal;
    notFound: typeof notFoundSignal;
    loadListDetail: ReturnType<typeof vi.fn>;
    addItem: ReturnType<typeof vi.fn>;
    updateItem: ReturnType<typeof vi.fn>;
    deleteItem: ReturnType<typeof vi.fn>;
    toggleItemPurchased: ReturnType<typeof vi.fn>;
    updateList: ReturnType<typeof vi.fn>;
    completeList: ReturnType<typeof vi.fn>;
    reopenList: ReturnType<typeof vi.fn>;
    duplicateList: ReturnType<typeof vi.fn>;
    clearPurchased: ReturnType<typeof vi.fn>;
    uncheckAll: ReturnType<typeof vi.fn>;
    deleteList: ReturnType<typeof vi.fn>;
  };
  let confirmService: ZConfirmService;
  let router: Router;

  beforeEach(() => {
    paramMap$ = new BehaviorSubject(convertToParamMap({ id: 'list-1' }));
    detailSignal = signal<ShoppingListDetail | null>(makeDetail());
    loadingSignal = signal<boolean>(false);
    submittingSignal = signal<boolean>(false);
    notFoundSignal = signal<boolean>(false);

    mockStore = {
      currentDetail: detailSignal,
      loadingDetail: loadingSignal,
      submitting: submittingSignal,
      notFound: notFoundSignal,
      loadListDetail: vi.fn().mockResolvedValue(undefined),
      addItem: vi.fn().mockImplementation(async (_listId: string, payload: { name: string }) =>
        makeItem({ id: 'new-item', name: payload.name })
      ),
      updateItem: vi.fn().mockResolvedValue(makeItem()),
      deleteItem: vi.fn().mockResolvedValue(undefined),
      toggleItemPurchased: vi.fn().mockResolvedValue(makeItem({ purchased: true })),
      updateList: vi.fn().mockResolvedValue(makeDetail()),
      completeList: vi.fn().mockImplementation(async () => {
        const current = detailSignal();
        if (current) {
          detailSignal.set({
            ...current,
            status: 'COMPLETED',
            completedAt: '2026-12-30T12:00:00Z',
          });
        }
        return detailSignal();
      }),
      reopenList: vi.fn().mockImplementation(async () => {
        const current = detailSignal();
        if (current) {
          detailSignal.set({ ...current, status: 'ACTIVE', completedAt: null });
        }
        return detailSignal();
      }),
      duplicateList: vi.fn().mockResolvedValue(makeDetail({ id: 'dup-1', title: 'Mercado (cópia)' })),
      clearPurchased: vi.fn().mockResolvedValue({ removedCount: 1 }),
      uncheckAll: vi.fn().mockResolvedValue({ updatedCount: 1 }),
      deleteList: vi.fn().mockResolvedValue(undefined),
    };

    TestBed.configureTestingModule({
      imports: [ShoppingListDetailPageComponent],
      providers: [
        provideRouter([]),
        ZConfirmService,
        ZToastService,
        { provide: ActivatedRoute, useValue: { paramMap: paramMap$.asObservable() } },
        { provide: ShoppingListsStoreService, useValue: mockStore },
      ],
    });

    confirmService = TestBed.inject(ZConfirmService);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  it('should quick-add sequentially on Enter and open item edit dialog with live subtotal', async () => {
    detailSignal.set(
      makeDetail({
        items: [
          makeItem({
            id: 'item-1',
            name: 'Queijo',
            quantity: 0.333,
            unit: 'KG',
            section: 'Quarto',
            unitPrice: 29.9,
            subtotal: 9.96,
            purchased: false,
            createdAt: '2026-12-30T10:00:00Z',
          }),
          makeItem({
            id: 'item-2',
            name: 'Pão',
            quantity: 1,
            unit: 'UN',
            unitPrice: 5,
            subtotal: 5,
            purchased: true,
            createdAt: '2026-12-30T10:01:00Z',
          }),
        ],
      })
    );
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(mockStore.loadListDetail).toHaveBeenCalledWith('list-1');

    const input = fixture.nativeElement.querySelector(
      '[data-testid="quick-add-input"]'
    ) as HTMLInputElement;
    const focusSpy = vi.spyOn(input, 'focus');

    input.value = 'Arroz';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', cancelable: true }));
    await fixture.whenStable();
    await Promise.resolve();
    fixture.detectChanges();

    expect(mockStore.addItem).toHaveBeenCalledWith('list-1', { name: 'Arroz' });
    expect(fixture.componentInstance.quickAddName()).toBe('');
    expect(focusSpy).toHaveBeenCalled();

    input.value = 'Feijão';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', cancelable: true }));
    await fixture.whenStable();
    await Promise.resolve();
    fixture.detectChanges();

    expect(mockStore.addItem).toHaveBeenCalledWith('list-1', { name: 'Feijão' });
    expect(mockStore.addItem).toHaveBeenCalledTimes(2);

    const itemBody = fixture.nativeElement.querySelector(
      '[data-testid="item-row-body"]'
    ) as HTMLButtonElement;
    itemBody.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.itemDialogVisible()).toBe(true);
    const preview = fixture.nativeElement.querySelector(
      '[data-testid="item-subtotal-preview"]'
    ) as HTMLElement;
    expect(preview.textContent?.replace(/\s+/g, ' ').trim()).toContain('R$ 9,96');

    const firstRowText = fixture.nativeElement
      .querySelector('[data-testid="shopping-item-row"]')
      .textContent.replace(/\s+/g, ' ');
    expect(firstRowText).toContain('R$ 29,90/kg');

    const sectionInput = fixture.nativeElement.querySelector(
      '[data-testid="item-section-input"]'
    ) as HTMLInputElement;
    expect(sectionInput).toBeTruthy();
    const chipLabels = Array.from(
      fixture.nativeElement.querySelectorAll('[data-testid="item-section-chips"] button')
    ).map((el) => (el as HTMLElement).textContent?.trim());
    expect(chipLabels).toEqual([
      'Hortifruti',
      'Padaria',
      'Açougue',
      'Laticínios e Frios',
      'Mercearia',
      'Bebidas',
      'Congelados',
      'Limpeza',
      'Higiene',
      'Pet',
      'Farmácia',
      'Quarto',
    ]);
  });

  it('should confirm pending items on complete and render read-only mode when completed', async () => {
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    const completeBtn = fixture.nativeElement.querySelector(
      '[data-testid="complete-list-btn"] button'
    ) as HTMLButtonElement;
    completeBtn.click();
    fixture.detectChanges();

    expect(confirmService.activeConfirmation()?.header).toBe('Concluir lista');
    expect(confirmService.activeConfirmation()?.message).toContain('1 item não comprado');
    expect(mockStore.completeList).not.toHaveBeenCalled();

    confirmService.accept();
    await Promise.resolve();
    fixture.detectChanges();

    expect(mockStore.completeList).toHaveBeenCalledWith('list-1');
    expect(fixture.nativeElement.querySelector('[data-testid="readonly-banner"]').textContent).toContain(
      'Lista concluída — somente leitura'
    );
    expect(fixture.nativeElement.querySelector('[data-testid="quick-add-input"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="clear-purchased-btn"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="uncheck-all-btn"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="reopen-list-btn"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="duplicate-list-btn"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="delete-list-btn"]')).toBeTruthy();

    const checkbox = fixture.nativeElement.querySelector(
      '[data-testid="item-checkbox"]'
    ) as HTMLButtonElement;
    expect(checkbox.disabled).toBe(true);
    const rowBody = fixture.nativeElement.querySelector(
      '[data-testid="item-row-body"]'
    ) as HTMLButtonElement;
    expect(rowBody.disabled).toBe(true);
  });

  it('should open duplicate modal with keepPrices checked and confirm clear-purchased and uncheck-all', async () => {
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    const dupBtn = fixture.nativeElement.querySelector(
      '[data-testid="duplicate-list-btn"] button'
    ) as HTMLButtonElement;
    dupBtn.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.duplicateDialogVisible()).toBe(true);
    const titleInput = fixture.nativeElement.querySelector(
      '[data-testid="duplicate-list-title-input"]'
    ) as HTMLInputElement;
    await fixture.whenStable();
    fixture.detectChanges();
    expect(titleInput.value).toBe('Mercado (cópia)');
    const keepCheckbox = fixture.nativeElement.querySelector(
      '#duplicate-keep-prices'
    ) as HTMLInputElement;
    expect(keepCheckbox.checked).toBe(true);

    const dupSubmitBtn = fixture.nativeElement.querySelector(
      '[data-testid="duplicate-list-submit-btn"] button'
    ) as HTMLButtonElement;
    dupSubmitBtn.click();
    await fixture.whenStable();
    await Promise.resolve();
    fixture.detectChanges();
    expect(mockStore.duplicateList).toHaveBeenCalledWith('list-1', {
      title: 'Mercado (cópia)',
      keepPrices: true,
    });
    expect(router.navigate).toHaveBeenCalledWith(['/shopping-lists', 'dup-1']);

    const uncheckBtn = fixture.nativeElement.querySelector(
      '[data-testid="uncheck-all-btn"] button'
    ) as HTMLButtonElement;
    uncheckBtn.click();
    expect(confirmService.activeConfirmation()?.header).toBe('Desmarcar todos');
    expect(mockStore.uncheckAll).not.toHaveBeenCalled();
    confirmService.accept();
    await Promise.resolve();
    expect(mockStore.uncheckAll).toHaveBeenCalledWith('list-1');

    const clearBtn = fixture.nativeElement.querySelector(
      '[data-testid="clear-purchased-btn"] button'
    ) as HTMLButtonElement;
    clearBtn.click();
    expect(confirmService.activeConfirmation()?.header).toBe('Limpar comprados');
    expect(mockStore.clearPurchased).not.toHaveBeenCalled();
    confirmService.accept();
    await Promise.resolve();
    expect(mockStore.clearPurchased).toHaveBeenCalledWith('list-1');

    detailSignal.set(
      makeDetail({
        items: [makeItem({ id: 'item-1', name: 'Queijo', purchased: false })],
        purchasedItemsCount: 0,
      })
    );
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="uncheck-all-btn"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="clear-purchased-btn"]')).toBeNull();
  });

  it('should render flat list when unsectioned and grouped sections when sectioned', () => {
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="pending-items-flat"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="pending-section-group"]')).toBeNull();

    detailSignal.set(
      makeDetail({
        items: [
          makeItem({ id: '1', name: 'Banana', section: 'Hortifruti' }),
          makeItem({ id: '2', name: 'Abajur', section: 'Quarto' }),
          makeItem({ id: '3', name: 'Pilha', section: null }),
        ],
      })
    );
    fixture.detectChanges();

    const groups = Array.from(
      fixture.nativeElement.querySelectorAll('[data-testid="pending-section-group"]')
    ) as HTMLElement[];
    expect(groups.map((g) => g.getAttribute('data-section-label'))).toEqual([
      'Hortifruti',
      'Quarto',
      'Sem seção',
    ]);
  });

  it('should filter displayed items by search without changing summary totals', () => {
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    fixture.componentInstance.searchQuery.set('queijo');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelectorAll('[data-testid="shopping-item-row"]').length).toBe(1);
    expect(
      fixture.nativeElement
        .querySelector('[data-testid="summary-estimated-total"]')
        .textContent.replace(/\s+/g, ' ')
    ).toContain('R$ 14,96');
    expect(
      fixture.nativeElement
        .querySelector('[data-testid="summary-cart-total"]')
        .textContent.replace(/\s+/g, ' ')
    ).toContain('R$ 5,00');
  });

  it('should toggle collapsible purchased section and use >=44px checkbox targets', () => {
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    const toggle = fixture.nativeElement.querySelector(
      '[data-testid="purchased-section-toggle"]'
    ) as HTMLButtonElement;
    expect(toggle.textContent).toContain('Comprados (1)');
    expect(fixture.nativeElement.querySelector('[data-testid="purchased-items-list"]')).toBeTruthy();

    toggle.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="purchased-items-list"]')).toBeNull();

    const checkbox = fixture.nativeElement.querySelector(
      '[data-testid="item-checkbox"]'
    ) as HTMLButtonElement;
    expect(checkbox.className).toContain('min-w-11');
    expect(checkbox.className).toContain('min-h-11');
  });

  it('should display 404 not-found state with link back to shopping lists', () => {
    detailSignal.set(null);
    notFoundSignal.set(true);
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    const notFound = fixture.nativeElement.querySelector('[data-testid="shopping-list-not-found"]');
    expect(notFound).toBeTruthy();
    expect(notFound.textContent).toContain('Lista não encontrada');
    expect(notFound.querySelector('[data-testid="not-found-back-btn"]')).toBeTruthy();
  });

  it('should confirm empty list completion without pending-items warning count and contain no green classes', () => {
    detailSignal.set(makeDetail({ items: [], totalItemsCount: 0, purchasedItemsCount: 0, pricedItemsCount: 0, cartTotal: 0, estimatedTotal: 0 }));
    const fixture = TestBed.createComponent(ShoppingListDetailPageComponent);
    fixture.detectChanges();

    const completeBtn = fixture.nativeElement.querySelector(
      '[data-testid="complete-list-btn"] button'
    ) as HTMLButtonElement;
    completeBtn.click();

    expect(confirmService.activeConfirmation()?.message).not.toContain('não comprado');
    expect(fixture.nativeElement.innerHTML).not.toContain('emerald-');
    expect(fixture.nativeElement.innerHTML).not.toContain('green-');
  });
});

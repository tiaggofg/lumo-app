import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  ShoppingListDetail,
  ShoppingListItem,
  ShoppingListSummary,
} from '../../core/models/shopping.models';
import { ShoppingListsStoreService } from './shopping-lists-store.service';

function makeSummary(overrides: Partial<ShoppingListSummary> = {}): ShoppingListSummary {
  return {
    id: overrides.id ?? 'list-1',
    title: overrides.title ?? 'Mercado',
    notes: overrides.notes ?? null,
    status: overrides.status ?? 'ACTIVE',
    totalItemsCount: overrides.totalItemsCount ?? 2,
    purchasedItemsCount: overrides.purchasedItemsCount ?? 0,
    pricedItemsCount: overrides.pricedItemsCount ?? 2,
    cartTotal: overrides.cartTotal ?? 0,
    estimatedTotal: overrides.estimatedTotal ?? 10.97,
    completedAt: overrides.completedAt ?? null,
    createdAt: overrides.createdAt ?? '2026-12-30T10:00:00Z',
    updatedAt: overrides.updatedAt ?? '2026-12-30T10:00:00Z',
  };
}

function makeItem(overrides: Partial<ShoppingListItem> = {}): ShoppingListItem {
  return {
    id: overrides.id ?? 'item-1',
    shoppingListId: overrides.shoppingListId ?? 'list-1',
    name: overrides.name ?? 'Queijo',
    quantity: overrides.quantity ?? 0.333,
    unit: overrides.unit ?? 'KG',
    section: overrides.section ?? 'Laticínios e Frios',
    unitPrice: overrides.unitPrice ?? 29.9,
    subtotal: overrides.subtotal ?? 9.96,
    purchased: overrides.purchased ?? false,
    notes: overrides.notes ?? null,
    createdAt: overrides.createdAt ?? '2026-12-30T10:00:00Z',
    updatedAt: overrides.updatedAt ?? '2026-12-30T10:00:00Z',
  };
}

function makeDetail(overrides: Partial<ShoppingListDetail> = {}): ShoppingListDetail {
  const items = overrides.items ?? [
    makeItem({ id: 'item-1', quantity: 0.333, unitPrice: 29.9, subtotal: 9.96, purchased: false }),
    makeItem({ id: 'item-2', name: 'Pão', quantity: 1.005, unitPrice: 1, subtotal: 1.01, purchased: false }),
  ];
  return {
    ...makeSummary(overrides),
    items,
  };
}

describe('ShoppingListsStoreService', () => {
  let store: ShoppingListsStoreService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), ShoppingListsStoreService],
    });
    store = TestBed.inject(ShoppingListsStoreService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should toggle purchased optimistically recompute totals and rollback on error', async () => {
    const detail = makeDetail();
    store.currentDetail.set(detail);
    store.lists.set([makeSummary()]);

    const successPromise = store.toggleItemPurchased('list-1', 'item-1', true);
    expect(store.currentDetail()?.items[0].purchased).toBe(true);
    expect(store.currentDetail()?.purchasedItemsCount).toBe(1);
    expect(store.currentDetail()?.cartTotal).toBe(9.96);
    expect(store.currentDetail()?.estimatedTotal).toBe(10.97);
    expect(store.lists()[0].cartTotal).toBe(9.96);

    const patchOk = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/item-1/purchased');
    expect(patchOk.request.method).toBe('PATCH');
    expect(patchOk.request.body).toEqual({ purchased: true });
    patchOk.flush({ ...detail.items[0], purchased: true, updatedAt: '2026-12-30T11:00:00Z' });
    await successPromise;

    expect(store.currentDetail()?.items[0].purchased).toBe(true);
    expect(store.currentDetail()?.updatedAt).toBe('2026-12-30T11:00:00Z');

    const failPromise = store.toggleItemPurchased('list-1', 'item-2', true);
    expect(store.currentDetail()?.items[1].purchased).toBe(true);
    expect(store.currentDetail()?.purchasedItemsCount).toBe(2);
    expect(store.currentDetail()?.cartTotal).toBe(10.97);

    const patchFail = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/item-2/purchased');
    patchFail.flush({ status: 500, detail: 'Erro' }, { status: 500, statusText: 'Server Error' });
    await expect(failPromise).rejects.toBeTruthy();

    expect(store.currentDetail()?.items[1].purchased).toBe(false);
    expect(store.currentDetail()?.purchasedItemsCount).toBe(1);
    expect(store.currentDetail()?.cartTotal).toBe(9.96);
    expect(store.lists()[0].cartTotal).toBe(9.96);

    // Concurrent toggle rollback: failing item-1 must NOT revert succeeded item-2
    const p1 = store.toggleItemPurchased('list-1', 'item-1', false);
    const p2 = store.toggleItemPurchased('list-1', 'item-2', true);

    const req1 = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/item-1/purchased');
    const req2 = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/item-2/purchased');
    req2.flush({ ...detail.items[1], purchased: true, updatedAt: '2026-12-30T11:05:00Z' });
    await p2;

    req1.flush({ status: 500, detail: 'Erro' }, { status: 500, statusText: 'Server Error' });
    await expect(p1).rejects.toBeTruthy();

    expect(store.currentDetail()?.items[0].purchased).toBe(true);
    expect(store.currentDetail()?.items[1].purchased).toBe(true);
    expect(store.currentDetail()?.purchasedItemsCount).toBe(2);
    expect(store.currentDetail()?.cartTotal).toBe(10.97);
    expect(store.lists()[0].cartTotal).toBe(10.97);
  });

  it('should rollback and reload detail when toggle receives HTTP 422', async () => {
    const detail = makeDetail();
    store.currentDetail.set(detail);

    const togglePromise = store.toggleItemPurchased('list-1', 'item-1', true);
    expect(store.currentDetail()?.items[0].purchased).toBe(true);

    const patchReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/item-1/purchased');
    patchReq.flush(
      { status: 422, detail: 'Lista concluída' },
      { status: 422, statusText: 'Unprocessable Entity' }
    );

    const reloadReq = await waitForRequest('/api/v1/shopping-lists/list-1');
    expect(reloadReq.request.method).toBe('GET');
    reloadReq.flush({ ...detail, status: 'COMPLETED', completedAt: '2026-12-30T12:00:00Z' });

    await expect(togglePromise).rejects.toBeTruthy();
    expect(store.currentDetail()?.status).toBe('COMPLETED');
    expect(store.currentDetail()?.items[0].purchased).toBe(false);
    expect(store.loadingDetail()).toBe(false);
  });

  it('should discard stale list response when switching tabs rapidly', async () => {
    const firstPromise = store.setActiveTab('ACTIVE');
    const secondPromise = store.setActiveTab('COMPLETED');

    const activeReq = httpMock.expectOne('/api/v1/shopping-lists?status=ACTIVE');
    const completedReq = httpMock.expectOne('/api/v1/shopping-lists?status=COMPLETED');

    const completedList = [makeSummary({ id: 'done-1', title: 'Concluída', status: 'COMPLETED' })];
    const activeList = [makeSummary({ id: 'act-1', title: 'Antiga', status: 'ACTIVE' })];

    completedReq.flush(completedList);
    activeReq.flush(activeList);

    await Promise.all([firstPromise, secondPromise]);

    expect(store.activeTab()).toBe('COMPLETED');
    expect(store.lists()).toEqual(completedList);
    expect(store.loadingList()).toBe(false);
  });

  it('should discard stale detail response when navigating rapidly between lists', async () => {
    const firstPromise = store.loadListDetail('list-a');
    const secondPromise = store.loadListDetail('list-b');

    const reqA = httpMock.expectOne('/api/v1/shopping-lists/list-a');
    const reqB = httpMock.expectOne('/api/v1/shopping-lists/list-b');

    reqB.flush(makeDetail({ id: 'list-b', title: 'Lista B' }));
    reqA.flush(makeDetail({ id: 'list-a', title: 'Lista A' }));

    await Promise.all([firstPromise, secondPromise]);

    expect(store.currentDetail()?.id).toBe('list-b');
    expect(store.loadingDetail()).toBe(false);
  });

  it('should set notFound to true and clear loadingDetail on HTTP 404', async () => {
    const loadPromise = store.loadListDetail('missing-id');
    expect(store.loadingDetail()).toBe(true);

    const req = httpMock.expectOne('/api/v1/shopping-lists/missing-id');
    req.flush({ status: 404, detail: 'Not found' }, { status: 404, statusText: 'Not Found' });

    await loadPromise;
    expect(store.notFound()).toBe(true);
    expect(store.currentDetail()).toBeNull();
    expect(store.loadingDetail()).toBe(false);
  });

  it('should clear loading flags on HTTP 500 errors', async () => {
    const listPromise = store.loadLists('ACTIVE');
    httpMock
      .expectOne('/api/v1/shopping-lists?status=ACTIVE')
      .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
    await expect(listPromise).rejects.toBeTruthy();
    expect(store.loadingList()).toBe(false);

    const detailPromise = store.loadListDetail('list-1');
    httpMock
      .expectOne('/api/v1/shopping-lists/list-1')
      .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
    await expect(detailPromise).rejects.toBeTruthy();
    expect(store.loadingDetail()).toBe(false);
  });

  it('should add, update, delete items and recompute list summary', async () => {
    store.currentDetail.set(makeDetail({ items: [], totalItemsCount: 0, pricedItemsCount: 0, estimatedTotal: 0 }));

    const addPromise = store.addItem('list-1', { name: 'Café' });
    const postReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/items');
    expect(postReq.request.method).toBe('POST');
    postReq.flush(makeItem({ id: 'i-new', name: 'Café', quantity: 1, unit: 'UN', unitPrice: null, subtotal: null }));
    await addPromise;
    expect(store.currentDetail()?.totalItemsCount).toBe(1);

    const updPromise = store.updateItem('list-1', 'i-new', { name: 'Café', quantity: 2, unit: 'PCT', unitPrice: 15.5 });
    const putReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/i-new');
    expect(putReq.request.method).toBe('PUT');
    putReq.flush(makeItem({ id: 'i-new', name: 'Café', quantity: 2, unit: 'PCT', unitPrice: 15.5, subtotal: 31 }));
    await updPromise;
    expect(store.currentDetail()?.estimatedTotal).toBe(31);
    expect(store.currentDetail()?.pricedItemsCount).toBe(1);

    const delPromise = store.deleteItem('list-1', 'i-new');
    const delReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/items/i-new');
    expect(delReq.request.method).toBe('DELETE');
    delReq.flush(null);
    await delPromise;
    expect(store.currentDetail()?.items).toEqual([]);
    expect(store.currentDetail()?.estimatedTotal).toBe(0);
    expect(store.submitting()).toBe(false);
  });

  it('should run clearPurchased, uncheckAll, and duplicateList mutations', async () => {
    store.currentDetail.set(
      makeDetail({
        items: [
          makeItem({ id: 'i1', purchased: true, quantity: 1, unitPrice: 10, subtotal: 10 }),
          makeItem({ id: 'i2', purchased: false, quantity: 1, unitPrice: 5, subtotal: 5 }),
        ],
      })
    );

    const uncheckPromise = store.uncheckAll('list-1');
    const uncheckReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/uncheck-all');
    expect(uncheckReq.request.method).toBe('POST');
    uncheckReq.flush({ updatedCount: 1 });
    await uncheckPromise;
    expect(store.currentDetail()?.purchasedItemsCount).toBe(0);

    store.currentDetail.update((d) =>
      d ? { ...d, items: d.items.map((it, idx) => (idx === 0 ? { ...it, purchased: true } : it)) } : d
    );

    const clearPromise = store.clearPurchased('list-1');
    const clearReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/clear-purchased');
    expect(clearReq.request.method).toBe('POST');
    clearReq.flush({ removedCount: 1 });
    await clearPromise;
    expect(store.currentDetail()?.items.map((it) => it.id)).toEqual(['i2']);
    expect(store.currentDetail()?.estimatedTotal).toBe(5);

    const dupPromise = store.duplicateList('list-1', { title: 'Mercado (cópia)', keepPrices: true });
    const dupReq = httpMock.expectOne('/api/v1/shopping-lists/list-1/duplicate');
    expect(dupReq.request.method).toBe('POST');
    expect(dupReq.request.body).toEqual({ title: 'Mercado (cópia)', keepPrices: true });
    const created = makeSummary({ id: 'list-2', title: 'Mercado (cópia)' });
    dupReq.flush(created);
    expect(await dupPromise).toEqual(created);
    expect(store.lists()[0].id).toBe('list-2');
    expect(store.submitting()).toBe(false);
  });

  async function waitForRequest(url: string) {
    for (let i = 0; i < 10; i++) {
      const matches = httpMock.match(url);
      if (matches.length > 0) {
        return matches[0];
      }
      await Promise.resolve();
    }
    return httpMock.expectOne(url);
  }
});

import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import {
  ClearPurchasedResponse,
  DuplicateShoppingListPayload,
  ShoppingItemPayload,
  ShoppingListDetail,
  ShoppingListItem,
  ShoppingListPayload,
  ShoppingListStatus,
  ShoppingListSummary,
  UncheckAllResponse,
} from '../../core/models/shopping.models';
import { recomputeListSummary } from './shopping-list.utils';

@Injectable({ providedIn: 'root' })
export class ShoppingListsStoreService {
  private readonly http = inject(HttpClient);

  readonly lists = signal<ShoppingListSummary[]>([]);
  readonly activeTab = signal<ShoppingListStatus>('ACTIVE');
  readonly currentDetail = signal<ShoppingListDetail | null>(null);
  readonly loadingList = signal<boolean>(false);
  readonly loadingDetail = signal<boolean>(false);
  readonly submitting = signal<boolean>(false);
  readonly notFound = signal<boolean>(false);

  private listRequestSeq = 0;
  private detailRequestSeq = 0;

  async loadLists(status: ShoppingListStatus = this.activeTab()): Promise<void> {
    const seq = ++this.listRequestSeq;
    this.loadingList.set(true);
    try {
      const params = new HttpParams().set('status', status);
      const result = await firstValueFrom(
        this.http.get<ShoppingListSummary[]>('/api/v1/shopping-lists', { params })
      );
      if (seq === this.listRequestSeq) {
        this.lists.set(result);
      }
    } finally {
      if (seq === this.listRequestSeq) {
        this.loadingList.set(false);
      }
    }
  }

  async setActiveTab(status: ShoppingListStatus): Promise<void> {
    this.activeTab.set(status);
    await this.loadLists(status);
  }

  async loadListDetail(id: string): Promise<void> {
    const seq = ++this.detailRequestSeq;
    this.notFound.set(false);
    if (this.currentDetail()?.id !== id) {
      this.currentDetail.set(null);
    }
    this.loadingDetail.set(true);
    try {
      const detail = await firstValueFrom(
        this.http.get<ShoppingListDetail>(`/api/v1/shopping-lists/${id}`)
      );
      if (seq === this.detailRequestSeq) {
        this.currentDetail.set(detail);
        this.notFound.set(false);
      }
    } catch (error) {
      if (
        seq === this.detailRequestSeq &&
        error instanceof HttpErrorResponse &&
        error.status === 404
      ) {
        this.currentDetail.set(null);
        this.notFound.set(true);
        return;
      }
      throw error;
    } finally {
      if (seq === this.detailRequestSeq) {
        this.loadingDetail.set(false);
      }
    }
  }

  async createList(payload: ShoppingListPayload): Promise<ShoppingListSummary> {
    this.submitting.set(true);
    try {
      const created = await firstValueFrom(
        this.http.post<ShoppingListSummary>('/api/v1/shopping-lists', payload)
      );
      if (this.activeTab() === 'ACTIVE') {
        this.lists.update((current) => [created, ...current]);
      }
      return created;
    } finally {
      this.submitting.set(false);
    }
  }

  async updateList(id: string, payload: ShoppingListPayload): Promise<ShoppingListSummary> {
    this.submitting.set(true);
    try {
      const updated = await firstValueFrom(
        this.http.put<ShoppingListSummary>(`/api/v1/shopping-lists/${id}`, payload)
      );
      this.mergeSummary(updated);
      return updated;
    } finally {
      this.submitting.set(false);
    }
  }

  async deleteList(id: string): Promise<void> {
    this.submitting.set(true);
    try {
      await firstValueFrom(this.http.delete<void>(`/api/v1/shopping-lists/${id}`));
      this.lists.update((current) => current.filter((item) => item.id !== id));
      if (this.currentDetail()?.id === id) {
        this.currentDetail.set(null);
      }
    } finally {
      this.submitting.set(false);
    }
  }

  async completeList(id: string): Promise<ShoppingListSummary> {
    this.submitting.set(true);
    try {
      const updated = await firstValueFrom(
        this.http.patch<ShoppingListSummary>(`/api/v1/shopping-lists/${id}/complete`, {})
      );
      this.mergeSummary(updated, this.activeTab() === 'ACTIVE');
      return updated;
    } finally {
      this.submitting.set(false);
    }
  }

  async reopenList(id: string): Promise<ShoppingListSummary> {
    this.submitting.set(true);
    try {
      const updated = await firstValueFrom(
        this.http.patch<ShoppingListSummary>(`/api/v1/shopping-lists/${id}/reopen`, {})
      );
      this.mergeSummary(updated, this.activeTab() === 'COMPLETED');
      return updated;
    } finally {
      this.submitting.set(false);
    }
  }

  async duplicateList(
    id: string,
    payload: DuplicateShoppingListPayload
  ): Promise<ShoppingListSummary> {
    this.submitting.set(true);
    try {
      const created = await firstValueFrom(
        this.http.post<ShoppingListSummary>(`/api/v1/shopping-lists/${id}/duplicate`, payload)
      );
      if (this.activeTab() === 'ACTIVE') {
        this.lists.update((current) => [created, ...current]);
      }
      return created;
    } finally {
      this.submitting.set(false);
    }
  }

  async addItem(listId: string, payload: ShoppingItemPayload): Promise<ShoppingListItem> {
    this.submitting.set(true);
    try {
      const created = await firstValueFrom(
        this.http.post<ShoppingListItem>(`/api/v1/shopping-lists/${listId}/items`, payload)
      );
      this.applyDetailItems(listId, (items) => [...items, created], created.updatedAt);
      return created;
    } finally {
      this.submitting.set(false);
    }
  }

  async updateItem(
    listId: string,
    itemId: string,
    payload: ShoppingItemPayload
  ): Promise<ShoppingListItem> {
    this.submitting.set(true);
    try {
      const updated = await firstValueFrom(
        this.http.put<ShoppingListItem>(
          `/api/v1/shopping-lists/${listId}/items/${itemId}`,
          payload
        )
      );
      this.applyDetailItems(
        listId,
        (items) => items.map((item) => (item.id === itemId ? updated : item)),
        updated.updatedAt
      );
      return updated;
    } finally {
      this.submitting.set(false);
    }
  }

  async deleteItem(listId: string, itemId: string): Promise<void> {
    this.submitting.set(true);
    try {
      await firstValueFrom(
        this.http.delete<void>(`/api/v1/shopping-lists/${listId}/items/${itemId}`)
      );
      this.applyDetailItems(listId, (items) => items.filter((item) => item.id !== itemId));
    } finally {
      this.submitting.set(false);
    }
  }

  async clearPurchased(listId: string): Promise<ClearPurchasedResponse> {
    this.submitting.set(true);
    try {
      const response = await firstValueFrom(
        this.http.post<ClearPurchasedResponse>(
          `/api/v1/shopping-lists/${listId}/clear-purchased`,
          null
        )
      );
      this.applyDetailItems(listId, (items) => items.filter((item) => !item.purchased));
      return response;
    } finally {
      this.submitting.set(false);
    }
  }

  async uncheckAll(listId: string): Promise<UncheckAllResponse> {
    this.submitting.set(true);
    try {
      const response = await firstValueFrom(
        this.http.post<UncheckAllResponse>(`/api/v1/shopping-lists/${listId}/uncheck-all`, null)
      );
      this.applyDetailItems(listId, (items) =>
        items.map((item) => (item.purchased ? { ...item, purchased: false } : item))
      );
      return response;
    } finally {
      this.submitting.set(false);
    }
  }

  async toggleItemPurchased(
    listId: string,
    itemId: string,
    purchased: boolean
  ): Promise<ShoppingListItem> {
    const detail = this.currentDetail();
    const previousItem =
      detail && detail.id === listId ? detail.items.find((item) => item.id === itemId) ?? null : null;

    if (previousItem) {
      this.applyDetailItems(listId, (items) =>
        items.map((item) => (item.id === itemId ? { ...item, purchased } : item))
      );
    }

    try {
      const updated = await firstValueFrom(
        this.http.patch<ShoppingListItem>(
          `/api/v1/shopping-lists/${listId}/items/${itemId}/purchased`,
          { purchased }
        )
      );
      this.applyDetailItems(
        listId,
        (items) => items.map((item) => (item.id === itemId ? updated : item)),
        updated.updatedAt
      );
      return updated;
    } catch (error) {
      if (previousItem && this.currentDetail()?.id === listId) {
        this.applyDetailItems(listId, (items) =>
          items.map((item) =>
            item.id === itemId
              ? { ...item, purchased: previousItem.purchased, updatedAt: previousItem.updatedAt }
              : item
          )
        );
      }
      if (error instanceof HttpErrorResponse && error.status === 422) {
        await this.loadListDetail(listId);
      }
      throw error;
    }
  }

  private mergeSummary(updated: ShoppingListSummary, removeFromCurrentTab = false): void {
    const current = this.currentDetail();
    if (current?.id === updated.id) {
      this.currentDetail.set({ ...updated, items: current.items });
    }
    if (removeFromCurrentTab) {
      this.lists.update((list) => list.filter((entry) => entry.id !== updated.id));
    } else {
      this.syncListRow(updated);
    }
  }

  private applyDetailItems(
    listId: string,
    updater: (items: ShoppingListItem[]) => ShoppingListItem[],
    updatedAt?: string
  ): void {
    const current = this.currentDetail();
    if (!current || current.id !== listId) {
      return;
    }
    const nextItems = updater(current.items);
    const nextSummary = recomputeListSummary(
      updatedAt ? { ...current, updatedAt } : current,
      nextItems
    );
    const nextDetail: ShoppingListDetail = { ...nextSummary, items: nextItems };
    this.currentDetail.set(nextDetail);
    this.syncListRow(nextSummary);
  }

  private syncListRow(summary: ShoppingListSummary): void {
    this.lists.update((list) =>
      list.map((entry) =>
        entry.id === summary.id
          ? {
              id: summary.id,
              title: summary.title,
              notes: summary.notes,
              status: summary.status,
              totalItemsCount: summary.totalItemsCount,
              purchasedItemsCount: summary.purchasedItemsCount,
              pricedItemsCount: summary.pricedItemsCount,
              cartTotal: summary.cartTotal,
              estimatedTotal: summary.estimatedTotal,
              completedAt: summary.completedAt,
              createdAt: summary.createdAt,
              updatedAt: summary.updatedAt,
            }
          : entry
      )
    );
  }
}

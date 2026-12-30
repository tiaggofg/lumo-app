export type ShoppingListStatus = 'ACTIVE' | 'COMPLETED';

export type ShoppingItemUnit = 'UN' | 'KG' | 'G' | 'L' | 'ML' | 'PCT' | 'CX' | 'DZ' | 'M' | 'PAR';

export interface ShoppingListSummary {
  id: string;
  title: string;
  notes: string | null;
  status: ShoppingListStatus;
  totalItemsCount: number;
  purchasedItemsCount: number;
  pricedItemsCount: number;
  cartTotal: number;
  estimatedTotal: number;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ShoppingListItem {
  id: string;
  shoppingListId: string;
  name: string;
  quantity: number;
  unit: ShoppingItemUnit;
  section: string | null;
  unitPrice: number | null;
  subtotal: number | null;
  purchased: boolean;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ShoppingListDetail extends ShoppingListSummary {
  items: ShoppingListItem[];
}

export interface ShoppingListPayload {
  title: string;
  notes: string | null;
}

export interface DuplicateShoppingListPayload {
  title: string;
  keepPrices: boolean;
}

export interface ShoppingItemPayload {
  name: string;
  quantity?: number;
  unit?: ShoppingItemUnit;
  section?: string | null;
  unitPrice?: number | null;
  notes?: string | null;
}

export interface ClearPurchasedResponse {
  removedCount: number;
}

export interface UncheckAllResponse {
  updatedCount: number;
}

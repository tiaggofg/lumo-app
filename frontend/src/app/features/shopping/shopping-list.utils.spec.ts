import { ShoppingListItem, ShoppingListSummary } from '../../core/models/shopping.models';
import {
  DEFAULT_SECTION_SUGGESTIONS,
  buildDuplicateTitle,
  buildSectionSuggestions,
  computeItemSubtotal,
  formatQuantity,
  partitionAndGroupItems,
  recomputeListSummary,
} from './shopping-list.utils';

function makeItem(overrides: Partial<ShoppingListItem> = {}): ShoppingListItem {
  return {
    id: overrides.id ?? 'item-1',
    shoppingListId: overrides.shoppingListId ?? 'list-1',
    name: overrides.name ?? 'Item',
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

function makeSummary(overrides: Partial<ShoppingListSummary> = {}): ShoppingListSummary {
  return {
    id: 'list-1',
    title: 'Mercado da Semana',
    notes: null,
    status: 'ACTIVE',
    totalItemsCount: 0,
    purchasedItemsCount: 0,
    pricedItemsCount: 0,
    cartTotal: 0,
    estimatedTotal: 0,
    completedAt: null,
    createdAt: '2026-12-30T10:00:00Z',
    updatedAt: '2026-12-30T10:00:00Z',
    ...overrides,
  };
}

describe('shopping-list.utils', () => {
  it('should compute exact HALF_UP subtotal for decimal quantities and prices', () => {
    expect(computeItemSubtotal(0.333, 29.9)).toBe(9.96);
    expect(computeItemSubtotal(1.005, 1)).toBe(1.01);
    expect(computeItemSubtotal(0.5, 39.9)).toBe(19.95);
    expect(computeItemSubtotal(3, 4.15)).toBe(12.45);
  });

  it('should return 0 when unitPrice is 0 and null when unitPrice is null', () => {
    expect(computeItemSubtotal(2.5, 0)).toBe(0);
    expect(computeItemSubtotal(1, null)).toBeNull();
  });

  it('should recompute list summary counts and totals using rounded item subtotals', () => {
    const items = [
      makeItem({
        id: '1',
        quantity: 0.333,
        unitPrice: 29.9,
        purchased: true,
      }),
      makeItem({
        id: '2',
        quantity: 1.005,
        unitPrice: 1,
        purchased: false,
      }),
      makeItem({
        id: '3',
        quantity: 2,
        unitPrice: null,
        purchased: true,
      }),
    ];

    const summary = recomputeListSummary(makeSummary(), items);
    expect(summary.totalItemsCount).toBe(3);
    expect(summary.purchasedItemsCount).toBe(2);
    expect(summary.pricedItemsCount).toBe(2);
    expect(summary.cartTotal).toBe(9.96);
    expect(summary.estimatedTotal).toBe(10.97);
  });

  it('should expose 11 default presets followed by deduplicated sorted custom sections', () => {
    expect(DEFAULT_SECTION_SUGGESTIONS).toEqual([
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
    ]);

    const items = [
      makeItem({ id: '1', section: 'hortifruti' }),
      makeItem({ id: '2', section: 'Quarto' }),
      makeItem({ id: '3', section: 'quarto' }),
      makeItem({ id: '4', section: 'Bazar' }),
      makeItem({ id: '5', section: '   ' }),
    ];

    expect(buildSectionSuggestions(items)).toEqual([
      ...DEFAULT_SECTION_SUGGESTIONS,
      'Bazar',
      'Quarto',
    ]);
  });

  it('should render flat list when unsectioned and group case-insensitively with presets first', () => {
    const flatItems = [
      makeItem({ id: 'b', name: 'Cabo HDMI', createdAt: '2026-12-30T10:02:00Z' }),
      makeItem({ id: 'a', name: 'Mouse', createdAt: '2026-12-30T10:01:00Z' }),
      makeItem({
        id: 'c',
        name: 'Teclado',
        section: 'Escritório',
        purchased: true,
        createdAt: '2026-12-30T10:00:00Z',
      }),
    ];

    const flatResult = partitionAndGroupItems(flatItems);
    expect(flatResult.grouped).toBe(false);
    expect(flatResult.pendingGroups).toEqual([]);
    expect(flatResult.pendingItems.map((i) => i.id)).toEqual(['a', 'b']);
    expect(flatResult.purchasedItems.map((i) => i.id)).toEqual(['c']);

    const sectionedItems = [
      makeItem({ id: 'u1', name: 'Pilha', section: null, createdAt: '2026-12-30T10:06:00Z' }),
      makeItem({ id: 'c2', name: 'Abajur', section: 'quarto', createdAt: '2026-12-30T10:05:00Z' }),
      makeItem({ id: 'c1', name: 'Travesseiro', section: 'Quarto', createdAt: '2026-12-30T10:04:00Z' }),
      makeItem({ id: 'c3', name: 'Furadeira', section: 'Bazar', createdAt: '2026-12-30T10:03:00Z' }),
      makeItem({ id: 'p2', name: 'Dipirona', section: 'farmácia', createdAt: '2026-12-30T10:02:00Z' }),
      makeItem({ id: 'p1', name: 'Banana', section: 'HORTIFRUTI', createdAt: '2026-12-30T10:01:00Z' }),
      makeItem({
        id: 'done',
        name: 'Pão',
        section: 'Padaria',
        purchased: true,
        createdAt: '2026-12-30T10:00:00Z',
      }),
    ];

    const groupedResult = partitionAndGroupItems(sectionedItems);
    expect(groupedResult.grouped).toBe(true);
    expect(groupedResult.pendingGroups.map((g) => g.label)).toEqual([
      'Hortifruti',
      'Farmácia',
      'Bazar',
      'Quarto',
      'Sem seção',
    ]);
    expect(groupedResult.pendingGroups[3].items.map((i) => i.id)).toEqual(['c1', 'c2']);
    expect(groupedResult.pendingGroups[4].isUnsectioned).toBe(true);
    expect(groupedResult.purchasedItems.map((i) => i.id)).toEqual(['done']);

    const searched = partitionAndGroupItems(sectionedItems, 'farmacia');
    expect(searched.pendingItems.map((i) => i.id)).toEqual(['p2']);
    expect(searched.purchasedItems).toEqual([]);
  });

  it('should filter items case-insensitively and accent-insensitively by name, section, or notes', () => {
    const items = [
      makeItem({ id: '1', name: 'Maçã Gala', section: 'Hortifruti', notes: 'Bem vermelha' }),
      makeItem({ id: '2', name: 'Café', section: 'Mercearia', notes: 'Sem açúcar' }),
      makeItem({ id: '3', name: 'Escova', section: 'Higiene', notes: 'Macia' }),
    ];

    expect(partitionAndGroupItems(items, 'maca').pendingItems.map((i) => i.id)).toEqual(['1']);
    expect(partitionAndGroupItems(items, 'acucar').pendingItems.map((i) => i.id)).toEqual(['2']);
    expect(partitionAndGroupItems(items, 'higiene').pendingItems.map((i) => i.id)).toEqual(['3']);
  });

  it('should break createdAt ties deterministically by id ascending', () => {
    const items = [
      makeItem({ id: 'b', createdAt: '2026-12-30T10:00:00Z' }),
      makeItem({ id: 'a', createdAt: '2026-12-30T10:00:00Z' }),
    ];

    expect(partitionAndGroupItems(items).pendingItems.map((i) => i.id)).toEqual(['a', 'b']);
  });

  it('should format quantities in pt-BR without trailing zeros', () => {
    expect(formatQuantity(1, 'UN')).toBe('1 un');
    expect(formatQuantity(0.5, 'KG')).toBe('0,5 kg');
    expect(formatQuantity(2.25, 'L')).toBe('2,25 L');
    expect(formatQuantity(0.333, 'KG')).toBe('0,333 kg');
  });

  it('should build duplicate titles with suffix and respect 120 char limit', () => {
    expect(buildDuplicateTitle('Mercado')).toBe('Mercado (cópia)');
    const longTitle = 'A'.repeat(120);
    const duplicated = buildDuplicateTitle(longTitle);
    expect(duplicated.length).toBeLessThanOrEqual(120);
    expect(duplicated.endsWith(' (cópia)')).toBe(true);
  });
});

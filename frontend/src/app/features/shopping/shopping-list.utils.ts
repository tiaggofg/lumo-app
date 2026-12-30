import {
  ShoppingItemUnit,
  ShoppingListItem,
  ShoppingListSummary,
} from '../../core/models/shopping.models';

export const DEFAULT_SECTION_SUGGESTIONS: readonly string[] = [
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
];

export const SHOPPING_ITEM_UNITS: readonly ShoppingItemUnit[] = [
  'UN',
  'KG',
  'G',
  'L',
  'ML',
  'PCT',
  'CX',
  'DZ',
  'M',
  'PAR',
];

export const UNIT_LABELS: Record<ShoppingItemUnit, string> = {
  UN: 'un',
  KG: 'kg',
  G: 'g',
  L: 'L',
  ML: 'ml',
  PCT: 'pct',
  CX: 'cx',
  DZ: 'dz',
  M: 'm',
  PAR: 'par',
};

export const UNIT_OPTIONS: readonly { value: ShoppingItemUnit; label: string }[] =
  SHOPPING_ITEM_UNITS.map((unit) => ({ value: unit, label: UNIT_LABELS[unit] }));

export const UNSECTIONED_LABEL = 'Sem seção';
export const MAX_LIST_TITLE_LENGTH = 120;
export const MAX_LIST_NOTES_LENGTH = 500;
export const MAX_ITEM_NAME_LENGTH = 160;
export const MAX_ITEM_SECTION_LENGTH = 60;
export const MAX_ITEM_NOTES_LENGTH = 300;
export const MAX_ITEM_QUANTITY = 99999.999;
export const MAX_ITEM_UNIT_PRICE = 99999999.99;

const QUANTITY_FORMATTER = new Intl.NumberFormat('pt-BR', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 3,
});

const PRESET_ORDER = new Map<string, { label: string; order: number }>(
  DEFAULT_SECTION_SUGGESTIONS.map((label, order) => [normalizeSectionKey(label), { label, order }])
);

export interface ShoppingSectionGroup {
  key: string;
  label: string;
  isUnsectioned: boolean;
  items: ShoppingListItem[];
}

export interface PartitionedShoppingItems {
  grouped: boolean;
  pendingItems: ShoppingListItem[];
  pendingGroups: ShoppingSectionGroup[];
  purchasedItems: ShoppingListItem[];
}

export function normalizeSectionKey(section: string): string {
  return section.trim().toLocaleLowerCase('pt-BR');
}

export function normalizeSearchText(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('pt-BR')
    .trim();
}

function toScaledBigInt(value: number, scale: number): bigint {
  const fixed = value.toFixed(scale);
  const negative = fixed.startsWith('-');
  const digits = fixed.replace('-', '').replace('.', '');
  const scaled = BigInt(digits);
  return negative ? -scaled : scaled;
}

export function computeItemSubtotal(quantity: number, unitPrice: number | null): number | null {
  if (unitPrice === null || unitPrice === undefined) {
    return null;
  }
  const scaledQty = toScaledBigInt(quantity, 3);
  const scaledPrice = toScaledBigInt(unitPrice, 2);
  const product = scaledQty * scaledPrice;
  const sign = product < 0n ? -1n : 1n;
  const abs = product < 0n ? -product : product;
  const cents = sign * ((abs + 500n) / 1000n);
  return Number(cents) / 100;
}

export function recomputeListSummary(
  list: ShoppingListSummary,
  items: ShoppingListItem[]
): ShoppingListSummary {
  let purchasedItemsCount = 0;
  let pricedItemsCount = 0;
  let cartCents = 0n;
  let estimatedCents = 0n;

  for (const item of items) {
    if (item.purchased) {
      purchasedItemsCount += 1;
    }
    const subtotal = computeItemSubtotal(item.quantity, item.unitPrice);
    if (subtotal !== null) {
      pricedItemsCount += 1;
      const subtotalCents = toScaledBigInt(subtotal, 2);
      estimatedCents += subtotalCents;
      if (item.purchased) {
        cartCents += subtotalCents;
      }
    }
  }

  return {
    ...list,
    totalItemsCount: items.length,
    purchasedItemsCount,
    pricedItemsCount,
    cartTotal: Number(cartCents) / 100,
    estimatedTotal: Number(estimatedCents) / 100,
  };
}

export function buildSectionSuggestions(items: ShoppingListItem[]): string[] {
  const seen = new Set<string>(PRESET_ORDER.keys());
  const customSections: string[] = [];

  for (const item of items) {
    const trimmed = item.section?.trim() ?? '';
    if (!trimmed) {
      continue;
    }
    const key = normalizeSectionKey(trimmed);
    if (!seen.has(key)) {
      seen.add(key);
      customSections.push(trimmed);
    }
  }

  customSections.sort((a, b) => a.localeCompare(b, 'pt-BR', { sensitivity: 'base' }));
  return [...DEFAULT_SECTION_SUGGESTIONS, ...customSections];
}

function compareItemsDeterministically(a: ShoppingListItem, b: ShoppingListItem): number {
  const timeA = Date.parse(a.createdAt);
  const timeB = Date.parse(b.createdAt);
  if (Number.isFinite(timeA) && Number.isFinite(timeB) && timeA !== timeB) {
    return timeA - timeB;
  }
  const createdCmp = a.createdAt.localeCompare(b.createdAt);
  if (createdCmp !== 0) {
    return createdCmp;
  }
  return a.id.localeCompare(b.id);
}

function matchesSearch(item: ShoppingListItem, normalizedQuery: string): boolean {
  if (!normalizedQuery) {
    return true;
  }
  return (
    normalizeSearchText(item.name).includes(normalizedQuery) ||
    normalizeSearchText(item.section ?? '').includes(normalizedQuery) ||
    normalizeSearchText(item.notes ?? '').includes(normalizedQuery)
  );
}

export function partitionAndGroupItems(
  items: ShoppingListItem[],
  searchQuery = ''
): PartitionedShoppingItems {
  const query = normalizeSearchText(searchQuery);
  const sorted = [...items]
    .filter((item) => matchesSearch(item, query))
    .sort(compareItemsDeterministically);

  const pendingItems: ShoppingListItem[] = [];
  const purchasedItems: ShoppingListItem[] = [];

  for (const item of sorted) {
    if (item.purchased) {
      purchasedItems.push(item);
    } else {
      pendingItems.push(item);
    }
  }

  const hasSectionedPending = pendingItems.some((item) => Boolean(item.section?.trim()));
  if (!hasSectionedPending) {
    return {
      grouped: false,
      pendingItems,
      pendingGroups: [],
      purchasedItems,
    };
  }

  const presetGroups = new Map<string, ShoppingSectionGroup>();
  const customGroups = new Map<string, ShoppingSectionGroup>();
  const unsectionedItems: ShoppingListItem[] = [];

  for (const item of pendingItems) {
    const trimmed = item.section?.trim() ?? '';
    if (!trimmed) {
      unsectionedItems.push(item);
      continue;
    }

    const key = normalizeSectionKey(trimmed);
    const preset = PRESET_ORDER.get(key);
    if (preset) {
      const existing = presetGroups.get(key);
      if (existing) {
        existing.items.push(item);
      } else {
        presetGroups.set(key, {
          key,
          label: preset.label,
          isUnsectioned: false,
          items: [item],
        });
      }
      continue;
    }

    const existing = customGroups.get(key);
    if (existing) {
      existing.items.push(item);
    } else {
      customGroups.set(key, {
        key,
        label: trimmed,
        isUnsectioned: false,
        items: [item],
      });
    }
  }

  const orderedPresets = [...presetGroups.values()].sort(
    (a, b) => (PRESET_ORDER.get(a.key)?.order ?? 0) - (PRESET_ORDER.get(b.key)?.order ?? 0)
  );
  const orderedCustoms = [...customGroups.values()].sort((a, b) =>
    a.label.localeCompare(b.label, 'pt-BR', { sensitivity: 'base' })
  );

  const pendingGroups: ShoppingSectionGroup[] = [...orderedPresets, ...orderedCustoms];
  if (unsectionedItems.length > 0) {
    pendingGroups.push({
      key: '__unsectioned__',
      label: UNSECTIONED_LABEL,
      isUnsectioned: true,
      items: unsectionedItems,
    });
  }

  return {
    grouped: true,
    pendingItems,
    pendingGroups,
    purchasedItems,
  };
}

export function formatQuantity(quantity: number, unit: ShoppingItemUnit): string {
  return `${QUANTITY_FORMATTER.format(quantity)} ${UNIT_LABELS[unit]}`;
}

export function buildDuplicateTitle(sourceTitle: string): string {
  const suffix = ' (cópia)';
  const trimmed = sourceTitle.trim();
  const candidate = `${trimmed}${suffix}`;
  if (candidate.length <= MAX_LIST_TITLE_LENGTH) {
    return candidate;
  }
  const maxPrefix = MAX_LIST_TITLE_LENGTH - suffix.length;
  return `${trimmed.slice(0, maxPrefix).trimEnd()}${suffix}`;
}

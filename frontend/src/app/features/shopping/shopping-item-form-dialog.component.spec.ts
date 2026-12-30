import { TestBed } from '@angular/core/testing';
import { ShoppingItemPayload, ShoppingListItem } from '../../core/models/shopping.models';
import { ShoppingItemFormDialogComponent } from './shopping-item-form-dialog.component';

const SAMPLE_ITEM: ShoppingListItem = {
  id: 'item-1',
  shoppingListId: 'list-1',
  name: 'Queijo prato',
  quantity: 1,
  unit: 'KG',
  section: null,
  unitPrice: 29.9,
  subtotal: 29.9,
  purchased: false,
  notes: null,
  createdAt: '2026-12-30T10:00:00Z',
  updatedAt: '2026-12-30T10:00:00Z',
};

describe('ShoppingItemFormDialogComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ShoppingItemFormDialogComponent],
    });
  });

  it('should fill section when clicking a suggestion chip and highlight active chip case-insensitively', () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', SAMPLE_ITEM);
    fixture.componentRef.setInput('sectionSuggestions', ['Hortifruti', 'Quarto']);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const chip = fixture.nativeElement.querySelector(
      '[data-testid="section-chip-Quarto"]'
    ) as HTMLButtonElement;
    chip.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.section()).toBe('Quarto');
    expect(chip.getAttribute('aria-pressed')).toBe('true');

    fixture.componentInstance.section.set('hortifruti');
    fixture.detectChanges();
    const hortiChip = fixture.nativeElement.querySelector(
      '[data-testid="section-chip-Hortifruti"]'
    ) as HTMLButtonElement;
    expect(hortiChip.getAttribute('aria-pressed')).toBe('true');
  });

  it('should support custom free-text section and clear button normalizing blank to null', () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', { ...SAMPLE_ITEM, section: 'Viagem' });
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const emitted: ShoppingItemPayload[] = [];
    fixture.componentInstance.saved.subscribe((p) => emitted.push(p));

    const clearBtn = fixture.nativeElement.querySelector(
      '[data-testid="item-section-clear"]'
    ) as HTMLButtonElement;
    expect(clearBtn).toBeTruthy();
    clearBtn.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.section()).toBe('');
    fixture.componentInstance.onSubmit();
    expect(emitted[0].section).toBeNull();
    expect(emitted[0].notes).toBeNull();
  });

  it('should update live subtotal preview for decimal quantity and price', () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', SAMPLE_ITEM);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    fixture.componentInstance.quantity.set(0.333);
    fixture.componentInstance.unitPrice.set(29.9);
    fixture.detectChanges();

    const preview = fixture.nativeElement.querySelector(
      '[data-testid="item-subtotal-preview"]'
    ) as HTMLElement;
    expect(preview.textContent?.replace(/\s+/g, ' ').trim()).toContain('R$ 9,96');

    fixture.componentInstance.unitPrice.set(null);
    fixture.detectChanges();
    expect(preview.textContent).toContain('—');
  });

  it('should reject invalid quantity values including zero, negative, over max, and >3 decimals', () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', SAMPLE_ITEM);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const emitted: ShoppingItemPayload[] = [];
    fixture.componentInstance.saved.subscribe((p) => emitted.push(p));

    for (const invalidQty of [0, -1, 100000, 0.1234]) {
      fixture.componentInstance.quantity.set(invalidQty);
      fixture.componentInstance.onSubmit();
      fixture.detectChanges();
      expect(emitted).toEqual([]);
      expect(fixture.nativeElement.querySelector('[data-testid="item-form-error"]')).toBeTruthy();
    }

    fixture.componentInstance.quantity.set(0.5);
    fixture.componentInstance.onSubmit();
    expect(emitted.length).toBe(1);
    expect(emitted[0].quantity).toBe(0.5);
  });

  it('should emit deleted event when clicking delete button in edit mode', () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', SAMPLE_ITEM);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const deletedItems: ShoppingListItem[] = [];
    fixture.componentInstance.deleted.subscribe((it) => deletedItems.push(it));

    const deleteBtn = fixture.nativeElement.querySelector(
      '[data-testid="item-delete-btn"] button'
    ) as HTMLButtonElement;
    deleteBtn.click();
    fixture.detectChanges();

    expect(deletedItems).toEqual([SAMPLE_ITEM]);
  });

  it('should render centered on mobile without handle and use rose destructive-ghost delete button', () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', SAMPLE_ITEM);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const overlay = fixture.nativeElement.querySelector('[data-testid="z-dialog-overlay"]') as HTMLElement;
    expect(overlay.className).toContain('items-center');
    expect(overlay.className).not.toContain('items-end');
    expect(fixture.nativeElement.querySelector('[data-testid="z-dialog-handle"]')).toBeNull();

    const deleteBtn = fixture.nativeElement.querySelector(
      '[data-testid="item-delete-btn"] button'
    ) as HTMLButtonElement;
    expect(deleteBtn.className).toContain('text-rose-600');
    expect(deleteBtn.className).not.toContain('text-slate-600');
  });

  it('should allow typing leading zero for decimal quantities without clamping to 0.001', async () => {
    const fixture = TestBed.createComponent(ShoppingItemFormDialogComponent);
    fixture.componentRef.setInput('item', SAMPLE_ITEM);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();
    await fixture.whenStable();

    const qtyInput = fixture.nativeElement.querySelector('#shopping-item-quantity') as HTMLInputElement;
    qtyInput.value = '0';
    qtyInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(fixture.componentInstance.quantity()).toBe(0);

    qtyInput.value = '0,5';
    qtyInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(fixture.componentInstance.quantity()).toBe(0.5);
  });
});

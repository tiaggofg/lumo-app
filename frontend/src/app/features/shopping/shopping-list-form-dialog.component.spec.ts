import { TestBed } from '@angular/core/testing';
import { ShoppingListPayload, ShoppingListSummary } from '../../core/models/shopping.models';
import { ShoppingListFormDialogComponent } from './shopping-list-form-dialog.component';

const SAMPLE_LIST: ShoppingListSummary = {
  id: 'list-1',
  title: 'Mercado',
  notes: 'Comprar frutas',
  status: 'ACTIVE',
  totalItemsCount: 0,
  purchasedItemsCount: 0,
  pricedItemsCount: 0,
  cartTotal: 0,
  estimatedTotal: 0,
  completedAt: null,
  createdAt: '2026-12-30T10:00:00Z',
  updatedAt: '2026-12-30T10:00:00Z',
};

describe('ShoppingListFormDialogComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ShoppingListFormDialogComponent],
    });
  });

  it('should reject blank title and show validation error', () => {
    const fixture = TestBed.createComponent(ShoppingListFormDialogComponent);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const emitted: ShoppingListPayload[] = [];
    fixture.componentInstance.submitted.subscribe((p) => emitted.push(p));

    fixture.componentInstance.title.set('   ');
    fixture.componentInstance.onSubmit();
    fixture.detectChanges();

    expect(emitted).toEqual([]);
    expect(fixture.nativeElement.querySelector('[data-testid="shopping-list-form-error"]')).toBeTruthy();
  });

  it('should render centered on mobile without bottom-sheet handle', () => {
    const fixture = TestBed.createComponent(ShoppingListFormDialogComponent);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const overlay = fixture.nativeElement.querySelector('[data-testid="z-dialog-overlay"]') as HTMLElement;
    expect(overlay.className).toContain('items-center');
    expect(overlay.className).not.toContain('items-end');
    expect(fixture.nativeElement.querySelector('[data-testid="z-dialog-handle"]')).toBeNull();
  });

  it('should trim title and normalize blank notes to null in create mode', () => {
    const fixture = TestBed.createComponent(ShoppingListFormDialogComponent);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const emitted: ShoppingListPayload[] = [];
    fixture.componentInstance.submitted.subscribe((p) => emitted.push(p));

    expect(fixture.componentInstance.header()).toBe('Nova lista');
    fixture.componentInstance.title.set('  Casa nova  ');
    fixture.componentInstance.notes.set('   ');
    fixture.componentInstance.onSubmit();

    expect(emitted).toEqual([{ title: 'Casa nova', notes: null }]);
  });

  it('should populate initial values in edit mode and enforce max lengths', () => {
    const fixture = TestBed.createComponent(ShoppingListFormDialogComponent);
    fixture.componentRef.setInput('initialList', SAMPLE_LIST);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    expect(fixture.componentInstance.header()).toBe('Editar lista');
    expect(fixture.componentInstance.title()).toBe('Mercado');
    expect(fixture.componentInstance.notes()).toBe('Comprar frutas');

    const emitted: ShoppingListPayload[] = [];
    fixture.componentInstance.submitted.subscribe((p) => emitted.push(p));

    fixture.componentInstance.title.set('A'.repeat(121));
    fixture.componentInstance.onSubmit();
    expect(emitted).toEqual([]);

    fixture.componentInstance.title.set('Mercado mensal');
    fixture.componentInstance.notes.set('B'.repeat(501));
    fixture.componentInstance.onSubmit();
    expect(emitted).toEqual([]);

    fixture.componentInstance.notes.set('Lista do mês');
    fixture.componentInstance.onSubmit();
    expect(emitted).toEqual([{ title: 'Mercado mensal', notes: 'Lista do mês' }]);
  });
});

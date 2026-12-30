import { TestBed } from '@angular/core/testing';
import { DuplicateShoppingListPayload } from '../../core/models/shopping.models';
import { DuplicateShoppingListDialogComponent } from './duplicate-shopping-list-dialog.component';

describe('DuplicateShoppingListDialogComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DuplicateShoppingListDialogComponent],
    });
  });

  it('should prefill title with (cópia) suffix and check keepPrices by default', () => {
    const fixture = TestBed.createComponent(DuplicateShoppingListDialogComponent);
    fixture.componentRef.setInput('sourceTitle', 'Feira de Domingo');
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const emitted: DuplicateShoppingListPayload[] = [];
    fixture.componentInstance.submitted.subscribe((p) => emitted.push(p));

    expect(fixture.componentInstance.title()).toBe('Feira de Domingo (cópia)');
    expect(fixture.componentInstance.keepPrices()).toBe(true);

    fixture.componentInstance.onSubmit();
    expect(emitted).toEqual([{ title: 'Feira de Domingo (cópia)', keepPrices: true }]);
  });

  it('should emit keepPrices false when unchecked', async () => {
    const fixture = TestBed.createComponent(DuplicateShoppingListDialogComponent);
    fixture.componentRef.setInput('sourceTitle', 'Mercado');
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const emitted: DuplicateShoppingListPayload[] = [];
    fixture.componentInstance.submitted.subscribe((p) => emitted.push(p));

    const checkbox = fixture.nativeElement.querySelector(
      '#duplicate-keep-prices'
    ) as HTMLInputElement;
    expect(checkbox.checked).toBe(true);
    checkbox.checked = false;
    checkbox.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    fixture.componentInstance.onSubmit();
    expect(emitted).toEqual([{ title: 'Mercado (cópia)', keepPrices: false }]);
  });

  it('should reject blank title and reset defaults on reopen', () => {
    const fixture = TestBed.createComponent(DuplicateShoppingListDialogComponent);
    fixture.componentRef.setInput('sourceTitle', 'Farmácia');
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    const emitted: DuplicateShoppingListPayload[] = [];
    fixture.componentInstance.submitted.subscribe((p) => emitted.push(p));

    fixture.componentInstance.title.set('   ');
    fixture.componentInstance.keepPrices.set(false);
    fixture.componentInstance.onSubmit();
    fixture.detectChanges();
    expect(emitted).toEqual([]);
    expect(fixture.nativeElement.querySelector('[data-testid="duplicate-list-form-error"]')).toBeTruthy();

    fixture.componentRef.setInput('visible', false);
    fixture.detectChanges();
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    expect(fixture.componentInstance.title()).toBe('Farmácia (cópia)');
    expect(fixture.componentInstance.keepPrices()).toBe(true);
    expect(fixture.componentInstance.errorMessage()).toBe('');
  });
});

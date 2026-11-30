import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { ZMonthPickerComponent } from './z-month-picker.component';

@Component({
  standalone: true,
  imports: [FormsModule, ZMonthPickerComponent],
  template: `
    <z-month-picker
      inputId="competence-month"
      [(ngModel)]="month"
      placeholder="Selecione um mês"
      [showClear]="true"
    />
  `,
})
class MonthPickerHostComponent {
  month = '2026-11';
}

function mockDomRect(partial: Partial<DOMRect>): DOMRect {
  const top = partial.top ?? 0;
  const left = partial.left ?? 0;
  const width = partial.width ?? 220;
  const height = partial.height ?? 44;
  return {
    x: left,
    y: top,
    top,
    left,
    width,
    height,
    right: partial.right ?? left + width,
    bottom: partial.bottom ?? top + height,
    toJSON: () => ({}),
  } as DOMRect;
}

describe('ZMonthPickerComponent', () => {
  const originalInnerWidth = window.innerWidth;
  const originalInnerHeight = window.innerHeight;

  afterEach(() => {
    Object.defineProperty(window, 'innerWidth', {
      configurable: true,
      writable: true,
      value: originalInnerWidth,
    });
    Object.defineProperty(window, 'innerHeight', {
      configurable: true,
      writable: true,
      value: originalInnerHeight,
    });
  });

  it('should render PT-BR month label without native month input and allow selecting another month', async () => {
    const fixture = TestBed.createComponent(MonthPickerHostComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect(host.querySelector('input[type="month"]')).toBeNull();

    const trigger = host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-trigger"]');
    expect(trigger?.textContent).toContain('Novembro 2026');

    trigger?.click();
    fixture.detectChanges();

    const yearLabel = host.querySelector('[data-testid="z-month-picker-year-label"]');
    expect(yearLabel?.textContent?.trim()).toBe('2026');

    const marchBtn = host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-month-03"]');
    expect(marchBtn).toBeTruthy();
    marchBtn?.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.month).toBe('2026-03');
    expect(trigger?.textContent).toContain('Março 2026');
    expect(host.querySelector('[data-testid="z-month-picker-panel"]')).toBeNull();
  });

  it('should navigate between years and select month in the new year', () => {
    const fixture = TestBed.createComponent(ZMonthPickerComponent);
    const emitted: string[] = [];
    fixture.componentInstance.registerOnChange((val) => emitted.push(val));
    fixture.componentInstance.writeValue('2026-05');
    fixture.detectChanges();

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-next-year"]')?.click();
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="z-month-picker-year-label"]')?.textContent?.trim()).toBe('2027');

    host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-month-01"]')?.click();
    fixture.detectChanges();
    expect(emitted.at(-1)).toBe('2027-01');
  });

  it('should select current month when clicking Mês atual button', () => {
    const fixture = TestBed.createComponent(ZMonthPickerComponent);
    const emitted: string[] = [];
    fixture.componentInstance.registerOnChange((val) => emitted.push(val));
    fixture.detectChanges();

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-current"]')?.click();
    fixture.detectChanges();

    const now = new Date();
    const expectedIso = `${String(now.getFullYear()).padStart(4, '0')}-${String(now.getMonth() + 1).padStart(2, '0')}`;
    expect(emitted.at(-1)).toBe(expectedIso);
    expect(fixture.componentInstance.open()).toBe(false);
  });

  it('should close popover on Escape key and outside click', () => {
    const fixture = TestBed.createComponent(ZMonthPickerComponent);
    fixture.detectChanges();

    fixture.componentInstance.toggleOpen();
    fixture.detectChanges();
    expect(fixture.componentInstance.open()).toBe(true);

    const escapeEvent = new KeyboardEvent('keydown', { key: 'Escape', cancelable: true });
    document.dispatchEvent(escapeEvent);
    fixture.detectChanges();
    expect(fixture.componentInstance.open()).toBe(false);
    expect(escapeEvent.defaultPrevented).toBe(true);

    fixture.componentInstance.toggleOpen();
    fixture.detectChanges();
    expect(fixture.componentInstance.open()).toBe(true);

    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(fixture.componentInstance.open()).toBe(false);
  });

  it('should fallback to placeholder and current year on invalid or empty value', () => {
    const fixture = TestBed.createComponent(ZMonthPickerComponent);
    fixture.componentInstance.writeValue('2026-15');
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const trigger = host.querySelector<HTMLButtonElement>('[data-testid="z-month-picker-trigger"]');
    expect(trigger?.textContent).toContain('Selecione um mês');

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    expect(fixture.componentInstance.viewYear()).toBe(new Date().getFullYear());
  });

  it('should open popover above trigger when near bottom of viewport', () => {
    Object.defineProperty(window, 'innerWidth', { configurable: true, writable: true, value: 390 });
    Object.defineProperty(window, 'innerHeight', { configurable: true, writable: true, value: 520 });

    const fixture = TestBed.createComponent(ZMonthPickerComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="z-month-picker-trigger"]'
    ) as HTMLButtonElement;
    vi.spyOn(trigger, 'getBoundingClientRect').mockReturnValue(
      mockDomRect({ top: 450, bottom: 494, left: 20, width: 300 })
    );

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    expect(fixture.componentInstance.panelPosition().placement).toBe('top');
    const panel = fixture.nativeElement.querySelector('[data-testid="z-month-picker-panel"]');
    expect(panel?.getAttribute('data-placement')).toBe('top');
  });
});

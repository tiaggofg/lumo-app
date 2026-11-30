import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { ZDatePickerComponent } from './z-date-picker.component';

@Component({
  standalone: true,
  imports: [FormsModule, ZDatePickerComponent],
  template: `
    <z-date-picker
      inputId="due-date"
      [(ngModel)]="dueDate"
      placeholder="Selecione uma data"
      [showClear]="true"
    />
  `,
})
class DatePickerHostComponent {
  dueDate = '2026-11-15';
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

describe('ZDatePickerComponent', () => {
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

  it('should render dd/MM/yyyy label without native date input and allow selecting another day', async () => {
    const fixture = TestBed.createComponent(DatePickerHostComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect(host.querySelector('input[type="date"]')).toBeNull();

    const trigger = host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-trigger"]');
    expect(trigger?.textContent).toContain('15/11/2026');

    trigger?.click();
    fixture.detectChanges();

    const monthLabel = host.querySelector('[data-testid="z-date-picker-month-label"]');
    expect(monthLabel?.textContent?.trim()).toBe('Novembro 2026');

    const day20 = host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-day-2026-11-20"]');
    expect(day20).toBeTruthy();
    day20?.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.dueDate).toBe('2026-11-20');
    expect(trigger?.textContent).toContain('20/11/2026');
    expect(host.querySelector('[data-testid="z-date-picker-panel"]')).toBeNull();
  });

  it('should navigate between previous and next months including year rollover', () => {
    const fixture = TestBed.createComponent(ZDatePickerComponent);
    fixture.componentInstance.writeValue('2026-01-10');
    fixture.detectChanges();

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect(host.querySelector('[data-testid="z-date-picker-month-label"]')?.textContent?.trim()).toBe(
      'Janeiro 2026'
    );

    host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-prev"]')?.click();
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="z-date-picker-month-label"]')?.textContent?.trim()).toBe(
      'Dezembro 2025'
    );

    host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-next"]')?.click();
    fixture.detectChanges();
    expect(host.querySelector('[data-testid="z-date-picker-month-label"]')?.textContent?.trim()).toBe(
      'Janeiro 2026'
    );
  });

  it('should select today when clicking Hoje button', () => {
    const fixture = TestBed.createComponent(ZDatePickerComponent);
    const emitted: string[] = [];
    fixture.componentInstance.registerOnChange((val) => emitted.push(val));
    fixture.detectChanges();

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-today"]')?.click();
    fixture.detectChanges();

    const now = new Date();
    const expectedIso = `${String(now.getFullYear()).padStart(4, '0')}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
    expect(emitted.at(-1)).toBe(expectedIso);
    expect(fixture.componentInstance.open()).toBe(false);
  });

  it('should clear selected date emitting empty string and showing placeholder', async () => {
    const fixture = TestBed.createComponent(DatePickerHostComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const clearBtn = host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-clear"]');
    expect(clearBtn).toBeTruthy();
    clearBtn?.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.dueDate).toBe('');
    const trigger = host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-trigger"]');
    expect(trigger?.textContent).toContain('Selecione uma data');
  });

  it('should close popover on Escape key and outside click', () => {
    const fixture = TestBed.createComponent(ZDatePickerComponent);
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

  it('should fallback to placeholder and current month on invalid or empty value', () => {
    const fixture = TestBed.createComponent(ZDatePickerComponent);
    fixture.componentInstance.writeValue('2026-02-31');
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const trigger = host.querySelector<HTMLButtonElement>('[data-testid="z-date-picker-trigger"]');
    expect(trigger?.textContent).toContain('Selecione uma data');

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    const now = new Date();
    expect(fixture.componentInstance.viewYear()).toBe(now.getFullYear());
    expect(fixture.componentInstance.viewMonth()).toBe(now.getMonth() + 1);
  });

  it('should open popover above trigger when near bottom of viewport', () => {
    Object.defineProperty(window, 'innerWidth', { configurable: true, writable: true, value: 390 });
    Object.defineProperty(window, 'innerHeight', { configurable: true, writable: true, value: 600 });

    const fixture = TestBed.createComponent(ZDatePickerComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="z-date-picker-trigger"]'
    ) as HTMLButtonElement;
    vi.spyOn(trigger, 'getBoundingClientRect').mockReturnValue(
      mockDomRect({ top: 520, bottom: 564, left: 20, width: 320 })
    );

    fixture.componentInstance.openPopover();
    fixture.detectChanges();

    expect(fixture.componentInstance.panelPosition().placement).toBe('top');
    const panel = fixture.nativeElement.querySelector('[data-testid="z-date-picker-panel"]');
    expect(panel?.getAttribute('data-placement')).toBe('top');
  });
});

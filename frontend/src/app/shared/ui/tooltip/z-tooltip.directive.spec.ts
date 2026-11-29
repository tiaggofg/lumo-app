import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ZTooltipDirective } from './z-tooltip.directive';

@Component({
  standalone: true,
  imports: [ZTooltipDirective],
  template: `
    <button
      type="button"
      data-testid="tooltip-trigger"
      [zTooltip]="text"
      [tooltipPosition]="position"
    >
      Info
    </button>
  `,
})
class TooltipHostComponent {
  text = 'Valor previsto — inclui lançamentos pendentes e estimados e pode sofrer alterações.';
  position: 'top' | 'bottom' | 'left' | 'right' = 'top';
}

function mockDomRect(partial: Partial<DOMRect>): DOMRect {
  const top = partial.top ?? 100;
  const left = partial.left ?? 100;
  const width = partial.width ?? 24;
  const height = partial.height ?? 24;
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

describe('ZTooltipDirective', () => {
  const originalInnerWidth = window.innerWidth;
  const originalInnerHeight = window.innerHeight;

  afterEach(() => {
    document.querySelectorAll('[data-testid="z-tooltip-popover"]').forEach((el) => el.remove());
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
    vi.restoreAllMocks();
  });

  it('should show tooltip on mouseenter and hide on mouseleave', () => {
    const fixture = TestBed.createComponent(TooltipHostComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="tooltip-trigger"]'
    ) as HTMLButtonElement;
    trigger.dispatchEvent(new MouseEvent('mouseenter'));

    const popover = document.querySelector('[data-testid="z-tooltip-popover"]') as HTMLElement;
    expect(popover).toBeTruthy();
    expect(popover.textContent).toContain('Valor previsto');
    expect(popover.className).toContain('max-w-[260px]');
    expect(popover.className).toContain('whitespace-normal');

    trigger.dispatchEvent(new MouseEvent('mouseleave'));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeNull();
  });

  it('should show tooltip on focusin and hide on focusout', () => {
    const fixture = TestBed.createComponent(TooltipHostComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="tooltip-trigger"]'
    ) as HTMLButtonElement;
    trigger.dispatchEvent(new FocusEvent('focusin'));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeTruthy();

    trigger.dispatchEvent(new FocusEvent('focusout'));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeNull();
  });

  it('should toggle tooltip on click and clamp popover inside viewport bounds', () => {
    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 375 });
    Object.defineProperty(window, 'innerHeight', { configurable: true, value: 812 });

    const fixture = TestBed.createComponent(TooltipHostComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="tooltip-trigger"]'
    ) as HTMLButtonElement;
    vi.spyOn(trigger, 'getBoundingClientRect').mockReturnValue(
      mockDomRect({ top: 200, left: 345, width: 20, height: 20 })
    );

    const originalCreateElement = document.createElement.bind(document);
    vi.spyOn(document, 'createElement').mockImplementation((tagName: string) => {
      const el = originalCreateElement(tagName);
      if (tagName === 'div') {
        vi.spyOn(el, 'getBoundingClientRect').mockReturnValue(
          mockDomRect({ top: 0, left: 0, width: 240, height: 48 })
        );
      }
      return el;
    });

    // First click opens and pins tooltip
    trigger.click();
    const popover = document.querySelector('[data-testid="z-tooltip-popover"]') as HTMLElement;
    expect(popover).toBeTruthy();

    // Clamped within [8, 375 - 240 - 8 = 127]
    const left = Number.parseFloat(popover.style.left);
    expect(left).toBeGreaterThanOrEqual(8);
    expect(left).toBeLessThanOrEqual(127);

    // Mouseleave does not hide click-pinned tooltip
    trigger.dispatchEvent(new MouseEvent('mouseleave'));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeTruthy();

    // Second click closes tooltip
    trigger.click();
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeNull();
  });

  it('should close click-opened tooltip when clicking outside', () => {
    const fixture = TestBed.createComponent(TooltipHostComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="tooltip-trigger"]'
    ) as HTMLButtonElement;
    trigger.click();
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeTruthy();

    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeNull();
  });

  it('should close click-opened tooltip on Escape key', () => {
    const fixture = TestBed.createComponent(TooltipHostComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="tooltip-trigger"]'
    ) as HTMLButtonElement;
    trigger.click();
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeTruthy();

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeNull();
  });

  it('should close click-opened tooltip on page scroll', () => {
    const fixture = TestBed.createComponent(TooltipHostComponent);
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="tooltip-trigger"]'
    ) as HTMLButtonElement;
    trigger.click();
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeTruthy();

    document.dispatchEvent(new Event('scroll'));
    expect(document.querySelector('[data-testid="z-tooltip-popover"]')).toBeNull();
  });
});

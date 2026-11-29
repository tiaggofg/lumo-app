import {
  Directive,
  ElementRef,
  HostListener,
  OnDestroy,
  effect,
  inject,
  input,
} from '@angular/core';

export type ZTooltipPosition = 'top' | 'bottom' | 'left' | 'right';

const VIEWPORT_MARGIN = 8;
const TOOLTIP_OFFSET = 8;

@Directive({
  selector: '[zTooltip]',
  standalone: true,
})
export class ZTooltipDirective implements OnDestroy {
  private readonly hostRef = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly zTooltip = input<string>('');
  readonly tooltipPosition = input<ZTooltipPosition>('top');

  private tooltipEl: HTMLDivElement | null = null;
  private pinnedByClick = false;
  private pinnedAt = 0;
  private pinnedHostTop = 0;
  private dismissListenersAttached = false;

  private readonly handleDocumentClick = (event: MouseEvent): void => {
    if (!this.tooltipEl) return;
    const target = event.target as Node | null;
    if (target && !this.hostRef.nativeElement.contains(target)) {
      this.hideTooltip();
    }
  };

  private readonly handleDocumentKeydown = (event: KeyboardEvent): void => {
    if (event.key === 'Escape' && this.tooltipEl) {
      this.hideTooltip();
    }
  };

  private readonly handleScroll = (event: Event): void => {
    if (!this.tooltipEl) return;
    if (event.isTrusted && Date.now() - this.pinnedAt < 250) {
      const currentTop = this.hostRef.nativeElement.getBoundingClientRect().top;
      if (Math.abs(currentTop - this.pinnedHostTop) <= 2) {
        return;
      }
    }
    this.hideTooltip();
  };

  constructor() {
    effect(() => {
      const text = this.zTooltip();
      const el = this.hostRef.nativeElement;
      if (text) {
        el.setAttribute('data-tooltip', text);
      } else {
        el.removeAttribute('data-tooltip');
        this.hideTooltip();
      }
    });
  }

  @HostListener('mouseenter')
  @HostListener('focusin')
  showTooltip(): void {
    const text = this.zTooltip()?.trim();
    if (!text || typeof document === 'undefined') return;

    this.removeTooltipElement();

    const tip = document.createElement('div');
    tip.setAttribute('role', 'tooltip');
    tip.setAttribute('data-testid', 'z-tooltip-popover');
    tip.className =
      'fixed z-[80] max-w-[260px] px-2.5 py-1.5 rounded-lg bg-slate-900 dark:bg-slate-800 text-white text-xs font-medium leading-snug shadow-lg border border-slate-700/80 pointer-events-none whitespace-normal break-words transition-opacity';
    tip.textContent = text;
    document.body.appendChild(tip);

    const hostRect = this.hostRef.nativeElement.getBoundingClientRect();
    const tipRect = tip.getBoundingClientRect();
    const pos = this.tooltipPosition();
    const viewportW = typeof window !== 'undefined' ? window.innerWidth : 1024;
    const viewportH = typeof window !== 'undefined' ? window.innerHeight : 768;

    let top = hostRect.top - tipRect.height - TOOLTIP_OFFSET;
    let left = hostRect.left + hostRect.width / 2 - tipRect.width / 2;

    if (pos === 'bottom') {
      top = hostRect.bottom + TOOLTIP_OFFSET;
    } else if (pos === 'right') {
      top = hostRect.top + hostRect.height / 2 - tipRect.height / 2;
      left = hostRect.right + TOOLTIP_OFFSET;
    } else if (pos === 'left') {
      top = hostRect.top + hostRect.height / 2 - tipRect.height / 2;
      left = hostRect.left - tipRect.width - TOOLTIP_OFFSET;
    }

    // Flip top <-> bottom when clipped vertically
    if (pos === 'top' && top < VIEWPORT_MARGIN) {
      const belowTop = hostRect.bottom + TOOLTIP_OFFSET;
      if (belowTop + tipRect.height + VIEWPORT_MARGIN <= viewportH) {
        top = belowTop;
      }
    } else if (pos === 'bottom' && top + tipRect.height + VIEWPORT_MARGIN > viewportH) {
      const aboveTop = hostRect.top - tipRect.height - TOOLTIP_OFFSET;
      if (aboveTop >= VIEWPORT_MARGIN) {
        top = aboveTop;
      }
    }

    const maxLeft = Math.max(VIEWPORT_MARGIN, viewportW - tipRect.width - VIEWPORT_MARGIN);
    const clampedLeft = Math.max(VIEWPORT_MARGIN, Math.min(left, maxLeft));

    const maxTop = Math.max(VIEWPORT_MARGIN, viewportH - tipRect.height - VIEWPORT_MARGIN);
    const clampedTop = Math.max(VIEWPORT_MARGIN, Math.min(top, maxTop));

    tip.style.top = `${Math.round(clampedTop)}px`;
    tip.style.left = `${Math.round(clampedLeft)}px`;
    this.tooltipEl = tip;
  }

  @HostListener('click', ['$event'])
  onHostClick(event: MouseEvent): void {
    const text = this.zTooltip()?.trim();
    if (!text) return;
    event.stopPropagation();

    if (this.pinnedByClick && this.tooltipEl) {
      this.hideTooltip();
      return;
    }

    this.pinnedByClick = true;
    this.pinnedAt = Date.now();
    this.pinnedHostTop = this.hostRef.nativeElement.getBoundingClientRect().top;
    this.showTooltip();
    this.attachDismissListeners();
  }

  @HostListener('mouseleave')
  @HostListener('focusout')
  onHoverOrFocusEnd(): void {
    if (!this.pinnedByClick) {
      this.hideTooltip();
    }
  }

  hideTooltip(): void {
    this.pinnedByClick = false;
    this.removeTooltipElement();
    this.detachDismissListeners();
  }

  ngOnDestroy(): void {
    this.hideTooltip();
  }

  private removeTooltipElement(): void {
    if (this.tooltipEl) {
      this.tooltipEl.remove();
      this.tooltipEl = null;
    }
  }

  private attachDismissListeners(): void {
    if (this.dismissListenersAttached || typeof document === 'undefined') return;
    document.addEventListener('click', this.handleDocumentClick, true);
    document.addEventListener('keydown', this.handleDocumentKeydown, true);
    document.addEventListener('scroll', this.handleScroll, true);
    this.dismissListenersAttached = true;
  }

  private detachDismissListeners(): void {
    if (!this.dismissListenersAttached || typeof document === 'undefined') return;
    document.removeEventListener('click', this.handleDocumentClick, true);
    document.removeEventListener('keydown', this.handleDocumentKeydown, true);
    document.removeEventListener('scroll', this.handleScroll, true);
    this.dismissListenersAttached = false;
  }
}

import {
  ChangeDetectorRef,
  Component,
  ElementRef,
  HostListener,
  OnDestroy,
  computed,
  effect,
  forwardRef,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

export interface ZMonthPickerPanelPosition {
  top: number;
  left: number;
  width: number;
  placement: 'bottom' | 'top';
}

interface MonthGridItem {
  month: number; // 1..12
  shortLabel: string;
  iso: string;
  isSelected: boolean;
  isCurrent: boolean;
}

const PANEL_GAP = 6;
const VIEWPORT_MARGIN = 8;
const PANEL_MIN_WIDTH = 264;
const ESTIMATED_PANEL_HEIGHT = 252;
const ISO_MONTH_RE = /^(\d{4})-(0[1-9]|1[0-2])$/;

const PT_MONTHS_FULL = [
  'Janeiro',
  'Fevereiro',
  'Março',
  'Abril',
  'Maio',
  'Junho',
  'Julho',
  'Agosto',
  'Setembro',
  'Outubro',
  'Novembro',
  'Dezembro',
] as const;

const PT_MONTHS_SHORT = [
  'Jan',
  'Fev',
  'Mar',
  'Abr',
  'Mai',
  'Jun',
  'Jul',
  'Ago',
  'Set',
  'Out',
  'Nov',
  'Dez',
] as const;

function parseIsoMonth(value: unknown): { year: number; month: number } | null {
  if (typeof value !== 'string') return null;
  const match = ISO_MONTH_RE.exec(value.trim());
  if (!match) return null;
  return {
    year: Number(match[1]),
    month: Number(match[2]),
  };
}

function formatIsoMonth(year: number, month: number): string {
  return `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}`;
}

function getCurrentMonthIso(): string {
  const now = new Date();
  return formatIsoMonth(now.getFullYear(), now.getMonth() + 1);
}

@Component({
  selector: 'z-month-picker',
  standalone: true,
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => ZMonthPickerComponent),
      multi: true,
    },
  ],
  template: `
    <div class="relative w-full" [class]="styleClass()">
      <div class="relative flex items-center w-full">
        <button
          #triggerBtn
          type="button"
          [id]="inputId() || null"
          [disabled]="disabled()"
          (click)="toggleOpen()"
          [attr.aria-expanded]="open()"
          aria-haspopup="dialog"
          class="w-full flex items-center justify-between gap-2 rounded-xl border border-slate-300 dark:border-slate-700 bg-slate-50/70 dark:bg-slate-950/60 px-3.5 py-2.5 text-[15px] text-left text-slate-900 dark:text-slate-100 hover:bg-white dark:hover:bg-slate-900 focus:bg-white dark:focus:bg-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-600 transition-all cursor-pointer disabled:opacity-50"
          data-testid="z-month-picker-trigger"
        >
          <span
            class="truncate"
            [class.text-slate-400]="!hasSelection()"
            [class.dark:text-slate-500]="!hasSelection()"
          >
            {{ formattedValue() || placeholder() }}
          </span>

          <span class="flex items-center gap-1 shrink-0">
            <i class="pi pi-calendar text-sm text-slate-400" aria-hidden="true"></i>
          </span>
        </button>

        @if (showClear() && hasSelection() && !disabled()) {
          <button
            type="button"
            (click)="clearValue($event)"
            class="absolute right-8 p-1 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-200/60 dark:hover:bg-slate-800 cursor-pointer"
            aria-label="Limpar mês"
            data-testid="z-month-picker-clear"
          >
            <i class="pi pi-times text-[11px]" aria-hidden="true"></i>
          </button>
        }
      </div>

      @if (open()) {
        <div
          #panelRef
          role="dialog"
          aria-label="Selecionar mês"
          data-testid="z-month-picker-panel"
          [attr.data-placement]="panelPosition().placement"
          [style.top.px]="panelPosition().top"
          [style.left.px]="panelPosition().left"
          [style.width.px]="panelPosition().width"
          (click)="$event.stopPropagation()"
          class="fixed z-[70] flex flex-col overflow-hidden rounded-xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-xl p-3"
        >
          <div class="flex items-center justify-between gap-2 mb-3">
            <button
              type="button"
              (click)="prevYear()"
              aria-label="Ano anterior"
              data-testid="z-month-picker-prev-year"
              class="w-8 h-8 rounded-lg flex items-center justify-center text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
            >
              <i class="pi pi-chevron-left text-xs" aria-hidden="true"></i>
            </button>

            <span
              class="text-sm font-semibold text-slate-800 dark:text-slate-100 select-none"
              data-testid="z-month-picker-year-label"
            >
              {{ viewYear() }}
            </span>

            <button
              type="button"
              (click)="nextYear()"
              aria-label="Próximo ano"
              data-testid="z-month-picker-next-year"
              class="w-8 h-8 rounded-lg flex items-center justify-center text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
            >
              <i class="pi pi-chevron-right text-xs" aria-hidden="true"></i>
            </button>
          </div>

          <div class="grid grid-cols-3 gap-1.5">
            @for (item of monthItems(); track item.month) {
              <button
                type="button"
                (click)="selectMonth(item.iso)"
                [attr.data-testid]="'z-month-picker-month-' + padMonth(item.month)"
                [attr.aria-pressed]="item.isSelected"
                [class]="
                  item.isSelected
                    ? 'bg-indigo-600 text-white font-semibold hover:bg-indigo-700'
                    : item.isCurrent
                      ? 'ring-1 ring-indigo-500 text-indigo-600 dark:text-indigo-400 font-semibold hover:bg-indigo-50 dark:hover:bg-indigo-950/50'
                      : 'text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800'
                "
                class="h-9 rounded-lg text-sm flex items-center justify-center transition-colors cursor-pointer"
              >
                {{ item.shortLabel }}
              </button>
            }
          </div>

          <div
            class="flex items-center justify-between gap-2 mt-3 pt-2.5 border-t border-slate-100 dark:border-slate-800"
          >
            <button
              type="button"
              (click)="selectCurrentMonth()"
              data-testid="z-month-picker-current"
              class="px-2.5 py-1 rounded-lg text-xs font-semibold text-indigo-600 dark:text-indigo-400 hover:bg-indigo-50 dark:hover:bg-indigo-950/50 transition-colors cursor-pointer"
            >
              Mês atual
            </button>

            @if (showClear() && hasSelection()) {
              <button
                type="button"
                (click)="clearValue($event)"
                data-testid="z-month-picker-footer-clear"
                class="px-2.5 py-1 rounded-lg text-xs font-medium text-slate-500 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
              >
                Limpar
              </button>
            }
          </div>
        </div>
      }
    </div>
  `,
})
export class ZMonthPickerComponent implements ControlValueAccessor, OnDestroy {
  private readonly hostRef = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly inputId = input<string>('');
  readonly placeholder = input<string>('Selecione um mês');
  readonly showClear = input<boolean>(false);
  readonly styleClass = input<string>('');

  readonly open = signal<boolean>(false);
  readonly disabled = signal<boolean>(false);
  readonly currentValue = signal<string>('');
  readonly viewYear = signal<number>(new Date().getFullYear());
  readonly panelPosition = signal<ZMonthPickerPanelPosition>({
    top: VIEWPORT_MARGIN,
    left: VIEWPORT_MARGIN,
    width: PANEL_MIN_WIDTH,
    placement: 'bottom',
  });

  private readonly triggerBtn = viewChild<ElementRef<HTMLButtonElement>>('triggerBtn');
  private readonly panelRef = viewChild<ElementRef<HTMLDivElement>>('panelRef');

  private listenersAttached = false;
  private onChange: (val: string) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  readonly hasSelection = computed(() => this.currentValue().length > 0);

  readonly formattedValue = computed(() => {
    const parsed = parseIsoMonth(this.currentValue());
    if (!parsed) return '';
    const monthName = PT_MONTHS_FULL[parsed.month - 1] ?? '';
    return `${monthName} ${parsed.year}`;
  });

  readonly monthItems = computed<MonthGridItem[]>(() => {
    const year = this.viewYear();
    const selected = this.currentValue();
    const current = getCurrentMonthIso();

    return PT_MONTHS_SHORT.map((shortLabel, idx) => {
      const month = idx + 1;
      const iso = formatIsoMonth(year, month);
      return {
        month,
        shortLabel,
        iso,
        isSelected: iso === selected,
        isCurrent: iso === current,
      };
    });
  });

  private readonly handleExternalScroll = (event: Event): void => {
    if (!this.open()) return;
    const panelEl = this.panelRef()?.nativeElement;
    const target = event.target;
    if (panelEl && target instanceof Node && panelEl.contains(target)) {
      return;
    }

    const triggerEl = this.triggerBtn()?.nativeElement ?? this.hostRef.nativeElement;
    const rect = triggerEl.getBoundingClientRect();
    const viewportW = typeof window !== 'undefined' ? window.innerWidth : 1024;
    const viewportH = typeof window !== 'undefined' ? window.innerHeight : 768;

    const outOfViewport =
      rect.bottom <= 0 || rect.top >= viewportH || rect.right <= 0 || rect.left >= viewportW;

    let outOfScrollContainer = false;
    if (
      target instanceof HTMLElement &&
      target !== document.documentElement &&
      target !== document.body &&
      target.contains(triggerEl)
    ) {
      const containerRect = target.getBoundingClientRect();
      if (containerRect.height > 0) {
        outOfScrollContainer =
          rect.bottom <= containerRect.top || rect.top >= containerRect.bottom;
      }
    }

    if (outOfViewport || outOfScrollContainer) {
      this.closePopover();
      return;
    }

    this.updatePanelPosition();
  };

  private readonly handleWindowResize = (): void => {
    if (!this.open()) return;
    this.updatePanelPosition();
  };

  private readonly handleDocumentKeydown = (event: KeyboardEvent): void => {
    if (!this.open() || event.key !== 'Escape') return;
    event.preventDefault();
    event.stopPropagation();
    event.stopImmediatePropagation();
    this.closePopover();
    this.cdr.detectChanges();
    this.triggerBtn()?.nativeElement.focus();
  };

  constructor() {
    effect(() => {
      if (!this.open()) return;
      if (this.panelRef()) {
        this.updatePanelPosition();
      }
    });
  }

  ngOnDestroy(): void {
    this.detachGlobalListeners();
  }

  padMonth(month: number): string {
    return String(month).padStart(2, '0');
  }

  writeValue(value: unknown): void {
    const parsed = parseIsoMonth(value);
    if (parsed) {
      this.currentValue.set(formatIsoMonth(parsed.year, parsed.month));
      this.viewYear.set(parsed.year);
    } else {
      this.currentValue.set('');
      this.viewYear.set(new Date().getFullYear());
    }
  }

  registerOnChange(fn: (val: string) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled.set(isDisabled);
    if (isDisabled && this.open()) {
      this.closePopover(false);
    }
  }

  toggleOpen(): void {
    if (this.disabled()) return;
    if (this.open()) {
      this.closePopover();
    } else {
      this.openPopover();
    }
  }

  openPopover(): void {
    if (this.disabled() || this.open()) return;
    const parsed = parseIsoMonth(this.currentValue());
    this.viewYear.set(parsed ? parsed.year : new Date().getFullYear());
    this.open.set(true);
    this.updatePanelPosition();
    this.attachGlobalListeners();
  }

  closePopover(markTouched = true): void {
    if (!this.open()) return;
    this.open.set(false);
    this.detachGlobalListeners();
    if (markTouched) {
      this.onTouched();
    }
  }

  prevYear(): void {
    this.viewYear.update((y) => y - 1);
  }

  nextYear(): void {
    this.viewYear.update((y) => y + 1);
  }

  selectMonth(iso: string): void {
    const parsed = parseIsoMonth(iso);
    if (!parsed) return;
    const normalized = formatIsoMonth(parsed.year, parsed.month);
    this.currentValue.set(normalized);
    this.viewYear.set(parsed.year);
    this.onChange(normalized);
    this.closePopover(true);
  }

  selectCurrentMonth(): void {
    this.selectMonth(getCurrentMonthIso());
  }

  clearValue(event: MouseEvent): void {
    event.stopPropagation();
    this.currentValue.set('');
    this.onChange('');
    if (this.open()) {
      this.closePopover(true);
    } else {
      this.onTouched();
    }
  }

  updatePanelPosition(): void {
    const triggerEl = this.triggerBtn()?.nativeElement ?? this.hostRef.nativeElement;
    const rect = triggerEl.getBoundingClientRect();
    const viewportW = typeof window !== 'undefined' ? window.innerWidth : 1024;
    const viewportH = typeof window !== 'undefined' ? window.innerHeight : 768;

    const maxWidth = Math.max(220, viewportW - VIEWPORT_MARGIN * 2);
    const width = Math.min(Math.max(rect.width, PANEL_MIN_WIDTH), maxWidth);
    const left = Math.max(
      VIEWPORT_MARGIN,
      Math.min(rect.left, viewportW - width - VIEWPORT_MARGIN)
    );

    const renderedEl = this.panelRef()?.nativeElement;
    const panelHeight =
      renderedEl && renderedEl.offsetHeight > 0
        ? renderedEl.offsetHeight
        : ESTIMATED_PANEL_HEIGHT;

    const spaceBelow = Math.max(0, viewportH - rect.bottom - PANEL_GAP - VIEWPORT_MARGIN);
    const spaceAbove = Math.max(0, rect.top - PANEL_GAP - VIEWPORT_MARGIN);

    const openAbove = spaceBelow < panelHeight && spaceAbove > spaceBelow;
    const placement: 'bottom' | 'top' = openAbove ? 'top' : 'bottom';

    const rawTop = openAbove ? rect.top - PANEL_GAP - panelHeight : rect.bottom + PANEL_GAP;
    const maxTop = Math.max(VIEWPORT_MARGIN, viewportH - VIEWPORT_MARGIN - panelHeight);
    const top = Math.max(VIEWPORT_MARGIN, Math.min(rawTop, maxTop));

    const next: ZMonthPickerPanelPosition = {
      top: Math.round(top),
      left: Math.round(left),
      width: Math.round(width),
      placement,
    };

    const current = this.panelPosition();
    if (
      current.top !== next.top ||
      current.left !== next.left ||
      current.width !== next.width ||
      current.placement !== next.placement
    ) {
      this.panelPosition.set(next);
    }
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.open()) return;
    const target = event.target as Node | null;
    if (target && !this.hostRef.nativeElement.contains(target)) {
      this.closePopover();
    }
  }

  private attachGlobalListeners(): void {
    if (this.listenersAttached || typeof document === 'undefined') return;
    document.addEventListener('scroll', this.handleExternalScroll, true);
    document.addEventListener('keydown', this.handleDocumentKeydown, true);
    if (typeof window !== 'undefined') {
      window.addEventListener('resize', this.handleWindowResize);
    }
    this.listenersAttached = true;
  }

  private detachGlobalListeners(): void {
    if (!this.listenersAttached || typeof document === 'undefined') return;
    document.removeEventListener('scroll', this.handleExternalScroll, true);
    document.removeEventListener('keydown', this.handleDocumentKeydown, true);
    if (typeof window !== 'undefined') {
      window.removeEventListener('resize', this.handleWindowResize);
    }
    this.listenersAttached = false;
  }
}

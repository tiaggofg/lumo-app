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

export interface ZDatePickerPanelPosition {
  top: number;
  left: number;
  width: number;
  placement: 'bottom' | 'top';
}

interface CalendarDayCell {
  iso: string;
  day: number;
  inCurrentMonth: boolean;
  isToday: boolean;
  isSelected: boolean;
}

const PANEL_GAP = 6;
const VIEWPORT_MARGIN = 8;
const PANEL_MIN_WIDTH = 288;
const ESTIMATED_PANEL_HEIGHT = 332;
const ISO_DATE_RE = /^(\d{4})-(\d{2})-(\d{2})$/;

const PT_MONTHS = [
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

const PT_WEEKDAYS = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'] as const;

function parseIsoDate(value: unknown): { year: number; month: number; day: number } | null {
  if (typeof value !== 'string') return null;
  const match = ISO_DATE_RE.exec(value.trim());
  if (!match) return null;
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  if (month < 1 || month > 12 || day < 1 || day > 31) return null;
  const check = new Date(year, month - 1, day);
  if (
    check.getFullYear() !== year ||
    check.getMonth() !== month - 1 ||
    check.getDate() !== day
  ) {
    return null;
  }
  return { year, month, day };
}

function formatIsoDate(year: number, month: number, day: number): string {
  return `${String(year).padStart(4, '0')}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

function getTodayIso(): string {
  const now = new Date();
  return formatIsoDate(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

@Component({
  selector: 'z-date-picker',
  standalone: true,
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => ZDatePickerComponent),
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
          data-testid="z-date-picker-trigger"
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
            aria-label="Limpar data"
            data-testid="z-date-picker-clear"
          >
            <i class="pi pi-times text-[11px]" aria-hidden="true"></i>
          </button>
        }
      </div>

      @if (open()) {
        <div
          #panelRef
          role="dialog"
          aria-label="Selecionar data"
          data-testid="z-date-picker-panel"
          [attr.data-placement]="panelPosition().placement"
          [style.top.px]="panelPosition().top"
          [style.left.px]="panelPosition().left"
          [style.width.px]="panelPosition().width"
          (click)="$event.stopPropagation()"
          class="fixed z-[70] flex flex-col overflow-hidden rounded-xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-xl p-3"
        >
          <div class="flex items-center justify-between gap-2 mb-2.5">
            <button
              type="button"
              (click)="prevMonth()"
              aria-label="Mês anterior"
              data-testid="z-date-picker-prev"
              class="w-8 h-8 rounded-lg flex items-center justify-center text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
            >
              <i class="pi pi-chevron-left text-xs" aria-hidden="true"></i>
            </button>

            <span
              class="text-sm font-semibold text-slate-800 dark:text-slate-100 select-none"
              data-testid="z-date-picker-month-label"
            >
              {{ viewMonthLabel() }}
            </span>

            <button
              type="button"
              (click)="nextMonth()"
              aria-label="Próximo mês"
              data-testid="z-date-picker-next"
              class="w-8 h-8 rounded-lg flex items-center justify-center text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors cursor-pointer"
            >
              <i class="pi pi-chevron-right text-xs" aria-hidden="true"></i>
            </button>
          </div>

          <div class="grid grid-cols-7 gap-1 mb-1">
            @for (weekday of weekdays; track weekday) {
              <div
                class="text-center text-[11px] font-semibold uppercase tracking-wide text-slate-400 dark:text-slate-500 py-1 select-none"
              >
                {{ weekday }}
              </div>
            }
          </div>

          <div class="grid grid-cols-7 gap-1">
            @for (cell of calendarDays(); track cell.iso) {
              <button
                type="button"
                (click)="selectDate(cell.iso)"
                [attr.data-testid]="'z-date-picker-day-' + cell.iso"
                [attr.aria-pressed]="cell.isSelected"
                [class]="
                  cell.isSelected
                    ? 'bg-indigo-600 text-white font-semibold hover:bg-indigo-700'
                    : cell.isToday
                      ? 'ring-1 ring-indigo-500 text-indigo-600 dark:text-indigo-400 font-semibold hover:bg-indigo-50 dark:hover:bg-indigo-950/50'
                      : cell.inCurrentMonth
                        ? 'text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800'
                        : 'text-slate-400 dark:text-slate-600 hover:bg-slate-100/70 dark:hover:bg-slate-800/50'
                "
                class="h-8 rounded-lg text-xs flex items-center justify-center transition-colors cursor-pointer"
              >
                {{ cell.day }}
              </button>
            }
          </div>

          <div
            class="flex items-center justify-between gap-2 mt-3 pt-2.5 border-t border-slate-100 dark:border-slate-800"
          >
            <button
              type="button"
              (click)="selectToday()"
              data-testid="z-date-picker-today"
              class="px-2.5 py-1 rounded-lg text-xs font-semibold text-indigo-600 dark:text-indigo-400 hover:bg-indigo-50 dark:hover:bg-indigo-950/50 transition-colors cursor-pointer"
            >
              Hoje
            </button>

            @if (showClear() && hasSelection()) {
              <button
                type="button"
                (click)="clearValue($event)"
                data-testid="z-date-picker-footer-clear"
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
export class ZDatePickerComponent implements ControlValueAccessor, OnDestroy {
  private readonly hostRef = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly inputId = input<string>('');
  readonly placeholder = input<string>('Selecione uma data');
  readonly showClear = input<boolean>(true);
  readonly styleClass = input<string>('');

  readonly weekdays = PT_WEEKDAYS;

  readonly open = signal<boolean>(false);
  readonly disabled = signal<boolean>(false);
  readonly currentValue = signal<string>('');
  readonly viewYear = signal<number>(new Date().getFullYear());
  readonly viewMonth = signal<number>(new Date().getMonth() + 1); // 1..12
  readonly panelPosition = signal<ZDatePickerPanelPosition>({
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
    const parsed = parseIsoDate(this.currentValue());
    if (!parsed) return '';
    return `${String(parsed.day).padStart(2, '0')}/${String(parsed.month).padStart(2, '0')}/${String(parsed.year).padStart(4, '0')}`;
  });

  readonly viewMonthLabel = computed(() => {
    const monthName = PT_MONTHS[this.viewMonth() - 1] ?? '';
    return `${monthName} ${this.viewYear()}`;
  });

  readonly calendarDays = computed<CalendarDayCell[]>(() => {
    const year = this.viewYear();
    const month = this.viewMonth();
    const selected = this.currentValue();
    const today = getTodayIso();

    const firstWeekday = new Date(year, month - 1, 1).getDay(); // 0=Sun..6=Sat
    const daysInMonth = new Date(year, month, 0).getDate();
    const prevMonthYear = month === 1 ? year - 1 : year;
    const prevMonthNum = month === 1 ? 12 : month - 1;
    const daysInPrevMonth = new Date(prevMonthYear, prevMonthNum, 0).getDate();
    const nextMonthYear = month === 12 ? year + 1 : year;
    const nextMonthNum = month === 12 ? 1 : month + 1;

    const cells: CalendarDayCell[] = [];

    for (let i = firstWeekday - 1; i >= 0; i--) {
      const day = daysInPrevMonth - i;
      const iso = formatIsoDate(prevMonthYear, prevMonthNum, day);
      cells.push({
        iso,
        day,
        inCurrentMonth: false,
        isToday: iso === today,
        isSelected: iso === selected,
      });
    }

    for (let day = 1; day <= daysInMonth; day++) {
      const iso = formatIsoDate(year, month, day);
      cells.push({
        iso,
        day,
        inCurrentMonth: true,
        isToday: iso === today,
        isSelected: iso === selected,
      });
    }

    let nextDay = 1;
    while (cells.length < 42) {
      const iso = formatIsoDate(nextMonthYear, nextMonthNum, nextDay);
      cells.push({
        iso,
        day: nextDay,
        inCurrentMonth: false,
        isToday: iso === today,
        isSelected: iso === selected,
      });
      nextDay++;
    }

    return cells;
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

  writeValue(value: unknown): void {
    const parsed = parseIsoDate(value);
    if (parsed) {
      this.currentValue.set(formatIsoDate(parsed.year, parsed.month, parsed.day));
      this.viewYear.set(parsed.year);
      this.viewMonth.set(parsed.month);
    } else {
      this.currentValue.set('');
      const now = new Date();
      this.viewYear.set(now.getFullYear());
      this.viewMonth.set(now.getMonth() + 1);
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
    const parsed = parseIsoDate(this.currentValue());
    if (parsed) {
      this.viewYear.set(parsed.year);
      this.viewMonth.set(parsed.month);
    } else {
      const now = new Date();
      this.viewYear.set(now.getFullYear());
      this.viewMonth.set(now.getMonth() + 1);
    }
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

  prevMonth(): void {
    if (this.viewMonth() === 1) {
      this.viewMonth.set(12);
      this.viewYear.update((y) => y - 1);
    } else {
      this.viewMonth.update((m) => m - 1);
    }
  }

  nextMonth(): void {
    if (this.viewMonth() === 12) {
      this.viewMonth.set(1);
      this.viewYear.update((y) => y + 1);
    } else {
      this.viewMonth.update((m) => m + 1);
    }
  }

  selectDate(iso: string): void {
    const parsed = parseIsoDate(iso);
    if (!parsed) return;
    const normalized = formatIsoDate(parsed.year, parsed.month, parsed.day);
    this.currentValue.set(normalized);
    this.viewYear.set(parsed.year);
    this.viewMonth.set(parsed.month);
    this.onChange(normalized);
    this.closePopover(true);
  }

  selectToday(): void {
    this.selectDate(getTodayIso());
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

    const maxWidth = Math.max(240, viewportW - VIEWPORT_MARGIN * 2);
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

    const next: ZDatePickerPanelPosition = {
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

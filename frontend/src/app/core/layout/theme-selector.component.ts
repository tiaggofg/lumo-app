import {
  Component,
  ElementRef,
  HostListener,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { ThemePreference, ThemeService } from '../services/theme.service';
import { ZTooltipDirective, ZTooltipPosition } from '../../shared/ui/tooltip/z-tooltip.directive';

export type ThemeSelectorTone = 'dark-surface' | 'adaptive';
export type ThemeSelectorPosition = 'above' | 'right' | 'below-right';

interface ThemeOption {
  value: ThemePreference;
  label: string;
  icon: string;
}

const THEME_OPTIONS: readonly ThemeOption[] = [
  { value: 'system', label: 'Sistema', icon: 'pi-desktop' },
  { value: 'light', label: 'Claro', icon: 'pi-sun' },
  { value: 'dark', label: 'Escuro', icon: 'pi-moon' },
];

@Component({
  selector: 'app-theme-selector',
  standalone: true,
  imports: [ZTooltipDirective],
  template: `
    <div class="relative inline-flex" data-theme-selector-root>
      <button
        type="button"
        [attr.data-testid]="buttonTestId()"
        (click)="toggleMenu($event)"
        aria-haspopup="menu"
        [attr.aria-expanded]="menuOpen()"
        [attr.aria-label]="triggerAriaLabel()"
        [zTooltip]="tooltip()"
        [tooltipPosition]="tooltipPosition()"
        [class]="triggerClasses()"
      >
        <i [class]="'pi ' + activeIcon() + ' text-base shrink-0'" aria-hidden="true"></i>
      </button>

      @if (menuOpen()) {
        <div
          data-testid="theme-selector-menu"
          role="menu"
          aria-label="Selecionar tema"
          [class]="menuClasses()"
        >
          @for (opt of options; track opt.value) {
            <button
              type="button"
              role="menuitemradio"
              [attr.data-testid]="'theme-option-' + opt.value"
              [attr.aria-checked]="isSelected(opt.value)"
              (click)="selectOption(opt.value)"
              [class]="
                isSelected(opt.value)
                  ? 'bg-indigo-50 text-indigo-700 dark:bg-indigo-950/60 dark:text-indigo-300 font-semibold'
                  : 'text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800/80'
              "
              class="w-full flex items-center justify-between gap-2.5 px-2.5 py-2 rounded-lg text-sm transition-colors cursor-pointer"
            >
              <span class="flex items-center gap-2.5 min-w-0">
                <i [class]="'pi ' + opt.icon + ' text-sm shrink-0'" aria-hidden="true"></i>
                <span class="truncate">{{ opt.label }}</span>
              </span>
              @if (isSelected(opt.value)) {
                <i
                  class="pi pi-check text-xs text-indigo-600 dark:text-indigo-400 shrink-0"
                  aria-hidden="true"
                  [attr.data-testid]="'theme-option-check-' + opt.value"
                ></i>
              }
            </button>
          }
        </div>
      }
    </div>
  `,
})
export class ThemeSelectorComponent {
  private readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);
  protected readonly themeService = inject(ThemeService);

  readonly buttonTestId = input<string>('theme-toggle');
  readonly tone = input<ThemeSelectorTone>('dark-surface');
  readonly position = input<ThemeSelectorPosition>('above');
  readonly compact = input<boolean>(false);
  readonly tooltip = input<string>('');
  readonly tooltipPosition = input<ZTooltipPosition>('right');

  readonly opened = output<void>();

  readonly menuOpen = signal<boolean>(false);
  protected readonly options = THEME_OPTIONS;

  readonly activeOption = computed(
    () =>
      THEME_OPTIONS.find((opt) => opt.value === this.themeService.preference()) ?? THEME_OPTIONS[0]
  );

  readonly activeIcon = computed(() => this.activeOption().icon);

  readonly triggerAriaLabel = computed(() => `Selecionar tema (atual: ${this.activeOption().label})`);

  readonly triggerClasses = computed(() => {
    const size = 'w-10 h-10 rounded-xl';
    if (this.tone() === 'adaptive') {
      return `${size} flex items-center justify-center border border-slate-200/80 dark:border-slate-800 bg-white/90 dark:bg-slate-900/90 backdrop-blur text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 hover:text-indigo-600 dark:hover:text-indigo-400 shadow-xs transition-colors cursor-pointer shrink-0`;
    }
    return `${size} flex items-center justify-center border border-slate-700/80 bg-slate-950/70 hover:bg-slate-800/90 hover:border-slate-600 text-slate-100 transition-colors cursor-pointer shrink-0`;
  });

  readonly menuClasses = computed(() => {
    const base =
      'absolute z-50 w-44 max-w-[calc(100vw-2rem)] p-1.5 space-y-0.5 rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-950 text-slate-900 dark:text-slate-100 shadow-2xl ring-1 ring-slate-950/5 dark:ring-white/5';
    const pos = this.position();
    if (pos === 'right') {
      return `${base} bottom-0 left-full ml-3`;
    }
    if (pos === 'below-right') {
      return `${base} top-full right-0 mt-2`;
    }
    return `${base} bottom-full right-0 mb-2.5`;
  });

  toggleMenu(event?: MouseEvent): void {
    event?.stopPropagation();
    const next = !this.menuOpen();
    this.menuOpen.set(next);
    if (next) {
      this.opened.emit();
    }
  }

  closeMenu(): void {
    this.menuOpen.set(false);
  }

  selectOption(mode: ThemePreference): void {
    this.themeService.setPreference(mode);
    this.menuOpen.set(false);
  }

  isSelected(mode: ThemePreference): boolean {
    return this.themeService.preference() === mode;
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.menuOpen()) {
      this.menuOpen.set(false);
    }
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.menuOpen()) return;
    const target = event.target as Node | null;
    if (target && !this.elementRef.nativeElement.contains(target)) {
      this.menuOpen.set(false);
    }
  }
}

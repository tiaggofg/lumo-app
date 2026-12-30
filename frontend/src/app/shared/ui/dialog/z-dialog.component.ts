import { NgTemplateOutlet } from '@angular/common';
import {
  Component,
  ElementRef,
  HostListener,
  OnDestroy,
  TemplateRef,
  computed,
  contentChild,
  effect,
  inject,
  input,
  model,
} from '@angular/core';

@Component({
  selector: 'z-dialog',
  standalone: true,
  imports: [NgTemplateOutlet],
  template: `
    @if (visible()) {
      <div
        [class]="overlayClasses()"
        role="dialog"
        aria-modal="true"
        [attr.aria-label]="header()"
        data-testid="z-dialog-overlay"
      >
        <div
          class="fixed inset-0 bg-slate-950/60 backdrop-blur-xs transition-opacity"
          (click)="close()"
          aria-hidden="true"
          data-testid="z-dialog-backdrop"
        ></div>

        <div
          data-testid="z-dialog-panel"
          [class]="panelClasses()"
        >
          @if (mobileLayout() === 'sheet') {
            <div
              data-testid="z-dialog-handle"
              class="sm:hidden flex justify-center pt-2.5 pb-1 shrink-0"
              aria-hidden="true"
            >
              <span class="w-10 h-1 rounded-full bg-slate-300 dark:bg-slate-700"></span>
            </div>
          }

          <div [class]="headerClasses()">
            <h2 class="text-lg font-bold text-slate-900 dark:text-slate-100">
              {{ header() }}
            </h2>
            <button
              type="button"
              (click)="close()"
              class="min-w-11 min-h-11 -my-1.5 -mr-2 flex items-center justify-center rounded-xl text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 transition-colors cursor-pointer"
              aria-label="Fechar modal"
              data-testid="z-dialog-close"
            >
              <i class="pi pi-times text-sm" aria-hidden="true"></i>
            </button>
          </div>

          <div [class]="bodyClasses()" data-testid="z-dialog-body">
            <ng-content />
          </div>

          <div
            data-testid="z-dialog-footer"
            [class]="footerClasses()"
          >
            @if (footerTemplate(); as tpl) {
              <ng-container *ngTemplateOutlet="tpl" />
            } @else {
              <ng-content select="[zDialogFooter]" />
            }
          </div>
        </div>
      </div>
    }
  `,
})
export class ZDialogComponent implements OnDestroy {
  private readonly hostRef = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly header = input<string>('');
  readonly visible = model<boolean>(false);
  readonly widthClass = input<string>('max-w-lg');
  readonly mobileLayout = input<'sheet' | 'center'>('sheet');
  readonly footerTemplate = contentChild<TemplateRef<unknown>>('footer');

  readonly overlayClasses = computed(() =>
    this.mobileLayout() === 'center'
      ? 'fixed inset-0 z-50 flex items-center justify-center p-4'
      : 'fixed inset-0 z-50 flex items-end justify-center p-0 sm:items-center sm:p-4'
  );

  readonly panelClasses = computed(() =>
    this.mobileLayout() === 'center'
      ? `relative z-10 w-full rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 shadow-2xl overflow-hidden flex flex-col max-h-[calc(100dvh-2rem)] sm:max-h-[92dvh] ${this.widthClass()}`
      : `relative z-10 w-full max-sm:max-w-none rounded-t-2xl sm:rounded-2xl bg-white dark:bg-slate-900 border-t sm:border border-slate-200/90 dark:border-slate-800 shadow-2xl overflow-hidden flex flex-col max-h-[90dvh] sm:max-h-[92dvh] ${this.widthClass()}`
  );

  readonly headerClasses = computed(() =>
    this.mobileLayout() === 'center'
      ? 'flex items-center justify-between px-4 sm:px-6 py-3.5 sm:py-4 border-b border-slate-100 dark:border-slate-800'
      : 'flex items-center justify-between px-4 sm:px-6 pt-1.5 pb-3 sm:py-4 border-b border-slate-100 dark:border-slate-800'
  );

  readonly bodyClasses = computed(() =>
    this.mobileLayout() === 'center'
      ? 'px-4 sm:px-6 py-4 overflow-y-auto overscroll-contain flex-1'
      : 'px-4 sm:px-6 py-3 sm:py-4 overflow-y-auto overscroll-contain flex-1'
  );

  readonly footerClasses = computed(() =>
    this.mobileLayout() === 'center'
      ? 'px-4 sm:px-6 py-3.5 sm:py-4 border-t border-slate-100 dark:border-slate-800 bg-slate-50/80 dark:bg-slate-950/50 max-sm:[&>div]:grid max-sm:[&>div]:grid-cols-2 max-sm:[&>div]:gap-2.5 max-sm:[&_z-button]:w-full max-sm:[&_z-button>button]:w-full'
      : 'px-4 sm:px-6 pt-3.5 pb-[calc(1rem+env(safe-area-inset-bottom))] sm:py-4 border-t border-slate-100 dark:border-slate-800 bg-slate-50/80 dark:bg-slate-950/50 max-sm:[&>div]:grid max-sm:[&>div]:grid-cols-2 max-sm:[&>div]:gap-2.5 max-sm:[&_z-button]:w-full max-sm:[&_z-button>button]:w-full'
  );

  private previousBodyOverflow: string | null = null;

  constructor() {
    effect(() => {
      if (this.visible()) {
        this.lockBodyScroll();
      } else {
        this.unlockBodyScroll();
      }
    });
  }

  ngOnDestroy(): void {
    this.unlockBodyScroll();
  }

  @HostListener('document:keydown.escape', ['$event'])
  onEscapeKey(event: Event): void {
    if (!this.visible() || event.defaultPrevented) {
      return;
    }
    if (this.hostRef.nativeElement.querySelector('[data-testid="z-select-panel"]')) {
      return;
    }
    this.close();
  }

  close(): void {
    this.visible.set(false);
  }

  private lockBodyScroll(): void {
    if (typeof document === 'undefined' || this.previousBodyOverflow !== null) {
      return;
    }
    this.previousBodyOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
  }

  private unlockBodyScroll(): void {
    if (typeof document === 'undefined' || this.previousBodyOverflow === null) {
      return;
    }
    document.body.style.overflow = this.previousBodyOverflow;
    this.previousBodyOverflow = null;
  }
}

import { Component, HostListener, inject } from '@angular/core';
import { ZButtonComponent } from '../button/z-button.component';
import { ZConfirmService } from './z-confirm.service';

@Component({
  selector: 'z-confirm-dialog',
  standalone: true,
  imports: [ZButtonComponent],
  template: `
    @if (confirmService.activeConfirmation(); as conf) {
      <div
        [class]="
          conf.mobileLayout === 'center'
            ? 'fixed inset-0 z-50 flex items-center justify-center p-4'
            : 'fixed inset-0 z-50 flex items-end justify-center p-0 sm:items-center sm:p-4'
        "
        role="alertdialog"
        aria-modal="true"
        [attr.aria-label]="conf.header"
        data-testid="z-confirm-dialog"
      >
        <div
          class="fixed inset-0 bg-slate-950/60 backdrop-blur-xs"
          (click)="confirmService.reject()"
          aria-hidden="true"
          data-testid="z-confirm-backdrop"
        ></div>

        <div
          data-testid="z-confirm-panel"
          [class]="
            conf.mobileLayout === 'center'
              ? 'relative z-10 w-full max-w-md rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 shadow-2xl p-5 sm:p-6 space-y-4'
              : 'relative z-10 w-full sm:max-w-md rounded-t-2xl sm:rounded-2xl bg-white dark:bg-slate-900 border-t sm:border border-slate-200/90 dark:border-slate-800 shadow-2xl px-5 pt-3 pb-[calc(1.25rem+env(safe-area-inset-bottom))] sm:p-6 space-y-4'
          "
        >
          @if (conf.mobileLayout !== 'center') {
            <div class="sm:hidden flex justify-center pb-1" aria-hidden="true">
              <span class="w-10 h-1 rounded-full bg-slate-300 dark:bg-slate-700"></span>
            </div>
          }

          <div class="flex items-start gap-3.5">
            <span
              class="w-10 h-10 rounded-xl flex items-center justify-center shrink-0"
              [class]="
                conf.variant === 'default'
                  ? 'bg-indigo-100 text-indigo-700 dark:bg-indigo-950/70 dark:text-indigo-300'
                  : 'bg-rose-100 text-rose-700 dark:bg-rose-950/70 dark:text-rose-300'
              "
            >
              <i [class]="(conf.icon || 'pi pi-exclamation-triangle') + ' text-base'" aria-hidden="true"></i>
            </span>
            <div class="space-y-1.5 min-w-0">
              <h2 class="text-lg font-bold text-slate-900 dark:text-slate-100">
                {{ conf.header }}
              </h2>
              <p class="text-sm text-slate-600 dark:text-slate-300 leading-relaxed">
                {{ conf.message }}
              </p>
            </div>
          </div>

          <div
            data-testid="z-confirm-actions"
            class="grid grid-cols-2 gap-2.5 pt-2 sm:flex sm:justify-end"
          >
            <z-button
              [label]="conf.rejectLabel || 'Cancelar'"
              variant="ghost"
              class="w-full sm:w-auto"
              styleClass="w-full sm:w-auto"
              data-testid="z-confirm-reject"
              (buttonClick)="confirmService.reject()"
            />
            <z-button
              [label]="conf.acceptLabel || 'Confirmar'"
              [variant]="conf.variant === 'default' ? 'default' : 'destructive'"
              class="w-full sm:w-auto"
              styleClass="w-full sm:w-auto"
              data-testid="z-confirm-accept"
              (buttonClick)="confirmService.accept()"
            />
          </div>
        </div>
      </div>
    }
  `,
})
export class ZConfirmDialogComponent {
  readonly confirmService = inject(ZConfirmService);

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.confirmService.activeConfirmation()) {
      this.confirmService.reject();
    }
  }
}

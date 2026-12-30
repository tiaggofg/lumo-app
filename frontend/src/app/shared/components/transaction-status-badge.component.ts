import { Component, computed, input } from '@angular/core';
import { TransactionStatus, TransactionType } from '../../core/models/api.models';

@Component({
  selector: 'app-transaction-status-badge',
  standalone: true,
  template: `
    <span
      [class]="badgeClasses()"
      [attr.aria-label]="'Status: ' + label()"
      class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-[13px] font-semibold whitespace-nowrap"
    >
      <i [class]="iconClass() + ' text-xs'" aria-hidden="true"></i>
      <span>{{ label() }}</span>
      @if (interactive()) {
        <i class="pi pi-arrow-right-arrow-left text-[9px] opacity-60" aria-hidden="true"></i>
      }
    </span>
  `,
})
export class TransactionStatusBadgeComponent {
  readonly status = input.required<TransactionStatus>();
  readonly type = input.required<TransactionType>();
  readonly interactive = input<boolean>(false);

  readonly label = computed(() => {
    const s = this.status();
    if (s === 'ESTIMATED') return 'Estimado';
    if (s === 'PENDING') return 'Pendente';
    return this.type() === 'INCOME' ? 'Recebido' : 'Pago';
  });

  readonly iconClass = computed(() => {
    const s = this.status();
    if (s === 'ESTIMATED') return 'pi pi-wave-pulse';
    if (s === 'PENDING') return 'pi pi-clock';
    return 'pi pi-check-circle';
  });

  readonly badgeClasses = computed(() => {
    const s = this.status();
    const isInteractive = this.interactive();
    if (s === 'ESTIMATED') {
      return isInteractive
        ? 'bg-amber-100 text-amber-800 dark:bg-amber-900/45 dark:text-amber-300 ring-1 ring-inset ring-amber-300/80 dark:ring-amber-700/70 hover:bg-amber-200/70 dark:hover:bg-amber-900/65 transition-colors'
        : 'bg-amber-100 text-amber-800 dark:bg-amber-900/45 dark:text-amber-300';
    }
    if (s === 'PENDING') {
      return isInteractive
        ? 'bg-indigo-50 text-indigo-700 dark:bg-indigo-950/60 dark:text-indigo-300 ring-1 ring-inset ring-indigo-200 dark:ring-indigo-800/80 hover:bg-indigo-100 dark:hover:bg-indigo-900/70 transition-colors'
        : 'bg-indigo-50 text-indigo-700 dark:bg-indigo-950/60 dark:text-indigo-300';
    }
    return isInteractive
      ? 'bg-sky-100 text-sky-800 dark:bg-sky-900/45 dark:text-sky-300 ring-1 ring-inset ring-sky-200 dark:ring-sky-800/80 hover:bg-sky-200/70 dark:hover:bg-sky-900/65 transition-colors'
      : 'bg-sky-100 text-sky-800 dark:bg-sky-900/45 dark:text-sky-300';
  });
}

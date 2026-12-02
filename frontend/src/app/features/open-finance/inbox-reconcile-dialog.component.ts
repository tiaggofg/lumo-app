import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZDialogComponent,
  ZMonthPickerComponent,
} from '../../shared/ui';
import { InboxItemView, RankedCandidate } from './open-finance.models';
import { OpenFinanceStoreService } from './open-finance-store.service';

@Component({
  selector: 'app-inbox-reconcile-dialog',
  standalone: true,
  imports: [
    BrlCurrencyPipe,
    DatePipe,
    FormsModule,
    ZBadgeComponent,
    ZButtonComponent,
    ZDialogComponent,
    ZMonthPickerComponent,
  ],
  template: `
    <z-dialog
      header="Conciliar com Lançamento Existente"
      [visible]="item() !== null"
      (visibleChange)="onVisibleChange($event)"
      widthClass="max-w-xl"
    >
      @if (item(); as current) {
        <div class="space-y-4" data-testid="inbox-reconcile-dialog">
          <div class="rounded-xl bg-slate-50 dark:bg-slate-950/60 border border-slate-200/80 dark:border-slate-800 p-3.5 text-sm">
            <div class="flex items-center justify-between gap-2">
              <span class="font-semibold text-slate-900 dark:text-slate-100">{{ current.description }}</span>
              <span class="font-mono font-bold text-slate-900 dark:text-slate-100 shrink-0">
                {{ current.amount | brlCurrency }}
              </span>
            </div>
            <p class="text-xs text-slate-500 mt-1">
              Ao conciliar, o lançamento selecionado receberá o valor real e o status
              <strong>{{ statusLabel(current.suggestedStatus, current.transactionType) }}</strong>.
            </p>
          </div>

          <div class="max-w-xs">
            <label for="rec-month" class="block text-xs font-semibold uppercase tracking-wide text-slate-500 mb-1">
              Orçamento de competência
            </label>
            <z-month-picker
              inputId="rec-month"
              [ngModel]="competenceMonth()"
              (ngModelChange)="onMonthChange($event)"
            />
          </div>

          @if (loading()) {
            <div class="py-8 text-center text-slate-500">
              <i class="pi pi-spin pi-spinner text-xl mb-2" aria-hidden="true"></i>
              <p class="text-sm">Buscando lançamentos do mês...</p>
            </div>
          } @else if (candidates().length === 0) {
            <div
              data-testid="reconcile-empty-candidates"
              class="rounded-xl border border-dashed border-slate-300 dark:border-slate-700 p-6 text-center text-sm text-slate-500"
            >
              Nenhum lançamento encontrado no orçamento de {{ competenceMonth() }}. Você pode escolher outro mês ou importar como novo lançamento.
            </div>
          } @else {
            <div class="space-y-2 max-h-72 overflow-y-auto pr-1">
              @for (entry of candidates(); track entry.candidate.transactionId; let idx = $index) {
                <button
                  type="button"
                  [attr.data-testid]="'reconcile-candidate-' + entry.candidate.transactionId"
                  (click)="selectedTransactionId.set(entry.candidate.transactionId)"
                  [class]="
                    'w-full text-left rounded-xl border p-3 transition-all cursor-pointer ' +
                    (selectedTransactionId() === entry.candidate.transactionId
                      ? 'border-indigo-600 bg-indigo-50/70 dark:bg-indigo-950/40 ring-2 ring-indigo-500/20'
                      : 'border-slate-200/80 dark:border-slate-800 hover:bg-slate-50 dark:hover:bg-slate-800/60')
                  "
                >
                  <div class="flex items-start justify-between gap-2">
                    <div class="min-w-0">
                      <div class="flex flex-wrap items-center gap-1.5">
                        <span class="font-semibold text-sm text-slate-900 dark:text-slate-100 truncate">
                          {{ entry.candidate.description }}
                        </span>
                        @if (idx === 0 && entry.score >= 80) {
                          <z-badge label="Melhor sugestão" variant="sky" />
                        }
                        @if (entry.candidate.fromRecurrence) {
                          <z-badge label="Recorrência" variant="default" />
                        }
                      </div>
                      <p class="text-xs text-slate-500 mt-0.5">
                        Status atual: {{ statusLabel(entry.candidate.status, entry.candidate.type) }}
                        @if (entry.candidate.dueDate) {
                          · Venc. {{ entry.candidate.dueDate | date: 'dd/MM/yyyy' }}
                        }
                      </p>
                    </div>
                    <span class="font-mono font-semibold text-sm text-slate-900 dark:text-slate-100 shrink-0">
                      {{ entry.candidate.amount | brlCurrency }}
                    </span>
                  </div>
                </button>
              }
            </div>
          }

          <div class="flex justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
            <z-button label="Cancelar" variant="outline" (buttonClick)="closed.emit()" />
            <z-button
              label="Confirmar conciliação"
              [disabled]="!selectedTransactionId()"
              [loading]="submitting()"
              data-testid="confirm-reconcile-btn"
              (buttonClick)="confirm()"
            />
          </div>
        </div>
      }
    </z-dialog>
  `,
})
export class InboxReconcileDialogComponent {
  private readonly store = inject(OpenFinanceStoreService);

  readonly item = input<InboxItemView | null>(null);
  readonly closed = output<void>();
  readonly reconciled = output<void>();

  readonly loading = signal(false);
  readonly submitting = signal(false);
  readonly competenceMonth = signal('');
  readonly candidates = signal<RankedCandidate[]>([]);
  readonly selectedTransactionId = signal<string | null>(null);

  constructor() {
    effect(() => {
      const current = this.item();
      if (!current) {
        return;
      }
      this.competenceMonth.set(current.competenceMonth);
      this.selectedTransactionId.set(null);
      void this.loadCandidates(current, current.competenceMonth);
    });
  }

  onVisibleChange(visible: boolean): void {
    if (!visible) {
      this.closed.emit();
    }
  }

  onMonthChange(month: string | null): void {
    const current = this.item();
    if (!current || !month) {
      return;
    }
    this.competenceMonth.set(month);
    this.selectedTransactionId.set(null);
    void this.loadCandidates(current, month);
  }

  async loadCandidates(current: InboxItemView, month: string): Promise<void> {
    this.loading.set(true);
    try {
      const res = await this.store.findCandidates(current.sourceType, current.id, month);
      this.candidates.set(res.candidates);
      if (res.candidates.length > 0) {
        this.selectedTransactionId.set(res.candidates[0].candidate.transactionId);
      }
    } finally {
      this.loading.set(false);
    }
  }

  async confirm(): Promise<void> {
    const current = this.item();
    const txId = this.selectedTransactionId();
    if (!current || !txId) {
      return;
    }
    this.submitting.set(true);
    try {
      await this.store.reconcileInboxItem(current.sourceType, current.id, txId);
      this.reconciled.emit();
      this.closed.emit();
    } catch {
      // Handled in store
    } finally {
      this.submitting.set(false);
    }
  }

  statusLabel(status: string, type: string): string {
    if (status === 'ESTIMATED') return 'Estimado';
    if (status === 'PENDING') return 'Pendente';
    return type === 'INCOME' ? 'Recebido' : 'Pago';
  }
}

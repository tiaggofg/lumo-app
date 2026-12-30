import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import {
  DuplicateShoppingListPayload,
  ShoppingListPayload,
  ShoppingListStatus,
  ShoppingListSummary,
} from '../../core/models/shopping.models';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZConfirmService,
  ZSkeletonComponent,
  ZToastService,
} from '../../shared/ui';
import { DuplicateShoppingListDialogComponent } from './duplicate-shopping-list-dialog.component';
import { ShoppingListFormDialogComponent } from './shopping-list-form-dialog.component';
import { ShoppingListsStoreService } from './shopping-lists-store.service';

@Component({
  selector: 'app-shopping-lists-page',
  standalone: true,
  imports: [
    RouterLink,
    BrlCurrencyPipe,
    ZBadgeComponent,
    ZButtonComponent,
    ZSkeletonComponent,
    ShoppingListFormDialogComponent,
    DuplicateShoppingListDialogComponent,
  ],
  template: `
    <div class="space-y-6 min-w-0">
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div class="min-w-0">
          <h1 class="text-2xl sm:text-3xl font-extrabold tracking-tight">Lista de Compras</h1>
          <p class="text-[15px] text-slate-500 dark:text-slate-400 mt-1">
            Organize supermercado ou listas genéricas com acompanhamento prático de itens e valores.
          </p>
        </div>

        <z-button
          label="Nova lista"
          icon="pi pi-plus"
          styleClass="w-full sm:w-auto whitespace-nowrap"
          data-testid="new-shopping-list-btn"
          (buttonClick)="openCreateDialog()"
        />
      </div>

      <div
        role="tablist"
        aria-label="Filtrar listas por status"
        class="grid grid-cols-2 w-full sm:inline-flex sm:w-auto p-1 rounded-xl bg-slate-200/70 dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 max-w-full"
      >
        <button
          type="button"
          role="tab"
          data-testid="tab-active"
          [attr.aria-selected]="store.activeTab() === 'ACTIVE'"
          (click)="switchTab('ACTIVE')"
          [class]="
            store.activeTab() === 'ACTIVE'
              ? 'bg-white dark:bg-slate-800 text-indigo-700 dark:text-indigo-300 shadow-xs'
              : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-200'
          "
          class="min-h-10 sm:min-h-0 px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer whitespace-nowrap focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40"
        >
          Ativas
        </button>
        <button
          type="button"
          role="tab"
          data-testid="tab-completed"
          [attr.aria-selected]="store.activeTab() === 'COMPLETED'"
          (click)="switchTab('COMPLETED')"
          [class]="
            store.activeTab() === 'COMPLETED'
              ? 'bg-white dark:bg-slate-800 text-indigo-700 dark:text-indigo-300 shadow-xs'
              : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-200'
          "
          class="min-h-10 sm:min-h-0 px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer whitespace-nowrap focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40"
        >
          Concluídas
        </button>
      </div>

      @if (store.loadingList()) {
        <div
          class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5"
          data-testid="shopping-lists-skeleton"
          aria-busy="true"
        >
          @for (n of [1, 2, 3]; track n) {
            <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-5 shadow-sm space-y-4">
              <div class="flex items-start justify-between gap-2">
                <div class="space-y-2 flex-1">
                  <z-skeleton styleClass="h-5 w-40" />
                  <z-skeleton styleClass="h-3.5 w-28" />
                </div>
                <z-skeleton shape="pill" styleClass="h-6 w-16" />
              </div>
              <div class="space-y-2">
                <z-skeleton styleClass="h-3.5 w-32" />
                <z-skeleton shape="pill" styleClass="h-2 w-full" />
              </div>
              <div class="grid grid-cols-2 gap-3 pt-2 border-t border-slate-100 dark:border-slate-800">
                <z-skeleton styleClass="h-9 w-full" />
                <z-skeleton styleClass="h-9 w-full" />
              </div>
            </div>
          }
        </div>
      } @else if (store.lists().length === 0) {
        <div
          data-testid="shopping-lists-empty"
          class="rounded-2xl bg-white dark:bg-slate-900 border border-dashed border-slate-300 dark:border-slate-700 p-6 sm:p-12 text-center space-y-4 shadow-sm"
        >
          <div class="w-16 h-16 mx-auto rounded-2xl bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 flex items-center justify-center">
            <i
              [class]="store.activeTab() === 'ACTIVE' ? 'pi pi-shopping-cart text-2xl' : 'pi pi-check-circle text-2xl'"
              aria-hidden="true"
            ></i>
          </div>
          @if (store.activeTab() === 'ACTIVE') {
            <div class="space-y-1.5">
              <h2 class="text-xl font-bold">Nenhuma lista ativa</h2>
              <p class="text-[15px] text-slate-500 dark:text-slate-400 max-w-md mx-auto">
                Crie sua primeira lista para adicionar itens rapidamente e acompanhar o valor do carrinho.
              </p>
            </div>
            <z-button
              label="Criar primeira lista"
              icon="pi pi-plus"
              variant="outline"
              styleClass="min-h-10 sm:min-h-0"
              data-testid="empty-create-shopping-list-btn"
              (buttonClick)="openCreateDialog()"
            />
          } @else {
            <div class="space-y-1.5">
              <h2 class="text-xl font-bold">Nenhuma lista concluída</h2>
              <p class="text-[15px] text-slate-500 dark:text-slate-400 max-w-md mx-auto">
                Listas encerradas ficam guardadas aqui em modo somente leitura para consulta ou duplicação.
              </p>
            </div>
          }
        </div>
      } @else {
        <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-5">
          @for (list of store.lists(); track list.id) {
            <article
              data-testid="shopping-list-card"
              [attr.data-list-id]="list.id"
              class="flex flex-col rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 hover:border-indigo-500 dark:hover:border-indigo-500 p-4 sm:p-5 shadow-sm transition-colors space-y-3 sm:space-y-4 min-w-0"
            >
              <a
                [routerLink]="['/shopping-lists', list.id]"
                class="block space-y-3 sm:space-y-4 flex-1 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 rounded-xl min-w-0"
              >
                <div class="flex items-start justify-between gap-3">
                  <div class="min-w-0">
                    <h2 class="text-lg font-bold text-slate-900 dark:text-slate-100 truncate">
                      {{ list.title }}
                    </h2>
                    @if (list.notes) {
                      <p class="text-sm text-slate-500 dark:text-slate-400 mt-1 line-clamp-2">
                        {{ list.notes }}
                      </p>
                    }
                  </div>
                  <z-badge
                    [variant]="list.status === 'ACTIVE' ? 'default' : 'slate'"
                    [label]="list.status === 'ACTIVE' ? 'Ativa' : 'Concluída'"
                  />
                </div>

                <div class="space-y-2">
                  <div class="flex items-center justify-between text-xs font-medium text-slate-600 dark:text-slate-300">
                    <span>
                      <span class="[font-variant-numeric:tabular-nums]">{{ list.purchasedItemsCount }}</span>
                      de
                      <span class="[font-variant-numeric:tabular-nums]">{{ list.totalItemsCount }}</span>
                      comprados
                    </span>
                    <span class="[font-variant-numeric:tabular-nums]">{{ progressPercent(list) }}%</span>
                  </div>
                  <div class="h-2 w-full rounded-full bg-slate-200/80 dark:bg-slate-800 overflow-hidden">
                    <div
                      class="h-full rounded-full bg-indigo-600 dark:bg-indigo-500 transition-[width] duration-200"
                      [style.width.%]="progressPercent(list)"
                    ></div>
                  </div>
                </div>

                <div class="grid grid-cols-2 gap-3 pt-3 border-t border-slate-100 dark:border-slate-800">
                  <div class="min-w-0">
                    <p class="text-xs font-medium text-slate-500 dark:text-slate-400">No carrinho</p>
                    <p class="text-base font-bold text-sky-600 dark:text-sky-400 tabular-nums truncate">
                      {{ list.cartTotal | brlCurrency }}
                    </p>
                  </div>
                  <div class="min-w-0 text-right">
                    <p class="text-xs font-medium text-slate-500 dark:text-slate-400">Total da lista</p>
                    <p class="text-base font-bold text-slate-900 dark:text-slate-100 tabular-nums truncate">
                      {{ list.estimatedTotal | brlCurrency }}
                    </p>
                  </div>
                </div>
              </a>

              <div class="flex items-center justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
                <z-button
                  label="Duplicar"
                  icon="pi pi-copy"
                  variant="ghost"
                  size="sm"
                  styleClass="min-h-10 sm:min-h-0 px-3"
                  data-testid="duplicate-list-btn"
                  (buttonClick)="openDuplicateDialog(list)"
                />
                <z-button
                  label="Excluir"
                  icon="pi pi-trash"
                  variant="ghost"
                  size="sm"
                  styleClass="min-h-10 sm:min-h-0 px-3 text-rose-600 hover:text-rose-700 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-950/40"
                  data-testid="delete-list-btn"
                  (buttonClick)="confirmDelete(list)"
                />
              </div>
            </article>
          }
        </div>
      }

      <app-shopping-list-form-dialog
        [(visible)]="createDialogVisible"
        [submitting]="store.submitting()"
        (submitted)="onCreateList($event)"
      />

      <app-duplicate-shopping-list-dialog
        [(visible)]="duplicateDialogVisible"
        [sourceTitle]="duplicateTarget()?.title ?? ''"
        [submitting]="store.submitting()"
        (submitted)="onDuplicateList($event)"
      />
    </div>
  `,
})
export class ShoppingListsPageComponent implements OnInit {
  readonly store = inject(ShoppingListsStoreService);
  private readonly router = inject(Router);
  private readonly confirmService = inject(ZConfirmService);
  private readonly toastService = inject(ZToastService);

  readonly createDialogVisible = signal<boolean>(false);
  readonly duplicateDialogVisible = signal<boolean>(false);
  readonly duplicateTarget = signal<ShoppingListSummary | null>(null);

  ngOnInit(): void {
    void this.store.loadLists(this.store.activeTab()).catch(() => undefined);
  }

  switchTab(status: ShoppingListStatus): void {
    void this.store.setActiveTab(status).catch(() => undefined);
  }

  openCreateDialog(): void {
    this.createDialogVisible.set(true);
  }

  async onCreateList(payload: ShoppingListPayload): Promise<void> {
    try {
      const created = await this.store.createList(payload);
      this.createDialogVisible.set(false);
      this.toastService.add({
        severity: 'success',
        summary: 'Lista criada',
        detail: `"${created.title}" está pronta para receber itens.`,
      });
      await this.router.navigate(['/shopping-lists', created.id]);
    } catch {
      // Error feedback handled by problemDetailInterceptor
    }
  }

  openDuplicateDialog(list: ShoppingListSummary): void {
    this.duplicateTarget.set(list);
    this.duplicateDialogVisible.set(true);
  }

  async onDuplicateList(payload: DuplicateShoppingListPayload): Promise<void> {
    const target = this.duplicateTarget();
    if (!target) {
      return;
    }
    try {
      const created = await this.store.duplicateList(target.id, payload);
      this.duplicateDialogVisible.set(false);
      this.duplicateTarget.set(null);
      this.toastService.add({
        severity: 'success',
        summary: 'Lista duplicada',
        detail: `"${created.title}" criada com itens desmarcados.`,
      });
      await this.router.navigate(['/shopping-lists', created.id]);
    } catch {
      // Error feedback handled by problemDetailInterceptor
    }
  }

  confirmDelete(list: ShoppingListSummary): void {
    this.confirmService.confirm({
      header: 'Excluir lista',
      message: `Deseja excluir "${list.title}" e todos os seus itens? Esta ação não pode ser desfeita.`,
      acceptLabel: 'Excluir',
      rejectLabel: 'Cancelar',
      variant: 'destructive',
      accept: () => {
        void this.store
          .deleteList(list.id)
          .then(() => {
            this.toastService.add({
              severity: 'success',
              summary: 'Lista excluída',
              detail: `"${list.title}" foi removida.`,
            });
          })
          .catch(() => undefined);
      },
    });
  }

  progressPercent(list: ShoppingListSummary): number {
    if (list.totalItemsCount <= 0) {
      return 0;
    }
    return Math.round((list.purchasedItemsCount / list.totalItemsCount) * 100);
  }
}

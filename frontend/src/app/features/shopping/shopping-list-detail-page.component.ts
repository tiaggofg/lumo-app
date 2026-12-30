import { NgTemplateOutlet } from '@angular/common';
import {
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  DuplicateShoppingListPayload,
  ShoppingItemPayload,
  ShoppingListItem,
  ShoppingListPayload,
  ShoppingListSummary,
} from '../../core/models/shopping.models';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import {
  ZBadgeComponent,
  ZButtonComponent,
  ZConfirmService,
  ZInputDirective,
  ZSkeletonComponent,
  ZToastService,
} from '../../shared/ui';
import { DuplicateShoppingListDialogComponent } from './duplicate-shopping-list-dialog.component';
import { ShoppingItemFormDialogComponent } from './shopping-item-form-dialog.component';
import { ShoppingListFormDialogComponent } from './shopping-list-form-dialog.component';
import {
  buildSectionSuggestions,
  formatQuantity,
  partitionAndGroupItems,
} from './shopping-list.utils';
import { ShoppingListsStoreService } from './shopping-lists-store.service';

@Component({
  selector: 'app-shopping-list-detail-page',
  standalone: true,
  imports: [
    NgTemplateOutlet,
    FormsModule,
    RouterLink,
    BrlCurrencyPipe,
    ZBadgeComponent,
    ZButtonComponent,
    ZInputDirective,
    ZSkeletonComponent,
    ShoppingListFormDialogComponent,
    DuplicateShoppingListDialogComponent,
    ShoppingItemFormDialogComponent,
  ],
  template: `
    <div class="space-y-5 min-w-0">
      @if (store.loadingDetail() && !detail()) {
        <div class="space-y-5" data-testid="shopping-detail-skeleton" aria-busy="true">
          <div class="space-y-2">
            <z-skeleton styleClass="h-4 w-28" />
            <z-skeleton styleClass="h-8 w-56" />
          </div>
          <div class="grid grid-cols-2 lg:grid-cols-4 gap-3">
            @for (n of [1, 2, 3, 4]; track n) {
              <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 space-y-2">
                <z-skeleton styleClass="h-3.5 w-20" />
                <z-skeleton styleClass="h-6 w-24" />
              </div>
            }
          </div>
          <z-skeleton styleClass="h-12 w-full rounded-xl" />
          <div class="space-y-2">
            @for (n of [1, 2, 3, 4]; track n) {
              <z-skeleton styleClass="h-16 w-full rounded-xl" />
            }
          </div>
        </div>
      } @else if (store.notFound()) {
        <div
          data-testid="shopping-list-not-found"
          class="rounded-2xl bg-white dark:bg-slate-900 border border-dashed border-slate-300 dark:border-slate-700 p-10 sm:p-12 text-center space-y-4 shadow-sm"
        >
          <div class="w-16 h-16 mx-auto rounded-2xl bg-amber-50 dark:bg-amber-950/50 text-amber-600 dark:text-amber-400 flex items-center justify-center">
            <i class="pi pi-search text-2xl" aria-hidden="true"></i>
          </div>
          <div class="space-y-1.5">
            <h1 class="text-xl font-bold">Lista não encontrada</h1>
            <p class="text-[15px] text-slate-500 dark:text-slate-400 max-w-md mx-auto">
              A lista solicitada não existe ou foi excluída.
            </p>
          </div>
          <a
            routerLink="/shopping-lists"
            data-testid="not-found-back-btn"
            class="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold transition-colors"
          >
            <i class="pi pi-arrow-left text-xs" aria-hidden="true"></i>
            <span>Voltar para listas</span>
          </a>
        </div>
      } @else if (detail(); as list) {
        <!-- Header -->
        <header class="flex flex-col gap-3">
          <div class="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3">
            <div class="min-w-0 space-y-1">
              <a
                routerLink="/shopping-lists"
                data-testid="shopping-back-btn"
                class="inline-flex items-center gap-1.5 -ml-1 px-1 py-0.5 rounded-md text-xs font-semibold uppercase tracking-wider text-indigo-600 dark:text-indigo-400 hover:text-indigo-700 dark:hover:text-indigo-300 transition-colors"
              >
                <i class="pi pi-arrow-left text-[11px]" aria-hidden="true"></i>
                <span>Lista de Compras</span>
              </a>

              <div class="flex flex-wrap items-center gap-2.5">
                <h1
                  class="text-2xl sm:text-3xl font-extrabold tracking-tight break-words"
                  data-testid="shopping-detail-title"
                >
                  {{ list.title }}
                </h1>
                <z-badge
                  [variant]="isCompleted() ? 'slate' : 'default'"
                  [label]="isCompleted() ? 'Concluída' : 'Ativa'"
                  data-testid="shopping-detail-status"
                />
              </div>

              @if (list.notes) {
                <p class="text-sm text-slate-500 dark:text-slate-400 max-w-2xl break-words">
                  {{ list.notes }}
                </p>
              }
            </div>

            <div class="flex flex-wrap items-center gap-2">
              @if (!isCompleted()) {
                <z-button
                  label="Editar"
                  icon="pi pi-pencil"
                  variant="outline"
                  size="sm"
                  data-testid="edit-list-btn"
                  (buttonClick)="openEditListDialog()"
                />
                <z-button
                  label="Duplicar"
                  icon="pi pi-copy"
                  variant="outline"
                  size="sm"
                  data-testid="duplicate-list-btn"
                  (buttonClick)="openDuplicateDialog()"
                />
                <z-button
                  label="Concluir lista"
                  icon="pi pi-check"
                  size="sm"
                  data-testid="complete-list-btn"
                  (buttonClick)="confirmComplete(list)"
                />
                <z-button
                  label="Excluir"
                  icon="pi pi-trash"
                  variant="ghost"
                  size="sm"
                  styleClass="text-rose-600 hover:text-rose-700 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-950/40"
                  data-testid="delete-list-btn"
                  (buttonClick)="confirmDeleteList(list)"
                />
              } @else {
                <z-button
                  label="Reabrir lista"
                  icon="pi pi-refresh"
                  size="sm"
                  data-testid="reopen-list-btn"
                  (buttonClick)="onReopenList(list)"
                />
                <z-button
                  label="Duplicar"
                  icon="pi pi-copy"
                  variant="outline"
                  size="sm"
                  data-testid="duplicate-list-btn"
                  (buttonClick)="openDuplicateDialog()"
                />
                <z-button
                  label="Excluir lista"
                  icon="pi pi-trash"
                  variant="ghost"
                  size="sm"
                  styleClass="text-rose-600 hover:text-rose-700 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-950/40"
                  data-testid="delete-list-btn"
                  (buttonClick)="confirmDeleteList(list)"
                />
              }
            </div>
          </div>

          @if (isCompleted()) {
            <div
              data-testid="readonly-banner"
              class="flex items-center gap-2.5 px-4 py-3 rounded-xl bg-amber-50 dark:bg-amber-950/40 border border-amber-200 dark:border-amber-900/60 text-amber-800 dark:text-amber-200 text-sm font-medium"
            >
              <i class="pi pi-lock text-sm shrink-0" aria-hidden="true"></i>
              <span>Lista concluída — somente leitura</span>
            </div>
          }
        </header>

        <!-- Summary Cards -->
        <section
          aria-label="Resumo da lista"
          class="grid grid-cols-2 lg:grid-cols-4 gap-3"
        >
          <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm space-y-2 min-w-0">
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Progresso
            </p>
            <p
              class="text-base sm:text-lg font-bold tabular-nums text-slate-900 dark:text-slate-100"
              data-testid="summary-progress"
            >
              {{ list.purchasedItemsCount }} de {{ list.totalItemsCount }} comprados
            </p>
            <div class="h-1.5 w-full rounded-full bg-slate-200/80 dark:bg-slate-800 overflow-hidden">
              <div
                class="h-full rounded-full bg-indigo-600 dark:bg-indigo-500 transition-all duration-200"
                [style.width.%]="progressPercent()"
              ></div>
            </div>
          </div>

          <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm space-y-1 min-w-0">
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
              No carrinho
            </p>
            <p
              class="text-lg sm:text-xl font-extrabold tabular-nums text-sky-600 dark:text-sky-400 truncate"
              data-testid="summary-cart-total"
            >
              {{ list.cartTotal | brlCurrency }}
            </p>
          </div>

          <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm space-y-1 min-w-0">
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Total da lista
            </p>
            <p
              class="text-lg sm:text-xl font-extrabold tabular-nums text-slate-900 dark:text-slate-100 truncate"
              data-testid="summary-estimated-total"
            >
              {{ list.estimatedTotal | brlCurrency }}
            </p>
          </div>

          <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm space-y-1 min-w-0">
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Preços informados
            </p>
            <p
              class="text-base sm:text-lg font-bold tabular-nums text-slate-700 dark:text-slate-200"
              data-testid="summary-priced-count"
            >
              {{ list.pricedItemsCount }} de {{ list.totalItemsCount }} com preço
            </p>
          </div>
        </section>

        <!-- Quick-add Bar (ACTIVE only) -->
        @if (!isCompleted()) {
          <form
            class="flex items-stretch gap-2"
            (ngSubmit)="onQuickAdd()"
          >
            <input
              #quickAddInput
              type="text"
              name="quickAdd"
              zInput
              [attr.maxlength]="160"
              placeholder="Adicionar item rapidamente e pressionar Enter..."
              aria-label="Adicionar item rapidamente"
              class="flex-1 min-w-0"
              [ngModel]="quickAddName()"
              (ngModelChange)="quickAddName.set($event)"
              (keydown.enter)="$event.preventDefault(); onQuickAdd()"
              data-testid="quick-add-input"
            />
            <z-button
              type="submit"
              label="Adicionar"
              icon="pi pi-plus"
              [loading]="addingItem()"
              [disabled]="addingItem() || !quickAddName().trim()"
              styleClass="h-full whitespace-nowrap"
              data-testid="quick-add-btn"
            />
          </form>
        }

        <!-- Search & Batch Action Bar -->
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div class="relative flex-1 sm:max-w-sm min-w-0">
            <i
              class="pi pi-search text-xs text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none"
              aria-hidden="true"
            ></i>
            <input
              type="search"
              zInput
              placeholder="Buscar por item, seção ou observação..."
              aria-label="Buscar itens"
              class="pl-9 pr-9 py-2 text-sm"
              [ngModel]="searchQuery()"
              (ngModelChange)="searchQuery.set($event)"
              data-testid="shopping-search-input"
            />
            @if (searchQuery()) {
              <button
                type="button"
                (click)="searchQuery.set('')"
                aria-label="Limpar busca"
                class="absolute right-2.5 top-1/2 -translate-y-1/2 p-1 rounded-md text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 cursor-pointer"
              >
                <i class="pi pi-times text-xs" aria-hidden="true"></i>
              </button>
            }
          </div>

          @if (!isCompleted() && list.purchasedItemsCount > 0) {
            <div class="flex flex-wrap items-center gap-2">
              <z-button
                label="Desmarcar todos"
                icon="pi pi-undo"
                variant="outline"
                size="sm"
                data-testid="uncheck-all-btn"
                (buttonClick)="confirmUncheckAll(list)"
              />
              <z-button
                label="Limpar comprados"
                icon="pi pi-trash"
                variant="outline"
                size="sm"
                styleClass="text-rose-600 border-rose-200 hover:bg-rose-50 dark:text-rose-400 dark:border-rose-900/70 dark:hover:bg-rose-950/40"
                data-testid="clear-purchased-btn"
                (buttonClick)="confirmClearPurchased(list)"
              />
            </div>
          }
        </div>

        <!-- Pending Items -->
        @if (list.items.length === 0) {
          <div
            data-testid="shopping-items-empty"
            class="rounded-2xl bg-white dark:bg-slate-900 border border-dashed border-slate-300 dark:border-slate-700 p-10 text-center space-y-2"
          >
            <i class="pi pi-list text-2xl text-slate-400" aria-hidden="true"></i>
            <p class="font-semibold text-slate-700 dark:text-slate-200">
              Esta lista ainda não possui itens
            </p>
            @if (!isCompleted()) {
              <p class="text-sm text-slate-500 dark:text-slate-400">
                Use o campo acima para adicionar itens em sequência pressionando Enter.
              </p>
            }
          </div>
        } @else if (partitioned().pendingItems.length === 0 && partitioned().purchasedItems.length === 0) {
          <div
            data-testid="shopping-search-empty"
            class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-8 text-center space-y-1.5"
          >
            <p class="font-semibold text-slate-700 dark:text-slate-200">
              Nenhum item encontrado para "{{ searchQuery() }}"
            </p>
            <p class="text-sm text-slate-500 dark:text-slate-400">
              Os totais acima continuam considerando todos os itens da lista.
            </p>
          </div>
        } @else {
          @if (partitioned().pendingItems.length > 0) {
            @if (!partitioned().grouped) {
              <div
                data-testid="pending-items-flat"
                class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 divide-y divide-slate-100 dark:divide-slate-800 overflow-hidden shadow-sm"
              >
                @for (item of partitioned().pendingItems; track item.id) {
                  <ng-container
                    *ngTemplateOutlet="itemRowTpl; context: { $implicit: item, showSection: false }"
                  />
                }
              </div>
            } @else {
              <div class="space-y-4">
                @for (group of partitioned().pendingGroups; track group.key) {
                  <section
                    data-testid="pending-section-group"
                    [attr.data-section-label]="group.label"
                    class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 overflow-hidden shadow-sm"
                  >
                    <div class="px-4 py-2.5 bg-slate-50/90 dark:bg-slate-950/50 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between gap-2">
                      <h2 class="text-xs font-bold uppercase tracking-wider text-slate-600 dark:text-slate-300">
                        {{ group.label }}
                      </h2>
                      <span class="text-xs font-semibold text-slate-500 dark:text-slate-400 tabular-nums">
                        {{ group.items.length }}
                      </span>
                    </div>
                    <div class="divide-y divide-slate-100 dark:divide-slate-800">
                      @for (item of group.items; track item.id) {
                        <ng-container
                          *ngTemplateOutlet="itemRowTpl; context: { $implicit: item, showSection: false }"
                        />
                      }
                    </div>
                  </section>
                }
              </div>
            }
          }

          <!-- Collapsible Purchased Section -->
          @if (partitioned().purchasedItems.length > 0) {
            <section class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 overflow-hidden shadow-sm">
              <button
                type="button"
                data-testid="purchased-section-toggle"
                [attr.aria-expanded]="purchasedExpanded()"
                (click)="togglePurchasedSection()"
                class="w-full px-4 py-3 bg-slate-50/90 dark:bg-slate-950/50 flex items-center justify-between gap-2 text-left hover:bg-slate-100/80 dark:hover:bg-slate-800/50 transition-colors cursor-pointer"
              >
                <span class="text-xs font-bold uppercase tracking-wider text-slate-600 dark:text-slate-300">
                  Comprados ({{ partitioned().purchasedItems.length }})
                </span>
                <i
                  [class]="purchasedExpanded() ? 'pi pi-chevron-up text-xs text-slate-400' : 'pi pi-chevron-down text-xs text-slate-400'"
                  aria-hidden="true"
                ></i>
              </button>

              @if (purchasedExpanded()) {
                <div
                  data-testid="purchased-items-list"
                  class="divide-y divide-slate-100 dark:divide-slate-800 border-t border-slate-100 dark:border-slate-800"
                >
                  @for (item of partitioned().purchasedItems; track item.id) {
                    <ng-container
                      *ngTemplateOutlet="itemRowTpl; context: { $implicit: item, showSection: true }"
                    />
                  }
                </div>
              }
            </section>
          }
        }

        <ng-template #itemRowTpl let-item let-showSection="showSection">
          <div
            data-testid="shopping-item-row"
            [attr.data-item-id]="item.id"
            class="flex items-stretch gap-1 px-1.5 py-1 hover:bg-slate-50/80 dark:hover:bg-slate-800/40 transition-colors"
            [class.opacity-70]="item.purchased"
          >
            <button
              type="button"
              role="checkbox"
              [attr.aria-checked]="item.purchased"
              [attr.aria-label]="'Marcar ' + item.name + (item.purchased ? ' como pendente' : ' como comprado')"
              [disabled]="isCompleted()"
              (click)="onTogglePurchased(list, item)"
              data-testid="item-checkbox"
              class="min-w-11 min-h-11 w-11 h-11 shrink-0 self-center flex items-center justify-center rounded-xl transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 disabled:cursor-not-allowed cursor-pointer"
            >
              <span
                [class]="
                  item.purchased
                    ? 'bg-indigo-600 border-indigo-600 text-white'
                    : 'bg-white dark:bg-slate-950 border-slate-300 dark:border-slate-600'
                "
                class="w-5 h-5 rounded-md border-2 flex items-center justify-center transition-colors"
              >
                @if (item.purchased) {
                  <i class="pi pi-check text-[10px] font-bold" aria-hidden="true"></i>
                }
              </span>
            </button>

            <button
              type="button"
              [disabled]="isCompleted()"
              (click)="openEditItem(item)"
              data-testid="item-row-body"
              class="flex-1 min-w-0 py-2.5 pr-3 flex items-center justify-between gap-3 text-left rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 disabled:cursor-default cursor-pointer"
            >
              <div class="min-w-0 space-y-0.5">
                <div class="flex flex-wrap items-center gap-2 min-w-0">
                  <span
                    class="font-semibold text-[15px] text-slate-900 dark:text-slate-100 break-words"
                    [class.line-through]="item.purchased"
                    [class.text-slate-500]="item.purchased"
                    [class.dark:text-slate-400]="item.purchased"
                  >
                    {{ item.name }}
                  </span>
                  <span class="text-xs font-medium text-slate-500 dark:text-slate-400 tabular-nums shrink-0">
                    {{ formatQty(item) }}
                  </span>
                  @if (showSection && item.section) {
                    <span class="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                      {{ item.section }}
                    </span>
                  }
                </div>
                @if (item.notes) {
                  <p class="text-xs text-slate-500 dark:text-slate-400 truncate">
                    {{ item.notes }}
                  </p>
                }
              </div>

              <div class="text-right shrink-0 space-y-0.5">
                @if (item.subtotal !== null) {
                  <p
                    class="text-sm font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100"
                    [class.line-through]="item.purchased"
                    [class.text-slate-500]="item.purchased"
                  >
                    {{ item.subtotal | brlCurrency }}
                  </p>
                  @if (item.unitPrice !== null && item.quantity !== 1) {
                    <p class="text-[11px] font-mono tabular-nums text-slate-500 dark:text-slate-400">
                      {{ item.unitPrice | brlCurrency }}/un
                    </p>
                  }
                } @else {
                  <span class="text-xs text-slate-400 dark:text-slate-500">Sem preço</span>
                }
              </div>
            </button>
          </div>
        </ng-template>

        <!-- Dialogs -->
        <app-shopping-list-form-dialog
          [(visible)]="editListDialogVisible"
          [initialList]="list"
          [submitting]="store.submitting()"
          (submitted)="onUpdateList(list, $event)"
        />

        <app-duplicate-shopping-list-dialog
          [(visible)]="duplicateDialogVisible"
          [sourceTitle]="list.title"
          [submitting]="store.submitting()"
          (submitted)="onDuplicateList(list, $event)"
        />

        <app-shopping-item-form-dialog
          [(visible)]="itemDialogVisible"
          [item]="editingItem()"
          [sectionSuggestions]="sectionSuggestions()"
          [submitting]="store.submitting()"
          (saved)="onSaveItem(list, $event)"
          (deleted)="confirmDeleteItem(list, $event)"
        />
      }
    </div>
  `,
})
export class ShoppingListDetailPageComponent implements OnInit {
  readonly store = inject(ShoppingListsStoreService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly confirmService = inject(ZConfirmService);
  private readonly toastService = inject(ZToastService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly quickAddInput = viewChild<ElementRef<HTMLInputElement>>('quickAddInput');

  readonly detail = this.store.currentDetail;
  readonly quickAddName = signal<string>('');
  readonly addingItem = signal<boolean>(false);
  readonly searchQuery = signal<string>('');
  readonly purchasedExpanded = signal<boolean>(true);

  readonly editListDialogVisible = signal<boolean>(false);
  readonly duplicateDialogVisible = signal<boolean>(false);
  readonly itemDialogVisible = signal<boolean>(false);
  readonly editingItem = signal<ShoppingListItem | null>(null);

  readonly isCompleted = computed(() => this.detail()?.status === 'COMPLETED');

  readonly progressPercent = computed(() => {
    const list = this.detail();
    if (!list || list.totalItemsCount <= 0) {
      return 0;
    }
    return Math.round((list.purchasedItemsCount / list.totalItemsCount) * 100);
  });

  readonly sectionSuggestions = computed(() => buildSectionSuggestions(this.detail()?.items ?? []));

  readonly partitioned = computed(() =>
    partitionAndGroupItems(this.detail()?.items ?? [], this.searchQuery())
  );

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const id = params.get('id');
      this.searchQuery.set('');
      this.quickAddName.set('');
      this.itemDialogVisible.set(false);
      this.editListDialogVisible.set(false);
      this.duplicateDialogVisible.set(false);
      this.editingItem.set(null);
      if (id) {
        void this.store.loadListDetail(id).catch(() => undefined);
      }
    });
  }

  formatQty(item: ShoppingListItem): string {
    return formatQuantity(item.quantity, item.unit);
  }

  togglePurchasedSection(): void {
    this.purchasedExpanded.update((open) => !open);
  }

  async onQuickAdd(): Promise<void> {
    const list = this.detail();
    const name = this.quickAddName().trim();
    if (!list || this.isCompleted() || !name || this.addingItem()) {
      return;
    }

    this.addingItem.set(true);
    try {
      await this.store.addItem(list.id, { name });
      this.quickAddName.set('');
    } catch {
      // Error feedback handled by problemDetailInterceptor
    } finally {
      this.addingItem.set(false);
      queueMicrotask(() => {
        this.quickAddInput()?.nativeElement.focus();
      });
    }
  }

  onTogglePurchased(list: ShoppingListSummary, item: ShoppingListItem): void {
    if (this.isCompleted()) {
      return;
    }
    void this.store.toggleItemPurchased(list.id, item.id, !item.purchased).catch(() => undefined);
  }

  openEditListDialog(): void {
    if (this.isCompleted()) {
      return;
    }
    this.editListDialogVisible.set(true);
  }

  async onUpdateList(list: ShoppingListSummary, payload: ShoppingListPayload): Promise<void> {
    try {
      await this.store.updateList(list.id, payload);
      this.editListDialogVisible.set(false);
      this.toastService.add({
        severity: 'success',
        summary: 'Lista atualizada',
        detail: `"${payload.title}" foi salva.`,
      });
    } catch {
      // Error feedback handled by problemDetailInterceptor
    }
  }

  openDuplicateDialog(): void {
    this.duplicateDialogVisible.set(true);
  }

  async onDuplicateList(
    list: ShoppingListSummary,
    payload: DuplicateShoppingListPayload
  ): Promise<void> {
    try {
      const created = await this.store.duplicateList(list.id, payload);
      this.duplicateDialogVisible.set(false);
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

  openEditItem(item: ShoppingListItem): void {
    if (this.isCompleted()) {
      return;
    }
    this.editingItem.set(item);
    this.itemDialogVisible.set(true);
  }

  async onSaveItem(list: ShoppingListSummary, payload: ShoppingItemPayload): Promise<void> {
    const current = this.editingItem();
    if (!current || this.isCompleted()) {
      return;
    }
    try {
      await this.store.updateItem(list.id, current.id, payload);
      this.itemDialogVisible.set(false);
      this.editingItem.set(null);
      this.toastService.add({
        severity: 'success',
        summary: 'Item atualizado',
        detail: `"${payload.name}" foi salvo.`,
      });
    } catch {
      // Error feedback handled by problemDetailInterceptor
    }
  }

  confirmDeleteItem(list: ShoppingListSummary, item: ShoppingListItem): void {
    this.itemDialogVisible.set(false);
    this.editingItem.set(null);
    this.confirmService.confirm({
      header: 'Excluir item',
      message: `Deseja remover "${item.name}" da lista?`,
      acceptLabel: 'Excluir',
      rejectLabel: 'Cancelar',
      variant: 'destructive',
      accept: () => {
        void this.store
          .deleteItem(list.id, item.id)
          .then(() => {
            this.toastService.add({
              severity: 'success',
              summary: 'Item removido',
              detail: `"${item.name}" foi excluído.`,
            });
          })
          .catch(() => undefined);
      },
    });
  }

  confirmComplete(list: ShoppingListSummary): void {
    const unpurchasedCount = Math.max(0, list.totalItemsCount - list.purchasedItemsCount);
    const message =
      unpurchasedCount >= 1
        ? `Ainda há ${unpurchasedCount} ${unpurchasedCount === 1 ? 'item não comprado' : 'itens não comprados'}. Deseja concluir a lista mesmo assim?`
        : `Deseja concluir a lista "${list.title}"? Ela ficará em modo somente leitura até ser reaberta.`;

    this.confirmService.confirm({
      header: 'Concluir lista',
      message,
      acceptLabel: 'Concluir lista',
      rejectLabel: 'Cancelar',
      variant: 'default',
      accept: () => {
        void this.store
          .completeList(list.id)
          .then(() => {
            this.toastService.add({
              severity: 'success',
              summary: 'Lista concluída',
              detail: `"${list.title}" agora está em modo somente leitura.`,
            });
          })
          .catch(() => undefined);
      },
    });
  }

  onReopenList(list: ShoppingListSummary): void {
    void this.store
      .reopenList(list.id)
      .then(() => {
        this.toastService.add({
          severity: 'success',
          summary: 'Lista reaberta',
          detail: `"${list.title}" voltou para edição.`,
        });
      })
      .catch(() => undefined);
  }

  confirmClearPurchased(list: ShoppingListSummary): void {
    this.confirmService.confirm({
      header: 'Limpar comprados',
      message: `Deseja remover ${list.purchasedItemsCount} ${list.purchasedItemsCount === 1 ? 'item comprado' : 'itens comprados'} desta lista?`,
      acceptLabel: 'Limpar comprados',
      rejectLabel: 'Cancelar',
      variant: 'destructive',
      accept: () => {
        void this.store
          .clearPurchased(list.id)
          .then((res) => {
            this.toastService.add({
              severity: 'success',
              summary: 'Comprados removidos',
              detail: `${res.removedCount} ${res.removedCount === 1 ? 'item removido' : 'itens removidos'}.`,
            });
          })
          .catch(() => undefined);
      },
    });
  }

  confirmUncheckAll(list: ShoppingListSummary): void {
    this.confirmService.confirm({
      header: 'Desmarcar todos',
      message: 'Deseja marcar todos os itens desta lista como não comprados?',
      acceptLabel: 'Desmarcar todos',
      rejectLabel: 'Cancelar',
      variant: 'default',
      accept: () => {
        void this.store
          .uncheckAll(list.id)
          .then((res) => {
            this.toastService.add({
              severity: 'success',
              summary: 'Itens desmarcados',
              detail: `${res.updatedCount} ${res.updatedCount === 1 ? 'item voltou' : 'itens voltaram'} para pendentes.`,
            });
          })
          .catch(() => undefined);
      },
    });
  }

  confirmDeleteList(list: ShoppingListSummary): void {
    this.confirmService.confirm({
      header: 'Excluir lista',
      message: `Deseja excluir "${list.title}" e todos os seus itens? Esta ação não pode ser desfeita.`,
      acceptLabel: 'Excluir',
      rejectLabel: 'Cancelar',
      variant: 'destructive',
      accept: () => {
        void this.store
          .deleteList(list.id)
          .then(async () => {
            this.toastService.add({
              severity: 'success',
              summary: 'Lista excluída',
              detail: `"${list.title}" foi removida.`,
            });
            await this.router.navigate(['/shopping-lists']);
          })
          .catch(() => undefined);
      },
    });
  }
}

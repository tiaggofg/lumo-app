import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  ConfirmEstimatePayload,
  Transaction,
  TransactionPayload,
  TransactionStatus,
  TransactionType,
} from '../../core/models/api.models';
import { TransactionStatusBadgeComponent } from '../../shared/components/transaction-status-badge.component';
import { BrlCurrencyPipe } from '../../shared/pipes/brl-currency.pipe';
import { CompetenceMonthPipe } from '../../shared/pipes/competence-month.pipe';
import {
  ZButtonComponent,
  ZConfirmService,
  ZInputDirective,
  ZSelectComponent,
  ZSkeletonComponent,
  ZToastService,
  ZTooltipDirective,
} from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { BudgetsStoreService } from './budgets-store.service';
import { ConfirmEstimateDialogComponent } from './confirm-estimate-dialog.component';
import { TransactionFormDrawerComponent } from './transaction-form-drawer.component';

@Component({
  selector: 'app-budget-detail-page',
  standalone: true,
  imports: [
    DatePipe,
    FormsModule,
    RouterLink,
    ZButtonComponent,
    ZInputDirective,
    ZSelectComponent,
    ZSkeletonComponent,
    ZTooltipDirective,
    BrlCurrencyPipe,
    CompetenceMonthPipe,
    TransactionStatusBadgeComponent,
    ConfirmEstimateDialogComponent,
    TransactionFormDrawerComponent,
  ],
  template: `
    <div class="space-y-4 sm:space-y-6">
      <!-- Top bar -->
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 sm:gap-4">
        <div
          data-testid="budget-title-row"
          class="flex items-center gap-3"
        >
          <div class="min-w-0">
            <a
              routerLink="/budgets"
              data-testid="budget-back-btn"
              aria-label="Voltar para orçamentos"
              class="inline-flex items-center gap-1.5 -ml-1 px-1 py-0.5 rounded-md text-xs font-semibold uppercase tracking-wider text-indigo-600 dark:text-indigo-400 hover:text-indigo-700 dark:hover:text-indigo-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 transition-colors"
            >
              <i class="pi pi-arrow-left text-[11px]" aria-hidden="true"></i>
              <span>Orçamentos</span>
            </a>
            @if (isInitialLoading()) {
              <z-skeleton data-testid="budget-title-skeleton" styleClass="h-8 w-44 mt-1" />
            } @else {
              <h1 class="text-2xl sm:text-3xl font-extrabold tracking-tight" data-testid="budget-detail-title">
                @if (matchedDetail(); as d) {
                  {{ d.competenceMonth | competenceMonth }}
                } @else {
                  Orçamento
                }
              </h1>
            }
          </div>
        </div>

        <div
          data-testid="budget-header-actions"
          class="flex items-center gap-2 sm:gap-3"
        >
          @if (matchedDetail(); as d) {
            <a
              [routerLink]="['/dashboard']"
              [queryParams]="{ budgetId: d.id }"
              data-testid="open-dashboard-charts-btn"
              class="flex-1 sm:flex-none inline-flex items-center justify-center gap-2 px-3 sm:px-4 py-2.5 rounded-xl border border-indigo-200 dark:border-indigo-800/70 bg-indigo-50/70 dark:bg-indigo-950/50 text-indigo-700 dark:text-indigo-300 hover:bg-indigo-100 dark:hover:bg-indigo-900/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 text-sm sm:text-[15px] font-semibold transition-colors whitespace-nowrap"
            >
              <i class="pi pi-chart-pie text-sm" aria-hidden="true"></i>
              <span class="sm:hidden">Gráficos</span>
              <span class="hidden sm:inline">Ver gráficos</span>
            </a>
          }
          <z-button
            icon="pi pi-plus"
            class="flex-1 sm:flex-none sm:w-auto"
            styleClass="w-full sm:w-auto text-sm sm:text-[15px] whitespace-nowrap"
            data-testid="new-transaction-btn"
            (buttonClick)="openCreateDrawer()"
          >
            <span class="sm:hidden">Novo</span>
            <span class="hidden sm:inline">Novo Lançamento</span>
          </z-button>
        </div>
      </div>

      <!-- Summary Cards / Skeleton -->
      @if (isInitialLoading()) {
        <div data-testid="budget-kpi-skeleton" aria-busy="true">
          <!-- Mobile 2x2 Cartesian KPI Skeleton (< md) -->
          <div class="md:hidden rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-700/70 shadow-sm dark:ring-1 dark:ring-white/5 grid grid-cols-2 overflow-hidden">
            <div class="p-3 space-y-2 border-r border-b border-slate-100 dark:border-slate-700/60">
              <div class="flex items-center justify-between gap-1">
                <z-skeleton styleClass="h-3 w-16" />
                <z-skeleton styleClass="h-5 w-5 rounded-md" />
              </div>
              <z-skeleton styleClass="h-5 w-24" />
              <z-skeleton styleClass="h-3 w-20" />
            </div>
            <div class="p-3 space-y-2 border-b border-slate-100 dark:border-slate-700/60">
              <div class="flex items-center justify-between gap-1">
                <z-skeleton styleClass="h-3 w-16" />
                <z-skeleton styleClass="h-5 w-5 rounded-md" />
              </div>
              <z-skeleton styleClass="h-5 w-24" />
              <z-skeleton styleClass="h-3 w-20" />
            </div>
            <div class="p-3 space-y-2 border-r border-slate-100 dark:border-slate-700/60">
              <div class="flex items-center justify-between gap-1">
                <z-skeleton styleClass="h-3 w-14" />
                <z-skeleton styleClass="h-5 w-5 rounded-md" />
              </div>
              <z-skeleton styleClass="h-5 w-24" />
              <z-skeleton styleClass="h-3 w-20" />
            </div>
            <div class="p-3 space-y-2">
              <div class="flex items-center justify-between gap-1">
                <z-skeleton styleClass="h-3 w-16" />
                <z-skeleton styleClass="h-5 w-5 rounded-md" />
              </div>
              <z-skeleton styleClass="h-5 w-20" />
              <z-skeleton shape="pill" styleClass="h-1.5 w-full" />
            </div>
          </div>

          <!-- Desktop 3-Card KPI Skeleton (>= md) -->
          <div class="hidden md:grid md:grid-cols-3 gap-4 items-stretch">
            @for (card of [1, 2, 3]; track card) {
              <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 space-y-2.5 shadow-sm">
                <div class="flex items-center justify-between">
                  <z-skeleton styleClass="h-3 w-20" />
                  <z-skeleton styleClass="h-7 w-7 rounded-lg" />
                </div>
                <div class="space-y-1.5">
                  <z-skeleton styleClass="h-3 w-14" />
                  <z-skeleton styleClass="h-7 w-32" />
                </div>
                <div class="pt-2.5 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
                  <z-skeleton styleClass="h-3 w-14" />
                  <z-skeleton styleClass="h-3 w-16" />
                </div>
              </div>
            }
          </div>
        </div>
      } @else if (matchedDetail(); as d) {
        <!-- Mobile 2x2 Cartesian KPI Card (< md) -->
        <div
          class="md:hidden rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-700/70 shadow-sm dark:ring-1 dark:ring-white/5 grid grid-cols-2 overflow-hidden"
          data-testid="budget-summary-mobile-grid"
        >
          <!-- Quadrant 1: Receitas -->
          <div
            class="p-3 flex flex-col justify-between min-w-0 border-r border-b border-slate-100 dark:border-slate-700/60"
            data-testid="mobile-kpi-card-income"
          >
            <div class="flex items-center justify-between gap-1">
              <span class="text-[11px] font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 truncate">
                RECEITAS
              </span>
              <span class="w-5 h-5 rounded-md bg-sky-50 dark:bg-sky-950/60 text-sky-600 dark:text-sky-400 inline-flex items-center justify-center shrink-0">
                <i class="pi pi-arrow-down-left text-[10px]" aria-hidden="true"></i>
              </span>
            </div>
            <div
              class="text-[15px] sm:text-base font-extrabold leading-tight text-sky-600 dark:text-sky-400 tabular-nums break-words mt-1"
              data-testid="mobile-summary-planned-income"
            >
              {{ d.summary.plannedIncome | brlCurrency }}
            </div>
            <div class="mt-1 flex items-center justify-between gap-1 text-[11px] leading-tight text-slate-500 dark:text-slate-400">
              <span>Recebido</span>
              <span class="font-semibold text-slate-700 dark:text-slate-200 tabular-nums truncate" data-testid="mobile-summary-realized-income">
                {{ d.summary.realizedIncome | brlCurrency }}
              </span>
            </div>
          </div>

          <!-- Quadrant 2: Despesas -->
          <div
            class="p-3 flex flex-col justify-between min-w-0 border-b border-slate-100 dark:border-slate-700/60"
            data-testid="mobile-kpi-card-expense"
          >
            <div class="flex items-center justify-between gap-1">
              <span class="text-[11px] font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 truncate">
                DESPESAS
              </span>
              <span class="w-5 h-5 rounded-md bg-rose-50 dark:bg-rose-950/60 text-rose-600 dark:text-rose-400 inline-flex items-center justify-center shrink-0">
                <i class="pi pi-arrow-up-right text-[10px]" aria-hidden="true"></i>
              </span>
            </div>
            <div
              class="text-[15px] sm:text-base font-extrabold leading-tight text-rose-600 dark:text-rose-400 tabular-nums break-words mt-1"
              data-testid="mobile-summary-planned-expense"
            >
              {{ d.summary.plannedExpense | brlCurrency }}
            </div>
            <div class="mt-1 flex items-center justify-between gap-1 text-[11px] leading-tight text-slate-500 dark:text-slate-400">
              <span>Pago</span>
              <span class="font-semibold text-slate-700 dark:text-slate-200 tabular-nums truncate" data-testid="mobile-summary-realized-expense">
                {{ d.summary.realizedExpense | brlCurrency }}
              </span>
            </div>
          </div>

          <!-- Quadrant 3: Saldo -->
          <div
            class="p-3 flex flex-col justify-between min-w-0 border-r border-slate-100 dark:border-slate-700/60"
            data-testid="mobile-kpi-card-balance"
          >
            <div class="flex items-center justify-between gap-1">
              <div class="flex items-center gap-0.5 min-w-0">
                <span class="text-[11px] font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 truncate">
                  SALDO
                </span>
                <button
                  type="button"
                  data-testid="mobile-kpi-planned-info-balance"
                  [zTooltip]="plannedAmountTooltip"
                  tooltipPosition="top"
                  aria-label="Sobre o saldo previsto"
                  class="inline-flex items-center justify-center min-w-6 min-h-6 -my-1 rounded-full text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 shrink-0 cursor-pointer"
                >
                  <i class="pi pi-info-circle text-[11px]" aria-hidden="true"></i>
                </button>
              </div>
              <span class="w-5 h-5 rounded-md bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 inline-flex items-center justify-center shrink-0">
                <i class="pi pi-chart-line text-[10px]" aria-hidden="true"></i>
              </span>
            </div>
            <div
              class="text-[15px] sm:text-base font-extrabold leading-tight tabular-nums break-words mt-1"
              [class]="d.summary.plannedBalance >= 0 ? 'text-sky-600 dark:text-sky-400' : 'text-rose-600 dark:text-rose-400'"
              data-testid="mobile-summary-planned-balance"
            >
              {{ d.summary.plannedBalance | brlCurrency }}
            </div>
            <div class="mt-1 flex items-center justify-between gap-1 text-[11px] leading-tight text-slate-500 dark:text-slate-400">
              <span>Realizado</span>
              <span class="font-semibold text-slate-700 dark:text-slate-200 tabular-nums truncate" data-testid="mobile-summary-realized-balance">
                {{ d.summary.realizedBalance | brlCurrency }}
              </span>
            </div>
          </div>

          <!-- Quadrant 4: Quitação / % Pago -->
          <div
            class="p-3 flex flex-col justify-between min-w-0"
            data-testid="mobile-kpi-card-progress"
          >
            <div class="flex items-center justify-between gap-1">
              <span class="text-[11px] font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 truncate">
                QUITAÇÃO
              </span>
              <span class="w-5 h-5 rounded-md bg-sky-50 dark:bg-sky-950/60 text-sky-600 dark:text-sky-400 inline-flex items-center justify-center shrink-0">
                <i class="pi pi-check-circle text-[10px]" aria-hidden="true"></i>
              </span>
            </div>
            <div class="mt-1 space-y-1" data-testid="mobile-expense-paid-progress">
              <div class="text-[15px] sm:text-base font-extrabold leading-tight text-sky-600 dark:text-sky-400">
                <span class="tabular-nums">{{ expensePaidPercent() }}%</span>{{ ' ' }}<span class="text-xs font-semibold">pago</span>
              </div>
              <div class="h-1.5 w-full rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                <div
                  class="h-full rounded-full bg-sky-500 transition-[width] duration-300"
                  [style.width.%]="expensePaidPercent()"
                ></div>
              </div>
            </div>
            <div class="mt-1 flex items-center justify-between gap-1 text-[11px] leading-tight text-slate-500 dark:text-slate-400">
              <span>Restante</span>
              <span
                class="font-semibold text-slate-700 dark:text-slate-200 tabular-nums truncate"
                data-testid="mobile-summary-remaining-expense"
              >
                {{ remainingExpense() | brlCurrency }}
              </span>
            </div>
          </div>
        </div>

        <!-- Desktop 3-Column Compact KPI Cards (>= md) -->
        <div class="hidden md:grid md:grid-cols-3 gap-4 items-stretch" data-testid="budget-summary-cards">
          <!-- Receitas -->
          <div class="h-full flex flex-col gap-2.5 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm">
            <div class="space-y-1.5">
              <div class="flex items-center justify-between text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400">
                <span>RECEITAS</span>
                <span class="w-7 h-7 rounded-lg bg-sky-50 dark:bg-sky-950/60 text-sky-600 dark:text-sky-400 inline-flex items-center justify-center">
                  <i class="pi pi-arrow-down-left text-xs" aria-hidden="true"></i>
                </span>
              </div>
              <div class="space-y-0.5">
                <div class="flex items-center gap-1.5 text-xs font-medium text-slate-500 dark:text-slate-400">
                  <span>Previsto</span>
                  <button
                    type="button"
                    data-testid="budget-kpi-planned-info-income"
                    [zTooltip]="plannedAmountTooltip"
                    tooltipPosition="top"
                    aria-label="Sobre o valor previsto de receitas"
                    class="inline-flex items-center justify-center w-6 h-6 -m-1 rounded-full text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 transition-colors cursor-pointer"
                  >
                    <i class="pi pi-info-circle text-xs" aria-hidden="true"></i>
                  </button>
                </div>
                <div class="text-2xl font-extrabold leading-tight text-sky-600 dark:text-sky-400 tabular-nums" data-testid="summary-planned-income">
                  {{ d.summary.plannedIncome | brlCurrency }}
                </div>
              </div>
            </div>
            <div
              class="mt-auto text-xs sm:text-sm text-slate-500 dark:text-slate-400 flex items-center justify-between gap-2 pt-2.5 border-t border-slate-100 dark:border-slate-800/80"
              data-testid="kpi-footer-income"
            >
              <span>Recebido</span>
              <span class="font-semibold text-slate-800 dark:text-slate-200 tabular-nums" data-testid="summary-realized-income">
                {{ d.summary.realizedIncome | brlCurrency }}
              </span>
            </div>
          </div>

          <!-- Despesas -->
          <div class="h-full flex flex-col gap-2.5 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm">
            <div class="space-y-1.5">
              <div class="flex items-center justify-between text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400">
                <span>DESPESAS</span>
                <span class="w-7 h-7 rounded-lg bg-rose-50 dark:bg-rose-950/60 text-rose-600 dark:text-rose-400 inline-flex items-center justify-center">
                  <i class="pi pi-arrow-up-right text-xs" aria-hidden="true"></i>
                </span>
              </div>
              <div class="space-y-0.5">
                <div class="flex items-center gap-1.5 text-xs font-medium text-slate-500 dark:text-slate-400">
                  <span>Previsto</span>
                  <button
                    type="button"
                    data-testid="budget-kpi-planned-info-expense"
                    [zTooltip]="plannedAmountTooltip"
                    tooltipPosition="top"
                    aria-label="Sobre o valor previsto de despesas"
                    class="inline-flex items-center justify-center w-6 h-6 -m-1 rounded-full text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 transition-colors cursor-pointer"
                  >
                    <i class="pi pi-info-circle text-xs" aria-hidden="true"></i>
                  </button>
                </div>
                <div class="text-2xl font-extrabold leading-tight text-rose-600 dark:text-rose-400 tabular-nums" data-testid="summary-planned-expense">
                  {{ d.summary.plannedExpense | brlCurrency }}
                </div>
              </div>
              <div class="pt-0.5 flex items-center gap-2" data-testid="expense-paid-progress">
                <div class="h-1.5 flex-1 rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                  <div
                    class="h-full rounded-full bg-sky-500 transition-[width] duration-300"
                    [style.width.%]="expensePaidPercent()"
                  ></div>
                </div>
                <span class="text-[11px] font-medium text-slate-500 dark:text-slate-400 shrink-0 whitespace-nowrap">
                  <span class="tabular-nums">{{ expensePaidPercent() }}%</span> pago
                </span>
              </div>
            </div>
            <div
              class="mt-auto text-xs sm:text-sm text-slate-500 dark:text-slate-400 flex items-center justify-between gap-2 pt-2.5 border-t border-slate-100 dark:border-slate-800/80"
              data-testid="kpi-footer-expense"
            >
              <span>Pago</span>
              <span class="font-semibold text-slate-800 dark:text-slate-200 tabular-nums" data-testid="summary-realized-expense">
                {{ d.summary.realizedExpense | brlCurrency }}
              </span>
            </div>
          </div>

          <!-- Saldo -->
          <div class="h-full flex flex-col gap-2.5 rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 shadow-sm">
            <div class="space-y-1.5">
              <div class="flex items-center justify-between text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400">
                <span>SALDO DO MÊS</span>
                <span class="w-7 h-7 rounded-lg bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 inline-flex items-center justify-center">
                  <i class="pi pi-chart-line text-xs" aria-hidden="true"></i>
                </span>
              </div>
              <div class="space-y-0.5">
                <div class="flex items-center gap-1.5 text-xs font-medium text-slate-500 dark:text-slate-400">
                  <span>Previsto</span>
                  <button
                    type="button"
                    data-testid="budget-kpi-planned-info-balance"
                    [zTooltip]="plannedAmountTooltip"
                    tooltipPosition="top"
                    aria-label="Sobre o saldo previsto"
                    class="inline-flex items-center justify-center w-6 h-6 -m-1 rounded-full text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40 transition-colors cursor-pointer"
                  >
                    <i class="pi pi-info-circle text-xs" aria-hidden="true"></i>
                  </button>
                </div>
                <div
                  class="text-2xl font-extrabold leading-tight tabular-nums"
                  [class]="d.summary.plannedBalance >= 0 ? 'text-sky-600 dark:text-sky-400' : 'text-rose-600 dark:text-rose-400'"
                  data-testid="summary-planned-balance"
                >
                  {{ d.summary.plannedBalance | brlCurrency }}
                </div>
              </div>
            </div>
            <div
              class="mt-auto text-xs sm:text-sm text-slate-500 dark:text-slate-400 flex items-center justify-between gap-2 pt-2.5 border-t border-slate-100 dark:border-slate-800/80"
              data-testid="kpi-footer-balance"
            >
              <span>Saldo Realizado</span>
              <span class="font-semibold text-slate-800 dark:text-slate-200 tabular-nums" data-testid="summary-realized-balance">
                {{ d.summary.realizedBalance | brlCurrency }}
              </span>
            </div>
          </div>
        </div>
      }

      <!-- Tabs & Filters -->
      <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-3 sm:p-5 space-y-2.5 sm:space-y-4 shadow-sm">
        <div
          role="tablist"
          aria-label="Filtrar lançamentos por tipo"
          class="flex flex-wrap items-center gap-2 border-b border-slate-100 dark:border-slate-800 pb-2.5 sm:pb-3"
        >
          @for (tab of typeTabs; track tab.label) {
            <button
              type="button"
              role="tab"
              [attr.aria-selected]="store.filters().type === tab.value"
              [attr.data-testid]="'tab-type-' + (tab.value || 'ALL')"
              (click)="setTypeTab(tab.value)"
              [class]="
                store.filters().type === tab.value
                  ? 'bg-indigo-600 text-white font-semibold shadow-xs'
                  : 'text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 font-medium'
              "
              class="px-3.5 sm:px-4 py-2 rounded-xl text-sm sm:text-[15px] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 transition-colors cursor-pointer"
            >
              {{ tab.label }}
            </button>
          }
        </div>

        <div
          data-testid="budget-filters-grid"
          [class]="
            showOriginColumn()
              ? 'space-y-3 lg:space-y-0 lg:grid lg:gap-2.5 lg:grid-cols-[minmax(190px,1.5fr)_repeat(4,minmax(0,1fr))_auto]'
              : 'space-y-3 lg:space-y-0 lg:grid lg:gap-2.5 lg:grid-cols-[minmax(200px,1.5fr)_repeat(3,minmax(0,1fr))_auto]'
          "
        >
          <div class="flex items-center gap-2 lg:contents">
            <input
              zInput
              name="transaction-search"
              autocomplete="off"
              aria-label="Buscar lançamento por descrição ou observação"
              data-testid="filter-search"
              class="flex-1 min-w-0 lg:w-full"
              [ngModel]="store.filters().search"
              (ngModelChange)="onFilterChange({ search: $event })"
              placeholder="Buscar lançamento…"
            />

            <button
              type="button"
              data-testid="budget-filters-toggle"
              aria-controls="budget-advanced-filters"
              [attr.aria-expanded]="mobileFiltersOpen()"
              (click)="toggleMobileFilters()"
              [class]="
                mobileFiltersOpen() || activeAdvancedFiltersCount() > 0
                  ? 'border-indigo-300 dark:border-indigo-700 bg-indigo-50/80 dark:bg-indigo-950/50 text-indigo-700 dark:text-indigo-300'
                  : 'border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800'
              "
              class="lg:hidden inline-flex items-center justify-center gap-1.5 h-10 px-3 rounded-xl border text-sm font-semibold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 transition-colors shrink-0 whitespace-nowrap cursor-pointer"
            >
              <i class="pi pi-sliders-h text-xs" aria-hidden="true"></i>
              <span>Filtros</span>
              @if (activeAdvancedFiltersCount() > 0) {
                <span
                  data-testid="budget-filters-badge"
                  class="inline-flex items-center justify-center min-w-5 h-5 px-1.5 rounded-full bg-indigo-600 text-white text-[11px] font-bold tabular-nums"
                >
                  {{ activeAdvancedFiltersCount() }}
                </span>
              }
            </button>
          </div>

          <div
            id="budget-advanced-filters"
            data-testid="budget-advanced-filters"
            [class]="mobileFiltersOpen() ? 'grid grid-cols-2 gap-3 lg:contents' : 'hidden lg:contents'"
          >
            <z-select
              inputId="filter-status"
              [ngModel]="store.filters().status"
              (ngModelChange)="onFilterChange({ status: $event })"
              [options]="statusFilterOptions"
              optionLabel="label"
              optionValue="value"
              placeholder="Status"
              [showClear]="true"
              styleClass="w-full"
            />

            <z-select
              inputId="filter-category"
              [ngModel]="store.filters().categoryId"
              (ngModelChange)="onFilterChange({ categoryId: $event })"
              [options]="filteredCategoryOptions()"
              optionLabel="name"
              optionValue="id"
              placeholder="Categoria"
              [showClear]="true"
              [searchable]="true"
              searchPlaceholder="Buscar categoria…"
              styleClass="w-full"
            />

            <z-select
              inputId="filter-beneficiary"
              [ngModel]="store.filters().beneficiaryId"
              (ngModelChange)="onFilterChange({ beneficiaryId: $event })"
              [options]="catalogStore.beneficiaries()"
              optionLabel="name"
              optionValue="id"
              placeholder="Beneficiário"
              [showClear]="true"
              [searchable]="true"
              searchPlaceholder="Buscar beneficiário…"
              styleClass="w-full"
            />

            @if (showOriginColumn()) {
              <z-select
                inputId="filter-origin"
                data-testid="filter-origin"
                [ngModel]="store.filters().originId"
                (ngModelChange)="onFilterChange({ originId: $event })"
                [options]="catalogStore.beneficiaries()"
                optionLabel="name"
                optionValue="id"
                placeholder="Origem"
                [showClear]="true"
                [searchable]="true"
                searchPlaceholder="Buscar origem…"
                styleClass="w-full"
              />
            }

            <z-button
              label="Limpar filtros"
              icon="pi pi-filter-slash"
              variant="outline"
              [class]="showOriginColumn() ? 'col-span-2 lg:col-span-1 block' : 'block'"
              styleClass="w-full lg:w-auto whitespace-nowrap"
              (buttonClick)="clearFilters()"
            />
          </div>
        </div>
      </div>

      <!-- Transactions List -->
      @if (isTransactionsLoading()) {
        <div data-testid="budget-transactions-skeleton" aria-busy="true">
          <!-- Desktop Table Skeleton (>= 1024px) -->
          <div class="hidden lg:block rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 overflow-hidden shadow-sm">
            <div class="h-12 bg-slate-100/80 dark:bg-slate-800/60 border-b border-slate-200 dark:border-slate-800 px-5 flex items-center gap-6">
              <z-skeleton styleClass="h-3.5 w-16" />
              <z-skeleton styleClass="h-3.5 w-36" />
              <z-skeleton styleClass="h-3.5 w-24" />
              <z-skeleton styleClass="h-3.5 w-24" />
              <z-skeleton styleClass="h-3.5 w-20 ml-auto" />
            </div>
            <div class="divide-y divide-slate-100 dark:divide-slate-800">
              @for (row of [1, 2, 3, 4, 5]; track row) {
                <div class="px-5 py-4 flex items-center gap-6">
                  <z-skeleton shape="pill" styleClass="h-6 w-20 shrink-0" />
                  <z-skeleton styleClass="h-4 w-48" />
                  <z-skeleton styleClass="h-6 w-24 rounded-lg" />
                  <z-skeleton styleClass="h-4 w-20" />
                  <z-skeleton styleClass="h-4 w-24 ml-auto" />
                </div>
              }
            </div>
          </div>

          <!-- Mobile Card Skeletons (< 1024px) -->
          <div class="lg:hidden space-y-3">
            @for (card of [1, 2, 3, 4]; track card) {
              <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-4 space-y-3 shadow-sm">
                <div class="flex items-start justify-between gap-3">
                  <div class="space-y-2 flex-1 min-w-0">
                    <z-skeleton styleClass="h-4 w-40" />
                    <div class="flex items-center gap-1.5">
                      <z-skeleton styleClass="h-5 w-20 rounded-md" />
                      <z-skeleton styleClass="h-5 w-16 rounded-md" />
                    </div>
                  </div>
                  <z-skeleton styleClass="h-5 w-20 shrink-0" />
                </div>
                <div class="pt-2 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
                  <z-skeleton shape="pill" styleClass="h-6 w-20" />
                  <div class="flex items-center gap-2">
                    <z-skeleton styleClass="h-8 w-8 rounded-lg" />
                    <z-skeleton styleClass="h-8 w-8 rounded-lg" />
                  </div>
                </div>
              </div>
            }
          </div>
        </div>
      } @else if (store.transactions().length === 0) {
        <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-12 text-center text-base text-slate-500 dark:text-slate-400 shadow-sm">
          Nenhum lançamento encontrado para os filtros selecionados.
        </div>
      } @else {
        <!-- Desktop Table (>= 1024px) -->
        <div class="hidden lg:block rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 overflow-x-auto shadow-sm">
          <table class="w-full text-sm text-left" data-testid="transactions-table">
            <thead class="text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 bg-slate-100/80 dark:bg-slate-800/60 border-b border-slate-200 dark:border-slate-800">
              <tr>
                <th class="pl-4 pr-2 xl:pr-3 py-3.5">
                  <span
                    class="inline-flex items-center gap-1.5 cursor-help"
                    zTooltip="Clique no status de qualquer lançamento para alternar entre Pendente e Pago/Recebido"
                    tooltipPosition="top"
                    data-testid="status-column-header"
                  >
                    <span>Status</span>
                    <i class="pi pi-info-circle text-indigo-500 text-xs" aria-hidden="true"></i>
                  </span>
                </th>
                <th class="px-3 xl:px-3.5 py-3.5">Descrição</th>
                <th class="px-3 xl:px-3.5 py-3.5" data-testid="category-column-header">Categoria</th>
                <th class="px-3 xl:px-3.5 py-3.5" data-testid="beneficiary-column-header">Beneficiário</th>
                @if (showOriginColumn()) {
                  <th class="px-3 xl:px-3.5 py-3.5" data-testid="origin-column-header">Origem</th>
                }
                <th class="px-3 xl:px-3.5 py-3.5">Vencimento</th>
                <th class="px-3 xl:px-3.5 py-3.5 text-right">Valor</th>
                <th class="pl-2.5 pr-4 xl:pl-3 py-3.5 text-right">Ações</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100 dark:divide-slate-800">
              @for (group of visibleTransactionGroups(); track group.type) {
                @if (group.showHeader) {
                  <tr
                    [attr.data-testid]="'txn-group-header-' + group.type"
                    class="bg-slate-50/90 dark:bg-slate-800/50"
                  >
                    <td [attr.colspan]="showOriginColumn() ? 8 : 7" class="px-4 py-2">
                      <div class="flex items-center justify-between gap-3">
                        <div class="inline-flex items-center gap-2">
                          <span
                            class="w-2 h-2 rounded-full"
                            [class]="group.type === 'INCOME' ? 'bg-sky-500' : 'bg-rose-500'"
                            aria-hidden="true"
                          ></span>
                          <span class="text-xs font-bold uppercase tracking-wider text-slate-600 dark:text-slate-300">
                            {{ group.label }}
                          </span>
                          <span class="text-xs font-medium text-slate-400 dark:text-slate-500">
                            (<span class="tabular-nums">{{ group.items.length }}</span>)
                          </span>
                        </div>
                        <span
                          class="text-xs font-bold tabular-nums"
                          [class]="group.type === 'INCOME' ? 'text-sky-600 dark:text-sky-400' : 'text-rose-600 dark:text-rose-400'"
                        >
                          {{ group.subtotal | brlCurrency }}
                        </span>
                      </div>
                    </td>
                  </tr>
                }
                @for (txn of group.items; track txn.id) {
                  <tr class="hover:bg-slate-50/70 dark:hover:bg-slate-800/40 transition-colors" [attr.data-testid]="'txn-row-' + txn.description">
                    <td class="pl-4 pr-2 xl:pr-3 py-3.5 whitespace-nowrap">
                      <button
                        type="button"
                        [attr.data-testid]="'toggle-status-' + txn.description"
                        [attr.aria-label]="statusAriaLabel(txn)"
                        (click)="toggleSettle(txn)"
                        class="cursor-pointer rounded-full transition-transform active:scale-95 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50"
                        [zTooltip]="statusTooltip(txn)"
                        tooltipPosition="top"
                        [title]="statusTooltip(txn)"
                      >
                        <app-transaction-status-badge [status]="txn.status" [type]="txn.type" [interactive]="true" />
                      </button>
                    </td>
                    <td class="px-3 xl:px-3.5 py-3.5 min-w-[160px] max-w-[240px]">
                      <div class="flex flex-wrap items-center gap-1.5 font-semibold text-slate-900 dark:text-slate-100">
                        <span class="break-words">{{ txn.description }}</span>
                        @if (txn.sourceRecurringTransactionId) {
                          <span
                            class="inline-flex items-center px-1.5 py-0.5 rounded-md bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-300 text-xs font-semibold"
                            title="Originado de recorrência"
                            aria-label="Originado de recorrência"
                          >
                            ↻
                          </span>
                        }
                        @if (txn.installmentCurrent && txn.installmentTotal) {
                          <span class="inline-flex items-center px-1.5 py-0.5 rounded-md bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 text-xs font-medium tabular-nums">
                            {{ txn.installmentCurrent }}/{{ txn.installmentTotal }}
                          </span>
                        }
                        @if (txn.status === 'ESTIMATED') {
                          <button
                            type="button"
                            [attr.data-testid]="'confirm-estimate-btn-' + txn.description"
                            (click)="openConfirmEstimate(txn)"
                            class="px-2 py-0.5 rounded-lg bg-amber-500/15 text-amber-700 dark:text-amber-300 hover:bg-amber-500/25 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-500/50 text-xs font-semibold cursor-pointer"
                          >
                            Confirmar valor
                          </button>
                        }
                      </div>
                      @if (txn.notes) {
                        <p class="text-xs text-slate-500 dark:text-slate-400 mt-0.5 truncate max-w-[220px]">{{ txn.notes }}</p>
                      }
                    </td>
                    <td class="px-3 xl:px-3.5 py-3.5">
                      @if (txn.categoryName) {
                        <span class="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-lg bg-slate-100 dark:bg-slate-800 text-xs font-medium whitespace-nowrap">
                          <span
                            class="w-2 h-2 rounded-full shrink-0"
                            [style.background-color]="txn.categoryColor || '#4F46E5'"
                          ></span>
                          {{ txn.categoryName }}
                        </span>
                      } @else {
                        <span class="text-xs text-slate-400">Sem categoria</span>
                      }
                    </td>
                    <td class="px-3 xl:px-3.5 py-3.5 text-[13px] text-slate-700 dark:text-slate-200 font-medium whitespace-nowrap" data-testid="txn-beneficiary-cell">
                      {{ txn.beneficiaryName || '—' }}
                    </td>
                    @if (showOriginColumn()) {
                      <td class="px-3 xl:px-3.5 py-3.5 text-xs whitespace-nowrap" data-testid="txn-origin-cell">
                        @if (txn.type === 'INCOME' && txn.originName) {
                          <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-lg bg-sky-50 dark:bg-sky-950/50 text-sky-700 dark:text-sky-300 font-medium">
                            <i class="pi pi-arrow-down-left text-[10px]" aria-hidden="true"></i>
                            {{ txn.originName }}
                          </span>
                        } @else {
                          <span class="text-slate-400">—</span>
                        }
                      </td>
                    }
                    <td class="px-3 xl:px-3.5 py-3.5 text-[13px] text-slate-600 dark:text-slate-300 tabular-nums whitespace-nowrap">
                      {{ txn.dueDate ? (txn.dueDate | date: 'dd/MM/yyyy') : '—' }}
                    </td>
                    <td
                      class="px-3 xl:px-3.5 py-3.5 text-right font-bold tabular-nums whitespace-nowrap text-sm"
                      [class]="txn.type === 'INCOME' ? 'text-sky-600 dark:text-sky-400' : 'text-slate-900 dark:text-slate-100'"
                    >
                      {{ txn.type === 'INCOME' ? '+ ' : '' }}{{ txn.amount | brlCurrency }}
                    </td>
                    <td class="pl-2.5 pr-4 xl:pl-3 py-3.5 text-right whitespace-nowrap">
                      <button
                        type="button"
                        (click)="openEditDrawer(txn)"
                        class="p-2 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 cursor-pointer"
                        [attr.aria-label]="'Editar ' + txn.description"
                      >
                        <i class="pi pi-pencil text-sm" aria-hidden="true"></i>
                      </button>
                      <button
                        type="button"
                        (click)="confirmDeleteTransaction(txn)"
                        class="p-2 rounded-lg text-rose-500 hover:bg-rose-50 dark:hover:bg-rose-950/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 cursor-pointer"
                        [attr.aria-label]="'Excluir ' + txn.description"
                      >
                        <i class="pi pi-trash text-sm" aria-hidden="true"></i>
                      </button>
                    </td>
                  </tr>
                }
              }
            </tbody>
          </table>
        </div>

        <!-- Mobile Stacked Cards (< 1024px) -->
        <div class="lg:hidden space-y-3" data-testid="transactions-mobile-cards">
          @for (group of visibleTransactionGroups(); track group.type) {
            @if (group.showHeader) {
              <div
                [attr.data-testid]="'mobile-txn-group-header-' + group.type"
                class="flex items-center justify-between gap-2 px-1 pt-1"
              >
                <div class="inline-flex items-center gap-2">
                  <span
                    class="w-2 h-2 rounded-full"
                    [class]="group.type === 'INCOME' ? 'bg-sky-500' : 'bg-rose-500'"
                    aria-hidden="true"
                  ></span>
                  <span class="text-xs font-bold uppercase tracking-wider text-slate-600 dark:text-slate-300">
                    {{ group.label }}
                  </span>
                  <span class="text-xs font-medium text-slate-400 dark:text-slate-500">
                    (<span class="tabular-nums">{{ group.items.length }}</span>)
                  </span>
                </div>
                <span
                  class="text-xs font-bold tabular-nums"
                  [class]="group.type === 'INCOME' ? 'text-sky-600 dark:text-sky-400' : 'text-rose-600 dark:text-rose-400'"
                >
                  {{ group.subtotal | brlCurrency }}
                </span>
              </div>
            }
            @for (txn of group.items; track txn.id) {
              <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-3.5 space-y-2.5 shadow-sm">
                <div class="flex items-start justify-between gap-2">
                  <div class="min-w-0">
                    <div class="flex items-center gap-1.5 font-semibold text-[15px]">
                      <span class="truncate">{{ txn.description }}</span>
                      @if (txn.sourceRecurringTransactionId) {
                        <span
                          class="text-indigo-500 text-xs shrink-0"
                          title="Originado de recorrência"
                          aria-label="Originado de recorrência"
                        >
                          ↻
                        </span>
                      }
                      @if (txn.installmentCurrent && txn.installmentTotal) {
                        <span class="text-xs text-slate-500 tabular-nums shrink-0">
                          ({{ txn.installmentCurrent }}/{{ txn.installmentTotal }})
                        </span>
                      }
                    </div>
                    @if (txn.notes) {
                      <p
                        data-testid="mobile-txn-notes"
                        class="text-xs text-slate-500 dark:text-slate-400 mt-0.5 truncate"
                      >
                        {{ txn.notes }}
                      </p>
                    }
                    <div class="flex flex-wrap items-center gap-1.5 mt-1.5 text-xs">
                      <span class="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 font-medium">
                        @if (txn.categoryName) {
                          <span
                            class="w-2 h-2 rounded-full shrink-0"
                            [style.background-color]="txn.categoryColor || '#4F46E5'"
                            aria-hidden="true"
                          ></span>
                        }
                        {{ txn.categoryName || 'Sem categoria' }}
                      </span>
                      @if (txn.dueDate) {
                        <span
                          data-testid="mobile-txn-due-date"
                          class="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-slate-100/70 dark:bg-slate-800/70 text-slate-600 dark:text-slate-300 font-medium"
                        >
                          <i class="pi pi-calendar text-[10px] text-slate-400" aria-hidden="true"></i>
                          <span class="tabular-nums">{{ txn.dueDate | date: 'dd/MM' }}</span>
                        </span>
                      }
                      @if (txn.beneficiaryName) {
                        <span
                          data-testid="mobile-txn-beneficiary"
                          [attr.title]="'Beneficiário: ' + txn.beneficiaryName"
                          [attr.aria-label]="'Beneficiário: ' + txn.beneficiaryName"
                          class="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-slate-100/70 dark:bg-slate-800/70 text-slate-600 dark:text-slate-300 font-medium"
                        >
                          <i class="pi pi-user text-[10px] text-slate-400" aria-hidden="true"></i>
                          {{ txn.beneficiaryName }}
                        </span>
                      }
                      @if (txn.type === 'INCOME' && txn.originName) {
                        <span
                          data-testid="mobile-txn-origin"
                          class="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-sky-50 dark:bg-sky-950/50 text-sky-700 dark:text-sky-300 font-medium"
                        >
                          <i class="pi pi-arrow-down-left text-[10px]" aria-hidden="true"></i>
                          Origem: {{ txn.originName }}
                        </span>
                      }
                    </div>
                  </div>

                  <div
                    class="font-bold text-base tabular-nums shrink-0"
                    [class]="txn.type === 'INCOME' ? 'text-sky-600 dark:text-sky-400' : ''"
                  >
                    {{ txn.type === 'INCOME' ? '+ ' : '' }}{{ txn.amount | brlCurrency }}
                  </div>
                </div>

                <div class="flex items-center justify-between gap-2 pt-2 border-t border-slate-100 dark:border-slate-800">
                  <div class="flex items-center gap-2">
                    <button
                      type="button"
                      [attr.aria-label]="statusAriaLabel(txn)"
                      (click)="toggleSettle(txn)"
                      class="cursor-pointer rounded-full transition-transform active:scale-95 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50"
                      [zTooltip]="statusTooltip(txn)"
                      tooltipPosition="top"
                    >
                      <app-transaction-status-badge [status]="txn.status" [type]="txn.type" [interactive]="true" />
                    </button>
                    @if (txn.status === 'ESTIMATED') {
                      <button
                        type="button"
                        (click)="openConfirmEstimate(txn)"
                        class="px-2.5 py-1 rounded-lg bg-amber-500/15 text-amber-700 dark:text-amber-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-500/50 text-xs font-semibold cursor-pointer"
                      >
                        Confirmar
                      </button>
                    }
                  </div>

                  <div class="flex items-center gap-1">
                    <button
                      type="button"
                      (click)="openEditDrawer(txn)"
                      class="p-2 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 cursor-pointer"
                      [attr.aria-label]="'Editar ' + txn.description"
                    >
                      <i class="pi pi-pencil text-sm" aria-hidden="true"></i>
                    </button>
                    <button
                      type="button"
                      (click)="confirmDeleteTransaction(txn)"
                      class="p-2 rounded-lg text-rose-500 hover:bg-rose-50 dark:hover:bg-rose-950/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/50 cursor-pointer"
                      [attr.aria-label]="'Excluir ' + txn.description"
                    >
                      <i class="pi pi-trash text-sm" aria-hidden="true"></i>
                    </button>
                  </div>
                </div>
              </div>
            }
          }
        </div>
      }
    </div>

    <app-transaction-form-drawer
      [visible]="drawerVisible()"
      (visibleChange)="drawerVisible.set($event)"
      [transaction]="editingTransaction()"
      (saved)="onTransactionSaved($event)"
    />

    <app-confirm-estimate-dialog
      [visible]="confirmEstimateVisible()"
      (visibleChange)="confirmEstimateVisible.set($event)"
      [transaction]="estimatingTransaction()"
      (confirmed)="onEstimateConfirmed($event)"
    />
  `,
})
export class BudgetDetailPageComponent implements OnInit {
  readonly id = input.required<string>();
  readonly store = inject(BudgetsStoreService);
  readonly catalogStore = inject(CatalogStoreService);
  private readonly confirmService = inject(ZConfirmService);
  private readonly toastService = inject(ZToastService);

  readonly detail = this.store.currentDetail;
  readonly matchedDetail = computed(() => {
    const d = this.detail();
    return d && d.id === this.id() ? d : null;
  });
  readonly isInitialLoading = computed(
    () => this.store.loadingDetail() && this.matchedDetail() === null
  );
  readonly isTransactionsLoading = computed(
    () => this.isInitialLoading() || this.store.loadingTransactions()
  );

  readonly plannedAmountTooltip =
    'Os valores principais correspondem ao previsto do mês (incluindo lançamentos pendentes e estimados) e podem sofrer alterações.';
  readonly drawerVisible = signal(false);
  readonly editingTransaction = signal<Transaction | null>(null);
  readonly confirmEstimateVisible = signal(false);
  readonly estimatingTransaction = signal<Transaction | null>(null);
  readonly mobileFiltersOpen = signal(false);

  readonly typeTabs: { label: string; value: TransactionType | null }[] = [
    { label: 'Todas', value: null },
    { label: 'Receitas', value: 'INCOME' },
    { label: 'Despesas', value: 'EXPENSE' },
  ];

  readonly statusFilterOptions: { label: string; value: TransactionStatus }[] = [
    { label: 'Estimado', value: 'ESTIMATED' },
    { label: 'Pendente', value: 'PENDING' },
    { label: 'Pago / Recebido', value: 'SETTLED' },
  ];

  readonly showOriginColumn = computed(() => this.store.filters().type !== 'EXPENSE');

  readonly visibleTransactionGroups = computed(() => {
    const typeFilter = this.store.filters().type;
    if (typeFilter !== null) {
      const items = this.store.transactions();
      return [
        {
          type: typeFilter,
          label: typeFilter === 'INCOME' ? 'Receitas' : 'Despesas',
          items,
          subtotal: items.reduce((acc, t) => acc + t.amount, 0),
          showHeader: false,
        },
      ];
    }

    const groups: {
      type: TransactionType;
      label: string;
      items: Transaction[];
      subtotal: number;
      showHeader: boolean;
    }[] = [];

    const incomes = this.store.incomes();
    if (incomes.length > 0) {
      groups.push({
        type: 'INCOME',
        label: 'Receitas',
        items: incomes,
        subtotal: incomes.reduce((acc, t) => acc + t.amount, 0),
        showHeader: true,
      });
    }

    const expenses = this.store.expenses();
    if (expenses.length > 0) {
      groups.push({
        type: 'EXPENSE',
        label: 'Despesas',
        items: expenses,
        subtotal: expenses.reduce((acc, t) => acc + t.amount, 0),
        showHeader: true,
      });
    }

    return groups;
  });

  readonly activeAdvancedFiltersCount = computed(() => {
    const f = this.store.filters();
    let count = 0;
    if (f.status) count++;
    if (f.categoryId) count++;
    if (f.beneficiaryId) count++;
    if (this.showOriginColumn() && f.originId) count++;
    return count;
  });

  readonly filteredCategoryOptions = computed(() => {
    const type = this.store.filters().type;
    const categories = this.catalogStore.categories();
    return type ? categories.filter((c) => c.type === type) : categories;
  });

  readonly expensePaidPercent = computed(() => {
    const d = this.matchedDetail();
    if (!d || d.summary.plannedExpense <= 0) return 0;
    return Math.min(100, Math.round((d.summary.realizedExpense / d.summary.plannedExpense) * 100));
  });

  readonly remainingExpense = computed(() => {
    const d = this.matchedDetail();
    if (!d) return 0;
    return Math.max(0, d.summary.plannedExpense - d.summary.realizedExpense);
  });

  constructor() {
    effect(() => {
      const budgetId = this.id();
      untracked(() => {
        void this.store.loadBudgetDetail(budgetId).catch(() => undefined);
      });
    });
  }

  ngOnInit(): void {
    void this.catalogStore.loadAll().catch(() => undefined);
  }

  toggleMobileFilters(): void {
    this.mobileFiltersOpen.update((open) => !open);
  }

  statusTooltip(txn: Transaction): string {
    if (txn.status === 'SETTLED') {
      return 'Clique para reverter para Pendente';
    }
    return txn.type === 'INCOME'
      ? 'Clique para marcar como Recebido'
      : 'Clique para marcar como Pago';
  }

  statusAriaLabel(txn: Transaction): string {
    if (txn.status === 'SETTLED') {
      const current = txn.type === 'INCOME' ? 'Recebido' : 'Pago';
      return `${current} — reverter ${txn.description} para Pendente`;
    }
    const current = txn.status === 'ESTIMATED' ? 'Estimado' : 'Pendente';
    const target = txn.type === 'INCOME' ? 'Recebido' : 'Pago';
    return `${current} — marcar ${txn.description} como ${target}`;
  }

  setTypeTab(type: TransactionType | null): void {
    const updates: Partial<{ type: TransactionType | null; categoryId: string | null; originId: string | null }> = {
      type,
    };
    const currentCategoryId = this.store.filters().categoryId;
    if (type && currentCategoryId) {
      const selected = this.catalogStore.categories().find((c) => c.id === currentCategoryId);
      if (selected && selected.type !== type) {
        updates.categoryId = null;
      }
    }
    if (type === 'EXPENSE' && this.store.filters().originId) {
      updates.originId = null;
    }
    void this.store.updateFilters(this.id(), updates).catch(() => undefined);
  }

  onFilterChange(
    partial: Partial<{ status: unknown; categoryId: unknown; beneficiaryId: unknown; originId: unknown; search: string }>
  ): void {
    void this.store
      .updateFilters(
        this.id(),
        partial as Partial<{
          status: TransactionStatus | null;
          categoryId: string | null;
          beneficiaryId: string | null;
          originId: string | null;
          search: string;
        }>
      )
      .catch(() => undefined);
  }

  clearFilters(): void {
    void this.store.resetFilters(this.id()).catch(() => undefined);
  }

  openCreateDrawer(): void {
    this.editingTransaction.set(null);
    this.drawerVisible.set(true);
  }

  openEditDrawer(txn: Transaction): void {
    this.editingTransaction.set(txn);
    this.drawerVisible.set(true);
  }

  async onTransactionSaved(payload: TransactionPayload): Promise<void> {
    const editing = this.editingTransaction();
    if (editing) {
      await this.store.updateTransaction(this.id(), editing.id, payload);
      this.toastService.add({ severity: 'success', summary: 'Lançamento atualizado' });
    } else {
      await this.store.createTransaction(this.id(), payload);
      this.toastService.add({ severity: 'success', summary: 'Lançamento criado' });
    }
    this.drawerVisible.set(false);
  }

  async toggleSettle(txn: Transaction): Promise<void> {
    const nextStatus: TransactionStatus = txn.status === 'SETTLED' ? 'PENDING' : 'SETTLED';
    await this.store.changeTransactionStatus(this.id(), txn.id, nextStatus);
  }

  openConfirmEstimate(txn: Transaction): void {
    this.estimatingTransaction.set(txn);
    this.confirmEstimateVisible.set(true);
  }

  async onEstimateConfirmed(payload: ConfirmEstimatePayload): Promise<void> {
    const txn = this.estimatingTransaction();
    if (!txn) return;
    await this.store.confirmEstimate(this.id(), txn.id, payload);
    this.confirmEstimateVisible.set(false);
    this.toastService.add({ severity: 'success', summary: 'Valor confirmado' });
  }

  confirmDeleteTransaction(txn: Transaction): void {
    const extra = txn.sourceRecurringTransactionId
      ? ' Como este lançamento veio de uma recorrência, ele não será recriado automaticamente neste mês.'
      : '';
    this.confirmService.confirm({
      header: 'Excluir Lançamento',
      message: `Deseja excluir "${txn.description}"?${extra}`,
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Excluir',
      rejectLabel: 'Cancelar',
      variant: 'destructive',
      accept: () => {
        void this.store.deleteTransaction(this.id(), txn.id).then(() => {
          this.toastService.add({ severity: 'success', summary: 'Lançamento excluído' });
        });
      },
    });
  }
}

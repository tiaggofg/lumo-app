import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ZButtonComponent, ZInputDirective, ZSelectComponent } from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { OpenFinanceStoreService } from './open-finance-store.service';

@Component({
  selector: 'app-open-finance-categories-tab',
  standalone: true,
  imports: [FormsModule, ZButtonComponent, ZInputDirective, ZSelectComponent],
  template: `
    <section class="space-y-5" data-testid="open-finance-categories-tab">
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h2 class="text-lg font-bold text-slate-900 dark:text-slate-100">Mapeamento de Categorias Pluggy</h2>
          <p class="text-sm text-slate-500 dark:text-slate-400">
            Configure qual categoria do Lumo será sugerida automaticamente na Caixa de Entrada para cada categoria vinda da Pluggy.
          </p>
        </div>
        <z-button
          label="Atualizar categorias Pluggy"
          icon="pi pi-refresh"
          variant="outline"
          data-testid="sync-pluggy-categories-btn"
          [loading]="store.loadingCategories()"
          (buttonClick)="store.syncPluggyCategories()"
        />
      </div>

      <div class="max-w-md">
        <input
          zInput
          type="search"
          placeholder="Buscar por nome PT-BR, inglês ou categoria Lumo..."
          data-testid="category-mapping-search-input"
          [ngModel]="search()"
          (ngModelChange)="onSearchChange($event)"
        />
      </div>

      @if (store.loadingCategories() && store.categoryMappings().length === 0) {
        <div class="rounded-2xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-slate-900 p-8 text-center text-slate-500">
          <i class="pi pi-spin pi-spinner text-2xl mb-2" aria-hidden="true"></i>
          <p class="text-sm">Carregando categorias Pluggy...</p>
        </div>
      } @else if (store.categoryMappings().length === 0) {
        <div class="rounded-2xl border border-dashed border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 p-8 text-center text-sm text-slate-500">
          Nenhuma categoria encontrada para o filtro informado.
        </div>
      } @else {
        <div class="rounded-2xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-slate-900 divide-y divide-slate-100 dark:divide-slate-800">
          @for (item of store.categoryMappings(); track item.pluggyCategoryId) {
            <div
              [attr.data-testid]="'category-mapping-row-' + item.pluggyCategoryId"
              class="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <div class="min-w-0">
                <p class="font-semibold text-sm text-slate-900 dark:text-slate-100">
                  {{ item.descriptionTranslated }}
                </p>
                <p class="text-xs text-slate-500 dark:text-slate-400">
                  {{ item.description }} · <span class="font-mono">{{ item.pluggyCategoryId }}</span>
                </p>
              </div>

              <div class="w-full sm:w-72 shrink-0">
                <z-select
                  [options]="lumoCategoryOptions()"
                  [searchable]="true"
                  [showClear]="true"
                  placeholder="Selecionar categoria Lumo"
                  [ngModel]="item.lumoCategoryId"
                  (ngModelChange)="onMappingChange(item.pluggyCategoryId, $event)"
                />
              </div>
            </div>
          }
        </div>
      }
    </section>
  `,
})
export class OpenFinanceCategoriesTabComponent implements OnInit {
  readonly store = inject(OpenFinanceStoreService);
  private readonly catalogStore = inject(CatalogStoreService);

  readonly search = signal('');

  readonly lumoCategoryOptions = computed(() =>
    this.catalogStore
      .categories()
      .filter((c) => c.active)
      .map((c) => ({
        label: `${c.name} (${c.type === 'INCOME' ? 'Receita' : 'Despesa'})`,
        value: c.id,
      }))
  );

  ngOnInit(): void {
    void this.store.loadCategoryMappings();
    if (this.catalogStore.categories().length === 0) {
      void this.catalogStore.loadAll();
    }
  }

  onSearchChange(value: string): void {
    this.search.set(value);
    void this.store.loadCategoryMappings(value);
  }

  onMappingChange(pluggyCategoryId: string, lumoCategoryId: string | null): void {
    if (lumoCategoryId) {
      void this.store.upsertCategoryMapping(pluggyCategoryId, lumoCategoryId);
    } else {
      void this.store.deleteCategoryMapping(pluggyCategoryId);
    }
  }
}

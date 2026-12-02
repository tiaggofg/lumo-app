import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { CategoryMappingView } from './open-finance.models';
import { OpenFinanceCategoriesTabComponent } from './open-finance-categories-tab.component';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('OpenFinanceCategoriesTabComponent', () => {
  const sampleMappings: CategoryMappingView[] = [
    {
      pluggyCategoryId: '10010000',
      description: 'Groceries',
      descriptionTranslated: 'Supermercados',
      parentId: '10000000',
      lumoCategoryId: 'cat-1',
      lumoCategoryName: 'Alimentação',
      lumoCategoryType: 'EXPENSE',
    },
  ];

  let storeMock: Record<string, unknown>;

  beforeEach(() => {
    storeMock = {
      categoryMappings: signal<CategoryMappingView[]>(sampleMappings),
      loadingCategories: signal(false),
      loadCategoryMappings: vi.fn().mockResolvedValue(undefined),
      syncPluggyCategories: vi.fn().mockResolvedValue(undefined),
      upsertCategoryMapping: vi.fn().mockResolvedValue(undefined),
      deleteCategoryMapping: vi.fn().mockResolvedValue(undefined),
    };

    TestBed.configureTestingModule({
      imports: [OpenFinanceCategoriesTabComponent],
      providers: [
        { provide: OpenFinanceStoreService, useValue: storeMock },
        {
          provide: CatalogStoreService,
          useValue: {
            categories: signal([{ id: 'cat-1', name: 'Alimentação', type: 'EXPENSE', active: true }]),
            loadAll: vi.fn().mockResolvedValue(undefined),
          },
        },
      ],
    });
  });

  it('should render Pluggy categories and search input', () => {
    const fixture = TestBed.createComponent(OpenFinanceCategoriesTabComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Supermercados');
    expect(fixture.nativeElement.textContent).toContain('Groceries');
  });

  it('should filter categories on search change', () => {
    const fixture = TestBed.createComponent(OpenFinanceCategoriesTabComponent);
    fixture.detectChanges();

    fixture.componentInstance.onSearchChange('super');
    expect(storeMock['loadCategoryMappings']).toHaveBeenCalledWith('super');
  });

  it('should upsert and delete category mappings', () => {
    const fixture = TestBed.createComponent(OpenFinanceCategoriesTabComponent);
    fixture.detectChanges();

    fixture.componentInstance.onMappingChange('10010000', 'cat-1');
    expect(storeMock['upsertCategoryMapping']).toHaveBeenCalledWith('10010000', 'cat-1');

    fixture.componentInstance.onMappingChange('10010000', null);
    expect(storeMock['deleteCategoryMapping']).toHaveBeenCalledWith('10010000');
  });
});

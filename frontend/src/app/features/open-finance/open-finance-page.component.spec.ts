import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { OpenFinancePageComponent } from './open-finance-page.component';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('OpenFinancePageComponent', () => {
  let pendingCount: ReturnType<typeof signal<number>>;
  let encryptionConfigured: ReturnType<typeof signal<boolean>>;
  let hasConnections: ReturnType<typeof signal<boolean>>;

  beforeEach(() => {
    pendingCount = signal(4);
    encryptionConfigured = signal(true);
    hasConnections = signal(true);

    TestBed.configureTestingModule({
      imports: [OpenFinancePageComponent],
      providers: [
        provideRouter([]),
        {
          provide: OpenFinanceStoreService,
          useValue: {
            loadingOverview: signal(false),
            loadingConnections: signal(false),
            loadingInbox: signal(false),
            loadingCardDetail: signal(false),
            loadingCategories: signal(false),
            syncing: signal(false),
            overviewError: signal(null),
            connectionsError: signal(null),
            inboxError: signal(null),
            cardDetailError: signal(null),
            overview: signal({ hasConnections: true, totalBankBalance: 1000, pendingInboxCount: 4, bankAccounts: [], creditCards: [] }),
            connections: signal([]),
            encryptionConfigured,
            inboxItems: signal([]),
            pendingInboxCount: pendingCount,
            selectedCardDetail: signal(null),
            categoryMappings: signal([]),
            hasConnections,
            loadOverview: vi.fn().mockResolvedValue(undefined),
            loadConnections: vi.fn().mockResolvedValue(undefined),
            loadInbox: vi.fn().mockResolvedValue(undefined),
            loadCategoryMappings: vi.fn().mockResolvedValue(undefined),
            syncAll: vi.fn().mockResolvedValue(undefined),
          },
        },
        {
          provide: CatalogStoreService,
          useValue: {
            categories: signal([]),
            beneficiaries: signal([]),
            loadAll: vi.fn().mockResolvedValue(undefined),
          },
        },
      ],
    });
  });

  it('should render all 4 tabs and display pending badge on Caixa de Entrada', () => {
    const fixture = TestBed.createComponent(OpenFinancePageComponent);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Contas e Cartões');
    expect(text).toContain('Caixa de Entrada');
    expect(text).toContain('Categorias Pluggy');
    expect(text).toContain('Conexões');
    expect(fixture.nativeElement.querySelector('[data-testid="inbox-pending-badge"]')?.textContent).toContain('4');
  });

  it('should hide pending badge when pendingInboxCount is 0', () => {
    pendingCount.set(0);
    const fixture = TestBed.createComponent(OpenFinancePageComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="inbox-pending-badge"]')).toBeNull();
  });

  it('should switch between tabs when selectTab is invoked', () => {
    const fixture = TestBed.createComponent(OpenFinancePageComponent);
    fixture.detectChanges();

    fixture.componentInstance.selectTab('connections');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="open-finance-connections-tab"]')).toBeTruthy();

    fixture.componentInstance.selectTab('inbox');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="open-finance-inbox-tab"]')).toBeTruthy();

    fixture.componentInstance.selectTab('categories');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="open-finance-categories-tab"]')).toBeTruthy();
  });

  it('should show encryption warning banner when encryptionConfigured is false', () => {
    encryptionConfigured.set(false);
    const fixture = TestBed.createComponent(OpenFinancePageComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="encryption-warning-banner"]')).toBeTruthy();
  });
});

import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { OpenFinanceOverviewView } from './open-finance.models';
import { OpenFinanceAccountsTabComponent } from './open-finance-accounts-tab.component';
import { OpenFinanceStoreService } from './open-finance-store.service';

describe('OpenFinanceAccountsTabComponent', () => {
  const sampleOverview: OpenFinanceOverviewView = {
    hasConnections: true,
    totalBankBalance: 3500.5,
    pendingInboxCount: 2,
    bankAccounts: [
      {
        id: 'acc-1',
        bankItemId: 'item-1',
        institutionName: 'Nubank',
        itemStatus: 'UPDATED',
        name: 'Conta Corrente',
        customName: null,
        displayName: 'Conta Corrente',
        accountType: 'BANK',
        subtype: 'CHECKING_ACCOUNT',
        numberMask: '0001',
        currencyCode: 'BRL',
        balance: 3500.5,
        defaultBeneficiaryId: 'ben-1',
        defaultBeneficiaryName: 'Família',
        syncToInbox: true,
        lastSyncedAt: '2026-12-01T12:00:00Z',
      },
    ],
    creditCards: [
      {
        id: 'cc-1',
        bankItemId: 'item-1',
        institutionName: 'Nubank',
        itemStatus: 'UPDATED',
        name: 'Ultravioleta',
        customName: null,
        displayName: 'Ultravioleta',
        numberMask: '4321',
        currencyCode: 'BRL',
        currentBillAmount: 950,
        creditLimit: 10000,
        availableCreditLimit: 9050,
        balanceCloseDate: '2026-12-05',
        balanceDueDate: '2026-12-12',
        defaultBeneficiaryId: 'ben-1',
        defaultBeneficiaryName: 'Família',
        syncToInbox: true,
        lastSyncedAt: '2026-12-01T12:00:00Z',
      },
    ],
  };

  let storeMock: Record<string, unknown>;

  beforeEach(() => {
    storeMock = {
      overview: signal<OpenFinanceOverviewView | null>(sampleOverview),
      hasConnections: signal(true),
      loadingOverview: signal(false),
      overviewError: signal<string | null>(null),
      loadingCardDetail: signal(false),
      cardDetailError: signal<string | null>(null),
      selectedCardDetail: signal(null),
      loadOverview: vi.fn().mockResolvedValue(undefined),
      updateAccountConfig: vi.fn().mockResolvedValue(undefined),
      loadCreditCardDetail: vi.fn().mockResolvedValue(undefined),
      clearCardDetail: vi.fn(),
    };

    TestBed.configureTestingModule({
      imports: [OpenFinanceAccountsTabComponent],
      providers: [
        provideRouter([]),
        { provide: OpenFinanceStoreService, useValue: storeMock },
        {
          provide: CatalogStoreService,
          useValue: { beneficiaries: signal([]), loadAll: vi.fn().mockResolvedValue(undefined) },
        },
      ],
    });
  });

  it('should render consolidated balance, bank account and credit card details', () => {
    const fixture = TestBed.createComponent(OpenFinanceAccountsTabComponent);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Nubank');
    expect(text).toContain('Conta Corrente');
    expect(text).toContain('Ultravioleta');
    expect(fixture.nativeElement.querySelector('[data-testid="consolidated-bank-balance"]')).toBeTruthy();
  });

  it('should render empty state with CTA to Conexões when hasConnections is false', () => {
    (storeMock['hasConnections'] as ReturnType<typeof signal<boolean>>).set(false);
    const fixture = TestBed.createComponent(OpenFinanceAccountsTabComponent);
    const emitSpy = vi.spyOn(fixture.componentInstance.navigateToConnections, 'emit');
    fixture.detectChanges();

    const cta: HTMLButtonElement | null = fixture.nativeElement.querySelector(
      '[data-testid="go-to-connections-btn"] button'
    );
    expect(cta).toBeTruthy();
    cta?.click();
    expect(emitSpy).toHaveBeenCalled();
  });

  it('should render loading and error states with retry button', () => {
    (storeMock['overview'] as ReturnType<typeof signal<OpenFinanceOverviewView | null>>).set(null);
    (storeMock['loadingOverview'] as ReturnType<typeof signal<boolean>>).set(true);
    const fixture = TestBed.createComponent(OpenFinanceAccountsTabComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Carregando contas e cartões');

    (storeMock['loadingOverview'] as ReturnType<typeof signal<boolean>>).set(false);
    (storeMock['overviewError'] as ReturnType<typeof signal<string | null>>).set('Erro de rede');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Erro de rede');
    expect(fixture.nativeElement.textContent).toContain('Tentar novamente');
  });

  it('should save updated account configuration via dialog', async () => {
    const fixture = TestBed.createComponent(OpenFinanceAccountsTabComponent);
    fixture.detectChanges();

    const cmp = fixture.componentInstance;
    cmp.openAccountConfig(sampleOverview.bankAccounts[0]);
    cmp.formCustomName = 'Minha Conta Principal';
    cmp.formSyncToInbox = false;
    await cmp.saveAccountConfig();

    expect(storeMock['updateAccountConfig']).toHaveBeenCalledWith('acc-1', {
      customName: 'Minha Conta Principal',
      defaultBeneficiaryId: 'ben-1',
      syncToInbox: false,
    });
  });

  it('should open and close credit card detail drawer', () => {
    const fixture = TestBed.createComponent(OpenFinanceAccountsTabComponent);
    fixture.detectChanges();

    fixture.componentInstance.openCardDetail(sampleOverview.creditCards[0]);
    expect(storeMock['loadCreditCardDetail']).toHaveBeenCalledWith('cc-1');

    fixture.componentInstance.closeCardDetail();
    expect(storeMock['clearCardDetail']).toHaveBeenCalled();
  });
});

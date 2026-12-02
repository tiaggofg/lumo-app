import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ZConfirmService, ZToastService } from '../../shared/ui';
import { CatalogStoreService } from '../catalog/catalog-store.service';
import { PluggyConnectionView } from './open-finance.models';
import { OpenFinanceConnectionsTabComponent } from './open-finance-connections-tab.component';
import { OpenFinanceStoreService } from './open-finance-store.service';
import { PluggyConnectWidgetService } from './pluggy-connect-widget.service';

describe('OpenFinanceConnectionsTabComponent', () => {
  const sampleConnection: PluggyConnectionView = {
    id: 'conn-1',
    label: 'Meu Pluggy Família',
    clientId: '11111111-1111-1111-1111-111111111111',
    hasClientSecret: true,
    hasWebhookSecret: true,
    webhookUrl: 'https://api.lumo.app/api/v1/open-finance/webhooks/pluggy/conn-1',
    defaultBeneficiaryId: null,
    active: true,
    createdAt: '2026-12-01T12:00:00Z',
    updatedAt: '2026-12-01T12:00:00Z',
    items: [
      {
        id: 'item-1',
        pluggyConnectionId: 'conn-1',
        externalItemId: '22222222-2222-2222-2222-222222222222',
        connectorId: 201,
        connectorName: 'Nubank',
        executionStatus: 'LOGIN_ERROR',
        needsReauthentication: true,
        lastSyncedAt: '2026-12-01T12:00:00Z',
        lastErrorMessage: 'Senha expirada',
      },
    ],
  };

  let storeMock: Record<string, unknown>;
  let widgetMock: { open: ReturnType<typeof vi.fn> };
  let confirmMock: { confirm: ReturnType<typeof vi.fn> };
  let toastMock: { add: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    storeMock = {
      connections: signal<PluggyConnectionView[]>([sampleConnection]),
      loadingConnections: signal(false),
      connectionsError: signal<string | null>(null),
      encryptionConfigured: signal(true),
      syncing: signal(false),
      loadConnections: vi.fn().mockResolvedValue(undefined),
      createConnection: vi.fn().mockResolvedValue(sampleConnection),
      updateConnection: vi.fn().mockResolvedValue(sampleConnection),
      deleteConnection: vi.fn().mockResolvedValue(undefined),
      createConnectToken: vi.fn().mockResolvedValue('ct-token-1'),
      linkItem: vi.fn().mockResolvedValue(undefined),
      unlinkItem: vi.fn().mockResolvedValue(undefined),
      syncItem: vi.fn().mockResolvedValue(undefined),
    };
    widgetMock = { open: vi.fn() };
    confirmMock = { confirm: vi.fn() };
    toastMock = { add: vi.fn() };

    TestBed.configureTestingModule({
      imports: [OpenFinanceConnectionsTabComponent],
      providers: [
        { provide: OpenFinanceStoreService, useValue: storeMock },
        { provide: PluggyConnectWidgetService, useValue: widgetMock },
        { provide: ZConfirmService, useValue: confirmMock },
        { provide: ZToastService, useValue: toastMock },
        {
          provide: CatalogStoreService,
          useValue: { beneficiaries: signal([]), loadAll: vi.fn().mockResolvedValue(undefined) },
        },
      ],
    });
  });

  it('should render connection card, webhook URL, secret badge and linked items', () => {
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent;
    expect(text).toContain('Meu Pluggy Família');
    expect(text).toContain('Webhook protegido');
    expect(text).toContain(sampleConnection.webhookUrl);
    expect(text).toContain('Nubank');
    expect(text).toContain('Reautenticar');
  });

  it('should render empty state when no connections exist', () => {
    (storeMock['connections'] as ReturnType<typeof signal<PluggyConnectionView[]>>).set([]);
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="connections-empty-state"]')).toBeTruthy();
  });

  it('should submit new connection via form', async () => {
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    const cmp = fixture.componentInstance;
    cmp.openCreateConnection();
    cmp.formLabel = 'Nova App';
    cmp.formClientId = '33333333-3333-3333-3333-333333333333';
    cmp.formClientSecret = 'sec-123';
    await cmp.submitConnection();

    expect(storeMock['createConnection']).toHaveBeenCalledWith(
      expect.objectContaining({ label: 'Nova App', clientSecret: 'sec-123' })
    );
  });

  it('should preserve blank secrets when editing existing connection', async () => {
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    const cmp = fixture.componentInstance;
    cmp.openEditConnection(sampleConnection);
    cmp.formLabel = 'Renomeada';
    await cmp.submitConnection();

    expect(storeMock['updateConnection']).toHaveBeenCalledWith(
      'conn-1',
      expect.objectContaining({ label: 'Renomeada', clientSecret: null, webhookSecret: null })
    );
  });

  it('should open Pluggy Connect widget and link item on success', async () => {
    widgetMock.open.mockResolvedValue({ status: 'success', itemId: 'new-item-uuid' });
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    await fixture.componentInstance.connectViaWidget(sampleConnection);

    expect(storeMock['createConnectToken']).toHaveBeenCalledWith('conn-1');
    expect(storeMock['linkItem']).toHaveBeenCalledWith('conn-1', 'new-item-uuid');
  });

  it('should not create orphan item when Pluggy Connect widget closes or errors', async () => {
    widgetMock.open.mockResolvedValueOnce({ status: 'closed' });
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    await fixture.componentInstance.connectViaWidget(sampleConnection);
    expect(storeMock['linkItem']).not.toHaveBeenCalled();

    widgetMock.open.mockResolvedValueOnce({ status: 'error', message: 'Cancelado' });
    await fixture.componentInstance.connectViaWidget(sampleConnection);
    expect(storeMock['linkItem']).not.toHaveBeenCalled();
    expect(toastMock.add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'error' }));
  });

  it('should reauthenticate existing item with updateItem option', async () => {
    widgetMock.open.mockResolvedValue({ status: 'success', itemId: sampleConnection.items[0].externalItemId });
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    await fixture.componentInstance.reauthenticateItem(sampleConnection, sampleConnection.items[0]);

    expect(storeMock['createConnectToken']).toHaveBeenCalledWith('conn-1', 'item-1');
    expect(widgetMock.open).toHaveBeenCalledWith({
      connectToken: 'ct-token-1',
      updateItem: sampleConnection.items[0].externalItemId,
    });
    expect(storeMock['syncItem']).toHaveBeenCalledWith('item-1', false);
  });

  it('should require confirmation dialog explaining budget preservation before deleting connection or item', () => {
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    fixture.componentInstance.confirmDeleteConnection(sampleConnection);
    expect(confirmMock.confirm).toHaveBeenCalledWith(
      expect.objectContaining({
        message: expect.stringContaining('mantidos intactos'),
      })
    );

    fixture.componentInstance.confirmUnlinkItem(sampleConnection.items[0]);
    expect(confirmMock.confirm).toHaveBeenCalledTimes(2);
  });

  it('should copy webhook URL and show toast', async () => {
    const fixture = TestBed.createComponent(OpenFinanceConnectionsTabComponent);
    fixture.detectChanges();

    await fixture.componentInstance.copyWebhookUrl(sampleConnection.webhookUrl);
    expect(toastMock.add).toHaveBeenCalled();
  });
});

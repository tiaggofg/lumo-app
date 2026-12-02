import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { OpenFinanceApiService } from './open-finance-api.service';

describe('OpenFinanceApiService', () => {
  let service: OpenFinanceApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(OpenFinanceApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should request connections list and create connection', () => {
    service.listConnections().subscribe();
    const listReq = httpMock.expectOne('/api/v1/open-finance/connections');
    expect(listReq.request.method).toBe('GET');
    listReq.flush({ encryptionConfigured: true, connections: [] });

    service
      .createConnection({ label: 'Família', clientId: 'c1', clientSecret: 's1' })
      .subscribe();
    const createReq = httpMock.expectOne('/api/v1/open-finance/connections');
    expect(createReq.request.method).toBe('POST');
    createReq.flush({});
  });

  it('should create connectToken with optional itemId query param', () => {
    service.createConnectToken('conn-1', 'item-2').subscribe();
    const req = httpMock.expectOne('/api/v1/open-finance/connections/conn-1/connect-token?itemId=item-2');
    expect(req.request.method).toBe('POST');
    req.flush({ accessToken: 'tok', externalItemId: 'ext-2' });
  });

  it('should build inbox query params and call import/reconcile/ignore/restore', () => {
    service
      .listInbox({
        status: 'PENDING_REVIEW',
        accountId: 'acc-1',
        sourceType: 'BANK_TRANSACTION',
        competenceMonth: '2026-12',
        search: 'mercado',
      })
      .subscribe();
    const listReq = httpMock.expectOne(
      '/api/v1/open-finance/inbox?status=PENDING_REVIEW&accountId=acc-1&sourceType=BANK_TRANSACTION&competenceMonth=2026-12&search=mercado'
    );
    expect(listReq.request.method).toBe('GET');
    listReq.flush({ pendingCount: 0, items: [] });

    service.ignoreInboxItem('BANK_TRANSACTION', 'tx-1').subscribe();
    const ignReq = httpMock.expectOne('/api/v1/open-finance/inbox/BANK_TRANSACTION/tx-1/ignore');
    expect(ignReq.request.method).toBe('PATCH');
    ignReq.flush(null);

    service.restoreInboxItem('BANK_TRANSACTION', 'tx-1').subscribe();
    const resReq = httpMock.expectOne('/api/v1/open-finance/inbox/BANK_TRANSACTION/tx-1/restore');
    expect(resReq.request.method).toBe('PATCH');
    resReq.flush(null);
  });

  it('should call credit card detail and category mapping endpoints', () => {
    service.getCreditCardDetail('card-1', 'bill-1', 'farmacia').subscribe();
    const cardReq = httpMock.expectOne(
      '/api/v1/open-finance/accounts/card-1/credit-card?billId=bill-1&search=farmacia'
    );
    expect(cardReq.request.method).toBe('GET');
    cardReq.flush({});

    service.upsertCategoryMapping('10010000', 'cat-1').subscribe();
    const mapReq = httpMock.expectOne('/api/v1/open-finance/category-mappings/10010000');
    expect(mapReq.request.method).toBe('PUT');
    mapReq.flush({});

    service.deleteCategoryMapping('10010000').subscribe();
    const delReq = httpMock.expectOne('/api/v1/open-finance/category-mappings/10010000');
    expect(delReq.request.method).toBe('DELETE');
    delReq.flush(null);
  });
});

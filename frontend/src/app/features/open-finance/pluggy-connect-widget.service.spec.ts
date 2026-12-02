import { TestBed } from '@angular/core/testing';
import {
  PLUGGY_CONNECT_FACTORY,
  PluggyConnectWidgetService,
} from './pluggy-connect-widget.service';

describe('PluggyConnectWidgetService', () => {
  afterEach(() => {
    delete window.__LUMO_PLUGGY_WIDGET_MOCK__;
  });

  it('should resolve success when PluggyConnect invokes onSuccess', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: PLUGGY_CONNECT_FACTORY,
          useValue: (props: { onSuccess: (d: { item: { id: string } }) => void }) => ({
            init: () => props.onSuccess({ item: { id: 'item-uuid-1' } }),
          }),
        },
      ],
    });
    const service = TestBed.inject(PluggyConnectWidgetService);

    const res = await service.open({ connectToken: 'ct-1' });
    expect(res).toEqual({ status: 'success', itemId: 'item-uuid-1' });
  });

  it('should resolve closed when PluggyConnect invokes onClose without onSuccess', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: PLUGGY_CONNECT_FACTORY,
          useValue: (props: { onClose: () => void }) => ({
            init: () => props.onClose(),
          }),
        },
      ],
    });
    const service = TestBed.inject(PluggyConnectWidgetService);

    const res = await service.open({ connectToken: 'ct-1' });
    expect(res).toEqual({ status: 'closed' });
  });

  it('should resolve error when PluggyConnect invokes onError', async () => {
    TestBed.configureTestingModule({
      providers: [
        {
          provide: PLUGGY_CONNECT_FACTORY,
          useValue: (props: { onError: (e: { message: string }) => void }) => ({
            init: () => props.onError({ message: 'Falha OAuth' }),
          }),
        },
      ],
    });
    const service = TestBed.inject(PluggyConnectWidgetService);

    const res = await service.open({ connectToken: 'ct-1', updateItem: 'ext-1' });
    expect(res).toEqual({ status: 'error', message: 'Falha OAuth' });
  });

  it('should use window mock hook when present for E2E determinism', async () => {
    window.__LUMO_PLUGGY_WIDGET_MOCK__ = async () => ({ status: 'success', itemId: 'mock-item-99' });
    TestBed.configureTestingModule({});
    const service = TestBed.inject(PluggyConnectWidgetService);

    const res = await service.open({ connectToken: 'ct-mock' });
    expect(res).toEqual({ status: 'success', itemId: 'mock-item-99' });
  });
});

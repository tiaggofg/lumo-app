import { Injectable, InjectionToken, inject } from '@angular/core';
import { PluggyConnect } from 'pluggy-connect-sdk';

export type PluggyWidgetResult =
  | { status: 'success'; itemId: string }
  | { status: 'closed' }
  | { status: 'error'; message: string };

export interface PluggyConnectOpenOptions {
  connectToken: string;
  updateItem?: string;
}

export interface PluggyConnectInstance {
  init(): Promise<void> | void;
  destroy?(): void;
}

export type PluggyConnectFactory = (props: {
  connectToken: string;
  updateItem?: string;
  onSuccess: (data: { item: { id: string } }) => void;
  onError: (error: { message?: string }) => void;
  onClose: () => void;
}) => PluggyConnectInstance;

export const PLUGGY_CONNECT_FACTORY = new InjectionToken<PluggyConnectFactory>(
  'PLUGGY_CONNECT_FACTORY',
  {
    providedIn: 'root',
    factory: () => (props) => new PluggyConnect(props),
  }
);

declare global {
  interface Window {
    __LUMO_PLUGGY_WIDGET_MOCK__?: (
      options: PluggyConnectOpenOptions
    ) => Promise<PluggyWidgetResult>;
  }
}

@Injectable({ providedIn: 'root' })
export class PluggyConnectWidgetService {
  private readonly factory = inject(PLUGGY_CONNECT_FACTORY);

  open(options: PluggyConnectOpenOptions): Promise<PluggyWidgetResult> {
    if (typeof window !== 'undefined' && typeof window.__LUMO_PLUGGY_WIDGET_MOCK__ === 'function') {
      return window.__LUMO_PLUGGY_WIDGET_MOCK__(options);
    }

    return new Promise<PluggyWidgetResult>((resolve) => {
      let settled = false;
      const finish = (result: PluggyWidgetResult) => {
        if (!settled) {
          settled = true;
          resolve(result);
        }
      };

      try {
        const widget = this.factory({
          connectToken: options.connectToken,
          updateItem: options.updateItem,
          onSuccess: (data) => {
            const itemId = data?.item?.id;
            if (itemId) {
              finish({ status: 'success', itemId });
            } else {
              finish({ status: 'error', message: 'Pluggy Connect não retornou um itemId válido.' });
            }
          },
          onError: (error) => {
            finish({
              status: 'error',
              message: error?.message || 'Falha ao conectar via Pluggy Connect.',
            });
          },
          onClose: () => {
            finish({ status: 'closed' });
          },
        });
        Promise.resolve(widget.init()).catch((err: unknown) => {
          const message = err instanceof Error ? err.message : 'Erro ao abrir Pluggy Connect.';
          finish({ status: 'error', message });
        });
      } catch (err: unknown) {
        const message = err instanceof Error ? err.message : 'Erro ao inicializar Pluggy Connect.';
        finish({ status: 'error', message });
      }
    });
  }
}

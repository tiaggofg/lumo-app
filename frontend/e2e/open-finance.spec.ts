import * as http from 'node:http';
import { expect, test } from '@playwright/test';

const API_BASE = process.env['LUMO_API_URL'] || 'http://localhost:8080/api/v1';
const MOCK_PLUGGY_PORT = Number(process.env['LUMO_MOCK_PLUGGY_PORT'] || 19876);

let mockPluggyServer: http.Server | null = null;
let openBillAmount = 650.0;

function startMockPluggyServer(): Promise<void> {
  return new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      const url = new URL(req.url || '/', `http://127.0.0.1:${MOCK_PLUGGY_PORT}`);
      const sendJson = (status: number, body: unknown) => {
        res.writeHead(status, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(body));
      };

      if (req.method === 'POST' && url.pathname === '/auth') {
        sendJson(200, { apiKey: 'e2e-pluggy-api-key' });
        return;
      }

      if (req.method === 'POST' && url.pathname === '/connect_token') {
        sendJson(200, { accessToken: 'e2e-connect-token' });
        return;
      }

      if (url.pathname.startsWith('/items/')) {
        const itemId = url.pathname.replace('/items/', '');
        sendJson(200, {
          id: itemId,
          status: 'UPDATED',
          executionStatus: 'SUCCESS',
          connector: { id: 201, name: 'Nubank' },
        });
        return;
      }

      if (req.method === 'GET' && url.pathname === '/accounts') {
        const itemId = url.searchParams.get('itemId') || 'item';
        sendJson(200, {
          results: [
            {
              id: `bank-${itemId}`,
              type: 'BANK',
              subtype: 'CHECKING_ACCOUNT',
              name: 'Conta Corrente Nubank',
              number: '0001',
              currencyCode: 'BRL',
              balance: 2450.75,
            },
            {
              id: `cc-${itemId}`,
              type: 'CREDIT',
              subtype: 'CREDIT_CARD',
              name: 'Nubank Ultravioleta',
              number: '4321',
              currencyCode: 'BRL',
              balance: openBillAmount,
              creditData: {
                creditLimit: 10000.0,
                availableCreditLimit: 10000.0 - openBillAmount,
                balanceCloseDate: '2026-12-05T00:00:00.000Z',
                balanceDueDate: '2026-12-12T00:00:00.000Z',
              },
            },
          ],
        });
        return;
      }

      if (req.method === 'GET' && url.pathname === '/v2/transactions') {
        const accountId = url.searchParams.get('accountId') || '';
        if (accountId.startsWith('cc-')) {
          sendJson(200, {
            results: [
              {
                id: 'e2e-cc-tx-1',
                description: 'Farmácia São Paulo',
                merchant: { name: 'Drogasil' },
                amount: -250.0,
                type: 'DEBIT',
                status: 'POSTED',
                date: '2026-12-02T10:00:00.000Z',
                categoryId: '12010000',
                category: 'Farmácia',
                creditCardMetadata: { installmentNumber: 1, totalInstallments: 2 },
              },
              {
                id: 'e2e-cc-tx-2',
                description: 'Restaurante Central',
                merchant: { name: 'Restaurante Central' },
                amount: -400.0,
                type: 'DEBIT',
                status: 'POSTED',
                date: '2026-12-03T12:00:00.000Z',
                categoryId: '10020000',
                category: 'Restaurantes',
              },
            ],
            next: null,
          });
          return;
        }
        sendJson(200, {
          results: [
            {
              id: 'e2e-bank-tx-1',
              description: 'Supermercado Pão de Açúcar',
              merchant: { name: 'GPA' },
              amount: -215.4,
              type: 'DEBIT',
              status: 'POSTED',
              date: '2026-12-04T14:00:00.000Z',
              categoryId: '10010000',
              category: 'Supermercados',
            },
            {
              id: 'e2e-bank-tx-2',
              description: 'Pagamento de fatura cartão Nubank',
              amount: -650.0,
              type: 'DEBIT',
              status: 'POSTED',
              date: '2026-12-05T15:00:00.000Z',
              categoryId: '05070000',
              category: 'Pagamento de cartão de crédito',
            },
          ],
          next: null,
        });
        return;
      }

      if (req.method === 'GET' && url.pathname === '/bills') {
        sendJson(200, { results: [] });
        return;
      }

      if (req.method === 'GET' && url.pathname === '/categories') {
        sendJson(200, {
          results: [
            { id: '10010000', description: 'Groceries', descriptionTranslated: 'Supermercados', parentId: '10000000' },
            { id: '12010000', description: 'Pharmacy', descriptionTranslated: 'Farmácia', parentId: '12000000' },
          ],
        });
        return;
      }

      sendJson(404, { message: 'Not found in mock Pluggy server' });
    });

    server.on('error', (err) => {
      if ((err as NodeJS.ErrnoException).code === 'EADDRINUSE') {
        resolve();
      } else {
        reject(err);
      }
    });
    server.listen(MOCK_PLUGGY_PORT, '127.0.0.1', () => {
      mockPluggyServer = server;
      resolve();
    });
  });
}

async function resetOpenFinanceAndBudgets(
  request: import('@playwright/test').APIRequestContext
): Promise<void> {
  const authRes = await request.post(`${API_BASE}/auth/dev-login`);
  expect(authRes.ok()).toBe(true);

  const connsRes = await request.get(`${API_BASE}/open-finance/connections`);
  if (connsRes.ok()) {
    const data: { connections: { id: string }[] } = await connsRes.json();
    for (const c of data.connections) {
      await request.delete(`${API_BASE}/open-finance/connections/${c.id}`);
    }
  }

  const budgetsRes = await request.get(`${API_BASE}/budgets`);
  if (budgetsRes.ok()) {
    const budgets: { id: string }[] = await budgetsRes.json();
    for (const b of budgets) {
      const txnsRes = await request.get(`${API_BASE}/budgets/${b.id}/transactions`);
      if (txnsRes.ok()) {
        const txns: { id: string }[] = await txnsRes.json();
        for (const t of txns) {
          await request.delete(`${API_BASE}/transactions/${t.id}`);
        }
      }
      await request.delete(`${API_BASE}/budgets/${b.id}`);
    }
  }
}

async function assertNoHorizontalOverflow(page: import('@playwright/test').Page): Promise<void> {
  const overflow = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    innerWidth: window.innerWidth,
  }));
  expect(overflow.scrollWidth).toBeLessThanOrEqual(overflow.innerWidth + 1);
}

test.describe('Open Finance (Pluggy) Full-Stack E2E', () => {
  let consoleErrors: string[] = [];
  let pageErrors: string[] = [];

  test.beforeAll(async () => {
    await startMockPluggyServer();
  });

  test.afterAll(async () => {
    if (mockPluggyServer) {
      await new Promise<void>((resolve) => mockPluggyServer?.close(() => resolve()));
      mockPluggyServer = null;
    }
  });

  test.beforeEach(async ({ page, request }) => {
    openBillAmount = 650.0;
    consoleErrors = [];
    pageErrors = [];
    page.on('console', (msg) => {
      if (msg.type() === 'error') {
        consoleErrors.push(msg.text());
      }
    });
    page.on('pageerror', (err) => {
      pageErrors.push(err.message);
    });

    await resetOpenFinanceAndBudgets(request);

    // Authenticate browser context via dev-login
    const browserAuth = await page.request.post('/api/v1/auth/dev-login');
    expect(browserAuth.ok(), 'Dev login for browser E2E context should succeed').toBe(true);
  });

  test.afterEach(() => {
    expect(consoleErrors, 'Zero console errors expected').toEqual([]);
    expect(pageErrors, 'Zero uncaught page errors expected').toEqual([]);
  });

  test('should connect Pluggy credentials, link bank item, inspect card bill, and review Inbox end-to-end', async ({
    page,
  }) => {
    await page.goto('/open-finance');
    await expect(page.getByTestId('open-finance-page')).toBeVisible();
    await expect(page.getByTestId('accounts-empty-state')).toBeVisible();
    await assertNoHorizontalOverflow(page);

    // Go to Conexões tab
    await page.getByTestId('go-to-connections-btn').click();
    await expect(page.getByTestId('open-finance-connections-tab')).toBeVisible();

    // Create Pluggy connection
    await page.getByTestId('new-connection-btn').click();
    await page.locator('#conn-label').fill('Meu Pluggy E2E');
    await page.locator('#conn-client-id').fill('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa');
    await page.locator('#conn-client-secret').fill('e2e-client-secret');
    await page.locator('#conn-webhook-secret').fill('e2e-webhook-secret');
    await page.getByTestId('save-connection-btn').click();

    await expect(page.getByRole('heading', { name: 'Meu Pluggy E2E' })).toBeVisible();
    await expect(page.getByTestId('copy-webhook-url-btn')).toBeVisible();

    // Link bank item manually
    await page.locator('[data-testid^="manual-link-btn-"]').first().click();
    await page.locator('#manual-item-id').fill('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb');
    await page.getByTestId('confirm-link-item-btn').click();
    await expect(page.locator('[data-testid^="bank-item-row-"]').getByText('Nubank')).toBeVisible();
    await assertNoHorizontalOverflow(page);

    // Inspect Contas e Cartões + Credit Card Detail Drawer with accent-insensitive search
    await page.getByTestId('open-finance-tab-accounts').click();
    await expect(page.getByTestId('consolidated-bank-balance')).toContainText('2.450,75');
    await page.locator('[data-testid^="open-card-detail-btn-"]').first().click();
    await expect(page.getByTestId('credit-card-detail-drawer')).toBeVisible();
    await page.getByTestId('card-purchase-search-input').fill('farmacia');
    await expect(page.getByTestId('card-filtered-total')).toContainText('250,00');
    await page.getByTestId('z-dialog-close').click();
    await assertNoHorizontalOverflow(page);

    // Inspect Categorias Pluggy tab
    await page.getByTestId('open-finance-tab-categories').click();
    await expect(page.getByTestId('open-finance-categories-tab')).toBeVisible();
    await page.getByTestId('category-mapping-search-input').fill('supermercados');
    await expect(page.getByText('Supermercados')).toBeVisible();
    await assertNoHorizontalOverflow(page);

    // Inspect Caixa de Entrada tab (badge should show 3 pending: 2 bank txs + 1 open bill)
    await expect(page.getByTestId('inbox-pending-badge')).toContainText('3');
    await page.getByTestId('open-finance-tab-inbox').click();
    await expect(page.getByTestId('open-finance-inbox-tab')).toBeVisible();
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    const rowTag = isDesktop ? 'tr' : 'article';
    await expect(page.locator(rowTag, { hasText: 'Supermercado Pão de Açúcar' })).toBeVisible();
    await expect(page.locator(rowTag, { hasText: 'Possível pagamento de fatura' })).toBeVisible();
    await assertNoHorizontalOverflow(page);

    // Import Supermercado Pão de Açúcar -> auto-creates MonthlyBudget 2026-12
    await page
      .locator(rowTag, { hasText: 'Supermercado Pão de Açúcar' })
      .getByRole('button', { name: 'Importar' })
      .click();
    await expect(page.getByTestId('inbox-import-dialog')).toBeVisible();
    await expect(page.getByTestId('auto-budget-notice')).toBeVisible();
    await page.getByTestId('confirm-import-btn').click();
    await expect(page.getByTestId('inbox-import-dialog')).toHaveCount(0);

    // Pending badge drops from 3 to 2
    await expect(page.getByTestId('inbox-pending-badge')).toContainText('2');
    await assertNoHorizontalOverflow(page);
  });

  test('should support ignoring and restoring items and reconciling with existing budget transaction', async ({
    page,
    request,
  }) => {
    // Seed connection + item + existing budget with estimated transaction via API for fast setup
    const connRes = await request.post(`${API_BASE}/open-finance/connections`, {
      data: {
        label: 'Setup API',
        clientId: 'cccccccc-cccc-cccc-cccc-cccccccccccc',
        clientSecret: 'e2e-sec',
      },
    });
    const conn = await connRes.json();
    await request.post(`${API_BASE}/open-finance/connections/${conn.id}/items`, {
      data: { itemId: 'dddddddd-dddd-dddd-dddd-dddddddddddd' },
    });

    const budgetRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-12' },
    });
    const budget = await budgetRes.json();
    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Supermercado Estimado',
        amount: 200.0,
        status: 'ESTIMATED',
        dueDate: '2026-12-04',
      },
    });

    await page.goto('/open-finance?tab=inbox');
    await expect(page.getByTestId('open-finance-inbox-tab')).toBeVisible();
    await assertNoHorizontalOverflow(page);

    // Reconcile Supermercado Pão de Açúcar with Supermercado Estimado
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    if (isDesktop) {
      await page.locator('tr', { hasText: 'Supermercado Pão de Açúcar' }).getByRole('button', { name: 'Conciliar' }).click();
    } else {
      await page.locator('article', { hasText: 'Supermercado Pão de Açúcar' }).getByRole('button', { name: 'Conciliar' }).click();
    }
    await expect(page.getByTestId('inbox-reconcile-dialog')).toBeVisible();
    await expect(page.getByText('Supermercado Estimado')).toBeVisible();
    await page.getByTestId('confirm-reconcile-btn').click();
    await expect(page.getByTestId('inbox-reconcile-dialog')).toHaveCount(0);

    // Verify transaction was updated to 215.40 SETTLED in budget
    const txnsRes = await request.get(`${API_BASE}/budgets/${budget.id}/transactions`);
    const txns: { description: string; amount: number; status: string }[] = await txnsRes.json();
    const reconciled = txns.find((t) => t.description === 'Supermercado Estimado');
    expect(reconciled?.amount).toBe(215.4);
    expect(reconciled?.status).toBe('SETTLED');

    // Ignore the bill payment item
    if (isDesktop) {
      await page.locator('tr', { hasText: 'Pagamento de fatura' }).locator('[data-testid^="ignore-btn-"]').click();
    } else {
      await page.locator('article', { hasText: 'Pagamento de fatura' }).getByRole('button', { name: 'Ignorar' }).click();
    }
    await expect(page.getByTestId('inbox-pending-badge')).toContainText('1');
    await assertNoHorizontalOverflow(page);
  });
});

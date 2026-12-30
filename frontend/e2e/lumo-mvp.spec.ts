import { expect, test } from '@playwright/test';

const API_BASE = process.env['LUMO_API_URL'] || 'http://localhost:8080/api/v1';

async function selectMonthInPicker(
  page: import('@playwright/test').Page,
  trigger: import('@playwright/test').Locator,
  yearMonth: string
): Promise<void> {
  const [targetYearStr, targetMonth] = yearMonth.split('-');
  const targetYear = Number(targetYearStr);

  await trigger.click();
  const panel = page.getByTestId('z-month-picker-panel');
  await expect(panel).toBeVisible();

  for (let i = 0; i < 12; i++) {
    const currentYearText = (await panel.getByTestId('z-month-picker-year-label').innerText()).trim();
    const currentYear = Number(currentYearText);
    if (currentYear === targetYear) break;
    if (currentYear < targetYear) {
      await panel.getByTestId('z-month-picker-next-year').click();
    } else {
      await panel.getByTestId('z-month-picker-prev-year').click();
    }
  }

  await panel.getByTestId(`z-month-picker-month-${targetMonth}`).click();
  await expect(panel).toHaveCount(0);
}

async function resetTestData(request: import('@playwright/test').APIRequestContext): Promise<void> {
  // Authenticate API context via dev-login
  const authRes = await request.post(`${API_BASE}/auth/dev-login`);
  expect(authRes.ok(), 'Dev login for E2E reset should succeed').toBe(true);

  // Clean up any budgets, transactions, and recurrences created by previous test runs
  const budgetsRes = await request.get(`${API_BASE}/budgets`);
  if (budgetsRes.ok()) {
    const budgets: { id: string }[] = await budgetsRes.json();
    for (const b of budgets) {
      const txnsRes = await request.get(`${API_BASE}/budgets/${b.id}/transactions`);
      if (txnsRes.ok()) {
        const grouped: { incomes?: { id: string }[]; expenses?: { id: string }[] } =
          await txnsRes.json();
        const txns = [...(grouped.incomes ?? []), ...(grouped.expenses ?? [])];
        for (const t of txns) {
          await request.delete(`${API_BASE}/transactions/${t.id}`);
        }
      }
      await request.delete(`${API_BASE}/budgets/${b.id}`);
    }
  }

  const recRes = await request.get(`${API_BASE}/recurring-transactions`);
  if (recRes.ok()) {
    const recs: { id: string; active: boolean; hasGeneratedTransactions: boolean }[] =
      await recRes.json();
    for (const r of recs) {
      if (!r.hasGeneratedTransactions) {
        await request.delete(`${API_BASE}/recurring-transactions/${r.id}`);
      } else if (r.active) {
        await request.patch(`${API_BASE}/recurring-transactions/${r.id}/deactivate`, {
          data: { removeFutureOpenTransactions: true },
        });
      }
    }
  }
}

test.describe('Lumo MVP Full-Stack E2E', () => {
  let consoleErrors: string[] = [];
  let pageErrors: string[] = [];

  test.beforeEach(async ({ page, request }) => {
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
    await resetTestData(request);
    const browserAuth = await page.request.post('/api/v1/auth/dev-login');
    expect(browserAuth.ok(), 'Dev login for browser E2E context should succeed').toBe(true);
  });

  test.afterEach(() => {
    expect(pageErrors, 'Zero uncaught page errors').toEqual([]);
    expect(consoleErrors, 'Zero console errors').toEqual([]);
  });

  test('dashboard default route and navigation, dashboard and typography scale', async ({ page }) => {
    await page.goto('/');
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByTestId('dashboard-empty-state')).toBeVisible();

    // Verify 100% absence of PrimeNG license banner
    const bodyText = await page.locator('body').innerText();
    expect(bodyText).not.toContain('Invalid PrimeUI License');

    // Verify Lumo SVG brand assets (/favicon.svg & /site.webmanifest)
    const favRes = await page.request.get('/favicon.svg');
    expect(favRes.ok()).toBe(true);
    expect(await favRes.text()).toContain('#4F46E5');

    const manifestRes = await page.request.get('/site.webmanifest');
    expect(manifestRes.ok()).toBe(true);
    expect(await manifestRes.text()).toContain('Lumo');

    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    if (isDesktop) {
      await expect(page.getByTestId('desktop-sidebar').getByTestId('lumo-logo')).toBeVisible();
    } else {
      await expect(page.locator('header').getByTestId('lumo-logo')).toBeVisible();
    }

    const mainClass = await page.locator('main').getAttribute('class');
    expect(mainClass).toContain('w-full');
    expect(mainClass).not.toContain('max-w-7xl');

    const bodyStyle = await page.evaluate(() => {
      const style = window.getComputedStyle(document.body);
      return {
        fontSize: style.fontSize,
        fontFamily: style.fontFamily,
        backgroundColor: style.backgroundColor,
      };
    });
    expect(bodyStyle.fontSize).toBe('16px');
    expect(bodyStyle.fontFamily).toContain('Plus Jakarta Sans');
    // Light mode canvas is slate-100 (#F1F5F9 -> rgb(241, 245, 249))
    expect(bodyStyle.backgroundColor).toBe('rgb(241, 245, 249)');

    if (isDesktop) {
      const sidebar = page.getByTestId('desktop-sidebar');
      await expect(sidebar).toBeVisible();

      const sidebarBox = await sidebar.boundingBox();
      expect(sidebarBox?.height).toBe(900);
      expect(sidebarBox?.width).toBe(272);

      const sidebarClass = await sidebar.getAttribute('class');
      expect(sidebarClass).toContain('bg-slate-900');
      expect(sidebarClass).toContain('h-dvh');
      expect(sidebarClass).toContain('sticky');

      // Collapse sidebar to icon-only rail (w-20 / 80px)
      await page.getByTestId('sidebar-collapse-toggle').click();
      await expect(sidebar).toHaveAttribute('data-collapsed', 'true');
      await expect
        .poll(async () => (await sidebar.boundingBox())?.width)
        .toBe(80);

      // Reload and confirm collapsed state persists from localStorage
      await page.reload();
      await expect(page.getByTestId('desktop-sidebar')).toHaveAttribute('data-collapsed', 'true');

      // Expand sidebar back to w-68 (272px)
      await page.getByTestId('sidebar-collapse-toggle').click();
      await expect(page.getByTestId('desktop-sidebar')).toHaveAttribute('data-collapsed', 'false');
    }

    const bodyHtml = await page.locator('body').innerHTML();
    expect(bodyHtml).not.toContain('emerald-');

    await page.getByTestId('dashboard-empty-create-btn').click();
    await expect(page).toHaveURL(/\/budgets$/);
  });

  test('budgets list and create flow', async ({ page }) => {
    await page.goto('/budgets');
    await expect(page.getByTestId('budgets-empty-state')).toBeVisible();
    expect(await page.locator('body').innerText()).not.toContain('Invalid PrimeUI License');

    await page.getByTestId('empty-create-budget-btn').click();
    await expect(page.locator('input[type="month"]')).toHaveCount(0);
    await selectMonthInPicker(page, page.locator('#competence-month'), '2026-11');
    await page.getByTestId('confirm-create-budget-btn').click();

    await expect(page).toHaveURL(/\/budgets\/[0-9a-f-]+$/);
    await expect(page.getByTestId('budget-detail-title')).toContainText('Novembro 2026');
    const isMdUp = (page.viewportSize()?.width ?? 1440) >= 768;
    await expect(
      page.getByTestId(isMdUp ? 'summary-planned-balance' : 'mobile-summary-planned-balance')
    ).toContainText('R$');
  });

  test('catalog categories and beneficiaries', async ({ page }) => {
    const suffix = Date.now().toString().slice(-5);
    const catName = `Pets E2E ${suffix}`;
    const benName = `Tiago E2E ${suffix}`;

    await page.goto('/catalog');
    await expect(page.getByText('Moradia')).toBeVisible();
    expect(await page.locator('body').innerText()).not.toContain('Invalid PrimeUI License');

    await page.getByTestId('new-category-btn').click();
    await page.locator('#cat-name').fill(catName);
    await page.getByTestId('save-category-btn').click();
    await expect(page.getByText(catName)).toBeVisible();

    await page.getByTestId('tab-beneficiaries').click();
    await expect(page.getByText('Família', { exact: true })).toBeVisible();

    await page.getByTestId('new-beneficiary-btn').click();
    await page.locator('#ben-name').fill(benName);
    await page.getByTestId('save-beneficiary-btn').click();
    await expect(page.getByText(benName)).toBeVisible();
  });

  test('recurrences lifecycle and automatic materialization', async ({ page, request }) => {
    const suffix = Date.now().toString().slice(-5);
    const aguaName = `Água E2E ${suffix}`;
    const aluguelName = `Aluguel E2E ${suffix}`;

    // Create an ESTIMATED recurrence via API + a FIXED recurrence via UI
    await request.post(`${API_BASE}/recurring-transactions`, {
      data: {
        type: 'EXPENSE',
        description: aguaName,
        amount: 180.0,
        amountType: 'ESTIMATED',
        recurrenceType: 'INDEFINITE',
        startMonth: '2026-10',
        dueDay: 20,
      },
    });

    await page.goto('/recurrences');
    await expect(page.getByTestId(`recurrence-card-${aguaName}`)).toBeVisible();
    expect(await page.locator('body').innerText()).not.toContain('Invalid PrimeUI License');

    await page.getByRole('button', { name: 'Nova Recorrência' }).click();
    await page.getByTestId('rec-description-input').fill(aluguelName);
    await page.locator('#rec-amount').click();
    await page.locator('#rec-amount').fill('800');
    await selectMonthInPicker(page, page.locator('#rec-start-month'), '2026-10');
    await page.getByTestId('rec-save-btn').click();

    await expect(page.getByTestId(`recurrence-card-${aluguelName}`)).toBeVisible();

    // Create budget 2026-11 and verify both recurrences materialized automatically
    await page.goto('/budgets');
    await page.getByRole('button', { name: 'Novo Orçamento' }).click();
    await selectMonthInPicker(page, page.locator('#competence-month'), '2026-11');
    await page.getByRole('button', { name: 'Criar Orçamento' }).click();

    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    const listContainer = page.getByTestId(
      isDesktop ? 'transactions-table' : 'transactions-mobile-cards'
    );
    await expect(listContainer.getByText(aguaName)).toBeVisible();
    await expect(listContainer.getByText(aluguelName)).toBeVisible();
  });

  test('budget detail settle and confirm estimate', async ({ page, request }) => {
    const budgetRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-11' },
    });
    const budget: { id: string } = await budgetRes.json();

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'INCOME',
        description: 'Salário E2E',
        amount: 6362.29,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000010',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Aluguel E2E',
        amount: 800.0,
        status: 'PENDING',
        dueDate: '2026-11-05',
        categoryId: '10000000-0000-0000-0000-000000000001',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Água E2E',
        amount: 180.0,
        status: 'ESTIMATED',
        dueDate: '2026-11-20',
        categoryId: '10000000-0000-0000-0000-000000000002',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    const isMdUp = (page.viewportSize()?.width ?? 1440) >= 768;
    const kpiPrefix = isMdUp ? '' : 'mobile-';
    await page.goto(`/budgets/${budget.id}`);
    await expect(page.getByTestId(`${kpiPrefix}summary-planned-income`)).toContainText('6.362,29');
    await expect(page.getByTestId(`${kpiPrefix}summary-planned-expense`)).toContainText('980,00');
    await expect(page.getByTestId(`${kpiPrefix}summary-realized-expense`)).toContainText('0,00');
    expect(await page.locator('body').innerText()).not.toContain('Invalid PrimeUI License');

    // Charts must NOT be embedded in /budgets/:id; shortcut to /dashboard must be visible
    await expect(page.getByTestId('budget-charts')).toHaveCount(0);
    await expect(page.getByTestId('open-dashboard-charts-btn')).toBeVisible();

    // 1-click settle on Aluguel E2E (works on both desktop table & mobile card)
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    if (isDesktop) {
      const statusHeader = page.getByTestId('status-column-header');
      await expect(statusHeader).toBeVisible();
      await expect(statusHeader).toHaveText('Status');
      await expect(statusHeader).toHaveAttribute(
        'data-tooltip',
        /Clique no status de qualquer lançamento para alternar/
      );

      const toggleBtn = page.getByTestId('toggle-status-Aluguel E2E');
      await expect(toggleBtn).toHaveAttribute('data-tooltip', 'Clique para marcar como Pago');
      await toggleBtn.click();
    } else {
      await page
        .getByTestId('transactions-mobile-cards')
        .locator('div', { hasText: 'Aluguel E2E' })
        .getByRole('button', { name: /Pendente/i })
        .first()
        .click();
    }

    await expect(page.getByTestId(`${kpiPrefix}summary-realized-expense`)).toContainText('800,00');
    if (isDesktop) {
      await expect(page.getByTestId('toggle-status-Aluguel E2E')).toHaveAttribute(
        'data-tooltip',
        'Clique para reverter para Pendente'
      );
    }

    // Confirm estimate on Água E2E
    if (isDesktop) {
      await page.getByTestId('confirm-estimate-btn-Água E2E').click();
    } else {
      await page
        .getByTestId('transactions-mobile-cards')
        .getByRole('button', { name: /Confirmar/i })
        .first()
        .click();
    }

    await page.locator('#estimate-amount').click();
    await page.locator('#estimate-amount').fill('195,64');
    await page.getByTestId('confirm-estimate-submit').click();

    await expect(page.getByTestId(`${kpiPrefix}summary-planned-expense`)).toContainText('995,64');
  });

  test('dashboard multi-color charts and dark mode persistence', async ({ page, request }) => {
    const octBudgetRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-10' },
    });
    const octBudget: { id: string } = await octBudgetRes.json();

    await request.post(`${API_BASE}/budgets/${octBudget.id}/transactions`, {
      data: {
        type: 'INCOME',
        description: 'Salário Outubro',
        amount: 6000.0,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000010',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    const budgetRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-11' },
    });
    const budget: { id: string } = await budgetRes.json();

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'INCOME',
        description: 'Salário Novembro',
        amount: 7000.0,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000010',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Aluguel Chart',
        amount: 1200.0,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000001',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Energia Chart',
        amount: 400.0,
        status: 'ESTIMATED',
        categoryId: '10000000-0000-0000-0000-000000000002',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    await page.goto('/dashboard');
    await expect(page.getByTestId('dashboard-kpi-cards')).toBeVisible();
    await expect(page.getByTestId('z-chart-container')).toHaveCount(4);
    await expect(page.getByTestId('chart-category')).toBeVisible();
    await expect(page.getByTestId('chart-category-center')).toContainText('1.600,00');
    await expect(page.getByTestId('chart-beneficiary')).toBeVisible();
    await expect(page.getByTestId('chart-status')).toBeVisible();
    await expect(page.getByTestId('chart-status-center')).toContainText('75%');
    await expect(page.getByTestId('chart-evolution')).toBeVisible();
    await expect(page.getByTestId('category-breakdown-list')).toContainText('75%');
    await expect(page.getByTestId('category-breakdown-list')).toContainText('25%');

    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    if (isDesktop) {
      // Verify all 4 KPI cards on the row share the exact same height
      const kpiCards = page.getByTestId('dashboard-kpi-cards').locator('> div');
      const kpi0 = await kpiCards.nth(0).boundingBox();
      const kpi3 = await kpiCards.nth(3).boundingBox();
      expect(kpi0?.height).toBeGreaterThan(0);
      expect(Math.abs((kpi0?.height ?? 0) - (kpi3?.height ?? 0))).toBeLessThanOrEqual(1);

      // Verify left and right chart cards in each row share the exact same height
      const chartCards = page.getByTestId('z-chart-container');
      const chart0 = await chartCards.nth(0).boundingBox();
      const chart1 = await chartCards.nth(1).boundingBox();
      const chart2 = await chartCards.nth(2).boundingBox();
      const chart3 = await chartCards.nth(3).boundingBox();
      expect(Math.abs((chart0?.height ?? 0) - (chart1?.height ?? 0))).toBeLessThanOrEqual(1);
      expect(Math.abs((chart2?.height ?? 0) - (chart3?.height ?? 0))).toBeLessThanOrEqual(1);
    }

    // Interactive legend pill click in ZardUI chart container
    const incomeLegendBtn = page.getByTestId('z-chart-legend-item-income');
    await expect(incomeLegendBtn).toHaveAttribute('aria-pressed', 'true');
    await incomeLegendBtn.click();
    await expect(incomeLegendBtn).toHaveAttribute('aria-pressed', 'false');

    if (isDesktop) {
      await page.getByTestId('theme-toggle-desktop').click();
      await page.getByTestId('theme-option-dark').click();
    } else {
      await page.locator('header').getByTestId('theme-toggle-mobile').click();
      await page.getByTestId('theme-option-dark').click();
    }

    await expect(page.locator('html')).toHaveClass(/dark/);
    await page.reload();
    await expect(page.locator('html')).toHaveClass(/dark/);
    await expect(page.getByTestId('chart-category')).toBeVisible();
    await expect(page.getByTestId('chart-evolution')).toBeVisible();
  });

  test('UI polish: viewport-fixed searchable selects, aligned KPI footers, 3-zone recurrence cards, and slim scrollbars', async ({
    page,
    request,
  }) => {
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;

    // Seed two budgets so Dashboard month selector can filter across months
    const marRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-03' },
    });
    expect(marRes.ok()).toBe(true);

    const novRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-11' },
    });
    expect(novRes.ok()).toBe(true);
    const novBudget: { id: string } = await novRes.json();

    await request.post(`${API_BASE}/budgets/${novBudget.id}/transactions`, {
      data: {
        type: 'INCOME',
        description: 'Salário UI Polish',
        amount: 7500.0,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000010',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });
    await request.post(`${API_BASE}/budgets/${novBudget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Aluguel UI Polish',
        amount: 1500.0,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000001',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });
    await request.post(`${API_BASE}/budgets/${novBudget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Água UI Polish',
        amount: 500.0,
        status: 'PENDING',
        categoryId: '10000000-0000-0000-0000-000000000002',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    // 1. Budget Detail: KPI footer alignment & progress bar above divider (desktop) / compact consolidated card (mobile)
    const isMdUp = (page.viewportSize()?.width ?? 1440) >= 768;
    await page.goto(`/budgets/${novBudget.id}`);
    if (isMdUp) {
      await expect(page.getByTestId('budget-summary-cards')).toBeVisible();
      await expect(page.getByTestId('expense-paid-progress')).toContainText('75% pago');

      const progressBox = await page.getByTestId('expense-paid-progress').boundingBox();
      const incomeFooterBox = await page.getByTestId('kpi-footer-income').boundingBox();
      const expenseFooterBox = await page.getByTestId('kpi-footer-expense').boundingBox();
      const balanceFooterBox = await page.getByTestId('kpi-footer-balance').boundingBox();

      expect(progressBox).toBeTruthy();
      expect(incomeFooterBox).toBeTruthy();
      expect(expenseFooterBox).toBeTruthy();
      expect(balanceFooterBox).toBeTruthy();
      expect((progressBox?.y ?? 0) + (progressBox?.height ?? 0)).toBeLessThanOrEqual(
        (expenseFooterBox?.y ?? 0) + 1
      );

      if (isDesktop) {
        expect(
          Math.abs((incomeFooterBox?.y ?? 0) - (expenseFooterBox?.y ?? 0))
        ).toBeLessThanOrEqual(2);
        expect(
          Math.abs((balanceFooterBox?.y ?? 0) - (expenseFooterBox?.y ?? 0))
        ).toBeLessThanOrEqual(2);
      }
    } else {
      const mobileGrid = page.getByTestId('budget-summary-mobile-grid');
      await expect(mobileGrid).toBeVisible();
      await expect(page.getByTestId('mobile-expense-paid-progress')).toContainText('75% pago');
      const mobileGridBox = await mobileGrid.boundingBox();
      expect(mobileGridBox?.height ?? 999).toBeLessThanOrEqual(210);
    }

    // 2. Viewport-fixed <z-select> inside <z-dialog> (no scrollHeight increase, accent-insensitive search, Escape keeps dialog open)
    await page.getByTestId('new-transaction-btn').click();
    await expect(page.getByTestId('z-dialog-overlay')).toBeVisible();

    const dialogBody = page.getByTestId('z-dialog-body');
    const scrollBefore = await dialogBody.evaluate((el) => el.scrollHeight);

    await page.locator('#txn-category').click();
    const panel = page.getByTestId('z-select-panel');
    await expect(panel).toBeVisible();

    const panelMetrics = await panel.evaluate((el) => {
      const style = window.getComputedStyle(el);
      const rect = el.getBoundingClientRect();
      return {
        position: style.position,
        top: rect.top,
        left: rect.left,
        right: rect.right,
        bottom: rect.bottom,
        vw: window.innerWidth,
        vh: window.innerHeight,
      };
    });
    expect(panelMetrics.position).toBe('fixed');
    expect(panelMetrics.left).toBeGreaterThanOrEqual(0);
    expect(panelMetrics.right).toBeLessThanOrEqual(panelMetrics.vw + 1);
    expect(panelMetrics.top).toBeGreaterThanOrEqual(0);
    expect(panelMetrics.bottom).toBeLessThanOrEqual(panelMetrics.vh + 1);

    const scrollAfter = await dialogBody.evaluate((el) => el.scrollHeight);
    expect(scrollAfter).toBe(scrollBefore);

    const catSearch = page.getByTestId('z-select-search');
    await expect(catSearch).toBeVisible();
    await catSearch.fill('alimentacao');
    await expect(panel.getByRole('option', { name: 'Alimentação' })).toBeVisible();

    // First Escape closes only the open select popover, keeping the dialog open
    await page.keyboard.press('Escape');
    await expect(panel).toHaveCount(0);
    await expect(page.getByTestId('z-dialog-overlay')).toBeVisible();

    // Reopen category, filter without accent and select option
    await page.locator('#txn-category').click();
    await expect(page.getByTestId('z-select-search')).toHaveValue('');
    await page.getByTestId('z-select-search').fill('alimentacao');
    await page.getByTestId('z-select-panel').getByRole('option', { name: 'Alimentação' }).click();
    await expect(page.locator('#txn-category')).toContainText('Alimentação');

    // Beneficiary select is searchable
    await page.locator('#txn-beneficiary').click();
    await expect(page.getByTestId('z-select-search')).toBeVisible();
    await page.getByTestId('z-select-search').fill('familia');
    await page.getByTestId('z-select-panel').getByRole('option', { name: 'Família' }).click();
    await expect(page.locator('#txn-beneficiary')).toContainText('Família');

    // Short fixed select (Type) omits search input
    await page.locator('#txn-type').click();
    await expect(page.getByTestId('z-select-panel')).toBeVisible();
    await expect(page.getByTestId('z-select-search')).toHaveCount(0);
    await page.keyboard.press('Escape');
    await expect(page.getByTestId('z-select-panel')).toHaveCount(0);
    await expect(page.getByTestId('z-dialog-overlay')).toBeVisible();

    // Second Escape with no select open closes the dialog
    await page.keyboard.press('Escape');
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);

    // 3. Dashboard searchable month selector
    await page.goto('/dashboard');
    await expect(page.getByTestId('dashboard-month-selector')).toBeVisible();
    await page
      .getByTestId('dashboard-month-selector')
      .getByTestId('z-select-trigger')
      .click();
    await expect(page.getByTestId('z-select-search')).toBeVisible();
    await page.getByTestId('z-select-search').fill('marco');
    await page.getByTestId('z-select-panel').getByRole('option', { name: 'Março 2026' }).click();
    await expect(page.getByTestId('dashboard-title')).toContainText('Março 2026');

    // 4. Recurrence cards in 3 clean zones + maintenance actions
    const suffix = Date.now().toString().slice(-5);
    const richRecName = `Internet Fibra ${suffix}`;
    const minRecName = `Academia ${suffix}`;

    const r1 = await request.post(`${API_BASE}/recurring-transactions`, {
      data: {
        type: 'EXPENSE',
        description: richRecName,
        amount: 149.9,
        amountType: 'FIXED',
        recurrenceType: 'INDEFINITE',
        startMonth: '2026-11',
        dueDay: 15,
        categoryId: '10000000-0000-0000-0000-000000000002',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
        notes: 'Débito automático mensal',
      },
    });
    expect(r1.ok()).toBe(true);

    const r2 = await request.post(`${API_BASE}/recurring-transactions`, {
      data: {
        type: 'EXPENSE',
        description: minRecName,
        amount: 99.9,
        amountType: 'ESTIMATED',
        recurrenceType: 'FIXED_TERM',
        startMonth: '2027-01',
        endMonth: '2027-06',
      },
    });
    expect(r2.ok()).toBe(true);

    await page.goto('/recurrences');
    const richCard = page.getByTestId(`recurrence-card-${richRecName}`);
    const minCard = page.getByTestId(`recurrence-card-${minRecName}`);
    await expect(richCard).toBeVisible();
    await expect(minCard).toBeVisible();

    await expect(richCard.getByTestId('recurrence-card-header')).toContainText(richRecName);
    await expect(richCard.getByTestId('recurrence-card-status')).toContainText('Ativa');
    await expect(richCard.getByTestId('recurrence-card-category')).toContainText('Contas Básicas');
    await expect(richCard.getByTestId('recurrence-card-beneficiary')).toContainText('Família');
    await expect(richCard.getByTestId('recurrence-card-notes')).toContainText('Débito automático');
    expect(await richCard.innerText()).not.toContain('•');
    expect(await minCard.innerText()).not.toContain('•');
    await expect(minCard.getByTestId('recurrence-card-category')).toHaveCount(0);

    if (isDesktop) {
      const boxRich = await richCard.boundingBox();
      const boxMin = await minCard.boundingBox();
      expect(Math.abs((boxRich?.height ?? 0) - (boxMin?.height ?? 0))).toBeLessThanOrEqual(2);
      const footRich = await richCard.getByTestId('recurrence-card-footer').boundingBox();
      const footMin = await minCard.getByTestId('recurrence-card-footer').boundingBox();
      expect(Math.abs((footRich?.y ?? 0) - (footMin?.y ?? 0))).toBeLessThanOrEqual(2);
    }

    // Deactivate & reactivate rich card
    await richCard.getByTestId('recurrence-deactivate-btn').click();
    await page.getByTestId('confirm-deactivate-btn').click();
    await expect(richCard.getByTestId('recurrence-card-status')).toContainText('Inativa');
    await expect(richCard.getByTestId('recurrence-activate-btn')).toBeVisible();

    await richCard.getByTestId('recurrence-activate-btn').click();
    await expect(richCard.getByTestId('recurrence-card-status')).toContainText('Ativa');

    // Edit modal has searchable category select
    await richCard.getByTestId('recurrence-edit-btn').click();
    await expect(page.getByTestId('z-dialog-overlay')).toBeVisible();
    await page.locator('#rec-cat').click();
    await expect(page.getByTestId('z-select-search')).toBeVisible();
    await page.keyboard.press('Escape');
    await page.keyboard.press('Escape');
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);

    // Delete recurrence that has never generated transactions
    await minCard.getByTestId('recurrence-delete-btn').click();
    await page.getByTestId('z-confirm-accept').click();
    await expect(minCard).toHaveCount(0);

    // 5. Global slim scrollbars in Light Mode, Dark Mode, and dark sidebar
    const lightScrollbar = await page.evaluate(() => {
      const rootStyle = window.getComputedStyle(document.documentElement);
      const asideEl = document.querySelector('aside');
      const asideStyle = asideEl ? window.getComputedStyle(asideEl) : null;
      return {
        rootWidth: rootStyle.scrollbarWidth,
        rootThumb: rootStyle.getPropertyValue('--lumo-scrollbar-thumb').trim(),
        asideThumb: asideStyle?.getPropertyValue('--lumo-scrollbar-thumb').trim() ?? '',
      };
    });
    expect(lightScrollbar.rootWidth).toBe('thin');
    expect(lightScrollbar.rootThumb).not.toBe('');
    if (isDesktop) {
      expect(lightScrollbar.asideThumb).not.toBe('');
      expect(lightScrollbar.asideThumb).not.toBe(lightScrollbar.rootThumb);
    }

    if (isDesktop) {
      await page.getByTestId('theme-toggle-desktop').click();
      await page.getByTestId('theme-option-dark').click();
    } else {
      await page.locator('header').getByTestId('theme-toggle-mobile').click();
      await page.getByTestId('theme-option-dark').click();
    }

    await expect(page.locator('html')).toHaveClass(/dark/);
    const darkScrollbar = await page.evaluate(() => {
      const rootStyle = window.getComputedStyle(document.documentElement);
      return {
        rootWidth: rootStyle.scrollbarWidth,
        rootThumb: rootStyle.getPropertyValue('--lumo-scrollbar-thumb').trim(),
      };
    });
    expect(darkScrollbar.rootWidth).toBe('thin');
    expect(darkScrollbar.rootThumb).not.toBe('');
    expect(darkScrollbar.rootThumb).not.toBe(lightScrollbar.rootThumb);
  });

  test('mobile UI polish: responsive headers, touch tooltips, bottom-sheet modals, system theme and footer', async ({
    page,
    request,
  }) => {
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    const viewportW = page.viewportSize()?.width ?? 1440;
    const viewportH = page.viewportSize()?.height ?? 900;

    // Seed a budget with transactions
    const novRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-11' },
    });
    expect(novRes.ok()).toBe(true);
    const novBudget: { id: string } = await novRes.json();

    await request.post(`${API_BASE}/budgets/${novBudget.id}/transactions`, {
      data: {
        type: 'INCOME',
        description: 'Salário Mobile Polish',
        amount: 6000.0,
        status: 'SETTLED',
        categoryId: '10000000-0000-0000-0000-000000000010',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });
    await request.post(`${API_BASE}/budgets/${novBudget.id}/transactions`, {
      data: {
        type: 'EXPENSE',
        description: 'Aluguel Mobile Polish',
        amount: 1500.0,
        status: 'PENDING',
        categoryId: '10000000-0000-0000-0000-000000000001',
        beneficiaryId: '20000000-0000-0000-0000-000000000001',
      },
    });

    // 1. Dashboard: title without "Dashboard", unstacked mobile controls, KPI labels & tooltip, footer
    await page.goto('/dashboard');
    const dashTitle = page.getByTestId('dashboard-title');
    await expect(dashTitle).toHaveText('Novembro 2026');

    const hasHorizontalOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth
    );
    expect(hasHorizontalOverflow).toBe(false);

    const openBudgetBtn = page.getByTestId('dashboard-open-budget-btn');
    const manageBudgetsLink = page.getByTestId('dashboard-manage-budgets-link');
    const monthSelector = page.getByTestId('dashboard-month-selector');
    const openBox = await openBudgetBtn.boundingBox();
    const manageBox = await manageBudgetsLink.boundingBox();
    const monthBox = await monthSelector.boundingBox();
    expect(openBox).toBeTruthy();
    expect(manageBox).toBeTruthy();
    expect(monthBox).toBeTruthy();
    // Both action links share the same horizontal row
    expect(Math.abs((openBox?.y ?? 0) - (manageBox?.y ?? 0))).toBeLessThanOrEqual(2);
    if (!isDesktop) {
      // On mobile, month selector sits on its own row above the 2 side-by-side buttons
      expect((monthBox?.y ?? 0) + (monthBox?.height ?? 0)).toBeLessThanOrEqual(
        (openBox?.y ?? 0) + 2
      );
      await expect(openBudgetBtn).toContainText('Lançamentos');
      await expect(manageBudgetsLink).toContainText('Orçamentos');
    }

    const dashKpiText = await page.getByTestId('dashboard-kpi-cards').innerText();
    expect(dashKpiText).toContain('Recebido');
    expect(dashKpiText).toContain('Pago');
    expect(dashKpiText).not.toContain('Realizado (Recebido)');
    expect(dashKpiText).not.toContain('Realizado (Pago)');

    // Footer visible on authenticated route
    const authFooter = page.getByTestId('app-footer');
    await expect(authFooter).toBeVisible();
    await expect(authFooter).toHaveText('© 2026 Lumo · Made by Tiago Godoy');

    // 2. Budget Detail: responsive back button, unstacked header actions, no select auto-focus, touch tooltip
    await page.goto(`/budgets/${novBudget.id}`);
    await expect(page.getByTestId('budget-detail-title')).toHaveText('Novembro 2026');

    const chartsBtn = page.getByTestId('open-dashboard-charts-btn');
    const newTxnBtn = page.getByTestId('new-transaction-btn');
    const backBtn = page.getByTestId('budget-back-btn');
    const chartsBox = await chartsBtn.boundingBox();
    const newTxnBox = await newTxnBtn.boundingBox();
    const backBox = await backBtn.boundingBox();
    expect(chartsBox).toBeTruthy();
    expect(newTxnBox).toBeTruthy();
    expect(backBox).toBeTruthy();
    expect(Math.abs(chartsBox!.y - newTxnBox!.y)).toBeLessThanOrEqual(4);
    expect(backBox!.x).toBeLessThanOrEqual(chartsBox!.x);
    if (!isDesktop) {
      expect(backBox!.y + backBox!.height).toBeLessThanOrEqual(chartsBox!.y + 2);
    }

    // Searchable select MUST NOT auto-focus search input when opened
    if (!isDesktop) {
      await page.getByTestId('budget-filters-toggle').click();
      await expect(page.getByTestId('budget-advanced-filters')).toBeVisible();
    }
    await page.locator('#filter-category').click();
    await expect(page.getByTestId('z-select-panel')).toBeVisible();
    const searchIsFocused = await page.evaluate(
      () => document.activeElement?.getAttribute('data-testid') === 'z-select-search'
    );
    expect(searchIsFocused).toBe(false);
    await page.keyboard.press('Escape');

    // KPI labels without parentheses + touch/click tooltip clamped inside viewport
    const isMdUp = viewportW >= 768;
    const budgetKpiText = await page
      .getByTestId(isMdUp ? 'budget-summary-cards' : 'budget-summary-mobile-grid')
      .innerText();
    expect(budgetKpiText).toContain('Recebido');
    expect(budgetKpiText).toContain('Pago');
    expect(budgetKpiText).not.toContain('Realizado (Recebido)');
    expect(budgetKpiText).not.toContain('Realizado (Pago)');

    await page
      .getByTestId(isMdUp ? 'budget-kpi-planned-info-income' : 'mobile-kpi-planned-info-balance')
      .click();
    const tooltipPopover = page.getByTestId('z-tooltip-popover');
    await expect(tooltipPopover).toBeVisible();
    const tipBox = await tooltipPopover.boundingBox();
    expect(tipBox).toBeTruthy();
    expect(tipBox!.x).toBeGreaterThanOrEqual(4);
    expect(tipBox!.x + tipBox!.width).toBeLessThanOrEqual(viewportW + 1);
    await page.keyboard.press('Escape');
    await expect(tooltipPopover).toHaveCount(0);

    // 3. Modal: bottom-sheet on mobile with side-by-side footer buttons, centered on desktop
    await newTxnBtn.click();
    const dialogPanel = page.getByTestId('z-dialog-panel');
    await expect(dialogPanel).toBeVisible();
    const panelBox = await dialogPanel.boundingBox();
    expect(panelBox).toBeTruthy();
    if (!isDesktop) {
      // Bottom-sheet anchored to bottom edge
      expect(panelBox!.y + panelBox!.height).toBeGreaterThanOrEqual(viewportH - 2);
      const footerButtons = page.getByTestId('z-dialog-footer').locator('button');
      const btn0 = await footerButtons.nth(0).boundingBox();
      const btn1 = await footerButtons.nth(1).boundingBox();
      expect(btn0).toBeTruthy();
      expect(btn1).toBeTruthy();
      expect(Math.abs(btn0!.y - btn1!.y)).toBeLessThanOrEqual(2);
    } else {
      // Centered modal has space below it
      expect(panelBox!.y + panelBox!.height).toBeLessThan(viewportH - 10);
    }
    await page.keyboard.press('Escape');
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);

    // 4. System theme detection, popover selection, and persistence after reload
    await page.evaluate(() => localStorage.removeItem('lumo-theme'));
    await page.emulateMedia({ colorScheme: 'dark' });
    await page.reload();
    await expect(page.locator('html')).toHaveClass(/dark/);

    // Switch to explicit Light via theme popover and verify persistence after reload
    if (isDesktop) {
      await page.getByTestId('theme-toggle-desktop').click();
    } else {
      await page.locator('header').getByTestId('theme-toggle-mobile').click();
    }
    await expect(page.getByTestId('theme-selector-menu')).toBeVisible();
    await page.getByTestId('theme-option-light').click();
    await expect(page.locator('html')).not.toHaveClass(/dark/);
    expect(await page.evaluate(() => localStorage.getItem('lumo-theme'))).toBe('light');

    await page.reload();
    await expect(page.locator('html')).not.toHaveClass(/dark/);

    // Switch back to Sistema and confirm dark OS preference resumes
    if (isDesktop) {
      await page.getByTestId('theme-toggle-desktop').click();
    } else {
      await page.locator('header').getByTestId('theme-toggle-mobile').click();
    }
    await page.getByTestId('theme-option-system').click();
    await expect(page.locator('html')).toHaveClass(/dark/);
    expect(await page.evaluate(() => localStorage.getItem('lumo-theme'))).toBe('system');

    // 5. Logout and verify theme selector & footer on /login
    if (isDesktop) {
      await page.getByTestId('user-profile-desktop').click();
      await page.getByTestId('profile-popover-logout').click();
    } else {
      await page.getByTestId('user-profile-mobile').click();
      await page.getByTestId('profile-popover-logout').click();
    }
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByTestId('theme-toggle-login')).toBeVisible();
    const loginFooter = page.getByTestId('app-footer');
    await expect(loginFooter).toBeVisible();
    await expect(loginFooter).toHaveText('© 2026 Lumo · Made by Tiago Godoy');

    // Verify login footer spans full width at the bottom below the login card
    const loginBtnBox = await page.getByTestId('google-login-button').boundingBox();
    const loginFooterBox = await loginFooter.boundingBox();
    expect(loginBtnBox).toBeTruthy();
    expect(loginFooterBox).toBeTruthy();
    expect(loginFooterBox!.y).toBeGreaterThan(loginBtnBox!.y + loginBtnBox!.height);
    expect(loginFooterBox!.width).toBeGreaterThanOrEqual(viewportW - 2);
  });

  test('income categories, separated beneficiary & origin, ZardUI date/month pickers and back button placement', async ({
    page,
  }) => {
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    const suffix = Date.now().toString().slice(-4);
    const beneficiaryName = `Tiago ${suffix}`;
    const originName = `Hellen ${suffix}`;

    // 1. Register both Tiago (beneficiary) and Hellen (origin) in Cadastros -> Beneficiários e Origens
    await page.goto('/catalog');
    const benTab = page.getByTestId('tab-beneficiaries');
    await expect(benTab).toContainText('Beneficiários e Origens');
    await benTab.click();

    for (const name of [beneficiaryName, originName]) {
      await page.getByTestId('new-beneficiary-btn').click();
      await page.locator('#ben-name').fill(name);
      await page.getByTestId('save-beneficiary-btn').click();
      await expect(page.getByText(name)).toBeVisible();
    }

    // 2. Create monthly budget via <z-month-picker> (zero native month inputs)
    await page.goto('/budgets');
    await page.getByTestId('empty-create-budget-btn').click();
    await expect(page.locator('input[type="month"]')).toHaveCount(0);
    await selectMonthInPicker(page, page.locator('#competence-month'), '2026-11');
    await page.getByTestId('confirm-create-budget-btn').click();
    await expect(page).toHaveURL(/\/budgets\/[0-9a-f-]+$/);

    // 3. Create INCOME transaction with Reembolso / Rateio, Beneficiário = Tiago, Origem = Hellen, and <z-date-picker>
    await page.getByTestId('new-transaction-btn').click();
    await expect(page.locator('input[type="date"]')).toHaveCount(0);
    await expect(page.getByTestId('txn-origin-field')).toHaveCount(0);

    // Switch type to Receita
    await page.locator('#txn-type').click();
    await page.getByRole('option', { name: 'Receita' }).click();

    // Both Beneficiário and Origem fields are visible
    await expect(page.getByTestId('txn-beneficiary-label')).toHaveText('Beneficiário');
    await expect(page.getByTestId('txn-origin-label')).toHaveText('Origem');

    // Fill description and amount
    await page.getByTestId('txn-description-input').fill('Rateio Netflix');
    await page.locator('#txn-amount').click();
    await page.locator('#txn-amount').fill('27.95');

    // Select due date via <z-date-picker>
    await page.locator('#txn-due').click();
    const datePanel = page.getByTestId('z-date-picker-panel');
    await expect(datePanel).toBeVisible();
    await datePanel.getByTestId('z-date-picker-today').click();
    await expect(datePanel).toHaveCount(0);

    // Select income category Reembolso / Rateio
    await page.locator('#txn-category').click();
    await expect(page.getByRole('option', { name: 'Moradia' })).toHaveCount(0);
    await page.getByRole('option', { name: 'Reembolso / Rateio' }).click();

    // Select Beneficiário = Tiago and Origem = Hellen
    await page.locator('#txn-beneficiary').click();
    await page.getByRole('option', { name: beneficiaryName }).click();

    await page.locator('#txn-origin').click();
    await page.getByRole('option', { name: originName }).click();

    await page.getByTestId('txn-save-btn').click();

    if (isDesktop) {
      const row = page.getByTestId('txn-row-Rateio Netflix');
      await expect(row).toBeVisible();
      await expect(row.getByTestId('txn-beneficiary-cell')).toHaveText(beneficiaryName);
      await expect(row.getByTestId('txn-origin-cell')).toHaveText(originName);
    } else {
      const mobileList = page.getByTestId('transactions-mobile-cards');
      await expect(mobileList.getByText('Rateio Netflix')).toBeVisible();
      const benChip = mobileList.getByTestId('mobile-txn-beneficiary').first();
      await expect(benChip).toHaveText(beneficiaryName);
      await expect(benChip).toHaveAttribute('aria-label', `Beneficiário: ${beneficiaryName}`);
      await expect(mobileList.getByTestId('mobile-txn-origin').first()).toContainText(
        `Origem: ${originName}`
      );
      await expect(mobileList.getByTestId('mobile-txn-due-date').first()).toBeVisible();
    }

    // 4. Verify back link placement (top-left above/left of actions) & navigation
    const newTxnBtn = page.getByTestId('new-transaction-btn');
    const backBtn = page.getByTestId('budget-back-btn');
    const newTxnBox = await newTxnBtn.boundingBox();
    const backBox = await backBtn.boundingBox();
    expect(newTxnBox).toBeTruthy();
    expect(backBox).toBeTruthy();
    expect(backBox!.x).toBeLessThan(newTxnBox!.x);

    const hasHorizontalOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth
    );
    expect(hasHorizontalOverflow).toBe(false);

    await expect(backBtn).toContainText('Orçamentos');
    await backBtn.click();
    await expect(page).toHaveURL(/\/budgets$/);

    // 5. Recurrences: switch to INCOME, verify Reembolso / Rateio + Beneficiário + Origem + <z-month-picker>
    await page.goto('/recurrences');
    await page.getByTestId('new-recurrence-btn').click();
    await expect(page.locator('input[type="month"]')).toHaveCount(0);
    await expect(page.getByTestId('rec-origin-field')).toHaveCount(0);

    await page.locator('#rec-type').click();
    await page.getByRole('option', { name: 'Receita' }).click();
    await expect(page.getByTestId('rec-beneficiary-label')).toHaveText('Beneficiário');
    await expect(page.getByTestId('rec-origin-label')).toHaveText('Origem');

    await page.getByTestId('rec-description-input').fill(`Rateio Recorrente ${suffix}`);
    await page.locator('#rec-amount').click();
    await page.locator('#rec-amount').fill('30');
    await selectMonthInPicker(page, page.locator('#rec-start-month'), '2026-11');

    await page.locator('#rec-cat').click();
    await page.getByRole('option', { name: 'Reembolso / Rateio' }).click();

    await page.locator('#rec-ben').click();
    await page.getByRole('option', { name: beneficiaryName }).click();

    await page.locator('#rec-origin').click();
    await page.getByRole('option', { name: originName }).click();

    await page.getByTestId('rec-save-btn').click();
    const recCard = page.getByTestId(`recurrence-card-Rateio Recorrente ${suffix}`);
    await expect(recCard).toBeVisible();
    await expect(recCard.getByTestId('recurrence-card-beneficiary')).toContainText(`Beneficiário: ${beneficiaryName}`);
    await expect(recCard.getByTestId('recurrence-card-origin')).toContainText(`Origem: ${originName}`);
  });

  test('grouped transactions ordering (amount DESC), continuous list, mobile KPI <= 210px, and collapsible filters', async ({
    page,
    request,
  }) => {
    const viewportW = page.viewportSize()?.width ?? 1440;
    const isDesktop = viewportW >= 1024;
    const isMdUp = viewportW >= 768;

    const hellenRes = await request.post(`${API_BASE}/beneficiaries`, {
      data: { name: `Hellen Order ${Date.now().toString().slice(-4)}` },
    });
    expect(hellenRes.ok()).toBe(true);
    const hellen: { id: string; name: string } = await hellenRes.json();

    const budgetRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2027-03' },
    });
    expect(budgetRes.ok()).toBe(true);
    const budget: { id: string } = await budgetRes.json();

    // Seed incomes & expenses out of order (including large amount >= R$ 100.000,00 and tie-breakers)
    const seed = [
      { type: 'EXPENSE', description: 'Internet Ord', amount: 150, status: 'PENDING', dueDate: '2027-03-02' },
      { type: 'INCOME', description: 'Freelance Ord', amount: 1000, status: 'PENDING', dueDate: '2027-03-25', originId: hellen.id },
      { type: 'EXPENSE', description: 'Aluguel Ord', amount: 2400, status: 'SETTLED', dueDate: '2027-03-20' },
      { type: 'INCOME', description: 'Salário Alto Ord', amount: 125000, status: 'SETTLED', dueDate: '2027-03-05' },
      { type: 'EXPENSE', description: 'Academia Ord', amount: 500, status: 'PENDING', dueDate: '2027-03-08' },
      { type: 'INCOME', description: 'Reembolso Sem Data Ord', amount: 1000, status: 'PENDING', dueDate: null },
    ];
    for (const item of seed) {
      const r = await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, { data: item });
      expect(r.ok()).toBe(true);
    }

    // Verify API contract { incomes, expenses } ordering
    const apiGroupedRes = await request.get(`${API_BASE}/budgets/${budget.id}/transactions`);
    expect(apiGroupedRes.ok()).toBe(true);
    const apiGrouped: { incomes: { description: string }[]; expenses: { description: string }[] } =
      await apiGroupedRes.json();
    expect(apiGrouped.incomes.map((t) => t.description)).toEqual([
      'Salário Alto Ord',
      'Freelance Ord',
      'Reembolso Sem Data Ord',
    ]);
    expect(apiGrouped.expenses.map((t) => t.description)).toEqual([
      'Aluguel Ord',
      'Academia Ord',
      'Internet Ord',
    ]);

    await page.goto(`/budgets/${budget.id}`);

    // Tab order: Todas, Receitas, Despesas (auto-waits for lazy route render)
    await expect(page.locator('[data-testid^="tab-type-"]')).toHaveText([
      'Todas',
      'Receitas',
      'Despesas',
    ]);

    // Grouped sections on Todas tab (incomes then expenses)
    const expectedOrder = [
      'Salário Alto Ord',
      'Freelance Ord',
      'Reembolso Sem Data Ord',
      'Aluguel Ord',
      'Academia Ord',
      'Internet Ord',
    ];
    if (isDesktop) {
      await expect(page.getByTestId('txn-group-header-INCOME')).toBeVisible();
      await expect(page.getByTestId('txn-group-header-EXPENSE')).toBeVisible();
      const rowsLocator = page.locator('[data-testid="transactions-table"] tbody tr[data-testid^="txn-row-"]');
      await expect(rowsLocator).toHaveCount(6);
      const rowTexts = await rowsLocator.allInnerTexts();
      let prevIdx = -1;
      for (const label of expectedOrder) {
        const idx = rowTexts.findIndex((t) => t.includes(label));
        expect(idx).toBeGreaterThan(prevIdx);
        prevIdx = idx;
      }

      // Desktop 1440x900 table must fit without horizontal overflow and Edit button must be fully visible
      const tableMetrics = await page.evaluate(() => {
        const table = document.querySelector('[data-testid="transactions-table"]') as HTMLElement | null;
        const wrapper = table?.parentElement ?? null;
        const firstEdit = table?.querySelector(
          'tbody tr[data-testid^="txn-row-"] button[aria-label^="Editar "]'
        ) as HTMLElement | null;
        const editRect = firstEdit?.getBoundingClientRect() ?? null;
        const wrapRect = wrapper?.getBoundingClientRect() ?? null;
        return {
          tableScrollW: table?.scrollWidth ?? 0,
          wrapClientW: wrapper?.clientWidth ?? 0,
          editRight: editRect?.right ?? 0,
          wrapRight: wrapRect?.right ?? 0,
        };
      });
      expect(tableMetrics.tableScrollW).toBeLessThanOrEqual(tableMetrics.wrapClientW + 1);
      expect(tableMetrics.editRight).toBeLessThanOrEqual(tableMetrics.wrapRight + 1);

      await expect(page.getByTestId('budget-summary-cards')).toBeVisible();
      await expect(page.getByTestId('budget-summary-mobile-grid')).toBeHidden();
      await expect(page.getByTestId('budget-filters-toggle')).toBeHidden();
      await expect(page.locator('#filter-status')).toBeVisible();
      await expect(page.locator('#filter-origin')).toBeVisible();

      // Switching to Despesas hides group section headers
      await page.getByTestId('tab-type-EXPENSE').click();
      await expect(page.getByTestId('txn-group-header-INCOME')).toHaveCount(0);
      await expect(page.getByTestId('txn-group-header-EXPENSE')).toHaveCount(0);
    } else {
      const mobileList = page.getByTestId('transactions-mobile-cards');
      await expect(mobileList.getByTestId('mobile-txn-group-header-INCOME')).toBeVisible();
      await expect(mobileList.getByTestId('mobile-txn-group-header-EXPENSE')).toBeVisible();
      await expect(mobileList.getByText('Internet Ord')).toBeVisible();
      const mobileCardsText = await mobileList.innerText();
      let prevPos = -1;
      for (const label of expectedOrder) {
        const pos = mobileCardsText.indexOf(label);
        expect(pos).toBeGreaterThan(prevPos);
        prevPos = pos;
      }
      if (!isMdUp) {
        const mobileGrid = page.getByTestId('budget-summary-mobile-grid');
        await expect(mobileGrid).toBeVisible();
        await expect(page.getByTestId('budget-summary-cards')).toBeHidden();

        const c1 = page.getByTestId('mobile-kpi-card-income');
        const c2 = page.getByTestId('mobile-kpi-card-expense');
        const c3 = page.getByTestId('mobile-kpi-card-balance');
        const c4 = page.getByTestId('mobile-kpi-card-progress');
        await expect(c1).toBeVisible();
        await expect(c2).toBeVisible();
        await expect(c3).toBeVisible();
        await expect(c4).toBeVisible();
        await expect(page.getByTestId('mobile-summary-remaining-expense')).toContainText('650,00');

        const b1 = await c1.boundingBox();
        const b2 = await c2.boundingBox();
        const b3 = await c3.boundingBox();
        const b4 = await c4.boundingBox();
        expect(b1 && b2 && b3 && b4).toBeTruthy();
        expect(Math.abs(b1!.y - b2!.y)).toBeLessThanOrEqual(2);
        expect(Math.abs(b3!.y - b4!.y)).toBeLessThanOrEqual(2);
        expect(b3!.y).toBeGreaterThan(b1!.y + b1!.height - 1);

        const gridBox = await mobileGrid.boundingBox();
        expect(gridBox?.height ?? 999).toBeLessThanOrEqual(210);
      }

      const hasOverflow = await page.evaluate(
        () => document.documentElement.scrollWidth > window.innerWidth
      );
      expect(hasOverflow).toBe(false);

      // Filters collapsed by default on < 1024px
      const toggleBtn = page.getByTestId('budget-filters-toggle');
      await expect(toggleBtn).toBeVisible();
      await expect(toggleBtn).toHaveAttribute('aria-expanded', 'false');
      await expect(page.getByTestId('budget-advanced-filters')).toBeHidden();

      await toggleBtn.click();
      await expect(toggleBtn).toHaveAttribute('aria-expanded', 'true');
      await expect(page.getByTestId('budget-advanced-filters')).toBeVisible();

      // Apply Status + Origem -> badge = 2
      await page.locator('#filter-status').click();
      await page.getByTestId('z-select-panel').getByRole('option', { name: 'Pendente' }).click();
      await expect(page.getByTestId('budget-filters-badge')).toHaveText('1');

      await page.locator('#filter-origin').click();
      await page.getByTestId('z-select-panel').getByRole('option', { name: hellen.name }).click();
      await expect(page.getByTestId('budget-filters-badge')).toHaveText('2');

      // Switch to Despesas -> clears originId -> badge = 1
      await page.getByTestId('tab-type-EXPENSE').click();
      await expect(page.getByTestId('budget-filters-badge')).toHaveText('1');
    }
  });

  test('cold-start boot skeleton (shell & login) with 2s notice and page skeletons', async ({
    page,
    request,
  }) => {
    const budgetRes = await request.post(`${API_BASE}/budgets`, {
      data: { competenceMonth: '2026-11' },
    });
    expect(budgetRes.ok()).toBe(true);
    const budget: { id: string } = await budgetRes.json();

    await request.post(`${API_BASE}/budgets/${budget.id}/transactions`, {
      data: { type: 'INCOME', description: 'Salário Skeleton', amount: 5000, status: 'SETTLED' },
    });

    // Helper for deterministic deferred route release
    const deferRoute = async (pattern: string) => {
      let release!: () => void;
      const gate = new Promise<void>((resolve) => {
        release = resolve;
      });
      await page.route(pattern, async (route) => {
        await gate;
        await route.continue();
      });
      return {
        release,
        cleanup: () => page.unroute(pattern),
      };
    };

    // 1. Authenticated cold-start boot skeleton with > 2000ms notice (deterministic gate)
    const authGate = await deferRoute('**/api/v1/auth/me');
    await page.goto('/dashboard', { waitUntil: 'commit' });
    await expect(page.getByTestId('boot-shell-skeleton')).toBeVisible();
    await expect(page.getByTestId('boot-slow-notice')).toBeVisible({ timeout: 4500 });
    await expect(page.getByTestId('boot-slow-notice')).toContainText('Conectando ao servidor...');
    await expect(page.getByTestId('boot-slow-notice')).toHaveAttribute('role', 'status');
    authGate.release();
    await expect(page.getByTestId('boot-shell-skeleton')).toHaveCount(0, { timeout: 6000 });
    await expect(page.getByTestId('dashboard-kpi-cards')).toBeVisible();
    await authGate.cleanup();

    // 2. Dashboard skeleton
    const dashGate = await deferRoute('**/api/v1/budgets');
    await page.goto('/dashboard', { waitUntil: 'commit' });
    await expect(page.getByTestId('dashboard-skeleton')).toBeVisible();
    await expect(page.getByTestId('dashboard-kpi-skeleton-card')).toHaveCount(4);
    await expect(page.getByTestId('dashboard-chart-skeleton-card')).toHaveCount(4);
    dashGate.release();
    await expect(page.getByTestId('dashboard-skeleton')).toHaveCount(0);
    await expect(page.getByTestId('dashboard-kpi-cards')).toBeVisible();
    await dashGate.cleanup();

    // 3. Budgets list skeleton
    const budgetsGate = await deferRoute('**/api/v1/budgets');
    await page.goto('/budgets', { waitUntil: 'commit' });
    await expect(page.getByTestId('budgets-list-skeleton')).toBeVisible();
    budgetsGate.release();
    await expect(page.getByTestId('budgets-list-skeleton')).toHaveCount(0);
    await expect(page.getByTestId('budget-card-2026-11')).toBeVisible();
    await budgetsGate.cleanup();

    // 4. Budget detail initial skeleton + filter reload list-only skeleton
    const detailGate = await deferRoute(`**/api/v1/budgets/${budget.id}`);
    await page.goto(`/budgets/${budget.id}`, { waitUntil: 'commit' });
    await expect(page.getByTestId('budget-title-skeleton')).toBeVisible();
    await expect(page.getByTestId('budget-kpi-skeleton')).toBeVisible();
    await expect(page.getByTestId('budget-transactions-skeleton')).toBeVisible();
    detailGate.release();
    await expect(page.getByTestId('budget-kpi-skeleton')).toHaveCount(0);
    await detailGate.cleanup();

    const filterGate = await deferRoute(`**/api/v1/budgets/${budget.id}/transactions*`);
    await page.getByTestId('tab-type-EXPENSE').click();
    await expect(page.getByTestId('budget-transactions-skeleton')).toBeVisible();
    const isMdUp = (page.viewportSize()?.width ?? 1440) >= 768;
    await expect(
      page.getByTestId(isMdUp ? 'budget-summary-cards' : 'budget-summary-mobile-grid')
    ).toBeVisible();
    filterGate.release();
    await expect(page.getByTestId('budget-transactions-skeleton')).toHaveCount(0);
    await filterGate.cleanup();

    // 5. Recurrences skeleton (no premature empty state)
    const recGate = await deferRoute('**/api/v1/recurring-transactions*');
    await page.goto('/recurrences', { waitUntil: 'commit' });
    await expect(page.getByTestId('recurrences-skeleton')).toBeVisible();
    await expect(page.getByText('Nenhuma recorrência cadastrada ainda.')).toHaveCount(0);
    recGate.release();
    await expect(page.getByTestId('recurrences-skeleton')).toHaveCount(0);
    await recGate.cleanup();

    // 6. Catalog skeleton (no premature (0) count)
    const catGate = await deferRoute('**/api/v1/categories');
    await page.goto('/catalog', { waitUntil: 'commit' });
    await expect(page.getByTestId('catalog-skeleton')).toBeVisible();
    await expect(page.getByTestId('tab-categories')).not.toContainText('(0)');
    catGate.release();
    await expect(page.getByTestId('catalog-skeleton')).toHaveCount(0);
    await catGate.cleanup();
  });
});

test.describe('Lumo Skeleton Error Resilience', () => {
  let pageErrors: string[] = [];

  test.beforeEach(async ({ page }) => {
    pageErrors = [];
    page.on('pageerror', (err) => {
      pageErrors.push(err.message);
    });
  });

  test.afterEach(() => {
    expect(pageErrors, 'Zero uncaught page errors').toEqual([]);
  });

  test('shows login boot skeleton with 2s notice when unauthenticated auth/me is slow (401)', async ({
    page,
  }) => {
    await page.context().clearCookies();
    let releaseAuth!: () => void;
    const authGate = new Promise<void>((resolve) => {
      releaseAuth = resolve;
    });
    await page.route('**/api/v1/auth/me', async (route) => {
      await authGate;
      await route.fulfill({
        status: 401,
        contentType: 'application/problem+json',
        body: JSON.stringify({ title: 'Unauthorized', status: 401, detail: 'Not authenticated' }),
      });
    });

    await page.goto('/login', { waitUntil: 'commit' });
    await expect(page.getByTestId('boot-login-skeleton')).toBeVisible();
    await expect(page.getByTestId('boot-shell-skeleton')).toHaveCount(0);
    await expect(page.getByTestId('boot-slow-notice')).toBeVisible({ timeout: 4500 });
    await expect(page.getByTestId('boot-slow-notice')).toContainText('Conectando ao servidor...');
    releaseAuth();
    await expect(page.getByTestId('boot-login-skeleton')).toHaveCount(0, { timeout: 6000 });
    await expect(page.getByTestId('google-login-button')).toBeVisible();
    await page.unroute('**/api/v1/auth/me');
  });

  test('clears page skeleton and shows error toast when budgets API returns 500', async ({ page }) => {
    const browserAuth = await page.request.post('/api/v1/auth/dev-login');
    expect(browserAuth.ok()).toBe(true);

    await page.route('**/api/v1/budgets', async (route) => {
      await route.fulfill({
        status: 500,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          title: 'Internal Server Error',
          status: 500,
          detail: 'Falha simulada ao carregar orçamentos',
        }),
      });
    });

    await page.goto('/budgets');
    await expect(page.getByTestId('budgets-list-skeleton')).toHaveCount(0);
    await expect(page.getByTestId('z-toast-error')).toBeVisible();
    await expect(page.getByTestId('z-toast-error')).toContainText('Falha simulada ao carregar orçamentos');
    await page.unroute('**/api/v1/budgets');
  });

  test('clears boot skeleton and redirects to /login when auth/me returns 500', async ({ page }) => {
    await page.context().clearCookies();
    await page.route('**/api/v1/auth/me', async (route) => {
      await route.fulfill({
        status: 500,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          title: 'Internal Server Error',
          status: 500,
          detail: 'Database unavailable',
        }),
      });
    });

    await page.goto('/dashboard');
    await expect(page.getByTestId('boot-shell-skeleton')).toHaveCount(0);
    await expect(page).toHaveURL(/\/login/);
    await page.unroute('**/api/v1/auth/me');
  });
});

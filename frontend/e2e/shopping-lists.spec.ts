import { APIRequestContext, Page, expect, test } from '@playwright/test';

const API_BASE = process.env['LUMO_API_URL'] || 'http://localhost:8080/api/v1';
const UNKNOWN_LIST_ID = '00000000-0000-0000-0000-000000000000';

async function resetShoppingLists(request: APIRequestContext): Promise<void> {
  const authRes = await request.post(`${API_BASE}/auth/dev-login`);
  expect(authRes.ok(), 'Dev login for shopping E2E reset should succeed').toBe(true);

  for (const status of ['ACTIVE', 'COMPLETED']) {
    const res = await request.get(`${API_BASE}/shopping-lists?status=${status}`);
    if (res.ok()) {
      const lists: { id: string }[] = await res.json();
      for (const list of lists) {
        await request.delete(`${API_BASE}/shopping-lists/${list.id}`);
      }
    }
  }
}

async function assertNoHorizontalOverflow(page: Page): Promise<void> {
  const metrics = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
  }));
  expect(
    metrics.scrollWidth,
    `Horizontal overflow detected: scrollWidth=${metrics.scrollWidth} > clientWidth=${metrics.clientWidth}`
  ).toBeLessThanOrEqual(metrics.clientWidth);
}

async function quickAddItem(page: Page, name: string): Promise<void> {
  const input = page.getByTestId('quick-add-input');
  await input.fill(name);
  await input.press('Enter');
  await expect(page.getByTestId('shopping-item-row').filter({ hasText: name })).toBeVisible();
  await expect(input).toHaveValue('');
  await expect(input).toBeFocused();
}

test.describe('Shopping Lists Full-Stack E2E', () => {
  let consoleErrors: string[] = [];
  let pageErrors: string[] = [];
  let allowExpected404 = false;

  test.beforeEach(async ({ page, request }) => {
    consoleErrors = [];
    pageErrors = [];
    allowExpected404 = false;

    page.on('console', (msg) => {
      if (msg.type() === 'error') {
        const text = msg.text();
        if (allowExpected404 && text.includes('status of 404')) {
          return;
        }
        consoleErrors.push(text);
      }
    });
    page.on('pageerror', (err) => {
      pageErrors.push(err.message);
    });

    await resetShoppingLists(request);
    const browserAuth = await page.request.post('/api/v1/auth/dev-login');
    expect(browserAuth.ok(), 'Dev login for browser E2E context should succeed').toBe(true);
  });

  test.afterEach(() => {
    expect(pageErrors, 'Zero uncaught page errors').toEqual([]);
    expect(consoleErrors, 'Zero unexpected console errors').toEqual([]);
  });

  test('full shopping lists lifecycle on desktop and mobile', async ({ page }) => {
    const isDesktop = (page.viewportSize()?.width ?? 1440) >= 1024;
    if (isDesktop) {
      await page.setViewportSize({ width: 1280, height: 800 });
    }

    // 1. Navigate via sidebar (desktop) or mobile drawer to /shopping-lists
    await page.goto('/dashboard');
    await expect(page).toHaveURL(/\/dashboard$/);

    if (isDesktop) {
      await page.getByTestId('desktop-sidebar').getByRole('link', { name: 'Lista de Compras' }).click();
    } else {
      await page.getByTestId('mobile-menu-toggle').click();
      await page.getByTestId('mobile-drawer').getByRole('link', { name: 'Lista de Compras' }).click();
    }

    await expect(page).toHaveURL(/\/shopping-lists$/);
    await expect(page.getByRole('heading', { name: 'Lista de Compras' })).toBeVisible();
    await expect(page.getByTestId('shopping-lists-empty')).toBeVisible();
    await assertNoHorizontalOverflow(page);

    // 2. Create generic list and verify redirect to /shopping-lists/:id
    await page.getByTestId('new-shopping-list-btn').locator('button').click();
    const createDialogPanel = page.getByTestId('z-dialog-panel');
    await expect(createDialogPanel).toBeVisible();
    if (!isDesktop) {
      const viewportH = page.viewportSize()?.height ?? 844;
      const panelBox = await createDialogPanel.boundingBox();
      expect(panelBox).toBeTruthy();
      expect(panelBox!.x).toBeGreaterThanOrEqual(12);
      expect(panelBox!.y).toBeGreaterThan(40);
      expect(panelBox!.y + panelBox!.height).toBeLessThan(viewportH - 40);
      await expect(page.getByTestId('z-dialog-handle')).toHaveCount(0);
    }
    await page.getByTestId('shopping-list-title-input').fill('Casa e Escritório');
    await page.getByTestId('shopping-list-submit-btn').locator('button').click();

    await expect(page).toHaveURL(/\/shopping-lists\/[0-9a-f-]+$/);
    const sourceListUrl = page.url();
    await expect(page.getByTestId('shopping-detail-title')).toHaveText('Casa e Escritório');

    // 3. Quick-add 3 items sequentially via Enter retaining focus; verify flat list without section headers
    await quickAddItem(page, 'Cabo HDMI');
    await quickAddItem(page, 'Mouse');
    await quickAddItem(page, 'Teclado');

    await expect(page.getByTestId('pending-items-flat')).toBeVisible();
    await expect(page.getByTestId('pending-section-group')).toHaveCount(0);
    await expect(page.getByTestId('pending-items-flat')).not.toContainText('Sem seção');
    await expect(page.getByTestId('pending-items-flat')).not.toContainText('Outros');
    await assertNoHorizontalOverflow(page);

    // 4. Edit item with decimal quantity 0,333 kg and unit price 29,90 -> live subtotal R$ 9,96
    const caboRow = page.getByTestId('shopping-item-row').filter({ hasText: 'Cabo HDMI' });
    await caboRow.getByTestId('item-row-body').click();
    await expect(page.getByTestId('item-subtotal-preview')).toBeVisible();

    await page.locator('#shopping-item-quantity').fill('0,333');
    await page.getByTestId('item-unit-select').getByTestId('z-select-trigger').click();
    await page.getByTestId('z-select-listbox').getByRole('option', { name: 'kg', exact: true }).click();
    await page.locator('#shopping-item-unit-price').fill('29,90');

    await expect(page.getByTestId('item-subtotal-preview')).toContainText('9,96');
    await page.getByTestId('item-save-btn').locator('button').click();
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);
    await expect(caboRow).toContainText('0,333 kg');
    await expect(caboRow).toContainText('9,96');

    // 5. Verify >=44x44px checkbox target and toggle item purchased -> check totals & collapsible Comprados
    const caboCheckbox = caboRow.getByTestId('item-checkbox');
    const box = await caboCheckbox.boundingBox();
    expect(box, 'Checkbox target bounding box must exist').not.toBeNull();
    expect(box!.width).toBeGreaterThanOrEqual(44);
    expect(box!.height).toBeGreaterThanOrEqual(44);

    await caboCheckbox.click();
    await expect(page.getByTestId('summary-cart-total')).toContainText('9,96');
    await expect(page.getByTestId('summary-estimated-total')).toContainText('9,96');
    await expect(page.getByTestId('summary-progress')).toContainText('1 de 3 comprados');

    const purchasedToggle = page.getByTestId('purchased-section-toggle');
    await expect(purchasedToggle).toContainText('Comprados (1)');
    await expect(page.getByTestId('purchased-items-list')).toBeVisible();
    await purchasedToggle.click();
    await expect(page.getByTestId('purchased-items-list')).toHaveCount(0);
    await purchasedToggle.click();
    await expect(page.getByTestId('purchased-items-list')).toBeVisible();

    // 6. Add preset section "Hortifruti" and custom section "Quarto", verify grouping & chip reuse
    const mouseRow = page.getByTestId('shopping-item-row').filter({ hasText: 'Mouse' });
    await mouseRow.getByTestId('item-row-body').click();
    await page.getByTestId('section-chip-Hortifruti').click();
    await page.getByTestId('item-save-btn').locator('button').click();
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);

    const tecladoRow = page.getByTestId('shopping-item-row').filter({ hasText: 'Teclado' });
    await tecladoRow.getByTestId('item-row-body').click();
    await page.getByTestId('item-section-input').fill('Quarto');
    await page.getByTestId('item-save-btn').locator('button').click();
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);

    await quickAddItem(page, 'Pilha');

    const groupLabels = await page
      .getByTestId('pending-section-group')
      .evaluateAll((els) => els.map((el) => el.getAttribute('data-section-label')));
    expect(groupLabels).toEqual(['Hortifruti', 'Quarto', 'Sem seção']);

    // Reopen edit dialog verifying custom section "Quarto" appears as reusable chip
    const pilhaRow = page.getByTestId('shopping-item-row').filter({ hasText: 'Pilha' });
    await pilhaRow.getByTestId('item-row-body').click();
    await expect(page.getByTestId('section-chip-Quarto')).toBeVisible();
    await page.getByTestId('z-dialog-close').click();
    await expect(page.getByTestId('z-dialog-overlay')).toHaveCount(0);

    // 7. Instant search filters items without changing full-list totals
    const searchInput = page.getByTestId('shopping-search-input');
    await searchInput.fill('quarto');
    await expect(page.getByTestId('shopping-item-row')).toHaveCount(1);
    await expect(page.getByTestId('shopping-item-row').first()).toContainText('Teclado');
    await expect(page.getByTestId('summary-cart-total')).toContainText('9,96');
    await expect(page.getByTestId('summary-estimated-total')).toContainText('9,96');
    await searchInput.fill('');

    // 8. Dark mode check
    const themeToggle = page.getByTestId(isDesktop ? 'theme-toggle-desktop' : 'theme-toggle-mobile');
    await themeToggle.click();
    await page.getByTestId('theme-option-dark').click();
    await expect(page.locator('html')).toHaveClass(/dark/);
    await assertNoHorizontalOverflow(page);

    await themeToggle.click();
    await page.getByTestId('theme-option-light').click();
    await expect(page.locator('html')).not.toHaveClass(/dark/);

    // 9. Complete list with 3 pending items -> verify exact count in confirm dialog & read-only banner
    await page.getByTestId('complete-list-btn').locator('button').click();
    const confirmDialog = page.getByTestId('z-confirm-dialog');
    await expect(confirmDialog).toContainText('3 itens não comprados');
    await confirmDialog.getByTestId('z-confirm-accept').click();

    await expect(page.getByTestId('readonly-banner')).toContainText('Lista concluída — somente leitura');
    await expect(page.getByTestId('quick-add-input')).toHaveCount(0);
    await expect(page.getByTestId('reopen-list-btn')).toBeVisible();
    await expect(page.getByTestId('item-checkbox').first()).toBeDisabled();
    await expect(page.getByTestId('item-row-body').first()).toBeDisabled();
    await assertNoHorizontalOverflow(page);

    // Verify in "Concluídas" tab
    await page.getByTestId('shopping-back-btn').click();
    await expect(page).toHaveURL(/\/shopping-lists$/);
    await page.getByTestId('tab-completed').click();
    await expect(page.getByTestId('shopping-list-card').filter({ hasText: 'Casa e Escritório' })).toBeVisible();

    // 10. Duplicate completed list with keepPrices: true
    await page.goto(sourceListUrl);
    await expect(page.getByTestId('readonly-banner')).toBeVisible();
    await page.getByTestId('duplicate-list-btn').locator('button').click();
    await expect(page.getByTestId('duplicate-list-title-input')).toHaveValue('Casa e Escritório (cópia)');
    await expect(page.locator('#duplicate-keep-prices')).toBeChecked();
    await page.getByTestId('duplicate-list-submit-btn').locator('button').click();

    await expect(page).not.toHaveURL(sourceListUrl);
    await expect(page).toHaveURL(/\/shopping-lists\/[0-9a-f-]+$/);
    await expect(page.getByTestId('shopping-detail-title')).toHaveText('Casa e Escritório (cópia)');
    await expect(page.getByTestId('summary-progress')).toContainText('0 de 4 comprados');
    await expect(page.getByTestId('summary-estimated-total')).toContainText('9,96');

    // 11. Duplicate completed list with keepPrices: false
    await page.goto(sourceListUrl);
    await page.getByTestId('duplicate-list-btn').locator('button').click();
    await page.getByTestId('duplicate-list-title-input').fill('Sem Preços');
    await page.locator('#duplicate-keep-prices').uncheck();
    await page.getByTestId('duplicate-list-submit-btn').locator('button').click();

    await expect(page).not.toHaveURL(sourceListUrl);
    await expect(page).toHaveURL(/\/shopping-lists\/[0-9a-f-]+$/);
    await expect(page.getByTestId('shopping-detail-title')).toHaveText('Sem Preços');
    await expect(page.getByTestId('summary-estimated-total')).toContainText('0,00');
    await expect(page.getByTestId('summary-priced-count')).toContainText('0 de 4 com preço');

    // 12. Reopen original list, test "Desmarcar todos" and "Limpar comprados"
    await page.goto(sourceListUrl);
    await page.getByTestId('reopen-list-btn').locator('button').click();
    await expect(page.getByTestId('readonly-banner')).toHaveCount(0);
    await expect(page.getByTestId('quick-add-input')).toBeVisible();

    await page.getByTestId('uncheck-all-btn').locator('button').click();
    await page.getByTestId('z-confirm-accept').click();
    await expect(page.getByTestId('summary-progress')).toContainText('0 de 4 comprados');

    await page.getByTestId('shopping-item-row').filter({ hasText: 'Cabo HDMI' }).getByTestId('item-checkbox').click();
    await expect(page.getByTestId('summary-progress')).toContainText('1 de 4 comprados');
    await page.getByTestId('clear-purchased-btn').locator('button').click();
    await page.getByTestId('z-confirm-accept').click();
    await expect(page.getByTestId('summary-progress')).toContainText('0 de 3 comprados');
    await expect(page.getByTestId('shopping-item-row').filter({ hasText: 'Cabo HDMI' })).toHaveCount(0);

    // 13. Delete list with confirmation
    await page.getByTestId('delete-list-btn').locator('button').click();
    await page.getByTestId('z-confirm-accept').click();
    await expect(page).toHaveURL(/\/shopping-lists$/);
    await assertNoHorizontalOverflow(page);
  });

  test('renders 404 not-found state for unknown shopping list id', async ({ page }) => {
    allowExpected404 = true;
    await page.goto(`/shopping-lists/${UNKNOWN_LIST_ID}`);

    await expect(page.getByTestId('shopping-list-not-found')).toBeVisible();
    await expect(page.getByTestId('shopping-list-not-found')).toContainText('Lista não encontrada');
    await assertNoHorizontalOverflow(page);

    await page.getByTestId('not-found-back-btn').click();
    await expect(page).toHaveURL(/\/shopping-lists$/);
  });
});

import { expect, Page, test } from '@playwright/test';

// The route of the intent (doc/intent.md), once, in order: S1 to S11. Runs on a fresh FCD-studio with the test basis
// (e2e/fixtures/fcd-basis, version 1.0.0) and an empty workspace. Each test leaves the state for the next one.
test.describe.configure({ mode: 'serial' });

const count = (page: Page, name: string) => page.locator(`[data-count="${name}"]`);

async function openFcd(page: Page, id: string) {
  await page.goto('/');
  await page.getByLabel('Kies een FCD').selectOption(id);
  await expect(page.locator('h1')).toBeVisible();
}

async function openPolicy(page: Page, name: string) {
  await page.getByRole('tab', { name: 'Policies' }).click();
  await page.locator(`[data-policy="${name}"]`).click();
}

async function save(page: Page) {
  await page.getByRole('button', { name: 'Opslaan', exact: true }).click();
  await expect(page.getByRole('status')).toContainText('Opgeslagen');
}

async function generate(page: Page, part: 'gelijk' | 'patch' | 'minor' | 'major') {
  await page.getByRole('tab', { name: 'Genereren' }).click();
  await page.getByRole('button', { name: part, exact: true }).click();
  await page.getByRole('button', { name: /^Genereer / }).click();
  await expect(page.getByText(/^Gegenereerd: versie/)).toBeVisible();
}

test('S1 Aanpassen: per policy in één view de perspectieven, principles, stap, gate en norm; perspectief toevoegen', async ({
  page,
}) => {
  await openFcd(page, 'basis');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');

  await page.getByRole('tab', { name: 'Perspectieven en principles' }).click();
  await page.getByRole('button', { name: 'Nieuw perspectief' }).click();
  await page.locator('input[name=labelName]').fill('operations');
  await page.locator('input[name=labelTitle]').fill('Operations');
  await page.getByRole('button', { name: 'Opslaan', exact: true }).click();
  await expect(page.getByRole('cell', { name: 'operations', exact: true })).toBeVisible();

  await openPolicy(page, 'database-postgresql');
  await page.getByRole('textbox', { name: /Uitspraak/ }).fill('De data staat in PostgreSQL 18');
  await page.locator('[data-perspective="operations"]').check();
  await page.locator('select[name=gate]').selectOption('deploy');
  await save(page);
  await expect(page.locator('[data-policy="database-postgresql"]')).toContainText('PostgreSQL 18');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('S2 Controleren: wat niet klopt zie je meteen, het houdt niet tegen, en genereren kan dan niet', async ({
  page,
}) => {
  await openFcd(page, 'basis');
  await openPolicy(page, 'database-postgresql');
  await page.locator('[data-principle="datamodel-first"]').uncheck();
  await expect(page.getByText('• Minstens één principle')).toBeVisible();
  await save(page);
  await expect(count(page, 'findings')).toHaveText('1 bevindingen');

  await page.getByRole('tab', { name: 'Controle' }).click();
  await expect(page.locator('[data-rule="policy-principle"]')).toContainText('✗ 1');
  await page.getByRole('tab', { name: 'Genereren' }).click();
  await expect(page.getByRole('button', { name: /^Genereer / })).toBeDisabled();

  await openPolicy(page, 'database-postgresql');
  await page.locator('[data-principle="datamodel-first"]').check();
  await save(page);
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('S8 Norm: sim007 markeert een policy als norm in FCD-basis', async ({ page }) => {
  await openFcd(page, 'basis');
  await openPolicy(page, 'database-postgresql');
  await page.getByRole('checkbox', { name: /Norm/ }).check();
  await save(page);
  await expect(page.locator('[data-policy="database-postgresql"]')).toContainText('norm');
  await expect(count(page, 'nonNegotiable')).toHaveText('3');
});

test('S3 Genereren: per policy wat er verandert, de versie, en de Overzichtsplaat FCD-basis', async ({
  page,
  request,
}) => {
  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Genereren' }).click();
  await expect(page.getByText('Vorige versie: 1.0.0')).toBeVisible();
  const row = page.locator('tr[data-change="changed"]');
  await expect(row).toContainText('PostgreSQL 18');
  await expect(row).toContainText('norm');
  await generate(page, 'minor');
  await expect(page.getByText(/Gegenereerd: versie 1\.1\.0/)).toBeVisible();
  await expect(page.locator('img[alt="overzichtsplaat-fcd-basis.svg"]')).toBeVisible();
  const svg = await (
    await request.get('/api/v1/fcds/basis/plates/overzichtsplaat-fcd-basis.svg')
  ).text();
  expect(svg).toContain('Overzichtsplaat FCD-basis');
  expect(svg).toContain('De data staat in PostgreSQL 18');
  expect(svg).toContain('>NORM<');
});

test('S5 Eigen repo: FCD-studio maakt de start van fcd-startup vanuit FCD-basis', async ({
  page,
}) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Nieuwe FCD-‹naam›' }).click();
  await page.locator('input[name=newId]').fill('startup');
  await page.locator('input[name=newTitle]').fill('FCD-startup');
  await page.locator('input[name=newOwner]').fill('eigenaar startup');
  await page.getByRole('button', { name: 'Maak fcd-startup' }).click();
  await expect(page.getByRole('status')).toContainText('De map fcd-startup is gemaakt');
  await expect(page.locator('h1')).toHaveText('FCD-startup');
  await expect(page.getByText('gebaseerd op FCD-basis 1.1.0')).toBeVisible();
  await expect(count(page, 'policies')).toHaveText('4');
  await page.getByRole('tab', { name: 'Bestanden' }).click();
  await expect(page.locator('pre').first()).toContainText('basisVersion: 1.1.0');
  await expect(page.locator('pre').nth(1)).toContainText('composeProjectPrefix: startup');
});

test('S6 Policies bepalen: comply, explain of niet van toepassing, met een eigen policy in de plaats', async ({
  page,
}) => {
  await openFcd(page, 'startup');
  await openPolicy(page, 'database-postgresql');
  await expect(page.getByRole('complementary', { name: 'Uitleg' })).toContainText(
    'Eerst het datamodel, dan de code',
  );
  await page.getByRole('radio', { name: 'niet van toepassing' }).check();
  await page.getByRole('textbox', { name: 'Reden' }).fill('We gebruiken geen database');
  await page.getByRole('textbox', { name: 'Besloten door' }).fill('eigenaar startup');
  await save(page);
  await expect(count(page, 'notApplicable')).toHaveText('1');

  await page.getByRole('button', { name: 'Eigen policy in de plaats…' }).click();
  await page.locator('input[name=name]').fill('data-in-files');
  await page.getByRole('textbox', { name: /Uitspraak/ }).fill('De data staat in bestanden');
  await page.locator('select[name=step]').selectOption('__new__');
  await page.locator('input[name=newStepName]').fill('file-check');
  await page.locator('input[name=newStepTitle]').fill('Bestandscontrole');
  await save(page);
  await expect(count(page, 'policies')).toHaveText('5');
  await expect(page.locator('[data-policy="data-in-files"]')).toContainText('eigen');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('S7 Explain vastleggen: reden, besloten door, en bij explain een einddatum', async ({
  page,
}) => {
  await openFcd(page, 'startup');
  await openPolicy(page, 'unit-testing');
  await page.getByRole('radio', { name: 'explain', exact: true }).check();
  await page.getByRole('textbox', { name: 'Reden' }).fill('Eerst een prototype');
  await page.getByRole('textbox', { name: 'Besloten door' }).fill('eigenaar startup');
  await expect(page.getByText('• Bij explain is de einddatum verplicht')).toBeVisible();
  await page.locator('input[name=until]').fill('2027-03-31');
  await expect(page.getByText('• Bij explain is de einddatum verplicht')).toBeHidden();
  await save(page);
  await expect(count(page, 'explain')).toHaveText('1');
  // S8: an explain on a norm stands out (also PostgreSQL: a norm since S8, not applicable since S6).
  await expect(count(page, 'explainOnNorm')).toHaveText('2');
});

test('S9 Genereren: de Overzichtsplaat en de Checkplaat FCD-startup', async ({ page, request }) => {
  await openFcd(page, 'startup');
  await generate(page, 'patch');
  await expect(page.getByText(/Gegenereerd: versie 0\.1\.1/)).toBeVisible();
  await expect(page.locator('img[alt="checkplaat-fcd-startup.svg"]')).toBeVisible();
  const overview = await (
    await request.get('/api/v1/fcds/startup/plates/overzichtsplaat-fcd-startup.svg')
  ).text();
  expect(overview).toContain('Niet van toepassing (1)');
  expect(overview).toContain('In de plaats: De data staat in bestanden');
  const check = await (
    await request.get('/api/v1/fcds/startup/plates/checkplaat-fcd-startup.svg')
  ).text();
  expect(check).toContain('Checkplaat FCD-startup');
  expect(check).toContain('Eigen policies (1)');
});

test('S4 Overnemen: de eigenaar exporteert het verschil, sim007 kiest per policy wat hij overneemt', async ({
  page,
  request,
}) => {
  const exported = await (await request.get('/api/v1/fcds/startup/export')).text();
  expect(exported).toContain('data-in-files');
  expect(exported).not.toContain('kind: Explanation');

  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Import en export' }).click();
  await page.getByLabel('Bestand om te importeren').setInputFiles({
    name: 'fcd-startup-export.fcd.yaml',
    mimeType: 'text/plain',
    buffer: Buffer.from(exported),
  });
  const row = page.locator('tr[data-change="added"]');
  await expect(row).toContainText('De data staat in bestanden');
  await page.getByRole('button', { name: 'Overnemen in het concept' }).click();
  await expect(page.getByRole('status')).toContainText('overgenomen');
  await expect(count(page, 'policies')).toHaveText('5');
  await generate(page, 'minor');
  await expect(page.getByText(/Gegenereerd: versie 1\.2\.0/)).toBeVisible();
});

test('S11 Nieuwe basis importeren: per policy kiezen, de explains blijven, de basisversie wordt vastgelegd', async ({
  page,
  request,
}) => {
  const basis = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(basis).toContain('version: 1.2.0');
  await openFcd(page, 'startup');
  await page.getByRole('tab', { name: 'Import en export' }).click();
  await page.getByLabel('Bestand om te importeren').setInputFiles({
    name: 'fcd-basis.fcd.yaml',
    mimeType: 'text/plain',
    buffer: Buffer.from(basis),
  });
  await expect(page.getByText(/Uit fcd-basis 1\.2\.0/)).toBeVisible();
  await page.getByRole('button', { name: 'Overnemen in het concept' }).click();
  await expect(page.getByRole('status')).toContainText('overgenomen');
  await expect(page.getByText('gebaseerd op FCD-basis 1.2.0')).toBeVisible();
  await expect(count(page, 'explain')).toHaveText('1');
});

test('S10 Zelf onderhouden: de eigenaar past zijn FCD-startup zelf aan en genereert', async ({
  page,
  request,
}) => {
  await openFcd(page, 'startup');
  await openPolicy(page, 'no-secrets');
  await page
    .getByRole('textbox', { name: /Uitspraak/ })
    .fill('Geen geheimen, ook niet in de tests');
  await save(page);
  await generate(page, 'minor');
  await expect(page.getByText(/Gegenereerd: versie 0\.2\.0/)).toBeVisible();
  const yaml = await (await request.get('/api/v1/fcds/startup/yaml')).text();
  expect(yaml).toContain('Geen geheimen, ook niet in de tests');
  expect(yaml).toContain('basisVersion: 1.2.0');
});

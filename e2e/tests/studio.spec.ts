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
  await page.getByRole('tab', { name: 'Overzichtsplaat' }).click();
  await page.getByRole('radio', { name: new RegExp(`^${part} `) }).check();
  // Vastleggen is the only button with an action; the choice only fills in the version.
  await expect(page.locator('input[name=version]')).not.toHaveValue('');
  await page.getByRole('button', { name: /^Vastleggen als versie/ }).click();
  await expect(page.getByText(/^Vastgelegd: versie/)).toBeVisible();
}

async function confirmRemove(page: Page) {
  await page.getByRole('dialog').getByRole('button', { name: 'Verwijderen' }).click();
  await expect(page.getByRole('dialog')).toBeHidden();
}

test('Hostnamen: FCD-studio antwoordt op zijn eigen naam en origin', async ({
  request,
  baseURL,
}) => {
  const create = (headers: Record<string, string>) =>
    request.post('/api/v1/fcds', {
      headers: { 'Content-Type': 'text/plain', ...headers },
      data: '{"id":"ander","title":"Ander"}',
    });
  for (const origin of ['http://other.example', 'null', 'http://127.0.0.1:1']) {
    expect((await create({ Origin: origin })).status(), origin).toBe(403);
  }
  for (const path of ['/', '/api/v1/fcds', '/api/v1/fcds/basis/yaml']) {
    const headers = { Host: 'other.example:8080', Origin: 'http://other.example:8080' };
    expect((await request.get(path, { headers })).status(), path).toBe(421);
  }
  expect((await create({ Host: 'other.example' })).status()).toBe(421);
  const own = await request.get('/api/v1/fcds', { headers: { Origin: new URL(baseURL!).origin } });
  expect(own.status()).toBe(200);
  const list = await (await request.get('/api/v1/fcds')).json();
  expect(list.map((f: { id: string }) => f.id)).toEqual(['basis']);
});

test('S1 Aanpassen: per policy in één view de perspectieven, principles, stap, gate en norm; perspectief toevoegen', async ({
  page,
}) => {
  await openFcd(page, 'basis');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');

  await page.getByRole('tab', { name: 'Gegevens' }).click();
  await page.getByRole('button', { name: 'Nieuw perspectief' }).click();
  await page.locator('input[name=labelName]').fill('operations');
  await page.locator('input[name=labelTitle]').fill('Operations');
  await page.getByRole('button', { name: 'Opslaan', exact: true }).click();
  await expect(page.locator('[data-label="perspectives/operations"]')).toContainText('Operations');

  await openPolicy(page, 'database-postgresql');
  await page.getByRole('textbox', { name: /Uitspraak/ }).fill('De data staat in PostgreSQL 18');
  await page.locator('[data-perspective="operations"]').check();
  await page.locator('select[name=gate]').selectOption('deploy');
  await save(page);
  await expect(page.locator('[data-policy="database-postgresql"]')).toContainText('PostgreSQL 18');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('S1 Gegevens: een gate toevoegen, wijzigen en verwijderen', async ({ page }) => {
  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Gegevens' }).click();
  await page.getByRole('button', { name: /^Gates/ }).click();
  await expect(page.locator('[data-label="gates/code"]')).toContainText('Codegate');

  await page.getByRole('button', { name: 'Nieuwe gate' }).click();
  await page.locator('input[name=labelName]').fill('run');
  await page.locator('input[name=labelTitle]').fill('Draaigate');
  await page.getByRole('button', { name: 'Opslaan', exact: true }).click();
  const run = page.locator('[data-label="gates/run"]');
  await expect(run).toContainText('Draaigate');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');

  await page.locator('[data-label="gates/code"]').click();
  const editor = page.getByRole('region', { name: 'Gegevens bewerken' });
  await expect(editor).toContainText('Policies (1)');
  await expect(
    editor.getByRole('button', { name: 'Elke wijziging heeft unittests' }),
  ).toBeVisible();

  await run.click();
  await expect(editor.getByRole('heading', { level: 2 })).toHaveText('Draaigate');
  await page.locator('input[name=labelTitle]').fill('Draai- en beheergate');
  await page.getByRole('button', { name: 'Opslaan', exact: true }).click();
  await expect(run).toContainText('Draai- en beheergate');

  await editor.getByRole('button', { name: 'Verwijderen' }).click();
  await confirmRemove(page);
  await expect(run).toHaveCount(0);
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('S1 Meerdere verwijderen: selecteren, bevestigen, en wat in gebruik is blijft', async ({
  page,
  request,
}) => {
  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Gegevens' }).click();
  for (const [name, title] of [
    ['free-one', 'Vrij een'],
    ['free-two', '<b>Vrij twee</b>'],
  ]) {
    await page.getByRole('button', { name: 'Nieuw perspectief' }).click();
    await page.locator('input[name=labelName]').fill(name);
    await page.locator('input[name=labelTitle]').fill(title);
    await page.getByRole('button', { name: 'Opslaan', exact: true }).click();
    await expect(page.locator(`[data-label="perspectives/${name}"]`)).toBeVisible();
  }
  const one = page.locator('[data-pick="perspectives/free-one"]');
  const two = page.locator('[data-pick="perspectives/free-two"]');
  const dialog = page.getByRole('dialog');

  // Removing is an exception: the list shows nothing of it until you choose it.
  const start = page.getByRole('complementary', { name: 'Gegevens' }).getByRole('button', {
    name: 'Verwijderen',
    exact: true,
  });
  await expect(one).toHaveCount(0);
  await expect(page.getByRole('button', { name: /^Alles wat weg kan/ })).toHaveCount(0);
  await expect(page.locator('[data-label="perspectives/testing"]')).not.toContainText('in gebruik');
  await start.click();
  await expect(one).toBeVisible();

  // In use: cannot be ticked, and says why; also not from the form.
  await expect(page.locator('[data-pick="perspectives/testing"]')).toBeDisabled();
  await expect(page.locator('[data-label="perspectives/testing"]')).toContainText(
    'in gebruik door 2 policies',
  );
  await page.locator('[data-label="perspectives/testing"]').click();
  const editor = page.getByRole('region', { name: 'Gegevens bewerken' });
  await expect(editor.getByRole('button', { name: 'Verwijderen' })).toBeDisabled();
  await expect(editor).toContainText('Verwijderen kan niet: in gebruik door 2 policies');

  // Everything that can go; another list empties the selection.
  await page.getByRole('button', { name: 'Alles wat weg kan (2)' }).click();
  await expect(one).toBeChecked();
  await expect(two).toBeChecked();
  await page.getByRole('button', { name: /^Principles/ }).click();
  await page.getByRole('button', { name: /^Perspectieven/ }).click();
  await expect(one).toHaveCount(0);

  // With the keyboard only. Cancel has the focus and changes nothing; so does Escape.
  await start.focus();
  await page.keyboard.press('Enter');
  await expect(one).toBeFocused();
  await one.focus();
  await page.keyboard.press('Space');
  await two.focus();
  await page.keyboard.press('Space');
  const remove = page.getByRole('button', { name: 'Verwijderen (2)' });
  await remove.focus();
  await page.keyboard.press('Enter');
  await expect(dialog).toContainText('Vrij een');
  // A title is text, never HTML.
  await expect(dialog).toContainText('<b>Vrij twee</b>');
  await expect(dialog.getByRole('button', { name: 'Annuleren' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(dialog).toBeHidden();
  await expect(one).toBeChecked();
  await remove.focus();
  await page.keyboard.press('Enter');
  await page.keyboard.press('Escape');
  await expect(dialog).toBeHidden();
  let yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).toContain('name: free-one');
  expect(yaml).toContain('name: free-two');

  await remove.focus();
  await page.keyboard.press('Enter');
  await page.keyboard.press('Tab');
  await expect(dialog.getByRole('button', { name: 'Verwijderen' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(one).toHaveCount(0);
  await expect(two).toHaveCount(0);
  await expect(page.getByRole('status')).toContainText('Verwijderd uit het concept');
  // Done: the list is as it was, with the focus on the button.
  await expect(start).toBeFocused();
  await expect(page.locator('input.pick')).toHaveCount(0);
  yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).not.toContain('free-');
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('S1 Meerdere verwijderen: de backend beslist, ook buiten het scherm om', async ({
  page,
  request,
}) => {
  const url = '/api/v1/fcds/basis/delete';
  const inUse = await request.post(url, { data: { kind: 'gates', names: ['code'] } });
  expect(inUse.status()).toBe(422);
  expect((await inUse.json()).blocked.code).toContain('in gebruik door');
  const wrong = await request.post(url, { data: { kind: 'gates', names: [] } });
  expect(wrong.status()).toBe(400);
  const other = await request.post(url, {
    headers: { Origin: 'http://other.example' },
    data: { kind: 'gates', names: ['code'] },
  });
  expect(other.status()).toBe(403);

  // Changed since the screen was loaded: nothing goes, and the screen shows how it is now.
  const base = '/api/v1/fcds/basis/perspectives';
  await request.post(base, { data: { name: 'late', title: 'Laat' } });
  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Gegevens' }).click();
  await page
    .getByRole('complementary', { name: 'Gegevens' })
    .getByRole('button', { name: 'Verwijderen', exact: true })
    .click();
  await page.locator('[data-pick="perspectives/late"]').check();
  await request.delete(`${base}/late`);
  await page.getByRole('button', { name: 'Verwijderen (1)' }).click();
  await confirmRemove(page);
  await expect(page.getByRole('alert')).toContainText('niets verwijderd');
  await expect(page.locator('[data-pick="perspectives/late"]')).toHaveCount(0);
});

test('F9 Volgorde: gates en policies in volgorde zetten, de pipeline volgt', async ({
  page,
  request,
}) => {
  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Gegevens' }).click();
  await page.getByRole('button', { name: /^Gates/ }).click();
  await page
    .getByRole('group', { name: 'Volgorde van Uitrolgate' })
    .getByRole('button', { name: 'Eerder' })
    .click();
  // The focus stays on the arrows of the gate that moved (now first: on 'Later').
  await expect(page.locator(':focus')).toHaveAttribute('data-move', 'gates/deploy/down');

  await page.getByRole('tab', { name: 'Policies' }).click();
  const headings = page
    .getByRole('complementary', { name: 'Policies' })
    .getByRole('heading', { level: 3 });
  await expect(headings.first()).toContainText('Uitrolgate');
  let yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).toMatch(/gates:\s+- deploy\s+- code/);

  // A policy one place earlier in its gate: its step moves along in the pipeline.
  const first = await page.locator('[data-policy]').first().getAttribute('data-policy');
  const second = await page.locator('[data-policy]').nth(1).getAttribute('data-policy');
  await page
    .getByRole('group', { name: /^Volgorde van / })
    .nth(1)
    .getByRole('button', { name: 'Eerder' })
    .click();
  await expect(page.locator('[data-policy]').first()).toHaveAttribute('data-policy', second!);
  await expect(page.locator('[data-policy]').nth(1)).toHaveAttribute('data-policy', first!);

  // And back: the gates as they were.
  await page.getByRole('tab', { name: 'Gegevens' }).click();
  await page.getByRole('button', { name: /^Gates/ }).click();
  await page
    .getByRole('group', { name: 'Volgorde van Uitrolgate' })
    .getByRole('button', { name: 'Later' })
    .click();
  await expect(page.locator('[data-label="gates/code"]')).toBeVisible();
  yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).toMatch(/gates:\s+- code\s+- deploy/);
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
});

test('Productie: een policy geldt in productie, na de laatste gate', async ({ page, request }) => {
  await openFcd(page, 'basis');
  const before = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  await openPolicy(page, 'end-to-end-playwright');
  await page.locator('select[name=gate]').selectOption({ label: 'Productie (geen gate)' });
  await save(page);
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
  const headings = page
    .getByRole('complementary', { name: 'Policies' })
    .getByRole('heading', { level: 3 });
  await expect(headings.last()).toContainText('Productie');
  expect(await (await request.get('/api/v1/fcds/basis/yaml')).text()).toMatch(
    /production:\s+- end-to-end-playwright/,
  );
  const plate = await (await request.get('/api/v1/fcds/basis/preview/overview')).text();
  expect(plate).toContain('In productie geldt 1 policy');

  // And back to its gate, where it was the last one: the file as it was.
  await page.locator('select[name=gate]').selectOption({ label: 'Uitrolgate' });
  await save(page);
  await expect(headings.last()).not.toContainText('Productie');
  expect(await (await request.get('/api/v1/fcds/basis/yaml')).text()).toBe(before);
});

test('F10 Handmatig: een mens checkt, met een rol', async ({ page, request }) => {
  await openFcd(page, 'basis');
  await page.locator('[data-policy="unit-testing"]').click();
  await page.getByRole('checkbox', { name: /^Handmatig/ }).check();
  await page.getByRole('button', { name: 'Opslaan' }).click();
  await expect(count(page, 'findings')).toHaveText('1 bevindingen');
  await page.getByLabel('Wie checkt (een rol)').fill('tester');
  await page.getByRole('button', { name: 'Opslaan' }).click();
  await expect(count(page, 'findings')).toHaveText('juist en volledig');
  await expect(page.locator('[data-policy="unit-testing"] .tag.manual')).toBeVisible();
  const yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).toMatch(/manual: true\s+approver: tester/);

  await page.getByRole('checkbox', { name: /^Handmatig/ }).uncheck();
  await page.getByRole('button', { name: 'Opslaan' }).click();
  await expect(page.locator('[data-policy="unit-testing"] .tag.manual')).toHaveCount(0);
});

test('F14 Stappen in Gegevens, en F12 een policy hernoemen', async ({ page, request }) => {
  await openFcd(page, 'basis');
  await page.getByRole('tab', { name: 'Gegevens' }).click();
  await page.getByRole('button', { name: /^Stappen/ }).click();

  // A new step, then another name: the pipeline follows.
  await page.getByRole('button', { name: 'Nieuwe stap' }).click();
  const editor = page.getByRole('region', { name: 'Gegevens bewerken' });
  await editor.getByLabel('Naam (code, kebab-case)').fill('smoke-test');
  await editor.getByLabel('Titel').fill('Smoketest');
  await editor.getByRole('button', { name: 'Opslaan' }).click();
  await expect(page.locator('[data-label="steps/smoke-test"]')).toContainText('zonder policy');
  await expect(editor.getByRole('heading', { name: 'Smoketest' })).toBeVisible();
  await editor.getByLabel('Naam (code, kebab-case)').fill('rook-test');
  await editor.getByRole('button', { name: 'Opslaan' }).click();
  await expect(page.locator('[data-label="steps/rook-test"]')).toBeVisible();
  let yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).toContain('- rook-test');
  expect(yaml).not.toContain('smoke-test');
  await editor.getByRole('button', { name: 'Verwijderen' }).click();
  await confirmRemove(page);
  await expect(page.locator('[data-label="steps/rook-test"]')).toHaveCount(0);

  // A policy gets another name; its step goes along.
  await page.getByRole('tab', { name: 'Policies' }).click();
  await page.locator('[data-policy="unit-testing"]').click();
  await page.getByLabel('Naam (code, kebab-case)').fill('unit-tests-green');
  await page.getByRole('button', { name: 'Opslaan' }).click();
  await expect(page.locator('[data-policy="unit-tests-green"]')).toBeVisible();
  yaml = await (await request.get('/api/v1/fcds/basis/yaml')).text();
  expect(yaml).toMatch(/policy: unit-tests-green/);
  await expect(count(page, 'findings')).toHaveText('juist en volledig');

  // And back, for the steps that follow.
  await page.getByLabel('Naam (code, kebab-case)').fill('unit-testing');
  await page.getByRole('button', { name: 'Opslaan' }).click();
  await expect(page.locator('[data-policy="unit-testing"]')).toBeVisible();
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
  await page.getByRole('tab', { name: 'Overzichtsplaat' }).click();
  await expect(page.getByRole('button', { name: /^Vastleggen als versie/ })).toBeDisabled();
  // The preview of the Overzichtsplaat is there anyway, with what is wrong.
  await expect(page.getByRole('img', { name: 'Overzichtsplaat' })).toBeVisible();
  const preview = await (await page.request.get('/api/v1/fcds/basis/preview/overview')).text();
  expect(preview).toContain('VOORBEELD  ·  1 bevindingen');
  expect(preview).toContain('geen principle');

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
  await page.getByRole('tab', { name: 'Overzichtsplaat' }).click();
  await expect(page.locator('dl.facts')).toContainText('Vorige versie1.0.0');
  const row = page.locator('tr[data-change="changed"]');
  await expect(row).toContainText('PostgreSQL 18');
  await expect(row).toContainText('norm');
  await generate(page, 'minor');
  await expect(page.getByText(/Vastgelegd: versie 1\.1\.0/)).toBeVisible();
  // FCD-studio does nothing with git: the remark says how to commit and push yourself.
  await expect(page.getByRole('note', { name: 'Git' })).toContainText(
    'git commit -m "FCD-basis 1.1.0"',
  );
  await expect(page.getByRole('link', { name: 'overzichtsplaat-fcd-basis.svg' })).toBeVisible();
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
  // A policy of FCD-basis stays; an own policy can go.
  await page
    .getByRole('complementary', { name: 'Policies' })
    .getByRole('button', { name: 'Verwijderen', exact: true })
    .click();
  await expect(page.locator('[data-pick="policies/no-secrets"]')).toBeDisabled();
  await expect(page.locator('[data-policy="no-secrets"]')).toContainText(
    'kies niet van toepassing',
  );
  await expect(page.locator('[data-pick="policies/data-in-files"]')).toBeEnabled();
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
  await expect(page.getByText(/Vastgelegd: versie 0\.1\.1/)).toBeVisible();
  await expect(page.getByRole('link', { name: 'checkplaat-fcd-startup.svg' })).toBeVisible();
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
  await expect(page.getByText(/Vastgelegd: versie 1\.2\.0/)).toBeVisible();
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
  await expect(page.getByText(/Vastgelegd: versie 0\.2\.0/)).toBeVisible();
  const yaml = await (await request.get('/api/v1/fcds/startup/yaml')).text();
  expect(yaml).toContain('Geen geheimen, ook niet in de tests');
  expect(yaml).toContain('basisVersion: 1.2.0');
});

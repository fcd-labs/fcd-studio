import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import {
  CHANGE_LABEL,
  COMPLIANCE_LABEL,
  Draft,
  NEW,
  PRODUCTION,
  Removable,
  bump,
  byGate,
  draftFindings,
  draftOf,
  emptyDraft,
  findingsOf,
  gitCommands,
  goesAlong,
  removable,
  replacementDraft,
  toEdit,
} from './logic';
import {
  Changes,
  Compliance,
  FcdSummary,
  Finding,
  Generated,
  ImportPreview,
  Label,
  LabelKind,
  PolicyState,
  Practical,
  RemoveKind,
  State,
} from './model';
import { StudioApi } from './studio-api';

type VersionPart = 'major' | 'minor' | 'patch' | 'same';
interface Removal {
  kind: RemoveKind;
  items: { name: string; title: string; along: string[] }[];
}

type Tab = 'policies' | 'labels' | 'check' | 'generate' | 'exchange' | 'files';

@Component({
  selector: 'app-root',
  imports: [FormsModule],
  templateUrl: './app.html',
})
export class App implements OnInit {
  private api = inject(StudioApi);

  readonly NEW = NEW;
  readonly PRODUCTION = PRODUCTION;
  readonly CHANGE_LABEL = CHANGE_LABEL;
  readonly COMPLIANCE_LABEL = COMPLIANCE_LABEL;
  readonly COMPLIANCES: Compliance[] = ['comply', 'explain', 'not-applicable'];

  fcds = signal<FcdSummary[]>([]);
  state = signal<State | null>(null);
  tab = signal<Tab>('policies');
  error = signal<string | null>(null);
  notice = signal<string | null>(null);

  // Policies (S1, S6, S7, S8)
  filter = signal('');
  selected = signal<string | null>(null);
  draft = signal<Draft | null>(null);

  // Perspectives and principles (S1)
  /** [original]: the name before editing (F14: a step can get another name). */
  label = signal<{ kind: LabelKind; create: boolean; value: Label; original: string } | null>(null);

  // New FCD-‹naam› (S5)
  creating = signal(false);
  newId = '';
  newTitle = '';
  newOwner = '';

  // Generate (S3, S9)
  changes = signal<Changes | null>(null);
  version = '';
  generated = signal<Generated | null>(null);
  plateStamp = signal(Date.now());

  // Import and export (S4, S11)
  importText = signal<string | null>(null);
  preview = signal<ImportPreview | null>(null);
  chosen = signal<Record<string, boolean>>({});

  // Files
  yaml = signal<string>('');
  practical = signal<Practical | null>(null);

  groups = computed(() => {
    const s = this.state();
    if (!s) return [];
    const q = this.filter().trim().toLowerCase();
    return byGate(s)
      .map((g) => ({
        ...g,
        policies: g.policies.filter(
          (p) => !q || p.name.includes(q) || (p.title ?? '').toLowerCase().includes(q),
        ),
      }))
      .filter((g) => g.policies.length);
  });

  live = computed(() => {
    const d = this.draft();
    const s = this.state();
    return d && s ? draftFindings(d, s.owned) : [];
  });

  saved = computed(() => {
    const s = this.state();
    const name = this.selected();
    return s && name ? findingsOf(s, name) : [];
  });

  current = computed(() => {
    const s = this.state();
    const name = this.selected();
    return s?.policies.find((p) => p.name === name) ?? null;
  });

  ngOnInit(): void {
    this.loadList();
  }

  // ---------------------------------------------------------------- common

  private run<T>(obs: Observable<T>, ok: (v: T) => void, failed?: () => void): void {
    this.error.set(null);
    obs.subscribe({
      next: ok,
      error: (e: HttpErrorResponse) => {
        const body = e.error;
        let msg: string = e.message;
        if (body && typeof body === 'object' && 'message' in body) msg = String(body.message);
        else if (typeof body === 'string') {
          try {
            msg = JSON.parse(body).message ?? msg;
          } catch {
            /* plain text */
          }
        }
        this.error.set(msg);
        failed?.();
      },
    });
  }

  private setState(s: State): void {
    this.plateStamp.set(Date.now());
    this.state.set(s);
    const sel = this.selected();
    if (sel && !s.policies.some((p) => p.name === sel)) {
      this.selected.set(null);
      this.draft.set(null);
    }
    // What is gone or in use by now is no longer ticked.
    const kind = this.listKind();
    const free = (kind === 'policies' ? s.policies : this.labelsOf(kind)).filter((x) => !x.usedBy);
    this.picks.set(this.picks().filter((n) => free.some((x) => x.name === n)));
  }

  /** [notice]: shown once the FCD is open (open clears the previous one). */
  loadList(select?: string, notice?: string): void {
    this.run(this.api.list(), (list) => {
      this.fcds.set(list);
      const id = select ?? this.state()?.id ?? list[0]?.id;
      if (id) this.open(id, notice);
    });
  }

  open(id: string, notice?: string): void {
    this.stopPicking();
    this.selected.set(null);
    this.draft.set(null);
    this.changes.set(null);
    this.generated.set(null);
    this.preview.set(null);
    this.importText.set(null);
    this.notice.set(null);
    this.run(this.api.state(id), (s) => {
      this.setState(s);
      this.showTab(this.tab());
      if (notice) this.notice.set(notice);
    });
  }

  showTab(t: Tab): void {
    this.stopPicking();
    this.tab.set(t);
    const s = this.state();
    if (!s) return;
    if (t === 'generate') this.loadChanges();
    if (t === 'files') {
      this.run(this.api.yaml(s.id), (y) => this.yaml.set(y));
      this.run(this.api.practical(s.id), (p) => this.practical.set(p));
    }
  }

  title(list: Label[], name: string): string {
    return list.find((l) => l.name === name)?.title ?? name;
  }

  titles(list: Label[], names: string[]): string {
    return names.map((n) => this.title(list, n)).join(', ') || '—';
  }

  statement(name: string): string {
    return this.state()?.principles.find((p) => p.name === name)?.statement ?? '';
  }

  stepTitle(name: string): string {
    return this.state()?.steps.find((s) => s.name === name)?.title ?? name;
  }

  policyTitle(name: string | null): string {
    if (!name) return '';
    return this.state()?.policies.find((p) => p.name === name)?.title ?? name;
  }

  hasFindings(p: PolicyState): boolean {
    return this.state()?.check.findings.some((f) => f.policy === p.name) ?? false;
  }

  // ---------------------------------------------------------------- S5

  create(): void {
    this.run(
      this.api.create(this.newId.trim(), this.newTitle.trim(), this.newOwner.trim() || null),
      (s) => {
        this.creating.set(false);
        this.newId = this.newTitle = this.newOwner = '';
        this.loadList(
          s.id,
          `De map fcd-${s.id} is gemaakt, vanuit FCD-basis. Maak er zelf een repository van (git init, gh repo create): zie de README in de map.`,
        );
      },
    );
  }

  // ---------------------------------------------------------------- S1, S6, S7, S8

  select(p: PolicyState): void {
    this.selected.set(p.name);
    this.draft.set(draftOf(p));
  }

  newPolicy(): void {
    this.selected.set(null);
    this.draft.set(emptyDraft());
  }

  replaceWithOwn(): void {
    const p = this.current();
    if (!p) return;
    this.selected.set(null);
    this.draft.set(replacementDraft(p));
  }

  patch(change: Partial<Draft>): void {
    const d = this.draft();
    if (d) this.draft.set({ ...d, ...change });
  }

  toggle(field: 'principles' | 'perspectives', name: string, on: boolean): void {
    const d = this.draft();
    if (!d) return;
    const list = d[field].filter((n) => n !== name);
    this.draft.set({ ...d, [field]: on ? [...list, name] : list });
  }

  save(): void {
    const s = this.state();
    const d = this.draft();
    if (!s || !d) return;
    const edit = toEdit(d, s.owned);
    const name = d.name.trim();
    const original = this.selected();
    const store = () =>
      this.run(
        d.isNew ? this.api.createPolicy(s.id, name, edit) : this.api.putPolicy(s.id, name, edit),
        (next) => {
          this.setState(next);
          const p = next.policies.find((x) => x.name === name);
          if (p) this.select(p);
          this.notice.set(`Opgeslagen in het concept: ${p?.title ?? name}`);
        },
      );
    // F12: a policy with another name is renamed first; its step, gate and explain follow.
    if (!d.isNew && original && original !== name)
      this.run(this.api.rename(s.id, 'policies', original, name), () => store());
    else store();
  }

  // ---------------------------------------------------------------- removing one or many (S1)

  /** Removing is an exception: the list shows the boxes and the reasons only after Verwijderen. */
  picking = signal(false);
  /** What is ticked, in the list that shows now; another list empties it. */
  picks = signal<string[]>([]);
  /** What the confirmation asks about. */
  removal = signal<Removal | null>(null);
  private dialog = viewChild<ElementRef<HTMLDialogElement>>('removeDialog');
  private cancelButton = viewChild<ElementRef<HTMLButtonElement>>('removeCancel');

  /** What can go from what the list shows now (with a search: only the result). */
  canGo = computed(() => {
    if (this.tab() === 'policies') return removable(this.groups().flatMap((g) => g.policies));
    return removable(this.labelsOf(this.labelTab()));
  });

  private listKind(): RemoveKind {
    return this.tab() === 'policies' ? 'policies' : this.labelTab();
  }

  startPicking(): void {
    this.picks.set([]);
    this.picking.set(true);
    this.focusAfter('.list input.pick:not(:disabled)', '.list .stop-picking');
  }

  stopPicking(focus = false): void {
    this.picks.set([]);
    this.picking.set(false);
    if (focus) this.focusAfter('.list .start-picking');
  }

  /** The button that was used is gone from the screen: the focus goes to the first of these that is there. */
  private focusAfter(...selectors: string[]): void {
    setTimeout(() =>
      selectors
        .map((s) => document.querySelector<HTMLElement>(s))
        .find((el) => el)
        ?.focus(),
    );
  }

  pick(name: string, on: boolean): void {
    const rest = this.picks().filter((n) => n !== name);
    this.picks.set(on ? [...rest, name] : rest);
  }

  askRemovePicked(): void {
    this.askRemove(this.listKind(), this.picks());
  }

  askRemove(kind: RemoveKind, names: string[]): void {
    const s = this.state();
    if (!s || !names.length) return;
    const list: Removable[] = kind === 'policies' ? s.policies : this.labelsOf(kind);
    const items = list
      .filter((x) => names.includes(x.name))
      .map((x) => {
        const p = kind === 'policies' ? s.policies.find((q) => q.name === x.name) : undefined;
        return {
          name: x.name,
          title: x.title || x.name,
          along: p ? goesAlong(p, (n) => this.stepTitle(n)) : [],
        };
      });
    this.removal.set({ kind, items });
    this.dialog()?.nativeElement.showModal();
    this.cancelButton()?.nativeElement.focus();
  }

  cancelRemove(): void {
    this.dialog()?.nativeElement.close();
  }

  confirmRemove(): void {
    const s = this.state();
    const r = this.removal();
    this.dialog()?.nativeElement.close();
    if (!s || !r) return;
    const names = r.items.map((i) => i.name);
    this.run(
      this.api.remove(s.id, r.kind, names),
      (next) => {
        const l = this.label();
        if (l && l.kind === r.kind && names.includes(l.original)) this.label.set(null);
        this.setState(next);
        this.stopPicking(true);
        const what = r.items.length === 1 ? r.items[0].title : `${r.items.length} tegelijk`;
        this.notice.set(`Verwijderd uit het concept: ${what}`);
      },
      // Something changed in the meantime: nothing is removed; show how it is now.
      () => this.api.state(s.id).subscribe({ next: (now) => this.setState(now), error: () => {} }),
    );
  }

  /** F12: in a FCD-‹naam› only an own policy gets another name. */
  canRename(): boolean {
    const s = this.state();
    if (!s?.owned) return true;
    return !!s.policies.find((p) => p.name === this.selected())?.own;
  }

  stepOwner(step: string): string | null {
    const d = this.draft();
    const owner = this.state()?.steps.find((s) => s.name === step)?.policy ?? null;
    return owner && owner !== d?.name ? owner : null;
  }

  // ---------------------------------------------------------------- S1: Gegevens (perspectives, principles, gates)

  readonly LABEL_KINDS: { kind: LabelKind; title: string; one: string; text: string | null }[] = [
    { kind: 'perspectives', title: 'Perspectieven', one: 'perspectief', text: 'Beschrijving' },
    { kind: 'principles', title: 'Principles', one: 'principle', text: 'Uitspraak' },
    { kind: 'gates', title: 'Gates', one: 'gate', text: null },
    { kind: 'steps', title: 'Stappen', one: 'stap', text: null },
  ];

  labelsOf(kind: LabelKind): Label[] {
    const s = this.state();
    if (!s) return [];
    if (kind === 'steps')
      return s.steps.map((x) => ({
        name: x.name,
        title: x.title,
        level: x.level,
        backlog: x.backlog,
        policy: x.policy,
        usedBy: x.usedBy,
      }));
    return s[kind];
  }

  labelText(kind: LabelKind, l: Label): string | null | undefined {
    return kind === 'perspectives' ? l.description : kind === 'principles' ? l.statement : null;
  }

  labelKind(kind: LabelKind) {
    return this.LABEL_KINDS.find((k) => k.kind === kind)!;
  }

  /** The findings that stop generating (F10: some are only shown). */
  blockingOf(findings: Finding[]): Finding[] {
    return findings.filter((f) => f.blocking !== false);
  }

  blocking(check: { findings: Finding[] }): Finding[] {
    return this.blockingOf(check.findings);
  }

  gateLegacy(name: string): boolean {
    return !!this.state()?.gates.find((g) => g.name === name)?.legacy;
  }

  /** F10: a gate of a human from before F10 becomes manual policies with its approver. */
  convertGate(name: string): void {
    const s = this.state();
    if (!s) return;
    this.run(this.api.convertGate(s.id, name), (next) => {
      this.setState(next);
      this.notice.set('Omgezet: de policies van deze gate zijn handmatig.');
    });
  }

  /** F9: a gate or a policy one place earlier or later; the pipeline follows. */
  move(kind: 'gates' | 'policies', name: string, direction: 'up' | 'down', ev?: Event): void {
    ev?.stopPropagation();
    const s = this.state();
    if (!s) return;
    this.run(this.api.move(s.id, kind, name, direction), (next) => {
      this.setState(next);
      // The item moved in the list: keep the focus on its arrow, or on the other one at the top or bottom.
      setTimeout(() => {
        const other = direction === 'up' ? 'down' : 'up';
        const at = (d: string) =>
          document.querySelector<HTMLButtonElement>(`[data-move="${kind}/${name}/${d}"]`);
        const b = at(direction);
        (b && !b.disabled ? b : at(other))?.focus();
      });
    });
  }

  /** The list shown on the Gegevens tab. */
  labelTab = signal<LabelKind>('perspectives');

  showLabels(kind: LabelKind): void {
    this.stopPicking();
    this.labelTab.set(kind);
    this.label.set(null);
  }

  labelUsedBy(kind: LabelKind, name: string): string | null {
    return this.labelsOf(kind).find((x) => x.name === name)?.usedBy ?? null;
  }

  /** The policies that use this perspective, principle or gate. */
  usersOf(kind: LabelKind, name: string): PolicyState[] {
    return this.state()?.policies.filter((p) => p[kind].includes(name)) ?? [];
  }

  openPolicy(p: PolicyState): void {
    this.showTab('policies');
    this.select(p);
  }

  editLabel(kind: LabelKind, value: Label | null): void {
    this.label.set({
      kind,
      create: value === null,
      value: value
        ? { ...value }
        : {
            name: '',
            title: '',
            description: '',
            statement: '',
            level: 'subProduct',
            backlog: false,
          },
      original: value?.name ?? '',
    });
  }

  saveLabel(): void {
    const s = this.state();
    const l = this.label();
    if (!s || !l) return;
    const put = () =>
      this.run(this.api.putLabel(s.id, l.kind, l.value, l.create), (next) => {
        this.setState(next);
        const saved = this.labelsOf(l.kind).find((x) => x.name === l.value.name);
        this.label.set(
          saved ? { kind: l.kind, create: false, value: { ...saved }, original: saved.name } : null,
        );
        this.notice.set(`Opgeslagen in het concept: ${saved?.title ?? l.value.name}`);
      });
    // F14: a step with another name is renamed first; the pipeline follows.
    if (l.kind === 'steps' && !l.create && l.value.name !== l.original)
      this.run(this.api.rename(s.id, 'steps', l.original, l.value.name.trim()), () => put());
    else put();
  }

  usage(kind: LabelKind, name: string): number {
    return this.state()?.policies.filter((p) => p[kind].includes(name)).length ?? 0;
  }

  // ---------------------------------------------------------------- S2

  findingsByRule(): { rule: string; text: string; findings: Finding[] }[] {
    const s = this.state();
    if (!s) return [];
    return Object.entries(s.rules).map(([rule, text]) => ({
      rule,
      text,
      findings: s.check.findings.filter((f) => f.rule === rule),
    }));
  }

  openFinding(f: Finding): void {
    const p = f.policy && this.state()?.policies.find((x) => x.name === f.policy);
    if (p) {
      this.tab.set('policies');
      this.select(p);
    }
  }

  // ---------------------------------------------------------------- S3, S9

  loadChanges(): void {
    const s = this.state();
    if (!s) return;
    this.run(this.api.changes(s.id), (c) => {
      this.changes.set(c);
      if (!this.version) this.version = bump(c.currentVersion ?? c.conceptVersion, 'same');
    });
  }

  readonly VERSION_PARTS = ['same', 'patch', 'minor', 'major'] as const;
  readonly VERSION_LABEL: Record<VersionPart, string> = {
    same: 'gelijk',
    patch: 'patch',
    minor: 'minor',
    major: 'major',
  };

  /** The number a choice gives, from the previous version (S3). */
  bumped(part: VersionPart): string {
    const c = this.changes();
    return bump(c?.currentVersion ?? c?.conceptVersion ?? null, part);
  }

  /** The choice that gives the version in the field; null when you typed another one yourself. */
  versionPart(): VersionPart | null {
    const v = this.version.trim();
    return this.VERSION_PARTS.find((p) => this.bumped(p) === v) ?? null;
  }

  setVersion(part: VersionPart): void {
    this.version = this.bumped(part);
  }

  generate(): void {
    const s = this.state();
    if (!s) return;
    this.run(this.api.generate(s.id, this.version.trim()), (g) => {
      this.generated.set(g);
      this.plateStamp.set(Date.now());
      this.version = '';
      this.run(this.api.state(s.id), (next) => {
        this.setState(next);
        this.loadChanges();
        this.run(this.api.list(), (l) => this.fcds.set(l));
      });
    });
  }

  /** What sim007 or the owner runs after Vastleggen: FCD-studio does nothing with git. */
  gitCommands(): string {
    const s = this.state();
    if (!s) return '';
    return gitCommands(s, this.generated()?.version ?? this.version.trim());
  }

  /** The preview of the Overzichtsplaat from the concept, also with findings (not written). */
  previewUrl(): string {
    const s = this.state();
    return s ? `${this.api.previewUrl(s.id)}?t=${this.plateStamp()}` : '';
  }

  plateUrl(file: string): string {
    const s = this.state();
    return s ? `${this.api.plateUrl(s.id, file)}?t=${this.plateStamp()}` : '';
  }

  // ---------------------------------------------------------------- S4, S11

  exportUrl(): string {
    const s = this.state();
    return s ? this.api.exportUrl(s.id) : '';
  }

  readFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    const s = this.state();
    if (!file || !s) return;
    file.text().then((text) => {
      this.importText.set(text);
      this.run(this.api.importPreview(s.id, text), (p) => {
        this.preview.set(p);
        const all: Record<string, boolean> = {};
        p.policies.forEach((c) => (all[c.policy] = true));
        this.chosen.set(all);
      });
    });
  }

  choose(policy: string, on: boolean): void {
    this.chosen.set({ ...this.chosen(), [policy]: on });
  }

  applyImport(): void {
    const s = this.state();
    const p = this.preview();
    const text = this.importText();
    if (!s || !p || text === null) return;
    const picked = p.policies.filter((c) => this.chosen()[c.policy]);
    const accept = picked.filter((c) => c.change !== 'removed').map((c) => c.policy);
    const remove = picked.filter((c) => c.change === 'removed').map((c) => c.policy);
    this.run(this.api.importApply(s.id, text, accept, remove), (next) => {
      this.setState(next);
      this.preview.set(null);
      this.importText.set(null);
      this.notice.set(
        `${accept.length + remove.length} policy/policies overgenomen in het concept. Controleer en genereer daarna een nieuwe versie.`,
      );
    });
  }
}

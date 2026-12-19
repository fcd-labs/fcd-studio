import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import {
  CHANGE_LABEL,
  COMPLIANCE_LABEL,
  Draft,
  NEW,
  bump,
  byGate,
  draftFindings,
  draftOf,
  emptyDraft,
  findingsOf,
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
  PolicyState,
  Practical,
  State,
} from './model';
import { StudioApi } from './studio-api';

type Tab = 'policies' | 'labels' | 'check' | 'generate' | 'exchange' | 'files';

@Component({
  selector: 'app-root',
  imports: [FormsModule],
  templateUrl: './app.html',
})
export class App implements OnInit {
  private api = inject(StudioApi);

  readonly NEW = NEW;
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
  label = signal<{ kind: 'perspectives' | 'principles'; create: boolean; value: Label } | null>(
    null,
  );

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

  private run<T>(obs: Observable<T>, ok: (v: T) => void): void {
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
      },
    });
  }

  private setState(s: State): void {
    this.state.set(s);
    const sel = this.selected();
    if (sel && !s.policies.some((p) => p.name === sel)) {
      this.selected.set(null);
      this.draft.set(null);
    }
  }

  loadList(select?: string): void {
    this.run(this.api.list(), (list) => {
      this.fcds.set(list);
      const id = select ?? this.state()?.id ?? list[0]?.id;
      if (id) this.open(id);
    });
  }

  open(id: string): void {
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
    });
  }

  showTab(t: Tab): void {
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
        this.notice.set(
          `De map fcd-${s.id} is gemaakt, vanuit FCD-basis. Maak er zelf een repository van (git init, gh repo create): zie de README in de map.`,
        );
        this.newId = this.newTitle = this.newOwner = '';
        this.loadList(s.id);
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
    const call = d.isNew
      ? this.api.createPolicy(s.id, d.name, edit)
      : this.api.putPolicy(s.id, d.name, edit);
    this.run(call, (next) => {
      this.setState(next);
      const p = next.policies.find((x) => x.name === d.name);
      if (p) this.select(p);
      this.notice.set(`Opgeslagen in het concept: ${p?.title ?? d.name}`);
    });
  }

  remove(): void {
    const s = this.state();
    const d = this.draft();
    if (!s || !d || d.isNew) return;
    if (!confirm(`Policy "${d.title || d.name}" verwijderen uit het concept?`)) return;
    this.run(this.api.deletePolicy(s.id, d.name), (next) => {
      this.selected.set(null);
      this.draft.set(null);
      this.setState(next);
    });
  }

  stepOwner(step: string): string | null {
    const d = this.draft();
    const owner = this.state()?.steps.find((s) => s.name === step)?.policy ?? null;
    return owner && owner !== d?.name ? owner : null;
  }

  // ---------------------------------------------------------------- S1: perspectives and principles

  editLabel(kind: 'perspectives' | 'principles', value: Label | null): void {
    this.label.set({
      kind,
      create: value === null,
      value: value ? { ...value } : { name: '', title: '', description: '', statement: '' },
    });
  }

  saveLabel(): void {
    const s = this.state();
    const l = this.label();
    if (!s || !l) return;
    this.run(this.api.putLabel(s.id, l.kind, l.value, l.create), (next) => {
      this.label.set(null);
      this.setState(next);
    });
  }

  deleteLabel(kind: 'perspectives' | 'principles', name: string): void {
    const s = this.state();
    if (!s) return;
    if (
      !confirm(
        `"${name}" verwijderen? Policies verliezen dit label; de controle laat zien wat dan niet klopt.`,
      )
    )
      return;
    this.run(this.api.deleteLabel(s.id, kind, name), (next) => this.setState(next));
  }

  usage(kind: 'perspectives' | 'principles', name: string): number {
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

  setVersion(part: 'major' | 'minor' | 'patch' | 'same'): void {
    const c = this.changes();
    this.version = bump(c?.currentVersion ?? c?.conceptVersion ?? null, part);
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

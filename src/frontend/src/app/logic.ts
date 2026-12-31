import { Compliance, Finding, PolicyEdit, PolicyState, State } from './model';

/** The draft of one policy in the view (S1, S6, S7, S8). */
export interface Draft {
  isNew: boolean;
  name: string;
  title: string;
  principles: string[];
  perspectives: string[];
  /** An existing step, '' for none, or NEW for a new step. */
  step: string;
  newStepName: string;
  newStepTitle: string;
  newStepLevel: string;
  newStepAfter: string;
  gate: string;
  newGateName: string;
  newGateTitle: string;
  nonNegotiable: boolean;
  manual: boolean;
  approver: string;
  compliance: Compliance;
  reason: string;
  decidedBy: string;
  until: string;
  replaces: string;
}

export const NEW = '__new__';
/** The choice in the place of a gate: the policy holds in production, after the last gate. */
export const PRODUCTION = '__production__';

const gateOf = (p: PolicyState) => (p.production ? PRODUCTION : (p.gates[0] ?? ''));

export function draftOf(p: PolicyState): Draft {
  return {
    isNew: false,
    name: p.name,
    title: p.title ?? '',
    principles: [...p.principles],
    perspectives: [...p.perspectives],
    step: p.steps[0] ?? '',
    newStepName: '',
    newStepTitle: '',
    newStepLevel: 'subProduct',
    newStepAfter: '',
    gate: gateOf(p),
    newGateName: '',
    newGateTitle: '',
    nonNegotiable: p.nonNegotiable,
    manual: p.manual,
    approver: p.approver ?? '',
    compliance: p.compliance,
    reason: p.explanation?.reason ?? '',
    decidedBy: p.explanation?.decidedBy ?? '',
    until: p.explanation?.until ?? '',
    replaces: p.replaces ?? '',
  };
}

export function emptyDraft(): Draft {
  return {
    ...draftOf({
      name: '',
      title: '',
      principles: [],
      perspectives: [],
      steps: [],
      gates: [],
      production: false,
      nonNegotiable: false,
      manual: false,
      approver: null,
      compliance: 'comply',
      explanation: null,
      replaces: null,
      own: false,
      usedBy: null,
    }),
    isNew: true,
  };
}

/** An own policy in the place of a policy that is not applicable (S6): same principles, perspectives and gate. */
export function replacementDraft(p: PolicyState): Draft {
  return {
    ...emptyDraft(),
    principles: [...p.principles],
    perspectives: [...p.perspectives],
    gate: gateOf(p),
    replaces: p.name,
  };
}

const blank = (s: string) => s.trim() === '';

export function toEdit(d: Draft, owned: boolean): PolicyEdit {
  const explain = owned && d.compliance !== 'comply';
  return {
    title: blank(d.title) ? null : d.title.trim(),
    principles: d.principles,
    perspectives: d.perspectives,
    step: d.step && d.step !== NEW ? d.step : null,
    newStep:
      d.step === NEW
        ? {
            name: d.newStepName.trim(),
            title: blank(d.newStepTitle) ? null : d.newStepTitle.trim(),
            level: d.newStepLevel,
            after: d.newStepAfter || null,
          }
        : null,
    gate: d.gate && d.gate !== NEW && d.gate !== PRODUCTION ? d.gate : null,
    newGate:
      d.gate === NEW
        ? {
            name: d.newGateName.trim(),
            title: blank(d.newGateTitle) ? null : d.newGateTitle.trim(),
          }
        : null,
    production: d.gate === PRODUCTION,
    nonNegotiable: d.nonNegotiable,
    manual: d.manual,
    approver: d.manual && !blank(d.approver) ? d.approver.trim() : null,
    compliance: owned ? d.compliance : 'comply',
    explanation: explain
      ? {
          reason: blank(d.reason) ? null : d.reason.trim(),
          decidedBy: blank(d.decidedBy) ? null : d.decidedBy.trim(),
          until: blank(d.until) ? null : d.until,
        }
      : null,
    replaces: blank(d.replaces) ? null : d.replaces,
  };
}

/**
 * The check of S2 on the draft, at once while typing: what is wrong is shown, but it never stops editing.
 * The whole check (also references, the pipeline and the schema) comes from FCD-studio after saving.
 */
export function draftFindings(d: Draft, owned: boolean): string[] {
  const out: string[] = [];
  if (d.isNew && !/^[a-z0-9]+(-[a-z0-9]+)*$/.test(d.name))
    out.push('De naam is kebab-case: a-z, 0-9 en -');
  if (blank(d.title)) out.push('De policy heeft nog geen uitspraak (titel)');
  if (d.principles.length === 0) out.push('Minstens één principle');
  if (d.perspectives.length === 0) out.push('Minstens één perspectief');
  if (!d.step) out.push('Precies één stap');
  if (d.step === NEW && !/^[a-z0-9]+(-[a-z0-9]+)*$/.test(d.newStepName))
    out.push('De nieuwe stap heeft een naam in kebab-case');
  if (!d.gate) out.push('Precies één gate, of Productie');
  if (d.gate === NEW && !/^[a-z0-9]+(-[a-z0-9]+)*$/.test(d.newGateName))
    out.push('De nieuwe gate heeft een naam in kebab-case');
  if (owned && d.compliance !== 'comply') {
    if (blank(d.reason)) out.push('De explain heeft een reden');
    if (blank(d.decidedBy)) out.push('De explain heeft besloten door');
    if (d.compliance === 'explain' && blank(d.until))
      out.push('Bij explain is de einddatum verplicht');
  }
  return out;
}

export function findingsOf(state: State, policy: string): Finding[] {
  return state.check.findings.filter((f) => f.policy === policy);
}

/** The policies per gate, in the order FCD-studio gives (F9: set by the owner, or derived); then production, without a gate last. */
export function byGate(state: State): { gate: string; title: string; policies: PolicyState[] }[] {
  const byName = new Map(state.policies.map((p) => [p.name, p]));
  const groups = state.gates.map((g) => ({
    gate: g.name,
    title: g.title ?? g.name,
    policies: g.policies
      .map((n) => byName.get(n))
      .filter((p): p is PolicyState => !!p && p.gates.length === 1),
  }));
  groups.push({
    gate: PRODUCTION,
    title: 'Productie',
    policies: state.production
      .map((n) => byName.get(n))
      .filter((p): p is PolicyState => !!p && p.gates.length === 0),
  });
  const rest = state.policies.filter((p) => p.gates.length !== (p.production ? 0 : 1));
  if (rest.length)
    groups.push({ gate: '', title: 'Zonder gate (of meer dan één)', policies: rest });
  return groups.filter((g) => g.policies.length > 0);
}

/** The next version, as the owner chooses: patch, minor, major or the same. */
export function bump(version: string | null, part: 'major' | 'minor' | 'patch' | 'same'): string {
  const m = /^(\d+)\.(\d+)\.(\d+)$/.exec(version ?? '');
  if (!m) return '0.1.0';
  const [a, b, c] = [Number(m[1]), Number(m[2]), Number(m[3])];
  if (part === 'major') return `${a + 1}.0.0`;
  if (part === 'minor') return `${a}.${b + 1}.0`;
  if (part === 'patch') return `${a}.${b}.${c + 1}`;
  return `${a}.${b}.${c}`;
}

/**
 * The git commands to commit and push yourself (F7): with the name of the folder (kebab-case, as FCD-studio makes it)
 * and a version x.y.z.
 */
export function gitCommands(fcd: { id: string; owned: boolean }, version: string): string {
  const isName = /^[a-z0-9]+(-[a-z0-9]+)*$/.test(fcd.id);
  const name = !fcd.owned ? 'FCD-basis' : isName ? `fcd-${fcd.id}` : 'FCD';
  const xyz = /^\d+\.\d+\.\d+$/.test(version) ? version : 'x.y.z';
  const paths = fcd.owned ? 'fcd platen' : 'fcd-basis/fcd fcd-basis/platen';
  return `git add ${paths}\ngit commit -m "${name} ${xyz}"\ngit push`;
}

export const CHANGE_LABEL: Record<string, string> = {
  added: 'toegevoegd',
  changed: 'gewijzigd',
  removed: 'verwijderd',
};

export const COMPLIANCE_LABEL: Record<Compliance, string> = {
  comply: 'comply',
  explain: 'explain',
  'not-applicable': 'niet van toepassing',
};

/** The most the API removes at once. */
export const MAX_REMOVE = 100;

export interface Removable {
  name: string;
  title: string | null;
  usedBy?: string | null;
}

/** What can go from what the list shows now. */
export function removable(list: Removable[]): string[] {
  return list
    .filter((x) => !x.usedBy)
    .slice(0, MAX_REMOVE)
    .map((x) => x.name);
}

/** What happens to the rest when this policy goes, for the confirmation. */
export function goesAlong(p: PolicyState, stepTitle: (name: string) => string): string[] {
  return [
    ...(p.explanation ? ['de explain gaat mee weg'] : []),
    ...p.steps.map((s) => `de stap "${stepTitle(s)}" blijft staan, zonder policy`),
  ];
}

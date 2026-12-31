// The contract between frontend and backend: contracts/studio-api.openapi.yaml.

export type Compliance = 'comply' | 'explain' | 'not-applicable';

export interface FcdSummary {
  id: string;
  name: string;
  title: string;
  owned: boolean;
  version: string | null;
  basisVersion: string | null;
}

export interface Explain {
  reason: string | null;
  decidedBy: string | null;
  until: string | null;
}

export interface PolicyState {
  name: string;
  title: string | null;
  principles: string[];
  perspectives: string[];
  steps: string[];
  gates: string[];
  /** Holds in production: after the last gate, so without a gate. */
  production: boolean;
  nonNegotiable: boolean;
  /** F10: a human checks; the pipeline waits. */
  manual: boolean;
  approver: string | null;
  compliance: Compliance;
  explanation: Explain | null;
  replaces: string | null;
  own: boolean;
  /** Why it cannot be removed; null when it can. The backend decides. */
  usedBy: string | null;
}

/** The Gegevens: perspectives, principles and quality gates. */
export type LabelKind = 'perspectives' | 'principles' | 'gates' | 'steps';

/** What can be removed: one kind at a time. */
export type RemoveKind = 'policies' | LabelKind;

export interface Gate extends Label {
  policies: string[];
  /** F10: a gate of a human from before F10 (beforeSteps, approver); can be converted. */
  legacy: boolean;
}

export interface Label {
  name: string;
  title: string | null;
  description?: string | null;
  statement?: string | null;
  /** F14: a step. */
  level?: string | null;
  backlog?: boolean;
  policy?: string | null;
  /** Why it cannot be removed; null when it can. The backend decides. */
  usedBy?: string | null;
}

export interface StepState {
  name: string;
  title: string | null;
  policy: string | null;
  gate: string | null;
  backlog: boolean;
  level: string | null;
  usedBy: string | null;
}

export interface Finding {
  rule: string;
  where: string;
  message: string;
  policy?: string;
  /** False: shown, but generating can go on (F10). */
  blocking?: boolean;
}

export interface Check {
  ok: boolean;
  findings: Finding[];
}

export interface Factory {
  name: string;
  title: string | null;
  version: string | null;
  basisVersion: string | null;
  owner: string | null;
}

export interface Counts {
  policies: number;
  comply: number;
  explain: number;
  notApplicable: number;
  nonNegotiable: number;
  explainOnNorm: number;
}

export interface State {
  id: string;
  name: string;
  file: string;
  owned: boolean;
  factory: Factory | null;
  publishedVersion: string | null;
  hasConcept: boolean;
  perspectives: Label[];
  principles: Label[];
  /** The gates in their order (F9), each with its policies in their order. */
  gates: Gate[];
  /** The policies that hold in production, in their order. */
  production: string[];
  /** F9: someone set the order; the steps of the pipeline follow from it. */
  orderSet: boolean;
  steps: StepState[];
  policies: PolicyState[];
  counts: Counts;
  check: Check;
  rules: Record<string, string>;
  plates: string[];
}

export interface PolicyEdit {
  title: string | null;
  principles: string[];
  perspectives: string[];
  step: string | null;
  newStep: { name: string; title: string | null; level: string; after: string | null } | null;
  gate: string | null;
  newGate: { name: string; title: string | null } | null;
  production: boolean;
  nonNegotiable: boolean;
  /** F10: a human checks; the pipeline waits. */
  manual: boolean;
  approver: string | null;
  compliance: Compliance;
  explanation: Explain | null;
  replaces: string | null;
}

export interface PropertyChange {
  property: string;
  before: string;
  after: string;
}

export interface PolicyChange {
  policy: string;
  title: string | null;
  change: 'added' | 'changed' | 'removed';
  properties: PropertyChange[];
}

export interface Changes {
  currentVersion: string | null;
  conceptVersion: string | null;
  policies: PolicyChange[];
  other: string[];
  counts: Record<string, number>;
  check: Check;
}

export interface Generated {
  version: string;
  files: string[];
}

export interface ImportPreview {
  kind: 'basis' | 'export';
  source: string | null;
  sourceVersion: string | null;
  currentBasisVersion: string | null;
  policies: PolicyChange[];
}

export interface Practical {
  pipeline: string | null;
  dashboard: string | null;
}

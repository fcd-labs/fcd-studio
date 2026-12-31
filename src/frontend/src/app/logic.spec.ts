import {
  NEW,
  bump,
  byGate,
  draftFindings,
  draftOf,
  emptyDraft,
  gitCommands,
  goesAlong,
  PRODUCTION,
  removable,
  replacementDraft,
  toEdit,
} from './logic';
import { PolicyState, State } from './model';

const policy = (over: Partial<PolicyState> = {}): PolicyState => ({
  name: 'unit-testing',
  title: 'Elke wijziging heeft unittests',
  principles: ['automated-testing'],
  perspectives: ['testing'],
  steps: ['unit-tests'],
  gates: ['code'],
  production: false,
  nonNegotiable: true,
  manual: false,
  approver: null,
  compliance: 'comply',
  explanation: null,
  replaces: null,
  own: false,
  usedBy: null,
  ...over,
});

describe('removing many at once', () => {
  it('only what is not in use can go, at most 100 at once', () => {
    expect(
      removable([
        { name: 'free', title: null, usedBy: null },
        { name: 'used', title: null, usedBy: 'in gebruik door 1 policy' },
      ]),
    ).toEqual(['free']);
    const many = Array.from({ length: 120 }, (_, i) => ({ name: `n${i}`, title: null }));
    expect(removable(many)).toHaveLength(100);
  });

  it('the confirmation says what goes along: the explain goes, the step stays', () => {
    const p = policy({ explanation: { reason: 'r', decidedBy: 'd', until: null } });
    expect(goesAlong(p, () => 'Unittests')).toEqual([
      'de explain gaat mee weg',
      'de stap "Unittests" blijft staan, zonder policy',
    ]);
    expect(goesAlong(policy({ steps: [] }), (s) => s)).toEqual([]);
  });
});

describe('logic of the policy view', () => {
  it('S1: a complete policy has no findings while typing', () => {
    expect(draftFindings(draftOf(policy()), false)).toEqual([]);
  });

  it('S2: what is missing shows at once, but never stops editing', () => {
    const d = { ...draftOf(policy()), principles: [], step: '', gate: NEW, newGateName: 'Fout' };
    const f = draftFindings(d, false);
    expect(f).toContain('Minstens één principle');
    expect(f).toContain('Precies één stap');
    expect(f).toContain('De nieuwe gate heeft een naam in kebab-case');
  });

  it('S7: explain needs a reason, decided by and an end date; not applicable no end date', () => {
    const d = {
      ...draftOf(policy()),
      compliance: 'explain' as const,
      reason: 'x',
      decidedBy: 'eigenaar',
    };
    expect(draftFindings(d, true)).toEqual(['Bij explain is de einddatum verplicht']);
    expect(draftFindings({ ...d, compliance: 'not-applicable' }, true)).toEqual([]);
    expect(draftFindings(d, false)).toEqual([]);
  });

  it('S6 and S8: the edit sends comply or explain only for a FCD-naam, and the norm always', () => {
    const d = {
      ...draftOf(policy()),
      compliance: 'explain' as const,
      reason: 'r',
      decidedBy: 'e',
      until: '2027-01-31',
    };
    expect(toEdit(d, true).explanation).toEqual({
      reason: 'r',
      decidedBy: 'e',
      until: '2027-01-31',
    });
    expect(toEdit(d, true).nonNegotiable).toBe(true);
    expect(toEdit(d, false).compliance).toBe('comply');
    expect(toEdit(d, false).explanation).toBeNull();
  });

  it('S6: an own policy in the place of a policy that is not applicable', () => {
    const r = replacementDraft(policy({ compliance: 'not-applicable' }));
    expect(r.isNew).toBe(true);
    expect(r.replaces).toBe('unit-testing');
    expect(r.gate).toBe('code');
    expect(emptyDraft().isNew).toBe(true);
  });

  it('S1: a new step goes with the edit', () => {
    const d = {
      ...draftOf(policy()),
      step: NEW,
      newStepName: 'lint',
      newStepTitle: 'Lint',
      newStepAfter: 'unit-tests',
    };
    expect(toEdit(d, false).newStep).toEqual({
      name: 'lint',
      title: 'Lint',
      level: 'subProduct',
      after: 'unit-tests',
    });
    expect(toEdit(d, false).step).toBeNull();
  });

  it('F10: a manual policy keeps its role; without manual no role', () => {
    const d = { ...draftOf(policy()), manual: true, approver: ' product owner ' };
    expect(toEdit(d, false).manual).toBe(true);
    expect(toEdit(d, false).approver).toBe('product owner');
    expect(toEdit({ ...d, manual: false }, false).approver).toBeNull();
  });

  it('S3: the owner chooses the version', () => {
    expect(bump('1.2.3', 'patch')).toBe('1.2.4');
    expect(bump('1.2.3', 'minor')).toBe('1.3.0');
    expect(bump('1.2.3', 'major')).toBe('2.0.0');
    expect(bump('1.2.3', 'same')).toBe('1.2.3');
    expect(bump(null, 'patch')).toBe('0.1.0');
  });

  it('F7: the git commands have the name of the folder and the version', () => {
    expect(gitCommands({ id: 'basis', owned: false }, '1.1.0')).toBe(
      'git add fcd-basis/fcd fcd-basis/platen\ngit commit -m "FCD-basis 1.1.0"\ngit push',
    );
    expect(gitCommands({ id: 'startup', owned: true }, '0.2.0')).toBe(
      'git add fcd platen\ngit commit -m "fcd-startup 0.2.0"\ngit push',
    );
  });

  it('F7: another name or version than the format gives the general text', () => {
    expect(gitCommands({ id: 'Mijn $ "FCD"', owned: true }, '1.0.0 "beta"')).toBe(
      'git add fcd platen\ngit commit -m "FCD x.y.z"\ngit push',
    );
    expect(gitCommands({ id: 'startup', owned: true }, '')).toContain('"fcd-startup x.y.z"');
  });

  it('F9: the policies per gate, in the order FCD-studio gives', () => {
    const state = {
      gates: [
        { name: 'deploy', title: 'Uitrolgate', policies: ['e2e', 'no-secrets'] },
        { name: 'code', title: 'Codegate', policies: ['unit-testing'] },
      ],
      production: ['healthy'],
      steps: [],
      policies: [
        policy({ name: 'healthy', gates: [], production: true }),
        policy({ name: 'no-secrets', gates: ['deploy'] }),
        policy({ name: 'e2e', steps: ['e2e'], gates: ['deploy'] }),
        policy(),
        policy({ name: 'x', gates: [] }),
      ],
    } as unknown as State;
    const groups = byGate(state);
    expect(groups.map((g) => g.gate)).toEqual(['deploy', 'code', PRODUCTION, '']);
    expect(groups[0].policies.map((p) => p.name)).toEqual(['e2e', 'no-secrets']);
    expect(groups[3].policies.map((p) => p.name)).toEqual(['x']);
  });

  it('Production in the place of a gate: the policy has no gate', () => {
    const d = draftOf(policy({ gates: [], production: true }));
    expect(d.gate).toBe(PRODUCTION);
    expect(draftFindings(d, false)).toEqual([]);
    expect(toEdit(d, false)).toMatchObject({ gate: null, newGate: null, production: true });
    expect(toEdit({ ...d, gate: 'code' }, false)).toMatchObject({
      gate: 'code',
      production: false,
    });
  });
});

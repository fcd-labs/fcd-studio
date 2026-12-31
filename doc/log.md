# Log

Analyses en overwegingen bij FCD-basis. Recente eerst. Een analyse is nog geen besluit; dat staat er apart bij.

## 2026-12-31: de principles van FCD-basis 0.1.0

Status: **besloten door sim007: voorstel 2** (16 principles). Doorgevoerd in het concept van FCD-basis op 2026-12-31; nog niet vastgelegd.

Aanleiding: 16 van de 27 principles hebben geen policy, terwijl het model zegt dat elk principle er minstens één heeft.

### De definitie

> Eén richtinggevende uitspraak: het waarom achter de policies. Hij blijft gelden, ook als de techniek verandert.

Drie vragen per principle:

1. Past het achter "want"? "Dit image moet hetzelfde zijn, want build once, deploy many."
2. Blijft het waar als je van techniek wisselt? Zo niet, dan is het een keuze.
3. Kan het bij meer dan één policy horen? Zo niet, dan is het misschien zelf een policy.

### Voorstel 1: van 27 naar 13 (analyse van Claude)

Houden:

| Principle in 0.1.0 | Voorstel | Policies |
|---|---|---|
| Geautomatiseerd testen, behalve exploratory | Test automatisch wat automatisch kan | 5 |
| Handmatige test | Een mens test wat je niet kunt automatiseren | 1 |
| Shift left | Shift left: vind fouten zo vroeg mogelijk | 2 |
| Contract first | Contract first: eerst de afspraak, dan de code | 2 |
| Het subproduct is de eenheid van deployment | blijft zo | 1 |
| Het subproduct heeft een eigen versie | blijft zo | 1 |
| Build once, deploy many | Build once, deploy many: wat je test, is wat je uitrolt | 2 |
| Secure by default | Secure by default: veilig is de standaard | 3 |
| Secure supply chain | Secure supply chain: ken en controleer wat je van anderen gebruikt | 3 |
| Een mens keurt goed | blijft zo | 1 |
| Wat niet beschreven is, is buiten scope | blijft zo | 1 |
| CI/CD, the only way to production | blijft zo | 0, wordt 1 met een extra label |
| Everything as code | Everything as code: alles staat in git | 0, wordt 2 met een extra label |

Weg:

| Reden | Principles |
|---|---|
| Is een keuze, geen principle | Kubernetes, Containerization, OTAP, Stubs zijn losse containers |
| Gaat op in Everything as code | Single source of truth, Declarative |
| Zegt hetzelfde als een ander | Test once, run many (Build once, deploy many) |
| Te breed om op te sturen | Automate everything |
| Belooft meer dan we doen | GitOps |
| Kan terug zodra er een policy voor is | Test-driven development (TDD), Shift right, Datamodel first, Opbouw in lagen |
| Huisregel, staat al in `CLAUDE.md` | Taal: bestanden Nederlands, code Engels |

Later, zodra er een policy voor is: "Kleine stappen naar main" en "Altijd terug kunnen".

### Sparren met sim007

| Punt van sim007 | Overweging | Voorstel |
|---|---|---|
| Is OTAP geen principle? | Vier omgevingen is een keuze. Het waarom erachter is wel een principle. | Wordt: **Test waar het op productie lijkt** |
| Single source of truth is ook intent en observability | Klopt. Everything as code zegt in welke vorm iets staat, dit zegt dat het op één plek staat. | **Houden**, apart van Everything as code |
| Automate everything is een droom? | Als ambitie goed, als label niet: het past bij bijna elke policy en onderscheidt dus niets. | Weg als principle |
| GitOps is ook Everything as code? | Verwant, niet hetzelfde. Everything as code: alles staat in git. GitOps: een agent haalt de gewenste stand uit git en herstelt afwijkingen. | Weg; is een keuze boven op Everything as code |
| Shift right: later, en dus juist en volledig, end-to-end | In de markt is shift right vooral testen en meten in productie. De gedachte van sim007 is een eigen principle: pas later staat het geheel er. | Wordt: **Test het geheel vóór de release** |
| Subproduct heeft een versie: alle artefacten hebben een versie | Beter: geldt ook voor images, contracten, de intent en FCD-basis zelf. | Wordt: **Elk artefact heeft een versie** |

### Voorstel 2: van 27 naar 16

| # | Principle | Policies (naam in FCD-basis) |
|---|---|---|
| 1 | Test automatisch wat automatisch kan | `unit-testing`, `test-coverage`, `integration-testing`, `end-to-end-testing`, `response-time` |
| 2 | Een mens test wat je niet kunt automatiseren | `exploratory-testing` |
| 3 | Shift left: vind fouten zo vroeg mogelijk | `static-check-lint`, `frontend-eslint` |
| 4 | Test waar het op productie lijkt (was OTAP) | `integration-testing` (extra label) |
| 5 | Test het geheel vóór de release (was Shift right) | `end-to-end-testing`, `dast-clean`, `response-time`, `exploratory-testing` (extra label) |
| 6 | Contract first: eerst de afspraak, dan de code | `contract-test-provider`, `contract-test-consumer` |
| 7 | Single source of truth: alles staat op één plek | `out-of-scope-open`, `semantic-versioning` (extra label) |
| 8 | Everything as code: alles staat in git | `image-traceable-to-commit`, `whole-subproduct-compose` (extra label) |
| 9 | Elk artefact heeft een versie (was Het subproduct heeft een eigen versie) | `semantic-versioning`, `image-traceable-to-commit` (extra label) |
| 10 | Het subproduct is de eenheid van deployment | `whole-subproduct-compose` |
| 11 | Build once, deploy many: wat je test, is wat je uitrolt | `image-traceable-to-commit`, `deployed-image-is-built-image` |
| 12 | CI/CD, the only way to production | `deployed-image-is-built-image` (extra label) |
| 13 | Secure by default: veilig is de standaard | `no-secrets`, `no-insecure-configuration`, `dast-clean` |
| 14 | Secure supply chain: ken en controleer wat je van anderen gebruikt | `no-critical-high-vulnerabilities`, `libraries-fresh`, `allowed-licenses-sbom` |
| 15 | Een mens keurt goed | `product-owner-approves-release` |
| 16 | Wat niet beschreven is, is buiten scope | `out-of-scope-open` |

Weg (11): Kubernetes, Containerization, Stubs zijn losse containers, Declarative, Test once run many, Automate everything, GitOps, TDD, Datamodel first, Opbouw in lagen, Taal.

### Bronnen

[MinimumCD](https://minimumcd.org/), [DORA](https://dora.dev/capabilities/), [OpenGitOps](https://opengitops.dev/). De omschrijving van shift right is eigen kennis van Claude, niet opgezocht.

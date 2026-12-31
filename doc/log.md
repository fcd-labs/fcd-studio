# Log

Analyses en overwegingen bij FCD-basis. Recente eerst. Een analyse is nog geen besluit; dat staat er apart bij.

## 2026-12-31: juistheid van de policies, en twee omgevingen

Status: **besloten door sim007**. Doorgevoerd in het concept van FCD-basis op 2026-12-31; vastgelegd in FCD-basis 0.2.0.

Aanleiding: "0 bevindingen" zegt dat alles is ingevuld, niet dat het klopt. Daarom zijn de policies naast de code van FCD-pipeline gelegd.

**Juistheid**

1. Bouwen stond na de Integratietests, terwijl die de gebouwde images gebruiken. Bouwen staat nu eerst.
2. "De integratietests draaien tegen PostgreSQL" is nu "Alle integratietests slagen": een falende test draait ook, en `sk-bestellen` gebruikt geen PostgreSQL.
3. De Contracttest controleert of een contract verandert zonder te breken, niet of de provider zich eraan houdt. Hij heeft nu een eigen policy; de provider-policy heeft een eigen stap in de Bouwgate.
4. FCD-pipeline slaat kwetsbaarheden zonder oplossing over. Dat staat nu in de policy.
5. Stappen die FCD-pipeline niet als stap kent, staan in de backlog.

**Omgevingen**

- FCD-basis heeft er twee, zoals een startup: Test/Acceptatie en Productie.
- **Een gate staat vóór wat komt** (sim007): hij beslist of je verder mag. De Acceptatiegate zegt of het werkt op Test/Acceptatie, de Releasegate of het naar productie mag.
- In productie gelden ook policies, maar daar staat geen gate: je bent er al. Is er een niet waar, dan herstel je of zet je de vorige versie terug.
- Een enterprise voegt per extra omgeving een gate toe, met eigen policies.
- Dezelfde controle op twee omgevingen zijn twee policies, zoals het FCD-model zegt. De gezondheidscontrole staat er dus twee keer in.
- "Met docker-compose" is vervallen: dat is een keuze van de omgeving.

**De cirkel** (sim007: de nieuwe intent mist)

- De cirkel is intent, delivery, product, leren en weer intent. De nieuwe intent is geen gate aan het eind, maar de eerste: wat productie leert, begint weer vooraan.
- Goedkeuring heet nu Intentgate: mag deze intent gebouwd worden? Nieuw daar: elke intent heeft een persona, een objective en een key result.
- Nieuw in Productie: elk key result van de intent is gemeten. Dat is valideren: is product gelijk aan intent? Beide horen bij het nieuwe principle "Meet of het product de intent waarmaakt".

**Nog open**

- FCD-pipeline kent één omgeving. Releasen zet een versietag en brengt nog niets naar productie. Bouwen, Deployen en Releasen controleren hun policy nog niet.
- "95% binnen 1 seconde" zegt niet bij welke drukte.

| Gate | Stap | Policy | Perspectieven |
|---|---|---|---|
| Intentgate | Intentcontrole (backlog) | Elke intent heeft een persona, een objective en een key result | Domein, Team |
| Intentgate | Scopecontrole (backlog) | Elke wijziging verwijst naar de intent of doc/changes/ | Kwaliteit, Domein |
| Codegate | Unittests | Alle unittests slagen | Testen |
| Codegate | Testdekking (backlog) | De testdekking is minstens 80% | Testen, Kwaliteit |
| Codegate | Statische controle | De statische controle vindt geen lintfouten | Kwaliteit |
| Codegate | ESLint (backlog) | De frontendcode voldoet aan de ESLint-regels | Kwaliteit |
| Codegate | Contracttest | Een contract breekt alleen met een nieuwe major-versie | Architectuur, Testen |
| Codegate | Consumer-contracttest (backlog) | De consumer gebruikt de API zoals het OpenAPI-contract zegt | Architectuur, Testen |
| Codegate | Versiecontrole (backlog) | Elke versie volgt semantic versioning en staat alleen in versions.env | Continuous Delivery |
| Bouwgate | Bouwen | Elk image is herleidbaar tot de commit waaruit het is gebouwd | Continuous Delivery, Operations |
| Bouwgate | Integratietests | Alle integratietests slagen | Testen, Architectuur |
| Bouwgate | Provider-contracttest (backlog) | De provider voldoet aan het OpenAPI-contract | Architectuur, Testen |
| Securitygate | Kwetsbaarheden | De images en libraries bevatten geen kritieke of hoge kwetsbaarheden waarvoor een oplossing bestaat | Security |
| Securitygate | Geheimen | De code bevat geen geheimen | Security |
| Securitygate | Configuratie | De configuratie bevat geen kritieke of hoge bevindingen | Security, Operations |
| Securitygate | Versheid | Elke library loopt hoogstens één major-versie achter | Security, Kwaliteit |
| Securitygate | SBOM en licenties | Elke library in de SBOM heeft een toegestane licentie | Security |
| Acceptatiegate | Deployen | Elk image op Test/Acceptatie is hetzelfde als het image dat is gebouwd en gescand | Continuous Delivery, Security |
| Acceptatiegate | Gezondheidscontrole (backlog) | Het hele subproduct is gezond op Test/Acceptatie | Architectuur, Operations |
| Acceptatiegate | End-to-end tests | De end-to-end tests slagen in Playwright, met stubs voor keuken, bar en kassa | Testen, Domein |
| Acceptatiegate | DAST (backlog) | De draaiende applicatie heeft geen hoge of kritieke bevindingen in de DAST-scan | Security, Testen |
| Acceptatiegate | Performancetests (backlog) | 95% van de verzoeken krijgt binnen 1 seconde antwoord | Testen, Operations |
| Acceptatiegate | Exploratory test (backlog) | Een tester heeft exploratory getest | Testen, Domein |
| Releasegate | Terugzettest (backlog) | De vorige versie is terug te zetten | Operations, Continuous Delivery |
| Releasegate | Zichtbaarheidscontrole (backlog) | Elke uitgevoerde stap en gate is zichtbaar in FCD-dashboard | Operations, Team |
| Releasegate | Akkoord | De product owner keurt goed vóór het releasen | Team, Continuous Delivery |
| Productie (geen gate) | Releasen | Elk image in productie is hetzelfde als het image dat is goedgekeurd | Continuous Delivery, Security |
| Productie (geen gate) | Gezondheidscontrole productie (backlog) | Het hele subproduct is gezond in productie | Operations |
| Productie (geen gate) | Dagelijkse scan (backlog) | Elk image in productie is hoogstens een dag geleden gescand op kwetsbaarheden | Security, Operations |
| Productie (geen gate) | Meten (backlog) | Elk key result van de intent is gemeten | Domein, Kwaliteit |

## 2026-12-31: de perspectieven van FCD-basis

Status: **besloten door sim007**. Doorgevoerd in het concept van FCD-basis op 2026-12-31; vastgelegd in FCD-basis 0.2.0.

- Perspectieven zijn belangrijk: ze laten zien waar nog geen policy is, en van welke kant iemand kijkt. Een perspectief zonder policy blijft daarom staan; een principle zonder policy niet.
- **Agile/DevOps** (people en process) en **AI** gelden overal. Ze staan op de plaat, maar worden niet per policy ingevuld.
- **Security** heeft prioriteit: een eigen gate, en ook twee policies bij de Uitrolgate.
- Hoogstens twee perspectieven per policy (eigen keuze van Claude).
- Nog open: Operations heeft geen policy over logging, monitoring of terugrollen.

| Gate | Policy | Perspectieven |
|---|---|---|
| Goedkeuring | Elke wijziging verwijst naar de intent of doc/changes/ | Kwaliteit, Domein |
| Codegate | Alle unittests slagen | Testen |
| Codegate | De testdekking is minstens 80% | Testen, Kwaliteit |
| Codegate | De statische controle vindt geen lintfouten | Kwaliteit |
| Codegate | De frontendcode voldoet aan de ESLint-regels | Kwaliteit |
| Codegate | De provider voldoet aan het OpenAPI-contract | Architectuur, Testen |
| Codegate | De consumer gebruikt de API zoals het OpenAPI-contract zegt | Architectuur, Testen |
| Codegate | Elke versie volgt semantic versioning en staat alleen in versions.env | Continuous Delivery |
| Bouwgate | De integratietests draaien tegen PostgreSQL | Testen, Architectuur |
| Bouwgate | Elk image is herleidbaar tot de commit waaruit het is gebouwd | Continuous Delivery, Operations |
| Securitygate | De images en libraries bevatten geen kritieke of hoge kwetsbaarheden | Security |
| Securitygate | De code bevat geen geheimen | Security |
| Securitygate | De configuratie bevat geen kritieke of hoge bevindingen | Security, Operations |
| Securitygate | Elke library loopt hoogstens één major-versie achter | Security, Kwaliteit |
| Securitygate | Elke library in de SBOM heeft een toegestane licentie | Security |
| Uitrolgate | Het hele subproduct staat gezond met docker-compose | Architectuur, Operations |
| Uitrolgate | Elk uitgerold image is hetzelfde als het image dat is gebouwd en gescand | Continuous Delivery, Security |
| Uitrolgate | De end-to-end tests slagen in Playwright, met stubs voor keuken, bar en kassa | Testen, Domein |
| Uitrolgate | De draaiende applicatie heeft geen hoge of kritieke bevindingen in de DAST-scan | Security, Testen |
| Uitrolgate | 95% van de verzoeken krijgt binnen 1 seconde antwoord | Testen, Operations |
| Uitrolgate | Een tester heeft exploratory getest | Testen, Domein |
| Uitrolgate | De product owner keurt goed vóór het releasen | Team, Continuous Delivery |

## 2026-12-31: de principles van FCD-basis 0.1.0

Status: **besloten door sim007: voorstel 2** (16 principles). Doorgevoerd in het concept van FCD-basis op 2026-12-31; vastgelegd in FCD-basis 0.2.0.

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

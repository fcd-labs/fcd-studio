# Wijziging: stap, policy en gate; zo schrijf je een policy

Status: besloten door sim007 (sparren, 2026-12-19). Voor het model en de site volgt een issue in fcd; FCD-studio wijzigt het model niet.

## Besluiten

1. **Elke policy** heeft precies één stap, precies één gate, minstens één principle en minstens één perspectief.
2. **Elke stap** hoort bij precies één policy, ook Bouwen, Deployen en Releasen. De uitvoering van de stap maakt de policy groen of rood; met een explain is hij uitgelegd en gaat de pipeline door.
3. **Een gate** is een groep policies en zegt of je verder mag: als al zijn policies groen of uitgelegd zijn.
4. **Per omgeving** is elke stap een eigen policy: deployen op T, testen op T, de Kubernetes-values voor T. Herhaling is goed; samenvoegen doe je in het principle, niet in de policy.
5. **Kan geen stap de policy rood maken**, dan is het geen policy, maar een keuze in de uitspraak van een policy, of een principle.

De pipeline wordt opgebouwd uit de policies: de volgorde van de gates en de policies bepaalt de volgorde van de stappen.

## Checklist: een policy schrijven

Loop de punten in volgorde af. Elk punt is een veld in FCD-studio (Policies), of een toets die je zelf doet.

| # | Check | Goed | Niet goed |
|---|---|---|---|
| 1 | **Rood te maken.** Er is één stap die de policy groen of rood maakt, elke keer dat hij draait. | Unittesten: de unittests slagen | "We gebruiken PostgreSQL" (geen stap maakt dit rood: maak er een keuze van, zie 4) |
| 2 | **Eén ding, één plek.** Eén handeling op één omgeving. Twee momenten of twee omgevingen zijn twee policies. | "De product owner keurt goed vóór het releasen" en apart "De product owner keurt goed bij de start" | "De product owner keurt goed bij de start en vóór het releasen" (twee momenten) |
| 3 | **De uitspraak** (titel) is een zin die waar of niet waar is: wat moet gelden, niet wat je doet. | "Er is een Kubernetes-valuesbestand voor T" | "Kubernetes" of "Kubernetes inrichten" |
| 4 | **De keuze staat in de uitspraak**, als die er is. | "De integratietests draaien tegen PostgreSQL" | een losse policy "Database, keuze PostgreSQL" zonder stap |
| 5 | **De omgeving staat in de uitspraak en in de naam**, als de policy op één omgeving geldt. | `deploy-test`: "Het deelproduct staat gezond op T" | `deploy`: "Het deelproduct wordt uitgerold" (op welke omgeving?) |
| 6 | **De naam** (code) is kebab-case, Engels, kort, en uniek. | `unit-testing`, `k8s-values-test`, `deploy-acceptance` | `Unittesten`, `policy-12`, `deploy_T` |
| 7 | **Principles: minstens één.** Het waarom. Hier voeg je policies samen: alle Kubernetes-policies hebben het principle `kubernetes`. | `k8s-values-test` → `kubernetes` | geen principle, of een nieuw principle per policy |
| 8 | **Perspectieven: minstens één.** Wie kijkt ernaar: labels, geen hiërarchie. | `unit-testing` → `testing` | alle perspectieven aanvinken "voor de zekerheid" |
| 9 | **Stap: precies één**, en die stap hoort bij geen andere policy. Uitgevoerd door de pipeline, of door een mens. | `deploy-test` → stap Deployen T | twee policies op stap Deployen; of een policy zonder stap |
| 10 | **Handmatig?** Voert een mens de stap uit, vink handmatig aan en noem de rol (geen naam van een persoon). | Goedkeuring vóór releasen: handmatig, rol product owner | handmatig zonder rol; of "sim007" als rol |
| 11 | **Gate: precies één.** De gate waarna je verder mag als deze policy groen of uitgelegd is. | `unit-testing` → gate Codegate | geen gate; of dezelfde policy in twee gates |
| 12 | **Norm?** Alleen als afwijken bijna nooit verstandig is. Ook op een norm blijft explain mogelijk; dat wordt geteld. | Geen geheimen in de code | elke policy een norm |
| 13 | **Controle leeg.** In de tab Controle staat geen bevinding meer voor deze policy. | — | — |

## Voorbeelden

**Kubernetes, per omgeving** (besluit 4 en 5; de stappen K8s-values T, Deployen T en End-to-end T zijn voorbeelden, die bestaan nog niet):

| Naam | Uitspraak | Principle | Perspectief | Stap | Gate |
|---|---|---|---|---|---|
| `k8s-values-test` | Er is een Kubernetes-valuesbestand voor T, en het klopt | `kubernetes` | architecture | K8s-values T | Codegate |
| `deploy-test` | Het deelproduct staat gezond op T | `kubernetes`, `environments` | continuous-delivery | Deployen T | Uitrolgate |
| `end-to-end-test` | De end-to-end tests slagen op T | `automated-testing` | testing | End-to-end T | Uitrolgate |

Een FCD die geen Kubernetes gebruikt, zoals FCD-demo met docker-compose, geeft op `k8s-values-test` een explain (afwijking), goedgekeurd door de eigenaar.

**Van keuze-policy naar policy met stap** (besluit 5):

| Nu | Wordt |
|---|---|
| "Database, keuze PostgreSQL", geen stap | "De integratietests draaien tegen PostgreSQL", stap Integratietests |
| "Draaien op Kubernetes", geen stap | `k8s-values-‹omgeving›` en `deploy-‹omgeving›`, per omgeving |
| "Omgevingen O, T, A en P", geen stap | per omgeving deployen en testen (besluit 4) |
| "Micro-frontend, UX-API, backend, datastore", geen stap | een stap die de lagen controleert, of de uitspraak gaat naar het principle `layered-structure` |

**Stappen die maken** (besluit 2): Bouwen krijgt bijvoorbeeld "Het image wordt gebouwd en is hetzelfde tot en met de uitrol"; Releasen krijgt "De product owner keurt goed vóór het releasen" (handmatig, rol product owner).

## Wat er in FCD-basis moet gebeuren

Dit doet sim007 in FCD-studio. De Controle telt nu 23 policies zonder stap, 9 zonder gate en 7 stappen zonder policy (Bouwen, Deployen, Releasen, ESLint, Testdekking, DAST, Performancetests).

## Gevolgen voor FCD-studio

- De regels van de Controle kloppen al met besluit 1 tot en met 3: geen wijziging.
- Geen veld voor de omgeving: met één stap per policy weet de stap al waar hij draait (Deployen T). De omgeving staat in de naam en de uitspraak; de site zegt al dat de omgeving in de policy optioneel is (sim007, 2026-12-19).

# fcd-studio

Het subproduct **FCD-studio** van [Full Circle Delivery](https://fcd-labs.github.io/fcd/), de opvolger van FCD-policy. Met FCD-studio onderhoudt sim007 **FCD-basis**: het startpunt voor elke FCD-‹naam›. Een eigenaar maakt daaruit samen met sim007 zijn eigen **FCD-‹naam›**, en onderhoudt die daarna zelf: per policy comply, explain of niet van toepassing. FCD-studio controleert of de policies juist en volledig zijn, en genereert daaruit de platen en de output voor FCD-pipeline en FCD-dashboard.

| | Wat |
|---|---|
| Intent | [doc/intent.md](doc/intent.md): de bron. Wijzigingen eerst in [doc/changes/](doc/changes/) |
| FCD-basis | [fcd-basis/fcd/fcd-basis.fcd.yaml](fcd-basis/fcd/fcd-basis.fcd.yaml), met de platen in [fcd-basis/platen/](fcd-basis/platen/) |
| Outputcontract `fcd/v0` | [contracts/fcd.schema.json](contracts/fcd.schema.json): wat FCD-pipeline en FCD-dashboard lezen |
| Contract frontend–backend | [contracts/studio-api.openapi.yaml](contracts/studio-api.openapi.yaml) |
| Subproduct | frontend (Angular, `src/frontend`) en backend (Kotlin, Ktor, Maven, `src/backend`), met de generators van de platen |
| Wat de eerste versie niet haalt | [doc/changes/explains-eerste-versie.md](doc/changes/explains-eerste-versie.md) |
| Wat FCD-pipeline en FCD-dashboard moeten wijzigen | [doc/changes/wijzigingen-pipeline-en-dashboard.md](doc/changes/wijzigingen-pipeline-en-dashboard.md) |
| Hoe FCD-studio gemaakt is | [doc/makingOf.md](doc/makingOf.md): tijden en tokens per werkblok, met Claude Code |

## FCD-studio starten

**Randvoorwaarde:** een container-runtime met Compose (zoals Docker). Alles draait lokaal, in containers, alleen op deze machine (127.0.0.1). Inloggen is er niet.

FCD-studio werkt op mappen naast zich: gereedschap en data staan naast elkaar, niet in elkaar.

| Map | Wat | Voor sim007 |
|---|---|---|
| `BASIS_DIR` | de map van FCD-basis | `./fcd-basis` (in deze clone) |
| `WORKSPACE_DIR` | de werkmap met de mappen fcd-‹naam›; hier maakt S5 een nieuwe | `..` (naast de andere repo's) |
| `SK_DIR` | ShowKitchen, voor de kopie in een nieuwe fcd-‹naam› (alleen-lezen) | `../sk-bestellen` |

Start FCD-studio (sim007, in deze clone):

```bash
BASIS_DIR=./fcd-basis WORKSPACE_DIR=.. SK_DIR=../sk-bestellen docker compose --env-file versie.env up -d --build --wait
```

Open http://127.0.0.1:8060. Stoppen:

```bash
docker compose --env-file versie.env down
```

FCD-studio toont in de werkmap alleen mappen fcd-‹naam› met de opbouw van de intent (`fcd/fcd-‹naam›.fcd.yaml` en `fcd-versies.env`). fcd-demo en de andere repo's laat hij dus met rust.

Zonder deze mappen start FCD-studio op de testbasis ([e2e/fixtures](e2e/fixtures/fcd-basis/fcd/fcd-basis.fcd.yaml)) en een lege werkmap, in volumes. Zo kun je rondkijken zonder iets te raken.

**De eigenaar (U3, S10)** start FCD-studio met alleen zijn werkmap: de map waarin zijn fcd-‹naam› staat. Zolang de images nog niet in ghcr.io staan, clonet hij fcd-studio daarvoor (explain E11):

```bash
WORKSPACE_DIR=.. docker compose --env-file versie.env up -d --build --wait
```

## De route

Bovenaan kies je de FCD: FCD-basis of een FCD-‹naam›. Daaronder staan de aantallen en de controle.

- **Policies** (S1, S6, S7, S8): de view is de policy. Per policy zie en wijzig je de uitspraak, de principles, de perspectieven, de stap, de gate en de norm. Bij een FCD-‹naam› kies je ook comply, explain of niet van toepassing, met de explain: de reden, besloten door en de einddatum (verplicht bij explain). Bij niet van toepassing kan direct een eigen policy in de plaats komen. Wat niet klopt, zie je meteen; het houdt je niet tegen. Met Handmatig zeg je dat een mens de policy checkt, en wie (een rol). Met ↑ en ↓ zet je een policy binnen zijn gate in volgorde: de pipeline volgt de volgorde van de gates en hun policies.
- **Gegevens** (S1): perspectieven, principles en gates toevoegen, wijzigen en verwijderen, en de gates met ↑ en ↓ in volgorde zetten; stappen toevoegen, wijzigen, hernoemen en verwijderen. Meerdere tegelijk verwijderen kan met een selectie, ook bij Policies; wat in gebruik is, kan niet weg. Links de lijst, met per item het aantal policies; rechts het formulier en de policies die het item gebruiken.
- **Controle** (S2): per regel of hij klopt, met de bevindingen.
- **Overzichtsplaat** (S3, S9): bovenaan de Overzichtsplaat uit het concept, ook als er nog bevindingen zijn: niet weggeschreven, met wat niet klopt op de plaat. Daaronder **Vastleggen**: per policy wat er verandert ten opzichte van de vorige versie, de huidige versie, en de nieuwe versie die jij kiest. Vastleggen (het genereren van de intent) kan alleen als de policies juist en volledig zijn: dan schrijft FCD-studio `fcd/fcd-‹naam›.fcd.yaml`, zo nodig de bestanden van FCD-pipeline en FCD-dashboard, en de platen.
- **Import en export** (S4, S11): de eigenaar exporteert alleen het verschil met FCD-basis; sim007 importeert het in FCD-basis. De eigenaar importeert een nieuwe FCD-basis. Steeds per policy het verschil, en jij kiest wat je overneemt.
- **Nieuwe FCD-‹naam›** (S5): de start van de eigen repo fcd-‹naam›, vanuit FCD-basis. git en GitHub doe je daarna zelf (de README in de nieuwe map zegt hoe).
- **Bestanden**: het concept en de bestanden van FCD-pipeline en FCD-dashboard.

Een wijziging gaat eerst naar het concept (`.studio/` in de map van de FCD). Pas bij vastleggen schrijft FCD-studio het bestand in `fcd/`. Daarna commit en push je zelf: FCD-studio doet niets met git.

**De startinhoud van FCD-basis** komt uit fcd-policy (`basis/fcd.fcd.yaml`), ongewijzigd. Die past nog niet bij het model van de intent, bijvoorbeeld stappen zonder policy en policies zonder gate. De controle (S2) laat dat zien, en zolang het niet klopt, genereert FCD-studio niet. De tab Overzichtsplaat laat wel al zien hoe de plaat wordt, met de bevindingen erop. sim007 brengt de inhoud zelf op orde.

## Platen

| Plaat | Uit | Waar |
|---|---|---|
| Overzichtsplaat FCD-basis | `fcd-basis.fcd.yaml` (S3) | `fcd-basis/platen/overzichtsplaat-fcd-basis.svg` |
| Overzichtsplaat FCD-‹naam› | `fcd-‹naam›.fcd.yaml` (S9) | `fcd-‹naam›/platen/overzichtsplaat-fcd-‹naam›.svg` |
| Checkplaat FCD-‹naam› | `fcd-‹naam›.fcd.yaml` (S9) | `fcd-‹naam›/platen/checkplaat-fcd-‹naam›.svg` |

Eén canvas voor beide Overzichtsplaten, een gewijzigde versie van de basisplaat (`fcd/generators/fcd_basisplaat.py`): de pipeline heeft meer plek, met de policy onder elke stap; de policies staan per gate, gesorteerd op stap, met de explains erbij; daarna de policies die niet van toepassing zijn, in en uit te klappen als je de SVG opent. Weg zijn de kolom "Zonder quality gate", de losse labels "keuze" en stappen zonder policy; "goedkeurder" is "besloten door". De Checkplaat toont de regels van de controle, comply or explain in getallen, de explains met besloten door en einddatum, en het verschil met FCD-basis. Het canvas komt iteratief tot stand: dit is de eerste versie.

## Bouwen en testen

```bash
ci/test.sh
```

Alles draait in containers: de unit tests van de backend (JUnit) en de frontend (Vitest) in de image-builds, daarna end-to-end met Playwright (`ci/e2e.sh`) op een verse FCD-studio met de testbasis: de route S1 tot en met S11. Per stap minstens één test.

Versie: [versie.env](versie.env). Wijzigingen: [CHANGELOG.md](CHANGELOG.md). Security: [SECURITY.md](SECURITY.md). Licentie: [MIT](LICENSE).

## Comply or explain: waar FCD-studio afwijkt van fcd-policy

De architectuur is die van fcd-policy: frontend en backend als containers met Compose, contract first, dezelfde hardening en images. Hergebruikt uit fcd-policy: het lezen en schrijven van de YAML, de schemacontrole, de afgeleide `afterSteps`, de Dockerfiles, nginx, de opzet van frontend en e2e. Hier wijkt FCD-studio af:

- **Code in `src/`** in plaats van `policy/`: de opbouw van de repo volgt de intent.
- **`versie.env`** in plaats van `versions.env`, zoals de opdracht vraagt. Daardoor draait `fcd ci .` (FCD-pipeline) nog niet op deze repo, en is er geen eigen pipeline (`fcd/fcd-studio.fcd.yaml`, `ci/steps.sh`); testen gaat met `ci/test.sh` (explain E10).
- **Concept en genereren**: fcd-policy schreef het bestand bij elke opslag na een preview. FCD-studio bewaart wijzigingen in een concept en schrijft het bestand pas bij genereren, omdat de controle het aanpassen niet tegenhoudt maar het genereren wel (S2, S3).
- **Geen versiecontrole bij opslaan** (fcd-policy gaf een 409 bij een gewijzigd bestand): explain E9.
- **De controle stopt niet** en kent geen explain op een bevinding: comply or explain gebeurt alleen op een policy.
- **nginx** stuurt de routes van het contract met één patroon door, in plaats van één blok per route. De route van de platen staat inline script toe, voor het in- en uitklappen (zie SECURITY.md).
- **De generator van de platen** is in Kotlin (in de backend) in plaats van Python, zodat er één taal en één image is. De tekstbreedte is een schatting; er zit geen font in de image (explain E13).

Gebruikt, alle open source: Ktor, Jackson, networknt json-schema-validator, Logback (backend); Angular, RxJS (frontend); Playwright (e2e). Geen nieuwe libraries ten opzichte van fcd-policy; java-diff-utils is weggelaten.

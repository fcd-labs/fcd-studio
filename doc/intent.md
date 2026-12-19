# Intent: FCD-studio

versie 0.1.0 · mijlpaal mvp0 · status akkoord · eigenaar sim007 · 2026-12-19

Subproduct FCD-studio (repo fcd-studio, komt) van Product FCD. Opvolger van FCD-policy. Uitgangspunten: `uitgangspunten-intent-fcd-studio.md`. Model en termen: https://fcd-labs.github.io/fcd/

**Hoe dit bestand werkt.** Dit bestand is altijd volledig: het is de bron. Een wijziging staat eerst apart in `doc/changes/‹wijziging›.md`. Is de wijziging verwerkt, dan krijgt dit bestand een nieuwe versie en gaat de wijziging naar `doc/changes/archive/JJJJ-MM-DD-‹wijziging›.md`.

---

## Intent

### 1. Persona's en userstories

Persona's: **sim007** en **de eigenaar** van een FCD-‹naam›.

- **U1. FCD-basis onderhouden.**
  > Als sim007 wil ik FCD-basis onderhouden, volledig en met alle stamgegevens. Daaruit genereert FCD-studio de Overzichtsplaat FCD-basis en de output naar FCD-pipeline en FCD-dashboard, zodat elke FCD-‹naam› een goed startpunt heeft om zijn eigen, specifieke FCD te maken.
- **U2. De inhoud van FCD-‹naam› krijgen.**
  > Als eigenaar wil ik samen met sim007 vanuit FCD-basis mijn eigen, specifieke FCD-‹naam› maken: per policy comply, explain of niet van toepassing, met de perspectieven, de principles, de stap, de gate en de norm die ik zelf aanpas. Daaruit genereert FCD-studio de Overzichtsplaat en de Checkplaat FCD-‹naam› en de output naar FCD-pipeline en FCD-dashboard, zodat ik een showcase heb die past bij mijn situatie.
- **U3. FCD-‹naam› onderhouden.**
  > Als eigenaar wil ik daarna mijn FCD-‹naam› zelf onderhouden: per policy comply, explain of niet van toepassing, met de perspectieven, de principles, de stap, de gate en de norm die ik zelf aanpas. Daaruit genereert FCD-studio de Overzichtsplaat en de Checkplaat FCD-‹naam› en de output naar FCD-pipeline en FCD-dashboard, zodat mijn showcase blijft passen bij mijn situatie, ook als die verandert.

### 2. Waarom (objective)

Elke FCD-‹naam› begint vanuit een goed startpunt, FCD-basis, wordt samen met sim007 gemaakt en past bij de situatie van de eigenaar: nu, en ook als die verandert.

Het objective voegt de "zodat" van U1, U2 en U3 samen.

### 3. Meten (key results)

Eén key result per userstory. Elk key result heeft dezelfde vorm: iemand past aan en ziet het resultaat.

- **KR1 (U1).** sim007 past FCD-basis aan, de policies en hun eigenschappen, en ziet het resultaat: FCD-studio genereert de Overzichtsplaat FCD-basis en de output, en FCD-pipeline en FCD-dashboard draaien erop.
- **KR2 (U2).** De eigenaar en sim007 passen samen vanuit FCD-basis per policy comply, explain of niet van toepassing, en de eigenschappen aan, en zien het resultaat: FCD-studio genereert de Overzichtsplaat en de Checkplaat FCD-‹naam› en de output, en FCD-pipeline en FCD-dashboard draaien erop.
- **KR3 (U3).** De eigenaar past daarna zelf per policy comply, explain of niet van toepassing, en de eigenschappen aan, en ziet het resultaat: FCD-studio genereert de Overzichtsplaat en de Checkplaat FCD-‹naam› en de output, en FCD-pipeline en FCD-dashboard draaien erop, zonder dat sim007 iets hoeft te doen.

### 4. Stappen

Per userstory.

- **S1. Aanpassen (U1).** sim007 past FCD-basis aan vanuit de policy. Elke policy is een expliciete uitspraak: is er een keuze, dan staat die in de policy zelf, zoals "De data staat in PostgreSQL". Per policy ziet en wijzigt sim007 in één view de perspectieven, de principles, de stap, de gate en de norm. Hij voegt ook policies, perspectieven en principles toe, of verwijdert ze.
- **S2. Controleren (U1).** FCD-studio controleert of de policies van FCD-basis juist en volledig zijn. Elke policy heeft minstens één principle en één perspectief als label. Elke policy heeft precies één stap en precies één gate. Elke stap hoort bij precies één policy. Bij een FCD-‹naam› heeft elke explain een reden en besloten door, en bij explain ook een einddatum. Alles verwijst alleen naar wat bestaat. Wat niet klopt, ziet sim007 meteen, ook tijdens het aanpassen, maar het houdt hem niet tegen. Om te genereren moeten de policies juist en volledig zijn. Anders genereert FCD-studio niet.
- **S3. Genereren (U1).** De policies van FCD-basis staan in één declaratief bestand (yaml): `fcd/fcd-basis.fcd.yaml`. Vóór het genereren ziet sim007 per policy wat er verandert ten opzichte van de vorige versie: toegevoegd, gewijzigd of verwijderd. Zijn de policies juist en volledig (S2), dan genereert FCD-studio daaruit de Overzichtsplaat FCD-basis. FCD-pipeline en FCD-dashboard lezen `fcd-basis.fcd.yaml` en elk hun eigen bestand (zie Bestanden van een FCD): de pipeline voert de stappen en gates uit, het dashboard toont de status. Bij een nieuwe stand bepaalt sim007, als eigenaar, of het versienummer van `fcd-basis.fcd.yaml` omhoog gaat; FCD-studio toont hem de huidige versie.
- **S4. Overnemen (U1).** Een eigenaar geeft via export alleen het verschil met FCD-basis terug: eigen policies en gewijzigde policies, geen explains. sim007 importeert dat in FCD-studio. FCD-studio toont per policy het verschil met FCD-basis, en sim007 kiest per policy wat hij overneemt. Wat hij overneemt, wordt een nieuwe versie van `fcd-basis.fcd.yaml`, en gaat daarna door S2 (controleren) en S3 (genereren).
- **S5. Eigen repo (U2).** De eigenaar krijgt een eigen repo fcd-‹naam› en werkt daarin. FCD-studio maakt de start ervan, vanuit FCD-basis. In de repo staan het bestand `fcd/fcd-‹naam›.fcd.yaml`, de vastgelegde versies van het product FCD (FCD-studio, FCD-pipeline en FCD-dashboard) en ShowKitchen als kopie. Zie Afbakening, FCD-‹naam›.
- **S6. Policies bepalen (U2).** De eigenaar en sim007 bepalen samen de policies van FCD-‹naam›, in de eigen repo fcd-‹naam›. Ze starten met de policies van FCD-basis. Per policy legt FCD-studio de eigenschappen uit: de perspectieven, de principles, de stap, de gate en de norm. De eigenschappen kunnen gewijzigd worden. Per policy is het comply, explain, of niet van toepassing met een explain. Bij niet van toepassing kan direct een eigen policy in de plaats komen. Tijdens het bepalen toont FCD-studio een overzicht van het aantal policies en explains.
- **S7. Explain vastleggen (U2, U3).** Bij explain en bij niet van toepassing legt de eigenaar een explain vast, met drie velden: de reden, besloten door en de einddatum. De einddatum is verplicht bij explain en optioneel bij niet van toepassing. Niet van toepassing staat in `fcd-‹naam›.fcd.yaml` en op de Overzichtsplaat FCD-‹naam›.
- **S8. Norm (U1, U2, U3).** Een policy kan een norm zijn. sim007 markeert in FCD-basis welke policies hij een norm vindt. De eigenaar kan dat in FCD-‹naam› wijzigen, en ook eigen policies tot norm maken. Een norm is informatief: ook op een norm kan de eigenaar explain of niet van toepassing zetten, en FCD-studio blokkeert niets. De Overzichtsplaat FCD-‹naam› toont welke policies een norm zijn, zodat een explain daarop opvalt.
- **S9. Genereren (U2, U3).** Voor FCD-‹naam› werken controleren en genereren zoals bij FCD-basis (S2 en S3), met de eigenaar in de plaats van sim007. FCD-studio genereert uit `fcd/fcd-‹naam›.fcd.yaml` de Overzichtsplaat en de Checkplaat FCD-‹naam›. FCD-pipeline en FCD-dashboard lezen `fcd-‹naam›.fcd.yaml` en elk hun eigen bestand (zie Bestanden van een FCD).
- **S10. Zelf onderhouden (U3).** De eigenaar onderhoudt zijn FCD-‹naam› zelf, zonder sim007, zoals in S6, S7, S8 en S9. Hij kan sim007 altijd vragen; daarvoor zijn import en export (S4 en S11).
- **S11. Nieuwe basis importeren (U3).** Komt er een nieuwe versie van `fcd-basis.fcd.yaml`, dan kan de eigenaar die importeren in zijn FCD-‹naam›. FCD-studio toont per policy het verschil tussen de nieuwe FCD-basis en FCD-‹naam›, en de eigenaar kiest per policy wat hij overneemt. Daarna legt FCD-‹naam› vast op welke versie van `fcd-basis.fcd.yaml` hij gebaseerd is, en gaat het resultaat door S9.

---

## Afbakening

### Omvang van mvp0

- Alles in deze intent hoort bij mvp0. Wat de bouwer niet haalt, krijgt een explain en gaat naar de backlog. Wat dan nog nodig is, gebeurt met de hand.

### Stamgegevens

- De view is de policy. Een policy heeft als eigenschappen: één of meer perspectieven, één of meer principles, precies één stap, precies één gate en de norm. In de yaml heet de norm `nonNegotiable`. In een FCD-‹naam› daarnaast: comply, explain, of niet van toepassing met een explain.
- Dezelfde controle op twee plekken, zoals end-to-end op Test en op Acceptatie, is twee policies.
- Comply or explain gebeurt alleen op een policy. Ook bij niet van toepassing hoort een explain.
- Elke stap hoort bij precies één policy, en toetst die of maakt hem waar. Dat geldt ook voor de stappen die maken, zoals build, deploy en release. Wie de stap uitvoert, mens of AI, maakt niet uit.
- De keuze zit in de policy zelf, zoals "De data staat in PostgreSQL". Er is geen apart object Keuze.
- Welke objecten er zijn, volgt uit het ERD op de site.

### FCD-basis

- De basis is FCD-basis: alle stamgegevens die nodig zijn (perspectieven, principles als label, policies, stappen en quality gates). FCD-basis is volledig.
- FCD-basis is ook een showcase, met alle policies; daarmee is het zelf ook een FCD-‹naam›.
- sim007 is de eigenaar en onderhoudt FCD-basis (U1).
- FCD-basis is het startpunt voor elke FCD-‹naam›; een eigenaar maakt daaruit zijn eigen, specifieke FCD.
- FCD-basis woont in FCD-studio, niet in een eigen repo: een explain op "elke showcase een eigen repo".
- De policies van FCD-basis staan in één declaratief bestand, `fcd/fcd-basis.fcd.yaml`, met een eigen versie (zie Bestanden).
- Daaruit komt de Overzichtsplaat FCD-basis; FCD-pipeline en FCD-dashboard lezen het, samen met hun eigen bestand.

### FCD-‹naam›

- Een FCD-‹naam› is een showcase, geen governance-systeem. FCD-studio legt vast en toont. Wat er daarna gebeurt, zoals na een einddatum, is een gesprek tussen mensen.
- Een FCD-‹naam› is een map met een vaste opbouw, met daarin `fcd/fcd-‹naam›.fcd.yaml`. FCD-studio werkt op die map; gereedschap en data staan naast elkaar, niet in elkaar.
- Bij een eigenaar is de map zijn eigen repo fcd-‹naam›:

  ```
  fcd-‹naam›/
  ├── README.md
  ├── doc/intent.md                 ← de intent van deze showcase
  ├── fcd/fcd-‹naam›.fcd.yaml       ← de FCD van de eigenaar; met de versie van fcd-basis.fcd.yaml
  ├── fcd/pipeline-‹naam›.fcd.yaml  ← praktische zaken van FCD-pipeline
  ├── fcd/dashboard-‹naam›.fcd.yaml ← praktische zaken van FCD-dashboard
  ├── platen/                       ← gegenereerd door FCD-studio
  ├── fcd-versies.env               ← vastgelegde versies van FCD-studio, FCD-pipeline en FCD-dashboard
  └── showkitchen/sk-bestellen/     ← ShowKitchen als kopie
  ```

- Het product FCD staat er niet als code in: FCD-studio, FCD-pipeline en FCD-dashboard draaien als container-images, met de versies uit `fcd-versies.env`.
- De container-images van FCD-studio, FCD-pipeline en FCD-dashboard staan openbaar in de GitHub Container Registry van fcd-labs (`ghcr.io/fcd-labs/…`), met een tag per versie. `fcd-versies.env` legt per image de tag en de digest vast. Publiceren hoort bij de release-stap van FCD-pipeline.
- Bij FCD-basis is de map `fcd-basis/` in de repo fcd-studio:

  ```
  fcd-studio/
  ├── README.md, CLAUDE.md
  ├── doc/intent.md, doc/changes/
  ├── fcd-basis/
  │   ├── fcd/fcd-basis.fcd.yaml
  │   ├── fcd/pipeline-basis.fcd.yaml
  │   ├── fcd/dashboard-basis.fcd.yaml
  │   └── platen/
  ├── contracts/fcd.schema.json     ← het outputcontract
  ├── src/                          ← de code van FCD-studio, met de generators
  └── versie.env                    ← de versie van FCD-studio
  ```

### Import en export

- Import en export gaan via een bestand, niet via een pull request in GitHub.

### Gebruikers en interface

- De gebruikers zijn de twee persona's: sim007 en de eigenaar.
- Ze werken via een webpagina van FCD-studio in de browser. FCD-studio draait daarvoor in een container op het eigen device, net als FCD-dashboard.

### Outputcontract

- Het outputcontract is `fcd/v0`: wat FCD-pipeline en FCD-dashboard lezen uit een `.fcd.yaml`. De intent noemt de objecten. De velden staan in `contracts/fcd.schema.json`, dat bij het bouwen volledig wordt gemaakt. Er draait niets in productie, dus het contract mag nog wijzigen.
- FCD-pipeline leest Policy, Step, QualityGate, Explanation, Pipeline, Contract, Environment, Factory, SubProduct en Dashboard.
- FCD-dashboard leest Policy, Step, QualityGate, Explanation, Pipeline, Dashboard, Factory, Product, SubProduct en Container.
- Geen van beide leest Principle of Perspective.
- De view is de policy, ook in FCD-pipeline en FCD-dashboard: via de policy vinden ze de stap, de gate en de explain.
- Een explain hangt aan een policy, met de reden, besloten door en de einddatum.
- Bij explain draaien de stap en de gate. De explain laat de gate voor die policy doorgaan, en FCD-dashboard toont de explain. De einddatum geeft FCD-pipeline alleen door, en FCD-dashboard toont hem.
- Bij niet van toepassing slaan FCD-pipeline en FCD-dashboard de policy over.
- Daarvoor wijzigt FCD-pipeline. De explain hangt niet meer aan een gate en een regel. Na de einddatum houdt de gate niet meer tegen. "Goedkeurder" wordt "besloten door".
- Wat van het product is (Product, SubProduct, Container en Contract), staat in het bestand van het product, zoals `sk-bestellen.fcd.yaml`. FCD-studio wijzigt dat niet.

### Platen

- Overzichtsplaat FCD-basis: uit `fcd-basis.fcd.yaml` (S3).
- Overzichtsplaat en Checkplaat FCD-‹naam›: uit `fcd-‹naam›.fcd.yaml` (S9).
- Stappenplaat naar FCD-‹naam›: uit een eigen declaratief bestand in FCD-studio.
- Productplaat FCD: uit een eigen declaratief bestand in FCD-studio.
- De Praatplaat FCD maakt sim007 met de hand, en de Productplaat ShowKitchen komt uit het product. Die maakt FCD-studio niet.

### Canvas van de Overzichtsplaat

- Eén canvas voor de Overzichtsplaat FCD-basis en de Overzichtsplaat FCD-‹naam›, met andere inhoud. Het canvas is een gewijzigde versie van de huidige basisplaat.
- De pipeline krijgt meer plek.
- De policies staan gesorteerd op stap en gate, met de explains erbij.
- Daarna komen de policies die niet van toepassing zijn. Die zijn in de plaat zelf in en uit te klappen, bijvoorbeeld op de site.
- Wat volgt uit het model, vervalt: de kolom "Zonder quality gate", de losse labels "keuze", en stappen zonder policy. "Goedkeurder" wordt "besloten door".
- Het canvas komt iteratief tot stand, te beginnen bij de eerste versie van FCD-studio.

### Site

- De site heeft geen contract, maar moet consistent zijn met FCD-studio: de site is de "marketing" van FCD. Wat er op de site moet wijzigen, staat in de uitgangspunten, punt 17. Dat gebeurt als de site consistent gemaakt wordt.

### Randvoorwaarden

- Om een FCD-‹naam› als showcase te laten draaien, heeft de eigenaar op zijn eigen device een container-runtime met Compose nodig, zoals Docker of een compatibel alternatief, en git.

### Verantwoordelijkheid

- Er komt geen aparte template-repo: fcd-template vervalt.

### Bestanden van een FCD

| Bestand | Wat erin staat | Wie onderhoudt het |
|---|---|---|
| `fcd/fcd-‹naam›.fcd.yaml` | De way of working: de policies met hun eigenschappen en explains, de versie, de versie van FCD-basis waarop hij gebaseerd is, en wat de FCD is (Factory). | De eigenaar, in FCD-studio |
| `fcd/pipeline-‹naam›.fcd.yaml` | De praktische zaken van FCD-pipeline, zoals de omgeving en de poorten (Environment). | De eigenaar, in FCD-studio |
| `fcd/dashboard-‹naam›.fcd.yaml` | De praktische zaken van FCD-dashboard, zoals de titel en de layout (Dashboard). | De eigenaar, in FCD-studio |
| `fcd-versies.env` | De vastgelegde versies van de images, met tag en digest. Apart, omdat Compose een .env-bestand direct leest. | De eigenaar |
| bestand van het product, zoals `sk-bestellen.fcd.yaml` | Product, SubProduct, Container en Contract. | Het product, niet FCD-studio |

- Bij FCD-basis heten ze `fcd-basis.fcd.yaml`, `pipeline-basis.fcd.yaml` en `dashboard-basis.fcd.yaml`. Ook FCD-basis heeft ze nodig, want FCD-pipeline en FCD-dashboard draaien erop (KR1).
- Import, export en de vergelijking met FCD-basis gaan alleen over `fcd-‹naam›.fcd.yaml`.

### Bestanden

- Het bestand van een FCD-‹naam› heet `fcd-‹naam›.fcd.yaml` en staat in `fcd/`. Het voorvoegsel `fcd-‹naam›` zegt welke soort bestand het is (de way of working van een FCD-‹naam›), de extensie `.fcd.yaml` in welke taal (de FCD-taal). Zo is het te onderscheiden van een bestand van het product, zoals `sk-bestellen.fcd.yaml`.
- Het bestand van FCD-basis heet `fcd-basis.fcd.yaml` (nu nog `fcd.fcd.yaml` in fcd-policy).
- Welke bestanden een FCD heeft, staat onder Bestanden van een FCD.
- Alles heeft een versie in semantic versioning: elk declaratief bestand (`fcd-basis.fcd.yaml` en elke `fcd-‹naam›.fcd.yaml`) en FCD-studio.
- De eigenaar van het bestand bepaalt of de versie omhoog gaat, en hoeveel. Gelijk laten mag ook, als een wijziging geen waarde toevoegt.
- Een `fcd-‹naam›.fcd.yaml` legt vast op welke versie van `fcd-basis.fcd.yaml` hij gebaseerd is.
- FCD-studio krijgt alleen een nieuwe versie als de code van FCD-studio wijzigt.


---

## Volgende iteraties (backlog)

- Toetsen of een FCD-‹naam› ook draait met een compatibel alternatief voor Docker, zoals Podman.

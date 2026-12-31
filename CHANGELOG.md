# Changelog

Wijzigingen van het subproduct FCD-studio, per versie. Formaat: [Keep a Changelog](https://keepachangelog.com/nl/1.1.0/), versies: [semantic versioning](https://semver.org/lang/nl/).

## [Unreleased]

### Toegevoegd
- **Productie na de laatste gate**: een policy heeft precies één gate, of geldt in productie. Productie is op de Overzichtsplaat de laatste kolom, zonder gate (wijziging `doc/changes/productie-na-de-gates.md`). Contracten: `fcd/v0` schema 0.3.0 (`Pipeline.production`) en studio-api 0.4.0.
- **FCD-basis 0.2.0**: 30 policies, 19 principles en 6 gates, van de Intentgate tot en met Productie. De policies zijn nagelopen tegen FCD-pipeline; wat die nog niet kan, staat in de backlog. Elk principle heeft minstens één policy, en er zijn twee omgevingen: Test/Acceptatie en Productie (overwegingen in `doc/log.md`).
- **FCD-basis 0.1.0**: de eerste vastgelegde versie, met 22 policies, 5 gates en de Overzichtsplaat (`fcd-basis/fcd/` en `fcd-basis/platen/`). De startinhoud uit fcd-policy is nagelopen: policies zonder controle zijn weg, de andere zijn uitspraken die waar of niet waar zijn.
- **Meerdere tegelijk verwijderen**: policies, perspectieven, principles, gates of stappen selecteren en na een bevestiging in één keer verwijderen; alles of niets, en bij wat niet weg kan staat waardoor (wijziging `doc/changes/meerdere-verwijderen.md`). Contract studio-api 0.3.0: `/v1/fcds/{id}/delete`, en `usedBy` per policy en gegeven.
- Versietag: verandert de versie op `main`, dan zet een GitHub Action de tag `v<versie>` (`.github/workflows/tag.yml`, gedeeld vanuit `fcd`).
- **Stappen in Gegevens** (finding F14): toevoegen, wijzigen, hernoemen en verwijderen, met niveau en backlog; de pipeline gaat mee. **Een policy hernoemen** (F12): stap, gate, explain en "in de plaats van" gaan mee; in een FCD-‹naam› alleen een eigen policy (wijziging `doc/changes/stappen-en-namen.md`).
- Favicon van FCD (besluit sim007): een lichtgele tegel met de cirkel in vier tinten blauw (intentie, delivery, product, leren) en in het midden het product, een groen cadeau met een rode strik. Klein: `favicon.svg`; groot: `fcd-icoon.svg`. Het standaardicoon van Angular is weg. Het icoon staat ook in de kop van FCD-studio en op de Overzichtsplaat en de Checkplaat.

### Gewijzigd
- **De Overzichtsplaat is liggend en rond**: zes gates en Productie op één regel, en een pijl "leren → nieuwe intent" van Productie terug naar het begin (wijziging `doc/changes/plaat-is-de-cirkel.md`).
- **De pipeline op de Overzichtsplaat** is een lijn met de stappen als genummerde bollen en de gates als stop. Een pijl loopt van elke gate naar zijn policies, en op elke policy staat de bol van zijn stap; een stap in de backlog heeft een gestippelde bol zonder nummer. Hoogstens zeven kolommen naast elkaar, daarna een tweede rij; lange namen breken af (wijziging `doc/changes/pipeline-op-de-plaat.md`).
- Verwijderen valt niet op: één knop naast Nieuwe policy; de vakjes en de redenen verschijnen pas na een klik. De knoppen boven de lijst blijven in beeld bij scrollen.
- `CLAUDE.md` verwijst naar de gezamenlijke regels in `fcd/CLAUDE.md`.
- Wat nog in gebruik is, kan niet meer weg, ook niet één voor één; een policy uit FCD-basis kan in een FCD-‹naam› niet weg, ook niet via een import.
- `doc/changes/policy-schrijven.md`: de besluiten over stap, policy en gate, en een checklist om een policy te schrijven, met voorbeelden.
- `doc/log.md`: analyses en overwegingen bij FCD-basis; als eerste de principles.
- `doc/makingOf.md`: hoe FCD-studio gemaakt is met Claude Code (tijden en tokens per werkblok).
- nginx antwoordt alleen op de eigen hostnamen (127.0.0.1, localhost en studio-frontend; anders 421) en de eigen origin (anders 403).
- De git-commando's onder Vastleggen gebruiken de naam van de map (`fcd-‹naam›`) in plaats van de titel, met een versie x.y.z.
- `.gitignore`: het concept (`fcd-basis/.studio/`) en backups (`*.bak`) gaan niet in git.
- Security: nginx 1.30.9; gnupg en sqlite-libs uit de backend-image; css-what 8.1.0 in de build. busybox wacht op Alpine (zie SECURITY.md).
- De pagina beweegt niet meer mee bij scrollen met een trackpad (geen verend meebewegen, niet opzij), en staat op een breed scherm vast (F22).
- De pagina scrolt niet meer als geheel: de kop, het overzicht en de tabs staan vast, alleen de inhoud van een tab scrolt (F21).
- De pagina wordt niet meer door de browser bewaard (`Cache-Control: no-cache`); de gebouwde bestanden wel (met hash, immutable); een ontbrekend bestand is een 404 in plaats van de pagina (F20).
- De accentkleur is het blauw van het icoon, niet meer paars (F19). De lijst en het paneel ernaast zijn even hoog (F18). Responsive: op een smal scherm staan de panelen onder elkaar (F17). De selectierand gaat om de hele regel, ook om de pijltjes (F16).
- Gegevens: de keuzes passen in het paneel (twee bij twee) en blijven bovenaan de lijst staan; het paneel rechts blijft staan als de pagina scrolt, ook bij Policies (finding F15).

### Opgelost
- Een policy die je opslaat, houdt zijn plek in de gate. Hij kwam achteraan te staan, waardoor ook de volgorde van de pipeline veranderde (bijvoorbeeld Releasen vóór Deployen).

## [0.2.0] - 2026-12-19

### Toegevoegd
- Tab **Gegevens** (was: Perspectieven en principles): perspectieven, principles en gates toevoegen, wijzigen en verwijderen. Links de lijst met per item het aantal policies, rechts het formulier met de policies die het gebruiken (wijziging `doc/changes/gegevens-onderhouden.md`, finding sim007). Contract: `/v1/fcds/{id}/gates`.
- Tab **Overzichtsplaat** (was: Genereren): bovenaan de Overzichtsplaat uit het concept, ook als er nog bevindingen zijn (niet weggeschreven, met wat niet klopt op de plaat); daaronder **Vastleggen als versie x.y.z** (was: Genereer). Wijziging `doc/changes/voorbeeld-overzichtsplaat.md`, findings F3 en F6. Contract: `/v1/fcds/{id}/preview/overview`. Contract studio-api 0.2.0.

- **Volgorde** (finding F9): gates (in Gegevens) en policies binnen hun gate (in Policies) met ↑ en ↓ in volgorde zetten; de stappen van de pipeline volgen daaruit, en de Overzichtsplaat ook (wijziging `doc/changes/volgorde.md`). Contract: `/gates/{name}/move` en `/policies/{name}/move`; outputcontract 0.2.0: `Pipeline.spec.gates`.
- **Handmatig** (finding F10): een policy kan handmatig zijn, met wie checkt (een rol); label in de lijst en op de platen. Een gate is een groep policies: een gate zonder policies of van vóór F10 is een bevinding die niet blokkeert; Omzetten in Gegevens maakt van een gate van een mens handmatige policies (wijziging `doc/changes/gate-is-groep-policies.md`). Outputcontract: `Policy.spec.manual` en `approver`.

### Gewijzigd
- Na ↑ of ↓ blijft de focus op de pijl (F9).
- FCD-studio luistert standaard op 127.0.0.1:8060, de poort van zijn voorganger FCD-policy (was 8065).
- De controle telt de versie als gezet (FCD-studio zet die bij het genereren): de bevinding "geen Factory met de naam en de versie" valt weg.
- Platen schalen mee met de breedte van het scherm.
- Invoervelden en knoppen in een rij staan op één lijn en zijn even hoog (finding F4).
- De uitleg bij de nieuwe versie staat als mouse-over (finding F5).
- De versie kies je in een keuzegroep (gelijk, patch, minor, major, met het nummer erbij) of vul je zelf in; Vastleggen is de enige knop met een actie (finding F8).
- Onder Vastleggen staat dat FCD-studio niet commit en pusht, met de commando's om het zelf te doen (finding F7, wijziging `doc/changes/git-zelf.md`).
- Alle findings van sim007 staan in `doc/changes/findings-sim007.md`.
- Na het maken van een FCD-‹naam› (S5) blijft de melding staan; die werd soms meteen weer gewist bij het openen van de nieuwe FCD.
- README: stoppen met `docker compose --env-file versie.env down` (zonder het env-bestand weigert Compose).

## [0.1.0] - 2026-12-19

### Toegevoegd
- De repo fcd-studio, met de intent (`doc/intent.md`, versie 0.1.0, akkoord sim007 19 december 2026) en `doc/changes/`.
- FCD-basis in `fcd-basis/`: de startinhoud is `basis/fcd.fcd.yaml` van fcd-policy, ongewijzigd. Die past nog niet bij het model van de intent; de controle (S2) laat zien wat niet klopt.
- De eerste versie van FCD-studio, de hele intent S1 tot en met S11: aanpassen vanuit de policy (S1), controleren (S2), genereren met per policy het verschil en de versie (S3, S9), overnemen uit een export (S4), de start van een eigen repo fcd-‹naam› (S5), policies bepalen met comply, explain of niet van toepassing (S6), explain vastleggen (S7), de norm (S8), zelf onderhouden (S10) en een nieuwe FCD-basis importeren (S11).
- Platen: de Overzichtsplaat FCD-basis, en de Overzichtsplaat en de Checkplaat FCD-‹naam›, op één canvas (eerste versie).
- Het outputcontract `fcd/v0` (`contracts/fcd.schema.json`) en het contract frontend–backend (`contracts/studio-api.openapi.yaml`).
- Tests: unit tests per stap (backend en frontend) en end-to-end met Playwright, de route S1 tot en met S11.
- Wat de eerste versie niet haalt: `doc/changes/explains-eerste-versie.md`. Wat het outputcontract vraagt van FCD-pipeline en FCD-dashboard: `doc/changes/wijzigingen-pipeline-en-dashboard.md`.

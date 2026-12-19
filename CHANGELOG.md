# Changelog

Wijzigingen van het subproduct FCD-studio, per versie. Formaat: [Keep a Changelog](https://keepachangelog.com/nl/1.1.0/), versies: [semantic versioning](https://semver.org/lang/nl/).

## [Unreleased]

### Gewijzigd
- FCD-studio luistert standaard op 127.0.0.1:8060, de poort van zijn voorganger FCD-policy (was 8065).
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

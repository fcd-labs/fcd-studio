# Wijziging: tijdelijk uitzetten en wie het deed

Intent 0.1.0 → 0.2.0 · 2026-12-19 · besluit sim007 (finding F11) · status: genoteerd, niets gebouwd

## Waarom

Een mens moet een policy tijdelijk kunnen uitzetten, en voor de audit is belangrijk wie dat deed. sim007: let op de showcase. De intent zegt al: "Een FCD-‹naam› is een showcase, geen governance-systeem. FCD-studio legt vast en toont." Dit blijft dus licht: geen nieuw auditsysteem, wel duidelijk wie wat besloot.

## Twee soorten uitzetten

| | Voor een periode | Voor één run |
|---|---|---|
| Voorbeeld | "Unittests nog niet, eerst een prototype, tot 31 maart" | "Spoedfix: laat deze run door, ondanks één rode check" |
| Waar | FCD-studio: de explain (S7). Geen nieuwe functie. | FCD-pipeline (zie `wijzigingen-pipeline-en-dashboard.md`, P11) |
| Wie en waarom | besloten door, reden, einddatum, in `fcd-‹naam›.fcd.yaml` | wie en waarom, verplicht, in de log van de run |
| Spoor | het bestand, en git: wie committe en pushte, en wanneer | de log van de run en FCD-dashboard (D7) |

## Wat verandert in de intent

**Afbakening, FCD-‹naam›**, na "Een FCD-‹naam› is een showcase, geen governance-systeem.":

> Een policy tijdelijk uitzetten is een explain, met de reden, besloten door en de einddatum. "Besloten door" is een opgegeven naam of rol: zonder IAM is het niet bewezen. Het spoor van wie iets vastlegde, is git: de commit en de push. Een run van FCD-pipeline doorlaten ondanks een rode check is een functie van FCD-pipeline, niet van FCD-studio.

## Niet doen (showcase)

- Geen eigen log of geschiedenis van wijzigingen in FCD-studio: git is de geschiedenis.
- Geen inloggen om "besloten door" te bewijzen (geen IAM).
- Geen blokkade na de einddatum: een verlopen explain valt op (Checkplaat, FCD-dashboard), het gesprek daarover is tussen mensen.

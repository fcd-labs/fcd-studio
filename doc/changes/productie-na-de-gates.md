# Wijziging: Productie na de laatste gate

FCD-studio na 0.2.0 · 2026-12-31 · besluit sim007 (finding: een gate geeft aan dat je naar productie kan; policies die pas in productie gelden, horen er niet onder)

## Waarom

Een gate beslist of je verder mag. Een policy zoals "Het hele subproduct is gezond in productie" kun je pas controleren als je er al bent. Zo'n policy hield FCD-studio tegen: elke policy moest precies één gate hebben. Het FCD-model vraagt dat niet: een policy is toetsbaar "in een stap, bij een gate of door een mens".

## Wat verandert

- Een policy heeft precies één gate, **of geldt in productie**. Allebei is een bevinding, geen van beide ook.
- **Policies**: bij Gate staat ook de keuze "Productie (geen gate)". In de lijst staat Productie als laatste groep. De volgorde stel je in met dezelfde pijltjes.
- **Pipeline**: de stappen van Productie komen na de stappen van de laatste gate.
- **Overzichtsplaat**: Productie is de laatste kolom, zonder ruit en zonder pijl, met de kop "In productie gelden 3 policies".
- **Bestand** (`fcd/v0`, schema 0.3.0): `Pipeline.spec.production`, een lijst met policies in volgorde. Een stap van zo'n policy heeft geen `gate`. Zonder Productie verandert er niets aan het bestand.
- **Contract** studio-api 0.4.0: `production` bij een policy (ja of nee) en bij de FCD (de volgorde).

## Niet

- Meer omgevingen als stamdata. Een extra omgeving, zoals bij een enterprise, is een extra gate met eigen policies.
- FCD-pipeline en FCD-dashboard: die lezen `production` nog niet.

## Eigen invullingen van de bouwer (ter beoordeling)

- De naam `production` en de plek bij de Pipeline.
- Kies je Productie voor een policy, dan ligt de volgorde van de gates vast zoals hij op dat moment te zien is. Alleen zo staan de stappen van Productie zeker achteraan.
- Productie telt mee als kolom op de plaat (hoogstens zeven naast elkaar), niet als gate.

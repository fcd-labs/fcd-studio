# Wijziging: FCD-studio doet niets met git

Intent 0.1.0 → 0.2.0 · FCD-studio 0.2.0 · 2026-12-19 · besluit sim007 (finding F7)

## Waarom

De intent zegt niet of FCD-studio commit en pusht. De bouwer had het zelf ingevuld, naar fcd-policy (I1). sim007 besluit: zo laten, met een opmerking bij de Overzichtsplaat.

## Wat verandert in de intent

**Afbakening, Bestanden van een FCD**, een regel erbij:

> FCD-studio doet niets met git. Na het vastleggen (S3, S9) committen en pushen sim007 of de eigenaar zelf, in de repo van de FCD: fcd-studio voor FCD-basis, fcd-‹naam› voor een FCD-‹naam›. Zo komt er geen toegang tot GitHub in de container.

## Hoe FCD-studio het doet

- In de tab Overzichtsplaat staat onder Vastleggen altijd de opmerking "FCD-studio commit en pusht niet", met de commando's om zelf te committen en te pushen (de versie in de commitboodschap).
- Explain E2 (S5: git en GitHub met de hand) blijft.

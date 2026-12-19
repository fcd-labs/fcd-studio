# Wijziging: een voorbeeld van de Overzichtsplaat, ook met bevindingen

Intent 0.1.0 → 0.2.0 · FCD-studio 0.2.0 · 2026-12-19 · besluit sim007 (finding na de eerste versie)

## Waarom

S2 zegt: om te genereren moeten de policies juist en volledig zijn. De startinhoud van FCD-basis heeft nog 49 bevindingen. sim007 kon de Overzichtsplaat dus niet zien, ook niet om te bepalen wat hij opruimt. sim007 wil een eerste versie van de Overzichtsplaat, met de fouten erop.

## Wat verandert in de intent

**S3. Genereren (U1)**, een zin erbij:

> Vóór het genereren toont FCD-studio een voorbeeld van de Overzichtsplaat uit het concept, ook als de policies nog niet juist en volledig zijn. Op het voorbeeld staat wat niet klopt. Het voorbeeld wordt niet weggeschreven; genereren blijft pas mogelijk als alles klopt.

**S9** verwijst naar S3 en volgt dus mee voor de Overzichtsplaat FCD-‹naam›.

## Hoe FCD-studio het doet

- De tab **Genereren** heet nu **Overzichtsplaat** (finding F6). Bovenaan staat de plaat: altijd de stand van het concept, ook met bevindingen. De plaat is ook als SVG te openen.
- Op een plaat met bevindingen staan: rechtsboven het rode label "VOORBEELD · N bevindingen · niet gegenereerd", onder de titel "voorbeeld uit het concept, niet gegenereerd", een kolom **Zonder gate (bevinding)** voor policies zonder gate, en onderaan een blok **Bevindingen** met wat niet klopt.
- Stappen zonder policy staan niet in de pipeline van de plaat (canvas: "stappen zonder policy vervallen"). Ze staan wel in het blok Bevindingen.
- Daaronder het blok **Vastleggen**: de vorige versie, per policy wat er verandert, de nieuwe versie en de knop **Vastleggen als versie x.y.z**. Dat is het genereren van S3: het schrijft `fcd/fcd-‹naam›.fcd.yaml` en de platen, en kan pas als alles klopt.
- Contract: `GET /v1/fcds/{id}/preview/overview` (studio-api 0.2.0).

## Woorden (voorstel)

In het scherm heet genereren **vastleggen**: voor sim007 is het "deze stand vastleggen als versie x.y.z"; de plaat zie je al eerder. In de intent blijft S3 "Genereren" heten, tenzij sim007 besluit het woord ook daar te wijzigen.

## Eigen invullingen van de bouwer (ter beoordeling)

- Alleen de Overzichtsplaat heeft een voorbeeld, de Checkplaat nog niet.
- De teller bovenaan en de controle tellen de versie als gezet, omdat FCD-studio de versie bij het genereren zet. De bevinding "er is geen Factory met de naam en de versie" valt daardoor weg (50 → 49 bij de startinhoud).

# Wijziging: de pipeline op de Overzichtsplaat

FCD-studio na 0.2.0 · 2026-12-29 en 2026-12-30 · besluiten sim007 (findings: de pipeline is te druk, de stappen passen niet; de link tussen pipeline en policies en de stappen zijn niet duidelijk)

## Waarom

Alle stappen stonden op één rij, met onder elke stap de uitspraak van de policy. Bij 17 stappen liepen de namen door elkaar. De intent verandert niet: "De pipeline krijgt meer plek".

## Wat verandert

- **Pipeline en policies** staan in één vlak, in dezelfde kolommen.
- **Pipeline** toont wanneer: één lijn van links naar rechts. Elke stap is een bol op de lijn met zijn nummer; de namen staan eronder. Boven de lijn staat welke stappen bij de gate horen ("Stap 2 t/m 6"). Elke gate is een stop aan het eind van zijn stappen: een ruit op de lijn.
- **Van gate naar policies**: een pijl loopt van de ruit naar het blok met zijn policies: "Codegate controleert 8 policies".
- **Van stap naar policy**: bovenaan elke kaart staat dezelfde bol, met het nummer en de naam van de stap.
- De uitspraken staan alleen nog op de kaarten. Een stap in de backlog staat alleen op zijn kaart, met een gestippelde bol zonder nummer.
- "Per container" staat op de kaart, achter de stap.
- Een gate van vóór F10 staat niet meer los tussen de stappen.
- **Meer gates**: hoogstens zeven naast elkaar (zie [plaat-is-de-cirkel.md](plaat-is-de-cirkel.md)). Daarna een volgende rij, zo gelijk mogelijk verdeeld (acht gates: vier en vier); een pijl aan het begin laat zien dat de lijn doorloopt. Elke rij heeft zijn policies er direct onder, zodat de pijlen geen andere rij kruisen.
- Een lange naam breekt af, zo nodig midden in een woord.

## Nog niet: stappen tegelijk

Stappen kunnen ook tegelijk draaien. Het model kent nu alleen een vaste volgorde, en FCD-pipeline draait de stappen na elkaar; de plaat toont dat zo. Besluit sim007 (2026-12-30): eerst deze plaat, daarna tegelijk, als eigen wijziging in `fcd`, FCD-studio en FCD-pipeline.

## Eigen invullingen van de bouwer (ter beoordeling)

- De grens van zeven kolommen.
- Bij veel stappen voor één gate worden de bollen kleiner en staan ze dichter op elkaar.
- Staan de stappen van een gate verspreid in de pipeline, dan staat er hoeveel het er zijn ("3 stappen").
- De link is alleen te zien, niet te klikken: klikken werkt niet als de plaat als afbeelding op een site staat.
- Een gate met alleen stappen in de backlog staat wel op de lijn, met "stappen in de backlog".
- In een FCD-‹naam› staat bij de stap van een policy die niet van toepassing is: "(niet van toepassing)".
- Zolang niemand een volgorde heeft gezet, kunnen de stappen van een gate verspreid in de pipeline staan. Ze staan dan toch bij hun gate; de nummers laten de echte volgorde zien.
- De Checkplaat is niet gewijzigd.

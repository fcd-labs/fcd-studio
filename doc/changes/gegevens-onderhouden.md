# Wijziging: gegevens onderhouden (perspectief, principle en gate)

Intent 0.1.0 → 0.2.0 · FCD-studio 0.2.0 · 2026-12-19 · besluit sim007 (finding na de eerste versie)

## Waarom

De intent is onvolledig: S1 noemt alleen "policies, perspectieven en principles toevoegen of verwijderen". Een gate kon je alleen nieuw maken vanuit de view van een policy, niet wijzigen of verwijderen (explain E7). sim007 wil ook de gate kunnen onderhouden, in één scherm voor de gegevens: perspectief, principle en gate.

## Wat verandert in de intent

**S1. Aanpassen (U1)**, gewijzigd. Nieuw is de laatste zin:

> sim007 past FCD-basis aan vanuit de policy. Elke policy is een expliciete uitspraak: is er een keuze, dan staat die in de policy zelf, zoals "De data staat in PostgreSQL". Per policy ziet en wijzigt sim007 in één view de perspectieven, de principles, de stap, de gate en de norm. Hij voegt ook policies toe, of verwijdert ze. **De gegevens, perspectieven, principles en gates, onderhoudt hij in één scherm: toevoegen, wijzigen en verwijderen.**

Dat geldt ook voor de eigenaar in zijn FCD-‹naam› (S6, S10): "de perspectieven, de principles, de stap, de gate en de norm die ik zelf aanpas".

## Hoe FCD-studio het doet

- De tab **Perspectieven en principles** heet nu **Gegevens**, opgezet als de tab Policies: links de lijst, rechts het formulier.
- Bovenaan de lijst kies je perspectieven, principles of gates. Elk item toont de titel, de naam (code) en het aantal policies.
- Rechts wijzig je de titel en de beschrijving of uitspraak, of verwijder je het item. Daaronder staan de policies die het gebruiken; een klik opent de policy.
- **Gate**: een naam en een titel. Verwijder je een gate, dan hebben zijn policies geen gate meer. De controle (S2) laat dat zien en houdt niets tegen, net als bij een perspectief of principle. Vervallen: wat in gebruik is, kan niet meer weg (`meerdere-verwijderen.md`).
- Een gate vanuit de view van een policy maken (Nieuwe gate…) blijft ook kunnen.

## Eigen invullingen van de bouwer (ter beoordeling)

- De naam (code) van een gate is niet te wijzigen, net als bij een perspectief en principle (explain E8).
- Een stap verwijdert verwijzingen naar een verwijderde gate (`Step.spec.gate`) mee.
- Stappen en de volgorde van de pipeline vallen niet onder deze wijziging; die blijven explain E7.

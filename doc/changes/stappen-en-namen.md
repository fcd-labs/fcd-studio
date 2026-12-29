# Wijziging: stappen als stamdata; een policy en een stap hernoemen

Intent 0.1.0 → 0.2.0 · FCD-studio, nog niet uitgebracht · 2026-12-19 · besluit sim007 (findings F12 en F14)

## Waarom

- F12: de naam (id) van een policy kon niet worden aangepast.
- F14: een stap hoort bij precies één policy (sparren). sim007: "Stap als stamdata. Ik kan de stappen alleen niet onderhouden als stamdata."

## Wat verandert in de intent

**S1. Aanpassen (U1)**, "Hij voegt ook policies, perspectieven en principles toe, of verwijdert ze" wordt:

> Hij voegt ook policies, perspectieven, principles, gates en stappen toe, wijzigt ze, of verwijdert ze. Een policy en een stap kunnen een andere naam krijgen; wat ernaar verwijst, gaat mee. Een stap hoort bij precies één policy.

**Afbakening**: in een FCD-‹naam› houdt een policy uit FCD-basis zijn naam; alleen een eigen policy krijgt een andere naam. Anders ziet de vergelijking met FCD-basis (S4, S11) een verwijderde en een nieuwe policy.

## Hoe FCD-studio het doet

- **Gegevens, Stappen**: de stappen in de volgorde van de pipeline, met de backlog. In de lijst "backlog" en "zonder policy". In de editor: naam, titel, niveau (deelproduct of container) en "in de backlog". Toevoegen, wijzigen, hernoemen en verwijderen. Onder de editor de policy die de stap gebruikt.
- **Hernoemen van een stap**: de pipeline (stappen en backlog) en de stappen die erna komen, gaan mee.
- **Verwijderen van een stap**: de stap gaat uit de pipeline; zijn policy heeft dan geen stap, een bevinding (S2). Vervallen: wat in gebruik is, kan niet meer weg (`meerdere-verwijderen.md`).
- **Een policy hernoemen**: in de view van de policy is de naam te wijzigen. Zijn stap, gate, explain en "in de plaats van" gaan mee.
- **In de policy** kies je de stap uit de lijst. Kies je een stap die bij een andere policy hoort, dan gaat die stap over (zoals al in 0.1.0): één stap, één policy.
- Contract: `/v1/fcds/{id}/steps`, `/steps/{name}`, `/steps/{name}/rename` en `/policies/{name}/rename`.

## Eigen invullingen van de bouwer (ter beoordeling)

- Een nieuwe stap komt achteraan in de pipeline; met een eigen volgorde (F9) zet de policy hem op zijn plaats.
- Perspectieven, principles en gates hernoemen kan nog niet; dat is niet gevraagd.
- "Na welke stap" van een backlogstap is niet te wijzigen in de editor.

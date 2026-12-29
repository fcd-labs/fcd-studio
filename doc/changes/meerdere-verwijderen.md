# Wijziging: meerdere tegelijk verwijderen; wat in gebruik is, blijft

Intent 0.1.0 → 0.2.0 · FCD-studio, nog niet uitgebracht · 2026-12-29 · besluit sim007

## Waarom

sim007 wil meerdere policies en andere stamdata met een selectie kunnen weggooien, op een veilige manier. Nu gaat dat één voor één. Verwijderen mag nu ook altijd: FCD-studio haalt de verwijzingen weg en de controle (S2) meldt achteraf wat ontbreekt. Zo verlies je ongemerkt gegevens die nog in gebruik zijn.

## Wat verandert in de intent

**S1. Aanpassen (U1)**, een alinea erbij:

> sim007 kan meerdere policies, perspectieven, principles, gates of stappen selecteren en in één keer verwijderen. Wat nog in gebruik is, kan niet weg; FCD-studio laat zien waardoor. Dat geldt ook als hij er één verwijdert.

**S2. Controleren (U1)**, bij "maar het houdt hem niet tegen" een zin erbij:

> Alleen verwijderen wat nog in gebruik is, kan niet.

**S6. Policies bepalen (U2)**, een zin erbij (geldt ook voor S10):

> Een policy uit FCD-basis verwijdert de eigenaar niet: past hij niet, dan is hij niet van toepassing, met een explain. Een eigen policy kan hij wel verwijderen.

**Vervalt** in eerdere wijzigingen: dat een gate, perspectief, principle of stap weg kan terwijl een policy hem gebruikt (`gegevens-onderhouden.md`, `stappen-en-namen.md`).

## Wanneer iets in gebruik is

| Verwijderen van | Kan niet als | Gaat mee weg |
|---|---|---|
| perspectief | een policy het gebruikt | niets |
| principle | een policy het gebruikt, of een ander principle eronder valt (`partOf`) | niets |
| gate | een policy bij deze gate hoort | zijn plaats in de volgorde |
| stap | hij bij een policy hoort | zijn plaats in de pipeline of de backlog |
| policy | een andere policy in de plaats van deze policy staat (`replaces`) | zijn explain en zijn plaats in de gate |
| policy uit FCD-basis, in een FCD-‹naam› | altijd: kies niet van toepassing | – |

- De gate en de stap van een policy houden hem niet tegen; anders kon een policy nooit weg.
- De stap van een verwijderde policy blijft staan, "zonder policy". Daarna kan hij weg, of naar een andere policy.
- Ook een policy die niet van toepassing is, telt mee: zolang hij er staat, zijn zijn gegevens in gebruik.

## Hoe FCD-studio het doet

- **Verwijderen is een uitzondering** en valt niet op: bij Policies en bij Gegevens staat één knop **Verwijderen**, naast Nieuwe policy (of Nieuw perspectief en zo), in dezelfde stijl. Pas na een klik verschijnen de vakjes, de redenen, Alles wat weg kan en Annuleren.
- **Selecteren**: elke regel heeft dan een vakje. Je selecteert binnen één lijst. Van lijst wisselen maakt de selectie leeg.
- **Wat niet weg kan**, is niet aan te vinken. De reden staat erbij, zoals "in gebruik door 3 policies".
- **Alles wat weg kan** is in één keer te selecteren, alleen uit wat de lijst op dat moment toont. Bij zoeken dus alleen het zoekresultaat.
- **Verwijderen (n)** opent een bevestiging met de titel en de naam van alles wat weggaat, en wat er meegaat, zoals een explain. De knop Annuleren heeft de focus.
- **Eén verwijderen** vanuit het formulier volgt dezelfde regels en dezelfde bevestiging.
- **Alles of niets**: kan er bij het uitvoeren toch één niet weg, dan verwijdert FCD-studio niets, en zegt het welke en waardoor.
- Alleen het concept wijzigt. Vóór het genereren toont FCD-studio de verwijderde policies, zoals nu (S3).

## Secure

1. **De backend beslist.** Hij controleert elke verwijdering zelf, ook als iemand het scherm omzeilt. Het scherm toont alleen de uitkomst.
2. **Eén handeling.** Controleren en verwijderen gebeuren samen, onder hetzelfde slot; er komt geen andere wijziging tussen.
3. **Strikte invoer.** Alleen een bekende soort en bestaande namen in kebab-case, zonder dubbele, minstens 1 en hoogstens 100 per keer. Al het andere wordt geweigerd, en er wijzigt niets.
4. **Geen nieuwe ingang.** Alleen de route van het contract wordt in nginx doorgelaten; de controle op hostnaam en origin blijft gelden.
5. **Veilige meldingen.** Titels en namen komen als tekst op het scherm, nooit als HTML.

Niet in deze wijziging: een knop om verwijderen ongedaan te maken, en vastleggen wie wat verwijderde. FCD-studio kent geen gebruikers (geen IAM), en git is het spoor (`explain-en-audit.md`).

## Contract

`studio-api` krijgt een nieuwe versie:

- Nieuw: `POST /v1/fcds/{id}/delete` met `kind` (`policies`, `perspectives`, `principles`, `gates` of `steps`) en `names`. Antwoord 200 met de hele stand; 400 bij verkeerde invoer; 422 als iets niet bestaat of in gebruik is.
- Bij 422 staat in `blocked` per naam waardoor hij niet weg kan.
- De bestaande `DELETE`-routes blijven en volgen dezelfde regels, met dezelfde 422.
- De stand geeft per policy en per gegeven mee waardoor het niet weg kan (`usedBy`). Zo staat de regel op één plek, in de backend.

Het outputcontract (`contracts/fcd.schema.json`) wijzigt niet. FCD-pipeline en FCD-dashboard merken er niets van.

## Klaar als deze tests groen zijn

**Backend**
1. Meerdere policies in één keer verwijderen; hun explains gaan mee, hun stappen blijven zonder policy.
2. Per soort: ongebruikt kan weg; in gebruik geeft 422 met de reden, en het concept is niet gewijzigd.
3. Een principle met een ander principle eronder, en een policy waar een andere voor in de plaats staat: 422.
4. Een selectie met één die in gebruik is: er wordt niets verwijderd.
5. Een lege lijst, meer dan 100, een dubbele, een onbekende soort of een ongeldige naam: 400. Een naam die niet bestaat: 422.
6. De bestaande `DELETE` van één geeft hetzelfde antwoord.
7. In een FCD-‹naam›: een policy uit FCD-basis kan niet weg, een eigen policy wel.
8. Een nieuwe FCD-basis importeren (S11) kan een policy die uit FCD-basis verdween nog steeds weghalen.

**End-to-end**
9. Twee ongebruikte gegevens selecteren, bevestigen, en ze zijn weg. Annuleren wijzigt niets.
10. Een gegeven dat in gebruik is, is niet aan te vinken en toont waardoor.
11. Alles is met het toetsenbord te doen.

Bestaande tests die nu iets verwijderen wat in gebruik is, worden aangepast aan de nieuwe regel.

## Eigen invullingen van de bouwer (ter beoordeling)

- Selecteren gaat per lijst, niet over soorten heen. Eerst de policies, dan de gegevens die daardoor vrijkomen.
- Dat geldt ook binnen een selectie: wil je een principle en het principle eronder weghalen, dan gaat het onderste eerst.
- Hoogstens 100 per keer. FCD-basis heeft nu 39 policies.
- "Na welke stap" (`after`) telt niet als gebruik: die verwijzing vervalt, zoals nu.
- Een eigenaar mag een ongebruikt perspectief, principle, gate of stap uit FCD-basis wel verwijderen, zoals nu. Alleen policies zijn beschermd, want alleen daarop gebeurt comply or explain.
- De import van een nieuwe FCD-basis (S11) kan alleen policies weghalen die niet meer in dat bestand staan. Anders was de import een omweg om een policy uit FCD-basis te verwijderen.
- De reden staat in de lijst op één regel; de hele tekst staat in het formulier en als mouse-over.
- Gaat verwijderen niet door omdat er intussen iets veranderde, dan haalt het scherm de stand opnieuw op.
- Is niet te bepalen of een policy uit FCD-basis komt, omdat de kopie van FCD-basis ontbreekt, dan kan hij niet weg.

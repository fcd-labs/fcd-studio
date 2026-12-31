# Wijzigingen

`doc/intent.md` is altijd volledig: het is de bron. Een wijziging staat eerst hier, in `doc/changes/‹wijziging›.md`: wat wordt toegevoegd, gewijzigd of verwijderd.

1. De wijziging staat in `doc/changes/`.
2. Na oplevering wordt ze verwerkt in `doc/intent.md`, en krijgt dat bestand een nieuwe versie.
3. Daarna gaat de wijziging met datum naar `doc/changes/archive/JJJJ-MM-DD-‹wijziging›.md`.

Nu in `doc/changes/`:

- [explains-eerste-versie.md](explains-eerste-versie.md): wat de eerste versie van FCD-studio (0.1.0) niet haalt, waarom, en wat er dan met de hand moet.
- [gegevens-onderhouden.md](gegevens-onderhouden.md): perspectieven, principles en gates onderhouden in één scherm, Gegevens (FCD-studio 0.2.0).
- [explain-en-audit.md](explain-en-audit.md): tijdelijk uitzetten is een explain; één run doorlaten is een functie van FCD-pipeline; git is het spoor (genoteerd, niets gebouwd).
- [findings-sim007.md](findings-sim007.md): de findings van sim007 en wat ermee gebeurt.
- [git-zelf.md](git-zelf.md): FCD-studio doet niets met git; na vastleggen commit en push je zelf (FCD-studio 0.2.0).
- [voorbeeld-overzichtsplaat.md](voorbeeld-overzichtsplaat.md): een voorbeeld van de Overzichtsplaat, ook als er nog bevindingen zijn (FCD-studio 0.2.0).
- [volgorde.md](volgorde.md): gates en policies in volgorde zetten; de pipeline volgt (FCD-studio 0.2.0).
- [gate-is-groep-policies.md](gate-is-groep-policies.md): handmatig op de policy; een gate is een groep policies (FCD-studio 0.2.0).
- [stappen-en-namen.md](stappen-en-namen.md): stappen als stamdata in Gegevens; een policy en een stap hernoemen.
- [meerdere-verwijderen.md](meerdere-verwijderen.md): meerdere policies of andere stamdata tegelijk verwijderen; wat in gebruik is, kan niet weg.
- [pipeline-op-de-plaat.md](pipeline-op-de-plaat.md): de pipeline op de Overzichtsplaat als lijn met stappen en gates, verbonden met de policies; ook met veel gates en policies leesbaar.
- [productie-na-de-gates.md](productie-na-de-gates.md): een policy kan in productie gelden, na de laatste gate en dus zonder gate.
- [plaat-is-de-cirkel.md](plaat-is-de-cirkel.md): de Overzichtsplaat liggend op één regel, met de pijl van Productie terug naar de nieuwe intent.
- [policy-schrijven.md](policy-schrijven.md): stap, policy en gate (besluiten van sim007) en een checklist om een policy te schrijven, met voorbeelden.
- [wijzigingen-pipeline-en-dashboard.md](wijzigingen-pipeline-en-dashboard.md): wat het outputcontract `fcd/v0` vraagt van FCD-pipeline en FCD-dashboard. Voorgesteld, niet uitgevoerd.

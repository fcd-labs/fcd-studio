# Wijziging: handmatig op de policy; een gate is een groep policies

Intent 0.1.0 → 0.2.0 · FCD-studio 0.2.0 · 2026-12-19 · besluit sim007 (finding F10)

## Waarom

Uitgangspunt: iedere policy-check moet groen zijn. Sommige checks doet een mens. sim007: "Ik denk aan veld handmatig: dan stopt de pipeline." Bij een explain gaat de pipeline ook door. Uit het sparren: een gate is een groep policies, niet meer en niet minder. Wie checkt, hoort dus bij de policy en niet bij de gate.

## Wat verandert in de intent

**Het model, de policy**, erbij:

> Een policy kan handmatig zijn: een mens checkt hem, en de pipeline wacht op die mens. De policy zegt wie checkt: een rol, geen persoon (geen IAM). Bij een explain gaat de pipeline door, ook bij een handmatige policy.

**Het model, de gate**: "Een gate is een moment waarop iets wel of niet door mag" wordt:

> Een gate is een groep policies, niet meer en niet minder. Als zijn policies voldoen, gaat de pipeline naar de volgende stappen.

**S2. Controleren**, twee regels erbij:
- Een handmatige policy zegt wie checkt (blokkeert).
- Een gate is een groep policies: een gate zonder policies, of een gate van een mens van vóór F10, is een bevinding die **niet blokkeert**. Vastleggen kan dan wel.

**Outputcontract** (fcd.schema.json 0.2.0): `Policy.spec.manual` en `Policy.spec.approver`. `QualityGate.spec.beforeSteps` en `QualityGate.spec.approver` blijven geldig, maar zijn verouderd.

## Hoe FCD-studio het doet

- In de view van de policy: het vinkje **Handmatig**, en dan het veld **Wie checkt (een rol)**. In de lijst het label "handmatig".
- Op de Overzichtsplaat het label **HANDMATIG · ‹rol›** op de policy; op de Checkplaat "HANDMATIG ·" voor de titel.
- Een gate van vóór F10 (in FCD-basis: Goedkeuring): in Gegevens, bij die gate, de knop **Omzetten**. Zijn policies worden handmatig, met de goedkeurder van de gate als rol; `beforeSteps` en `approver` gaan van de gate af. FCD-studio zet niets uit zichzelf om.
- Een bevinding die niet blokkeert, staat in Controle met "!" in plaats van "✗", en telt niet mee bij "N bevindingen".

## Eigen invullingen van de bouwer (ter beoordeling)

- De bevinding die niet blokkeert (`blocking: false`) is nieuw; tot nu toe blokkeerde elke bevinding.
- De oude velden op de gate blijven geldig in het schema, zodat bestaande bestanden niet breken zolang FCD-pipeline ze nog leest (P13).
- De drempels staan al op de policy (`thresholds`); daar verandert niets.
- Na het omzetten staat de stap Releasen nog op de gate Goedkeuring, zonder policy: dat was al een bevinding (een stap hoort bij precies één policy) en blijft het.

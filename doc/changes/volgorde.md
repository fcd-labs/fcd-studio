# Wijziging: de volgorde van gates en policies; de pipeline volgt

Intent 0.1.0 → 0.2.0 · FCD-studio 0.2.0 · 2026-12-19 · besluit sim007 (finding F9)

## Waarom

De pipeline wordt opgebouwd in de volgorde van de policies. Een gate is een groep policies die moeten voldoen voordat de pipeline naar de volgende stappen gaat. sim007 miste een functie om gates en policies in de goede volgorde te zetten.

## Wat verandert in de intent

**S1. Aanpassen (U1)**, een zin erbij:

> sim007 zet de gates in volgorde, en de policies binnen hun gate. De pipeline volgt daaruit: gate voor gate, en per gate de stappen van zijn policies in die volgorde.

**Canvas van de Overzichtsplaat**: "De policies staan gesorteerd op stap en gate" wordt "De policies staan per gate, in de volgorde van de pipeline".

**Outputcontract**: `Pipeline.spec.gates` is de volgorde van de gates. Staat die er, dan is `Pipeline.spec.steps` afgeleid; FCD-pipeline leest `steps` zoals nu.

## Hoe FCD-studio het doet

- **Gates**: in Gegevens, onder Gates, met ↑ (eerder) en ↓ (later) per gate.
- **Policies**: in de lijst bij Policies, met ↑ en ↓ per policy, binnen zijn gate. Niet tijdens zoeken, en niet bij policies zonder gate.
- **Afgeleid tot iemand iets verplaatst**: zolang niemand iets verplaatste, staan de gates in de volgorde van hun eerste stap en de policies in de volgorde van hun stap, zoals in de eerste versie. Bij de eerste keer verplaatsen legt FCD-studio die volgorde vast (`Pipeline.spec.gates`, en `QualityGate.spec.policies` in volgorde); vanaf dan volgen de stappen van de pipeline.
- **Stappen die bij geen policy in een gate horen**, houden hun plaats achteraan, in hun vorige volgorde. De backlog blijft de backlog.
- De Overzichtsplaat en de lijst bij Policies volgen dezelfde volgorde.
- Contract: `POST /v1/fcds/{id}/gates/{name}/move` en `POST /v1/fcds/{id}/policies/{name}/move` met `direction` up of down (studio-api 0.2.0); `Pipeline.spec.gates` in het outputcontract (fcd.schema.json 0.2.0).

## Eigen invullingen van de bouwer (ter beoordeling)

- Omhoog en omlaag per stap, geen slepen: eenvoudig en ook met het toetsenbord te doen.
- Een nieuwe gate komt achteraan; een verwijderde gate valt uit de volgorde.
- Een gate van een mens (`beforeSteps`) staat in de afgeleide volgorde vóór zijn eerste stap. Met F10 (handmatig op de policy) verdwijnt dat onderscheid.

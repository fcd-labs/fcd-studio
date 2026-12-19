# Wijzigingen in FCD-pipeline en FCD-dashboard

FCD-studio 0.1.0 · 2026-12-19 · status voorstel · niet uitgevoerd

Het outputcontract `fcd/v0` (`contracts/fcd.schema.json`) vraagt om wijzigingen in FCD-pipeline en FCD-dashboard (intent, Afbakening, Outputcontract). Ze staan hier, zodat ze als eigen wijziging in die repo's kunnen. FCD-studio heeft ze niet uitgevoerd. Er draait niets in productie: het contract mag nog wijzigen.

FCD-demo is bevroren en houdt zijn oude bestanden. Daarom moet het oude formaat blijven werken, of krijgt FCD-demo een vaste oude versie van FCD-pipeline en FCD-dashboard.

## FCD-pipeline

| # | Wijziging | Waarom (intent) |
|---|---|---|
| P1 | Lees per FCD drie bestanden: `fcd/fcd-‹naam›.fcd.yaml` (de way of working), `fcd/pipeline-‹naam›.fcd.yaml` (Environment) en het bestand van het product, zoals `sk-bestellen.fcd.yaml` (Product, SubProduct, Container, Contract). Bij FCD-basis: `fcd-basis.fcd.yaml` en `pipeline-basis.fcd.yaml`, in `fcd-basis/` van fcd-studio. | Bestanden van een FCD; KR1. |
| P2 | De view is de policy: vind de stap via `Step.spec.policy`, de gate via `QualityGate.spec.policies`, de explain via `Explanation.spec.policy`. Lees geen Principle en geen Perspective. | Outputcontract. |
| P3 | Een explain hangt niet meer aan een gate en een regel: weg zijn `gate`, `step`, `rule`, `subject(s)`, `principle`, `approver` en `approved`. Een explain heeft `policy`, `reason`, `decidedBy` en `until`. "Goedkeurder" wordt "besloten door". | Outputcontract. |
| P4 | `Policy.spec.compliance: explain`: de stap en de gate draaien; de explain laat de gate voor die policy doorgaan. | Outputcontract. |
| P5 | Na de einddatum (`until`) houdt de gate niet meer tegen: FCD-pipeline geeft de einddatum alleen door. | Outputcontract; FCD-‹naam› is een showcase, geen governance-systeem. |
| P6 | `Policy.spec.compliance: not-applicable`: sla de policy over, en zijn stap. | Outputcontract. |
| P7 | De release-stap publiceert de images van FCD-studio, FCD-pipeline en FCD-dashboard openbaar naar `ghcr.io/fcd-labs/…`, met een tag per versie, en geeft de digest door voor `fcd-versies.env`. | FCD-‹naam›; Bestanden van een FCD. |
| P8 | Lees de versies van een subproduct ook uit `versie.env` (fcd-studio), of spreek één naam af. Nu leest FCD-pipeline alleen `versions.env`; daarom draait `fcd ci .` nog niet op fcd-studio (explain E10). | Eigen pipeline van fcd-studio. |
| P9 | Toon of log `Factory.spec.version` en `Factory.spec.basisVersion` (de versie van de FCD en van FCD-basis waarop hij gebaseerd is). | Bestanden. |
| P10 | `QualityGate.spec.afterSteps` blijft afgeleid (FCD-studio schrijft het); `beforeSteps` blijft voor de gate van een mens. Een stap zonder policy bestaat niet meer. | Stamgegevens. |
| P11 | **Een run doorlaten ondanks een rode check** (finding F11): alleen met wie en waarom, verplicht; alleen voor die ene run; in de log van de run. Licht houden: het is een showcase, geen auditsysteem. Zonder IAM is "wie" opgegeven, niet bewezen. | `explain-en-audit.md` |
| P12 | `Pipeline.spec.gates` (de volgorde van de gates, finding F9) mag in het bestand staan. FCD-pipeline leest `steps` zoals nu; `steps` is dan afgeleid door FCD-studio. Negeren mag; gebruiken voor de volgorde van de gates op het dashboard ook. | `volgorde.md` |
| P13 | **Handmatige policy** (finding F10): wacht bij `Policy.spec.manual: true` op een mens met de rol `approver`, en ga door als die akkoord geeft. Bij een explain gaat de pipeline door, zonder te wachten. Lees `QualityGate.spec.beforeSteps` en `approver` alleen nog voor bestanden van vóór F10. | `gate-is-groep-policies.md` |

## FCD-dashboard

| # | Wijziging | Waarom (intent) |
|---|---|---|
| D1 | Lees `fcd/fcd-‹naam›.fcd.yaml` en `fcd/dashboard-‹naam›.fcd.yaml` (Dashboard), en het bestand van het product (Product, SubProduct, Container). Bij FCD-basis: `fcd-basis.fcd.yaml` en `dashboard-basis.fcd.yaml`. | Bestanden van een FCD; KR1. |
| D2 | De view is de policy: toon per policy de stap, de gate en de explain. Lees geen Principle en geen Perspective. | Outputcontract. |
| D3 | Toon bij een explain de reden, besloten door en de einddatum; ook na de einddatum (dan valt hij op). | Outputcontract. |
| D4 | Sla een policy met `compliance: not-applicable` over. | Outputcontract. |
| D5 | Toon welke policies een norm zijn (`nonNegotiable`), zodat een explain op een norm opvalt. | S8. |
| D6 | Toon `Factory.spec.version` en `Factory.spec.basisVersion`. | Bestanden. |
| D7 | Toon een run die is doorgelaten ondanks een rode check als zodanig, niet als groen: "doorgelaten door ‹wie›: ‹reden›". Toon ook een explain na zijn einddatum, zodat hij opvalt. | `explain-en-audit.md` |
| D8 | Toon een handmatige policy die wacht als "wacht op ‹rol›", en daarna wie akkoord gaf. | `gate-is-groep-policies.md` |

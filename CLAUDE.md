# fcd-studio

@../fcd/CLAUDE.md

Hierboven horen de gezamenlijke regels van fcd-labs te staan. Zie je ze niet, haal dan eerst `fcd` op naast deze repository (`git clone https://github.com/fcd-labs/fcd.git ../fcd`) en lees `../fcd/CLAUDE.md` voordat je iets wijzigt.

Het subproduct FCD-studio van Product FCD, opvolger van FCD-policy. Hiermee onderhoudt sim007 FCD-basis, en maakt en onderhoudt een eigenaar zijn FCD-‹naam›.

- **De intent is de bron**: `doc/intent.md`. Bouw wat daar staat, niet meer. Een wijziging staat eerst in `doc/changes/`, wordt na oplevering verwerkt in `doc/intent.md` en gaat dan met datum naar `doc/changes/archive/` (zie `doc/changes/README.md`).
- **Ontbreekt er iets in de intent of klopt iets niet**: niet zelf invullen, maar een wijziging voorstellen in `doc/changes/`.
- **Bestanden Nederlands, code Engels.** Termen volgens de pagina Terminologie op de site (https://fcd-labs.github.io/fcd/terminologie/).
- **Geen namen van personen** behalve sim007. **Geen geheimen** (wachtwoorden, sleutels, tokens) in de code; controleer dit vóór elke push.
- **Elke wijziging: een regel in `CHANGELOG.md`.** Een security-actie: ook een regel in `SECURITY.md`.
- FCD-basis staat in `fcd-basis/` (`fcd/fcd-basis.fcd.yaml`). FCD-studio schrijft dat bestand; wijzig het niet met de hand. FCD-studio doet niets met git: sim007 commit en pusht.
- Subproduct: containers `studio-frontend` (Angular, `src/frontend`) en `studio-backend` (Kotlin, Ktor, Maven, `src/backend`). Contract first: `contracts/studio-api.openapi.yaml`; het outputcontract: `contracts/fcd.schema.json`.
- Testen: `ci/test.sh` (unit tests in de image-builds, end-to-end met Playwright via `ci/e2e.sh`). Per stap S1 tot en met S11 minstens één test.
- Versie: `versie.env`. FCD-studio krijgt alleen een nieuwe versie als de code van FCD-studio wijzigt.
- Niets wijzigen in andere repositories (fcd-policy, fcd-pipeline, fcd-dashboard, fcd, sk-bestellen). Geen images publiceren; geen IAM.

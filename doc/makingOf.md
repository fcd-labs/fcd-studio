# Making of FCD-studio

Hoe FCD-studio gemaakt is met Claude Code: per werkblok de tijd, het werk en de tokens. Recente eerst.

Bron: de sessielogs van Claude Code op de Mac van sim007 (sessie `17d3b1db`) en `git log` van deze repository. Model: Claude Opus 5.5.

- **Tijd**: van het eerste tot het laatste bericht van het werkblok. **Actief** is een schatting: de som van de pauzes tussen berichten, met hoogstens 15 minuten per pauze.
- **Beurten**: antwoorden van Claude (elke tool-aanroep telt als een beurt).
- **Tokens**: *uit* = tokens die Claude schreef; *in* = nieuwe invoer zonder cache; *cache lezen* = context uit de cache; *cache schrijven* = context die in de cache werd gezet.

## Log

| Datum | Tijd | Actief | Beurten | Uit | In | Cache lezen | Cache schrijven | Wat |
|---|---|---|---|---|---|---|---|---|
| 2026-12-19 | 21:18–21:32 | 14 min | 12 | 5.025 | 26 | 1,6 mln | 6.841 | `.gitignore` aangevuld: het concept (`fcd-basis/.studio/`) en backups gaan niet in git; gepusht (5d770c0). Deze makingOf naar `doc/`. |
| 2026-12-19 | 19:48–21:17 | 81 min | 100 | 80.807 | 226 | 27,0 mln | 402.047 | Backup van FCD-basis. Findings sim007 F12–F22: stappen als stamdata en hernoemen van een policy en een stap (F12, F14); panelen even hoog en vast, responsive, blauw in plaats van paars, focusrand (F15–F19); cache-regels in nginx (F20); de pagina scrolt niet als geheel en veert niet mee (F21, F22). F13 nog open. Security: scan met Trivy en npm audit; nginx 1.30.9, gnupg en sqlite uit de backend, css-what 8.1.0; busybox wacht op Alpine. Tests: 22 backend, 9 frontend, 15 end-to-end. Gepusht (ed132ac). |
| 2026-12-19 | 14:22–15:02 | 41 min | 50 | 42.697 | 122 | 9,8 mln | 67.535 | **0.2.0** gepusht (34c8493). Favicon voor FCD: voorstellen, gekozen B2 (vier tinten blauw, groen cadeautje met rode strik, lichtgeel vlak); ook in de kop van FCD-studio en op de platen; issue fcd-labs/fcd#78. Gepusht (b976d7e). |
| 2026-12-19 | 12:10–14:22 | 132 min | 171 | 128.604 | 378 | 43,6 mln | 269.230 | Findings sim007 F2–F11, bijgehouden in `doc/changes/findings-sim007.md`. **0.2.0**: Gegevens als lijst met editor; tab Overzichtsplaat met een voorbeeld met bevindingen en Vastleggen eronder; uitgelijnd; mouse-over; opmerking over git; versie als keuzegroep met zelf invullen. Sparren over volgorde, handmatig en audit (F9–F11). Gebouwd: volgorde van gates en policies met ↑ en ↓, de pipeline volgt (F9, ook de focus); handmatig met een rol op de policy, een gate is een groep policies, bevindingen die niet blokkeren, Omzetten (F10). Tests: 21 backend, 9 frontend, 14 end-to-end. Niet gepusht. |
| 2026-12-19 | 11:38–12:10 | 32 min | 72 | 35.868 | 158 | 11,7 mln | 66.026 | Docker-projecten fcd-policy, fcd-dashboard en fcd-registry gestopt; FCD-studio op poort 8060 (9ae3119). Finding sim007: gate onderhouden. **0.2.0**: tab Gegevens met perspectieven, principles en gates (wijziging `gegevens-onderhouden.md`); nginx-route voor gates; melding na S5 bleef soms niet staan. Tests: 18 backend, 8 frontend, 12 end-to-end. |
| 2026-12-19 | 10:46–11:38 | 51 min | 106 | 193.627 | 222 | 23,1 mln | 400.990 | De prompt voor FCD-studio: main van fcd opgehaald, plan met K1–K6, akkoord ("Go met het plan"). Repo fcd-labs/fcd-studio gemaakt (MIT, sim007). Daarnaast `makingOf.md` voor fcd-policy. **0.1.0** gebouwd: intent, FCD-basis (kopie, ongewijzigd), contracten, backend (controle, bewerken, genereren, platen, export, start, import), frontend, unit tests (17 backend, 8 frontend) en end-to-end S1–S11 (11 groen). Explains en wijzigingen voor FCD-pipeline en FCD-dashboard in `doc/changes/`. Gepusht om 11:38 (2b6a38c). |

Totaal: 351 min actief, 511 beurten, 486.628 uit, 1.132 in, 116,8 mln cache lezen, 1.212.669 cache schrijven.

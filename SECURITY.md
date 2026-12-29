# Security

Meld een kwetsbaarheid via **Security → Report a vulnerability** in deze repository (privé). Maak er geen openbaar issue van. Je krijgt binnen een week antwoord.

FCD-studio heeft geen inloggen (geen IAM). Daarom luistert hij alleen op 127.0.0.1. De backend heeft geen poort naar buiten, en de containers draaien zonder root, met een alleen-lezen bestandssysteem en zonder capabilities. De backend schrijft alleen in de gekoppelde mappen (FCD-basis en de werkmap); ShowKitchen is alleen-lezen gekoppeld.

De platen zijn SVG met een klein eigen script (in- en uitklappen van "niet van toepassing"). Alle tekst erin wordt door de generator ge-escaped. Alleen voor de route van de platen staat de Content-Security-Policy inline script toe; de rest van FCD-studio niet.

## Log

| Datum | Actie |
|---|---|
| 2026-12-29 | Verwijderen aangescherpt: de backend weigert wat nog in gebruik is, controleert en verwijdert onder één slot, alles of niets, met strikte invoer (bekende soort, 1 tot en met 100 namen in kebab-case). |
| 2026-12-25 | Aanscherping van de configuratie: nginx antwoordt alleen op de eigen hostnamen en de eigen origin; vaste opmaak van de git-commando's. |
| 2026-12-19 | Scan met Trivy en npm audit. Opgelost: nginx 1.30.9 (CVE-2026-137663, CVE-2026-141128 tot en met 141138); gnupg en sqlite-libs uit de backend gehaald, ongebruikt (CVE-2026-119371 tot en met 119379, 119586, 119591); css-what 8.1.0 in de build van de frontend (GHSA-4x64-245j-54h4 e.a.). Open: busybox en ssl_client (CVE-2026-124747, CVE-2026-38753/38754/38755, CVE-2025-60876): Alpine 3.24 heeft nog geen gerepareerd pakket. Geen geheimen gevonden. |
| 2026-12-19 | FCD-studio 0.1.0: containers zonder root, alleen-lezen, zonder capabilities; frontend alleen op 127.0.0.1, met security-headers; alleen de routes van het contract gaan naar de backend; images met de Alpine-fixes van fcd-policy (CVE-2026-140044, CVE-2026-107494, CVE-2026-124709). |

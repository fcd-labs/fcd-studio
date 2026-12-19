# Security

Meld een kwetsbaarheid via **Security → Report a vulnerability** in deze repository (privé). Maak er geen openbaar issue van. Je krijgt binnen een week antwoord.

FCD-studio heeft geen inloggen (geen IAM). Daarom luistert hij alleen op 127.0.0.1. De backend heeft geen poort naar buiten, en de containers draaien zonder root, met een alleen-lezen bestandssysteem en zonder capabilities. De backend schrijft alleen in de gekoppelde mappen (FCD-basis en de werkmap); ShowKitchen is alleen-lezen gekoppeld.

De platen zijn SVG met een klein eigen script (in- en uitklappen van "niet van toepassing"). Alle tekst erin wordt door de generator ge-escaped. Alleen voor de route van de platen staat de Content-Security-Policy inline script toe; de rest van FCD-studio niet.

## Log

| Datum | Actie |
|---|---|
| 2026-12-19 | FCD-studio 0.1.0: containers zonder root, alleen-lezen, zonder capabilities; frontend alleen op 127.0.0.1, met security-headers; alleen de routes van het contract gaan naar de backend; images met de Alpine-fixes van fcd-policy (CVE-2026-140044, CVE-2026-107494, CVE-2026-124709). |

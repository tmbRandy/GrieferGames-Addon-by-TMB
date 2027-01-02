# GrieferGames Addon by TMB

Dieses Addon wurde speziell für das GrieferGames 1.8-Netzwerk entwickelt und bietet zahlreiche nützliche Funktionen, um deinen Alltag auf dem Server zu optimieren. Es unterstützt Minecraft **1.8.9** und **1.12.2**.

## Automatisierung & Tools

### Autokomprimierer
Drücke bei geschlossenem Inventar die Pfeiltasten **LINKS + RECHTS + OBEN** gleichzeitig, um das Komprimieren-Menü zu öffnen. Das Item in deinem ersten Hotbar-Slot wird als Basis verwendet. Mit den Pfeiltasten **HOCH** und **RUNTER** kannst du zwischen zwei Listen wählen:
* **Liste #1 (Standard):** Komprimiert die Stufen I bis V und beginnt dann wieder von vorn.
* **Liste #2 (Schnell):** Optimiert für extrem große Item-Mengen durch häufigeres Komprimieren der unteren Stufen. Komprimiert bis Stufe VI.

Der Autokomprimierer endet, sobald du das Menü schließt. Der Hotkey lässt sich in den Einstellungen ändern.

### Autodekomprimierer
Drücke bei geschlossenem Inventar die Pfeiltasten **LINKS + RECHTS + UNTEN** gleichzeitig. Das Item in deinem ersten Hotbar-Slot wird automatisch schrittweise dekomprimiert und auf den Boden geworfen. Mit **ESC** beendest du den Vorgang. Der Hotkey lässt sich in den Einstellungen ändern.

### Autocrafter (V1 – V3)
* **V1:** Öffne mit `/craft` das Menü, lege das Rezept fest und speichere es mit **SHIFT + ENTER**. Mit **ENTER** startest du den Prozess. Unterstützt Endlosmodus, automatisches Droppen und drei Geschwindigkeiten.
* **V2:** Wesentlich schneller als V1. Lege das Ziel-Item in den ersten Slot deiner Hotbar und nutze `/autocraft`. Das Addon nutzt das `/rezepte`-Menü, komprimiert oder droppt die fertigen Items automatisch und craftet weiter. Ideal in Verbindung mit Werferanlagen.
* **V3 (Effektivster):** Lege das Ziel-Item in den ersten Slot deiner Hotbar und nutze `/craftV3`. Öffne danach nacheinander die Truhen oder endlosen Lager mit den Materialien. Das Addon merkt sich diese, holt die Materialien selbst heraus, craftet vollautomatisch und komprimiert oder droppt die fertigen Items. Ist eine Quellkiste leer, beendet sich V3 mit einem Hinweis.

V2 und V3 beendest du mit **ESC**.

### Kampf-Hilfen (HABK & VABK)
* **Halbautomatische Bonzeklinge (HABK):** Wechselt nach einem Schuss mit dem Bogen automatisch zur Klinge (Slot 1) und nach einem einstellbaren Cooldown wieder zurück. Muss in den Einstellungen aktiviert werden.
* **Vollautomatische Bonzeklinge (VABK):** Aktivierung über **SHIFT + V**. Das Addon spannt den Bogen (Slot 3), schießt und wechselt zur Klinge (Slot 1). Spannzeit und Wechsel-Cooldown sind individuell konfigurierbar.

### Trichter & Lager
* **Automatische Trichtereinstellungen:** Speichere Filter, Radius und Stackgröße, um Trichter beim Öffnen automatisch zu konfigurieren. Auf Wunsch wird das Menü danach geschlossen oder das Verbinden bzw. Multi-Verbinden gestartet. Außerdem kann das Addon beim Rechtsklick auf einen Trichter automatisch sneaken.
* **Optische Trichterhilfe:** Zeigt Verbindungen per Linien und beim Verbinden die Reichweite (30 Blöcke) per Sphäre an.
* **Item-Shifter:** Verschiebt in geöffneten Truhen mit der Pfeiltaste **HOCH** Items aus deinem Inventar in die Truhe und mit **RUNTER** aus der Truhe in dein Inventar. Hältst du dabei ein Item mit der Maus, wird nur dieses verschoben. Im Trichter-Menü stellt **HOCH** den größtmöglichen Einsaugradius ein.
* **Inventar-Drop:** Drücke bei geöffnetem Inventar die Pfeiltasten **LINKS + RECHTS + OBEN** gleichzeitig, um alle Items aus Inventar und Hotbar auf den Boden zu werfen. Der Hotkey lässt sich in den Einstellungen ändern.

### Plots & CityBuilds
* **PlotWheel:** Auswahlrad für den schnellen Wechsel zwischen CBs und deinen gespeicherten Plots bzw. Befehlen (z. B. `/p h Farm`). Plots gelten für einen oder alle CBs und auf Wunsch nur für den aktuellen Account. Der Hotkey ist einstellbar.
* **Schneller Plotwechsel:** Springe nach einem `/p h` mit **SHIFT + RECHTS** zum nächsten und mit **SHIFT + LINKS** zum vorherigen Grundstück.
* **Plot-Grenzen:** Zeigt auf CB Nature und Extreme mit **SHIFT + N** die Plot-Grenzen grafisch an. Radius, Höhe und Farbe sind einstellbar.
* **Spawnen auf:** Bringt dich aus der Lobby automatisch in den Portalraum oder auf einen CB deiner Wahl.

### Weitere Utilities
* **Itemschutz:** Verhindert das Nutzen von Bonze-Klinge, Birth-Klinge und Birth-Bogen sowie das Setzen eines SoS. Wirkt auch bei Autoclickern und anderen Mods wie Schematica, aber nur auf GrieferGames.
* **Auto Angler:** Zieht die Angel automatisch ein/aus und wechselt zur nächsten Angel in der Hotbar, wenn die aktuelle verbraucht ist. Müll (nicht umbenannte Ersatzangeln, Bögen, Sättel, Kabeljau und Lachs, Zauberbücher und Seerosenblätter) wirft er je nach Einstellung auch bei geschlossenem Inventar weg. Auf Wunsch bewegt er die Items aus deinem Inventar (außer Angeln) in die EC, solange diese geöffnet ist.
* **InfinityMiner:** Hält für dich die linke Maustaste gedrückt, bis dein Werkzeug am Ende seiner Haltbarkeit ist. Aktivierung über **SHIFT + I**.
* **Block Marker:** Umrandet alle Blöcke, die du mit einer Orb-Spitzhacke oder Orb-Schaufel abbaust.
* **Tooltip Info:** Zeigt bei komprimierten Items die genaue Menge in DKs, Stacks und Items sowie bei Adventurer-Werkzeugen deinen Fortschritt an.
* **Account Unity:** Nimmt `/tpa`- und `/tpahere`-Anfragen deiner eigenen Accounts automatisch an, stimmt bei deren `/startkick` und `/startjail` automatisch mit `/ja` ab und überweist auf Wunsch das Guthaben deiner Accounts an deinen Hauptaccount, wenn dieser auf demselben CB ist.
* **Auto Loot:** Holt je nach Rang automatisch `/freekiste` und `/grieferboost` ab und erinnert an `/kopf`.

---

## Widgets

Alle Widgets findest du im Widget-Editor von LabyMod in der Kategorie **GrieferGames Addon**.

* **GG Scoreboard:** Ersetzt das Scoreboard von GrieferGames und merkt sich alle Infos, die du mit `/sideboard` ausgewählt hast, z. B. Kontostand, Bankguthaben, Server, Spielerzahl, Spielzeit, Kristalle, Orbs oder Grundstück. Jede Info lässt sich einzeln ausblenden. Zusätzlich siehst du die Zeit bis zum nächsten Item- und MobRemover.
* **In der Nähe:** Listet Spieler und auf Wunsch Mobs in deiner Nähe auf. Die Sortierung (Standard, alphabetisch oder nach Entfernung), Gesichter, Entfernung und Schriftfarbe der Spieler (Standard, Prefix oder nach Entfernung) sind einstellbar.
* **Trank Timer:** Zeigt die verbleibende Zeit deines Flug- und Abbautranks.
* **Item remover:** Zeigt die Zeit bis zum nächsten Item remover.
* **Abenteuer:** Zeigt den Fortschritt des Adventurer-Werkzeugs in deiner Hand.
* **Aktive Funktionen:** Zeigt Symbole für laufende Funktionen und den Verbindungsmodus von Trichtern.

---

## Chatfunktionen

### Kommunikation
* **Chat-Modus:** Legt fest, wo private Nachrichten erscheinen:
  * **Optimiert (Standard):** Jeder Chatpartner erhält ein eigenes Fenster, das du über seinen Kopf am Chat öffnest. Ungelesene Nachrichten werden am Kopf gezählt. Ein Rechtsklick auf den Kopf öffnet ein Menü mit `/tpa`, `/tpahere`, Ignorieren, Startkick und Startjail. Mit **SHIFT** + Chat-Taste öffnest du den letzten Chat. Im Fenster kannst du Teleport-Anfragen per Klick annehmen oder ablehnen und `/pay`, `/tpa` und `/tpahere` ohne Namen nutzen. Bei `/pay` sind auch Beträge wie `10K` oder `2M` möglich.
  * **Tabs:** Jeder Chatpartner erhält einen eigenen Reiter.
  * **Standard:** Private Nachrichten bleiben im normalen Chat.

  Fenster und Tabs verhindern das Senden an falsche Personen und machen das manuelle Voranstellen von `/r` oder `/msg` überflüssig.
* **Validierung von Zahlungen:** Erkennt Fake-Money bei eingehenden Zahlungen.
* **Aufteilung von `/msg`:** Nachrichten über 100 Zeichen werden automatisch aufgeteilt.
* **Autokorrektur:** Korrigiert häufige Tippfehler (z. B. `7msg` zu `/msg`).
* **Entfernung von Leerzeilen:** Hält den Chat übersichtlich und umgeht `/clearchat`.

### Filter & Blocker
* **Cooldown-Benachrichtigungen:** Informiert dich, sobald Befehle wie `/rand` oder `/sign` wieder bereit sind.
* **News- & Streamer-Blocker:** Blendet Server-News oder Live-Benachrichtigungen aus.
* **Case Opening & Lucky Blocks:** Blendet auf Wunsch Hauptgewinne aus dem Case Opening und Lucky-Block-Nachrichten aus.
* **Vereinfachter Chat:** Entfernt systemseitige Meldungen ohne Mehrwert. Muss aktiviert sein, damit auch Leerzeilen, News und Streamer-Nachrichten entfernt werden.

---

## Befehlsübersicht

| Befehl | Funktion |
| :--- | :--- |
| `/dks <zahl>` | Berechnet benötigte Items/Stufen für X Doppelkisten. |
| `/pay ** <betrag>` | Teilt den Betrag gleichmäßig auf alle Spieler auf dem aktuellen CB auf. |
| `/fahndung <name>` | Sucht alle CBs automatisch nach einem Spieler ab. Ohne Namen werden alle CBs kurz besucht. Mit **W**, **A**, **S** oder **D** brichst du ab. |
| `/autocraft` | Startet oder beendet den Autocrafter V2 (auch `/craftv2`). |
| `/craftV3` | Startet oder beendet den Autocrafter V3. |
| `/auswurf` | Leert endlose Lager automatisch auf den Boden. Mit **ESC** beendest du den Modus. |
| `/p t <name>` | Vereinfachte Schreibweise für `/p trust` (benötigt die Autokorrektur). |
| `/cb<nummer>` | Schnellwechsel zu einem bestimmten CityBuild, auch mit `/nature`, `/extreme`, `/evil`, `/wasser` und `/lava` (benötigt die Autokorrektur). |

---

## Installation
Lade die aktuelle `.jar`-Datei herunter und verschiebe sie in den entsprechenden Ordner:

| Betriebssystem | Pfad |
| :--- | :--- |
| **Windows** | `%APPDATA%\.minecraft\labymod-neo\addons` |
| **Linux** | `~/.minecraft/labymod-neo/addons` |
| **macOS** | `~/Library/Application Support/minecraft/labymod-neo/addons` |

***

*Hinweis: Für Funktionen wie den Itemschutz übernehmen wir keine Haftung. Nutze Automatisierungen stets mit Rücksicht auf die Serverleistung.*
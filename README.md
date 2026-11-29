# Auto RTP – Fabric 1.21.11

Clientseitige Mod: schickt in einem einstellbaren Intervall `/rtp`, wartet auf das Menü „Random Teleport“ und klickt den Slot an, dessen Itemname „Overworld“ enthält. Meldet der Activity Inspector eine Base, stoppt sie und schlägt Alarm.

## Steuerung
| Taste | Funktion |
|---|---|
| **J** | Auto RTP an/aus · beendet einen laufenden Alarm |
| **K** | Einstellungsmenü |
| **L** (im RTP-Menü) | Mausposition als Klickpunkt für Overworld speichern |

Beide Tasten lassen sich unter Optionen → Steuerung → „Auto RTP“ ändern.

## Einstellungsmenü
- **Auto RTP: AN/AUS** – ein- und ausschalten
- **Intervall** – Regler 1–120 Sekunden zwischen zwei `/rtp`
- **Klick-Verzögerung** – Wartezeit nach dem Öffnen des Menüs, bevor geklickt wird (0–2 s), falls die Items verzögert laden
- **Klickart** – Rechts- oder Linksklick
- **Bei Base: Stopp + Alarm** – an/aus
- **Alarm testen / Alarm stoppen**

## Base-Alarm
Erscheint oben rechts oder im Chat eine Meldung vom Activity Inspector wie „base detected“, „(Activity Inspector) Base erkannt: …“ oder „Spieler erkannt“, passiert Folgendes:
- Auto RTP schaltet sofort ab, ein offenes RTP-Menü wird geschlossen
- eine laute Sirene (Notenblock, Glocke, Amboss) läuft, bis du **J** drückst
- großer roter Titel „BASE ERKANNT“, Koordinaten im Chat

Erkannt werden Toasts (auch eigene Toast-Klassen), Chatnachrichten und Meldungen über der Hotbar.
Die Lautstärke hängt am Regler „Master“ in den Minecraft-Soundeinstellungen.

## Ablauf
1. `/rtp` senden
2. bis zu 5 s auf ein Menü warten
3. nach der Klick-Verzögerung den Overworld-Slot klicken
4. falls das Menü offen bleibt, nach 1 s schließen
5. auf das nächste Intervall warten

Solange Chat oder ein anderes Menü offen ist, wird kein neues `/rtp` gesendet.

## Spieler-Stopp
Sobald ein anderer Spieler geladen ist (also genau dann, wenn Tracers eine Linie zu ihm zeichnen würde), bleibt Auto RTP sofort stehen –
du teleportierst nicht weiter und verlierst ihn nicht. Im Chat stehen Name, Koordinaten und Entfernung, dazu läuft der Alarm (J beendet ihn).
- `stopOnPlayer` – an/aus (auch im K-Menü)
- `alarmOnPlayer` – Alarm dabei spielen (`false` = nur stoppen und melden)

## Ausgetabbt spielen
Solange Auto RTP an ist, geht Minecraft beim Austabben nicht ins Pausemenü (beim Ausschalten wird die Einstellung zurückgesetzt).
Im Hintergrund wird der Klick direkt über das Menü ausgeführt, ohne deinen Mauszeiger zu bewegen.
Bei einem Base-Alarm blinkt Minecraft zusätzlich in der Taskleiste. Nach einem Spielstart ist die Mod immer aus.

## Config (`.minecraft/config/autortp.json`)
- `command` – Befehl ohne Slash (Standard `rtp`)
- `targetName` – Wort im Itemnamen (Standard `overworld`)
- `learnedX` / `learnedY` – mit L gelernter Klickpunkt (`-1` = automatisch: Mitte des Overworld-Bildes)
- `moveCursor` – Mauszeiger vor dem Klick sichtbar auf den Slot bewegen
- `alarmRequired` – diese Wörter müssen alle in der Meldung stehen (Standard `activity inspector`)
- `alarmTriggers` – mindestens eines davon muss zusätzlich vorkommen (z. B. `base erkannt`, `spieler erkannt`, `base detected`, `erkannt`, `detected`)
- `alarmSeconds` – Alarmdauer (Standard 30), `0` = bis zum Quittieren mit J
- `alarmMuteSeconds` – nach dem Beenden so lange kein neuer Alarm (Standard 60); das Makro stoppt trotzdem

## Bauen
Mit GitHub Actions: Projekt in ein Repo pushen, unter Actions → „Build Auto RTP“ liegt die .jar als Artifact.
Lokal: `gradle build` (Gradle 9.2+, Java 21) → `build/libs/auto-rtp-1.0.0.jar`.
Benötigt **Fabric API** im mods-Ordner.

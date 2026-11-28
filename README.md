# Skyblock Odyssey – Minecraft 26.3 (Fabric)

Vollständige Skyblock-Mod: Void-Welt mit schwebenden Inseln, respawnende **Mystery Chest** mit animiertem 3D-Schloss,
einmalige **Erkundungstruhen** (bleiben für immer ~45° offen), leerer **Void-Nether**, Premium-**Timer-HUD**.

> ⚠️ **Wichtiger Hinweis:** Der Code wurde in einer Umgebung ohne Internet geschrieben. Er wurde **nicht kompiliert und
> nicht im Spiel getestet** (nur Syntax-Prüfung + JSON-Validierung). Minecraft 26.3 ist neu; einzelne API-Namen können
> abweichen. Die GitHub-Action baut die Mod – falls dabei Fehler auftreten, schicke mir das Build-Log und ich korrigiere sie.

## Technik
| | |
|---|---|
| Minecraft | **26.3** |
| Loader | **Fabric Loader 0.19.5+** |
| Fabric API | 0.165.0+26.3 (oder neuer für 26.3) |
| Java | **25** |
| Build | Gradle 9.6.0 + Fabric Loom 1.17 |

## Installation (Spieler)
1. Fabric Loader für 26.3 installieren (https://fabricmc.net/use/installer/).
2. `skyblock-odyssey-1.0.0.jar` und die **Fabric API** in `.minecraft/mods` legen.
3. Neue Einzelspielerwelt erstellen (Standard-Welttyp!) – die Mod ersetzt den Welttyp „Standard" durch die Skyblock-Void-Welt.
   Bereits bestehende Welten werden bewusst **nicht** verändert.

## Bauen
* **GitHub:** Projekt in ein Repo pushen → Actions → „Build Skyblock Odyssey" → JAR unter *Artifacts* (`.github/workflows/build.yml`).
* **Lokal:** JDK 25 + Gradle 9.6 installieren, dann `gradle build` → `build/libs/skyblock-odyssey-1.0.0.jar`.
* Assets neu erzeugen (optional): `python3 tools/generate_assets.py` (Pillow nötig).

## Features
* **Welt:** Flat-Void (Overworld + Nether). Startinsel bei 0/64/0 (Baum, Teich, Zuckerrohr, Mystery Chest). Weitere Inseln
  (9 Typen: Wald, Mining, Wüste, Schnee, Dschungel, Nether, Rare, Pilz, Badlands) deterministisch aus dem Weltseed,
  in 128er-Zellen mit Lücken (Brücken nötig), werden generiert, sobald man sich nähert.
* **Mystery Chest:** startet gesperrt, öffnet nach 2 Min (Serverzeit), Chat-Nachricht + Sound, 27 Slots mit je 1/3 Chance auf
  beliebiges Registry-Item (gültige Stackgrößen), Loot wird einmal erzeugt und gespeichert, Respawn-Timer beginnt nach dem Leeren.
  Slots werden einzeln aufgedeckt. `/chest` zeigt Status, `/chest <minuten>` setzt die Dauer (persistent).
* **Erkundungstruhen:** nur auf manchen Inseln, Loot nach Inseltyp/Seltenheit, nur **einmal** öffenbar, danach dauerhaft offen (Lid 45°).
* **Timer:** `/start`, `/pause`, HUD unten mittig (über der Hotbar), gespeichert pro Welt. `/skyhud on|off`.
* **Nether:** reiner Void; nach Portal-Ankunft wird die Vanilla-Obsidianplattform entfernt, nur der Portalrahmen bleibt.
* **Speicherung:** `skyodyssey_data.properties` im Weltordner (alle 30 s, bei wichtigen Ereignissen und beim Beenden).
* **Config:** `config/skyodyssey.properties` (`display_animations`, `display_model_flip`, `default_chest_minutes`).

## Bewusste technische Entscheidungen / Einschränkungen
* **Keine Client-Java-Klassen:** HUD = Aktionsleiste mit eigener Bitmap-Schrift (Panel mit Glanz-Animation, Verlaufsziffern,
  weiche Übergänge Läuft/Pausiert). Truhen-GUI = Vanilla-3×9-Oberfläche mit eigenem Menü (Platzhalter ↔ Aufdecken Slot für Slot).
  Das ist robuster gegen die ständigen Rendering-Änderungen in 26.x, erlaubt aber kein komplett eigenes GUI-Texturdesign.
* **Animation:** Deckel und Schloss-Bügel sind `item_display`-Entities mit Interpolation (flüssig). Fallback: Blockstate-Modelle.
  Falls Deckel/Bügel verdreht aussehen: `display_model_flip=false` setzen.
* Block-Modelle erlauben max. 45° Rotation pro Element – passt genau zum geforderten 45°-Deckel der Erkundungstruhen.
* Sounds sind Vanilla-Sounds (keine eigenen Audiodateien).
* Mystery-Loot nutzt alle Registry-Items außer Luft; Items ohne Komponenten (z. B. Tränke ohne Effekt).
* Nach einem Server-Absturz während einer Animation repariert die Mod den Truhenzustand beim Start.

## Nicht getestet
Kompilierung, Weltgenerierung, Truhen-Animationen, Portal-Bereinigung und HUD-Darstellung im Spiel sind **nicht** getestet.

## Änderungen in Version 1.1
* Kompaktes, dezentes Timer-HUD (kein Label), sitzt knapp über der Gesundheits-/XP-Leiste.
* Neues, vanilla-nahes Truhenmodell mit sauberem Eisen-Vorhängeschloss (Bügel schwenkt auf, offener Zustand mit 45°-Deckel).
* Leere Slots in der Truhe zeigen nichts mehr an; nur Slots mit Item haben bis zum Aufdecken einen Platzhalter.
* Startinsel: zufällige Form, Baum- und Truhenposition je Seed, kein Teich mehr.
* Deutlich mehr Inseln mit Truhen (75-100 %).
* **XP-Leiste = Truhen-Timer:** voll = Mystery Chest bereit (zeigt nicht deine echten XP).
* Client: beim ersten Start Render-Distanz 24 und Simulations-Distanz 6 (einmalig, danach frei änderbar).
* Nether: Nach Portal-Ankunft liegen je 2 Obsidianblöcke vor und hinter dem Portal zum Herausgehen.
* End (Skyblock-Stil): Void, kleine Hauptinsel mit Drache und 4 Obsidian-Säulen mit Kristallen, Trittinseln von der
  Ankunftsplattform (x=100) zur Mitte und 2 Schatzinseln mit Truhen.

## Änderungen in Version 1.2
* Timer-HUD sitzt jetzt auf Höhe der XP-Leiste (mittig über der Leiste, direkt über der Hotbar).
* Truhen-GUI: keine Platzhalter mehr, Slots bleiben leer, bis ihr Item aufgedeckt wird.
* Komplett neues Truhen- und Schlossmodell (32-px-Texturen, Eisenbänder, gewölbter Deckel, Vorhängeschloss mit LED).
* Neue Animationen: Schloss rattelt, Bügel springt auf, Deckel mit Anlauf, Überschwingen und Einrasten; Schließen mit leichtem Nachfedern.
* Natürliche Vanilla-Bäume (`/place feature`) und echte Riesenpilze statt selbstgebauter Bäume (Fallback vorhanden).

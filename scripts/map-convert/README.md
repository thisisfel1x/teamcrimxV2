# Maps auf die aktuelle Version umwandeln

`convert.sh` wandelt eine alte Welt (z. B. 1.8 bis 1.21) auf die aktuelle Minecraft-Version um. Damit wurden die MlgWars-Maps, die Lobby und die Wartelobbys aus der alten CloudNet-Cloud übernommen.

```
scripts/map-convert/convert.sh <alter Weltordner> <Zielordner> [paper.jar]
```

- Startet kurz einen normalen Paper-Server (ohne Cloud), lädt jeden vorhandenen Chunk einmal und speichert ihn neu. Nicht fertig generierte Chunks werden vorher entfernt, neue kommen nicht dazu.
- Ohne drittes Argument nimmt es die neueste `paper-*.jar` aus `run/cloud/software` (lädt der Controller beim ersten Start).
- Ergebnis: `<Zielordner>/<Name>` im klassischen Layout (`level.dat`, `region/`, `entities/`), das `/setup import`, `/bw setup import`, `/kt setup import` und `lobbyimport` übernehmen. Das Server-Log liegt daneben als `<Name>.convert.log`.
- Braucht Java 25 und `python3`. Läuft auf macOS und Linux, unter Windows nur in WSL (braucht `mkfifo`).

# BoardLog

**BoardLog** is a native Android app for tracking board game nights, managing matches offline, and generating player statistics, head-to-head rivalries, and group trophies.

> **Language notice:** The app user interface is currently available in **Italian only**.

## Features

- **Offline-first match log:** Stores games, players, matches, evenings, and optional notes in a local Room database.
- **Excel (`.xlsx`) import & export:**
  - Import an existing workbook (with a preview and optional backup prompt before overwriting local data).
  - Export matches (`Registro`) and summary metrics (`Statistiche`) to a new or existing `.xlsx` file.
- **Statistics & Leaderboards:**
  - Standard win rate (`xV / yG`) and player-count weighted win rate index (`vs expected`).
  - **Head-to-Head** comparison between any two players.
  - **Trophies:** `Cecchino`, `Sfigato`, `Sopra la Media`, `MVP`, `Sempre al Tavolo`, and per-game dominance badges (`🐐`), displayed directly next to player names on the leaderboard.
- **Game Nights (`Serate`):** Groups matches by evening code and highlights the evening's unique MVP (when there is no tie).
- **Catalog:** Manage games and players, customize each player's avatar color, and spot least-played games via *Scaffale da Rispolverare*.
- **In-app Updates:** Check for new GitHub Releases (`aikabox/BoardLog`), download the signed APK, and install it directly from Settings.

## Excel Schema

The `Registro` sheet uses 6 columns:

| `ID Partita` | `ID Serata` | `Gioco` | `Giocatore` | `Vittoria` | `Note` |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `P0001` | `S001` | `Agricola` | `Mario` | `SI` / `1` / `TRUE` | `Optional note` |

## Download & Updates

Download the latest signed APK from [GitHub Releases](https://github.com/aikabox/BoardLog/releases/latest), or check for updates inside the app via **Impostazioni → Aggiornamenti app**.

## Tech Stack

- Kotlin, Jetpack Compose, Material 3
- Room (with schema migrations) & Jetpack DataStore
- Lightweight native OOXML `.xlsx` reader/writer (`java.util.zip` + `SAXParserFactory`)

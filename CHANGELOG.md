# Changelog

## In lavorazione

### Fase 1 - nucleo (10 nov 2026, versione 0.1.0)
- Progetto ModDevGradle 2.0.148 per NeoForge 21.1.265, Java 21, mappature Parchment
  2024.11.17, Gradle Wrapper 9.5.1. `gradlew build` compila, esegue i test JUnit e
  produce `build/libs/farmsim_core-neoforge-1.21.1-0.1.0.jar`.
- Dipendenze: Serene Seasons obbligatoria; wd's Selling Bin, Farming for Blockheads
  e KubeJS facoltative. Senza Serene Seasons il gioco non parte e dice quale mod manca.
- `SeasonTracker`: legge la stagione dell'overworld da Serene Seasons ogni 20 tick
  (config `season.check_interval_ticks`) e lancia `FarmSeasonChangedEvent` sul bus
  NeoForge a ogni cambio di sottostagione, con stagione e sottostagione vecchie e nuove.
- Comando `/farmsim season` (operatori): stagione, sottostagione, giorno della
  stagione, giorni al prossimo cambio.
- `FarmSimAPI`: stagione attuale, prezzo base di un pezzo, prezzo di vendita di uno
  stack, moltiplicatore di saturazione (per ora sempre 1.0). Negli script KubeJS è
  disponibile come `FarmSim`.
- Prezzi base letti da wd's Selling Bin quando è installata; senza, i prezzi sono 0.
- Plugin dei mixin: i mixin di una mod facoltativa si applicano solo se la mod c'è.
  In questa fase non ci sono ancora mixin.
- Testi in italiano e in inglese.
- Test: 16 test JUnit, 3 GameTest su server dedicato di sviluppo.

### Fase 0 - ricerca e piano (10 nov 2026)
- `docs/RICERCA.md`: come funzionano Serene Seasons 10.1.0.9, wd's Selling Bin 1.6,
  Farming for Blockheads 21.1.14 e KubeJS 2101.7.2 nei punti che servono alla mod,
  verificato decompilando i jar di concept-dev; licenze delle mod.
- `docs/PIANO.md`: architettura, classi, formati dei dati, comandi, config, test e
  decisioni da approvare.
- Nessun codice.

# Rilascio di Farmers' Exchange

Checklist da ripetere a ogni versione. Accanto a ogni voce, l'esito per la 1.0.0
(13 nov 2026). Chi pubblica: G4l1le07; controlli tecnici fatti durante lo sviluppo.

## Prima del rilascio

- [x] **Versione** in `gradle.properties` (`mod_version=1.0.0`) e voce in `CHANGELOG.md`.
- [x] **Build pulita**: `./gradlew clean build` senza avvisi del compilatore; JUnit 99/99.
- [x] **Build riproducibile**: due `clean build` di fila danno lo stesso SHA-256 del jar.
- [x] **Contenuto del jar** (`farmers_exchange-neoforge-1.21.1-1.0.0.jar`): solo classi della
  mod, `neoforge.mods.toml` (versione, licenza MIT, logo, dipendenze), mixin, lingue,
  sprite del lucchetto, `kubejs.bindings.txt`, `LICENSE_farmers_exchange`. Niente test né
  datapack di prova.
- [x] **GameTest** (server dedicato di sviluppo): 30/30 con tutte le mod, 20/20 senza le
  mod facoltative.
- [x] **Senza Serene Seasons**: il server non parte e dice "Mod farmers_exchange requires
  sereneseasons 10.1 or above. Currently, sereneseasons is not installed".
- [x] **Server dedicato vero** (`./gradlew runServer`, EULA accettata solo in
  `runs/server`): avvio, comandi dalla console (RCON), `/season set`, arresto pulito; con
  e senza le mod facoltative. Nessun avviso o errore della mod.
- [x] **Client su un server dedicato** (due processi, rete vera,
  `./gradlew runClient -Pjoin=localhost:25565`): ingresso, data map e pacchetti della mod
  ricevuti, uscita pulita alla chiusura del server.
- [x] **Client senza la mod** sullo stesso server (`./gradlew runClientWithoutMod
  -Pjoin=localhost:25565`): entra e resta collegato, nessun avviso o errore sui due lati
  (verifica del 15 nov 2026).
- [x] **Pack completo** (concept-dev, con KubeJS): avvio, mondo aperto, tooltip del grano
  con la riga del prezzo, lista Mods con icona, versione, licenza e descrizione. Log
  senza righe nuove della mod rispetto all'avvio precedente.
- [x] **Code review** delle modifiche della versione.
- [x] **Documentazione**: `README.md`, `CHANGELOG.md`, `docs/PAGINA.md`,
  `docs/KUBEJS.md`, `LICENSE`.

## Rilascio

- [x] Commit e tag `v1.0.0` nel repository.
- [ ] Nel pack *Farming Simulator*: sostituire il jar della mod con
  `farmers_exchange-neoforge-1.21.1-1.0.0.jar` e aggiungere le righe di `docs/KUBEJS.md`
  (saturazione e stagioni: capitoli 1-2; licenze: capitolo 3).
- [ ] Su Modrinth e CurseForge (se si pubblica): testo, icona e immagini da
  `docs/PAGINA.md`; dipendenze Serene Seasons "required", le altre "optional".
- [ ] Prima di pubblicare: un sì esplicito dall'autore di Farming for Blockheads per il
  mixin sul suo mercato (licenza "All Rights Reserved", vedi `docs/RICERCA.md` cap. 6).

## Dopo il rilascio

- [ ] Primo avvio del pack con la 1.0.0: nel log "wd's Selling Bin found", "Farming for
  Blockheads found" e, con le righe di KubeJS, "Market licenses: 11 items need one of 3
  licenses"; nessun "Could not hook".
- [ ] `/exchange market minecraft:wheat`: prezzo base uguale a quello di Selling Bin, stagione
  giusta.
- [ ] Qualche vendita al Selling Bin: il prezzo scende; il giorno dopo risale.

## Quando tornare indietro

- Crash all'avvio o all'ingresso nel mondo.
- "Could not hook the sell method of wd's Selling Bin" o "Could not hook the market of
  Farming for Blockheads" con le versioni del pack.
- Prezzi sbagliati: vendite pagate 0, o prezzi che non risalgono.

Come: rimettere il jar della versione precedente. Il salvataggio del mercato
(`data/farmers_exchange_market.dat` nel mondo) ha lo stesso formato dalla 0.2.0, quindi il
mondo resta compatibile; le data map e le righe di KubeJS non cambiano.

# Rilascio di Farmers' Exchange

Checklist da ripetere a ogni versione. Accanto a ogni voce, l'esito per la 1.0.0 Beta
(25 nov 2026, dopo la rinomina e l'ultima code review). Chi pubblica: G4l1le07; controlli
tecnici fatti durante lo sviluppo.

## Prima del rilascio

- [x] **Versione** in `gradle.properties` (`mod_version=1.0.0`) e voce in `CHANGELOG.md`.
- [x] **Build pulita**: `./gradlew clean build` senza avvisi del compilatore; JUnit 130/130.
- [x] **Build riproducibile**: due `clean build --no-build-cache` di fila danno lo stesso jar,
  SHA-256 `ad125f47695d5e0ed344e4d4d6393e7852ab9efb4756267e60b928f3c0527d31`.
- [x] **Contenuto del jar** (`farmers_exchange-neoforge-1.21.1-1.0.0.jar`): solo classi della
  mod (tutte in `it/g4l1le07/farmersexchange`), `neoforge.mods.toml` (versione, licenza MIT,
  logo, dipendenze), mixin, lingua `en_us`, sprite del lucchetto, `kubejs.bindings.txt`,
  `LICENSE_farmers_exchange`. Niente test né datapack di prova, nessuna traccia del nome
  vecchio.
- [x] **GameTest** (server dedicato di sviluppo): 53/53 con tutte le mod, 25/25 senza le mod
  facoltative, 50/50 senza Vinery.
- [x] **Senza Serene Seasons**: il server non parte e dice "Mod farmers_exchange requires
  sereneseasons 10.1 or above. Currently, sereneseasons is not installed".
- [x] **Server dedicato vero** (`./gradlew runServer`, EULA accettata solo in
  `runs/server`): avvio, comandi `/exchange` via RCON, `/farmsim` sconosciuto, `/season set`,
  arresto pulito; con e senza le mod facoltative. Nessun errore della mod (gli avvisi sulle
  voci di età vengono dai dati di prova).
- [x] **Client su un server dedicato** (due processi, rete vera,
  `./gradlew runClient -Pjoin=localhost:25565`): ingresso e uscita puliti, con e senza le mod
  facoltative; scollegato pulito anche alla chiusura del server.
- [x] **Client senza la mod** sullo stesso server (`./gradlew runClientWithoutMod
  -Pjoin=localhost:25565`): entra e resta collegato, nessun avviso o errore sui due lati.
- [x] **Pack completo** (concept-dev, con KubeJS, copia del mondo, sostituzioni di
  `KUBEJS.md` applicate agli script): data map, prezzi, cassa, mercato, licenze, banca, cambio
  di stagione senza `/reload`, tooltip con e senza Shift, lista Mods con icona, versione,
  licenza e descrizione. Log: nessun avviso nuovo della mod; l'unica riga nuova dovuta alla
  rinomina è "farmsim_core (version 1.0.0 -> MISSING)" alla prima apertura di un mondo.
- [x] **Code review** delle modifiche della versione (esito in `CHANGELOG.md`, 25 nov).
- [x] **Documentazione**: `README.md`, `CHANGELOG.md`, `docs/PAGINA.md` con gli screen nuovi,
  `docs/KUBEJS.md`, `LICENSE`.

## Rilascio

- [x] Commit e tag `v1.0.0` nel repository.
- [ ] Nel pack: le righe di `docs/KUBEJS.md`, sezione "Rinomina", e il jar nuovo al posto di
  quello vecchio.
- [ ] Un sì esplicito dall'autore di Farming for Blockheads per i mixin sul suo mercato
  (licenza "All Rights Reserved", vedi `docs/RICERCA.md` cap. 6). La domanda è pronta in
  `docs/ISSUE-FFB.md`, inviata il 28 nov 2026 (issue #267 di FFB). **Senza, non si pubblica.**
- [ ] Controllare che il nome e lo slug siano liberi sui due siti.
- [ ] Su Modrinth e CurseForge, canale **Beta**: testo, icona e immagini da `docs/PAGINA.md`;
  dipendenze Serene Seasons "required", le altre "optional".

## Dopo il rilascio

- [ ] Primo avvio del pack con il jar nuovo: nel log "wd's Selling Bin found", "Farming for
  Blockheads found", "Numismatics found" e, con le righe di KubeJS, "Market licenses: 11 items
  need one of 3 licenses"; "Out-of-season growth guard: 7/7 hooks active"; nessun "Could not hook".
- [ ] `/exchange market minecraft:wheat`: prezzo base e stagione giusti.
- [ ] Qualche vendita al Selling Bin: il prezzo scende; il giorno dopo risale.

## Quando tornare indietro

- Crash all'avvio o all'ingresso nel mondo.
- "Could not hook the sell method of wd's Selling Bin" o "Could not hook the market of
  Farming for Blockheads" con le versioni del pack.
- Prezzi sbagliati: vendite pagate 0, o prezzi che non risalgono.
- Monete sbagliate al mercato: si può spegnere la sola banca con
  `market.pay_from_bank = false`.
- Colture che non crescono quando dovrebbero (di stagione o sotto serra): si spegne la sola
  regola con `season.out_of_season_growth_guard = false`.

Come: rimettere il jar della versione precedente. Il salvataggio del mercato è
`data/farmers_exchange_market.dat` nel mondo; prima della rinomina del 25 nov 2026 era
`data/farmsim_core_market.dat`, e i due non si parlano.

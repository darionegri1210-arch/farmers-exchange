# Diario di sviluppo

## 10 nov 2026 - fase 0: ricerca

Strumenti:
- JDK 21.0.12 già installato (`C:\Program Files\Java\jdk-21.0.12`), Git 2.55.
- Vineflower 1.11.1 scaricato da Maven Central in una cartella temporanea, SHA-1
  uguale a quello pubblicato (`77767cdb...`). Non fa parte del progetto.
- Decompilati i jar di `concept-dev/minecraft/mods`: Serene Seasons, GlitchCore,
  Selling Bin, Farming for Blockheads, KubeJS, Balm. Da NeoForge 21.1.265 solo il
  caricatore delle data map.

Scoperte che cambiano il progetto (dettagli in `RICERCA.md`):
- Selling Bin vende in un solo metodo, `SellingBinBlockEntity.sell(boolean)`, e
  calcola il valore una volta per chiamata: il prezzo per pezzo richiede un mixin nel
  ciclo. I processors esistono e sono registrabili ma non bastano.
- Selling Bin mostra già il prezzo nel tooltip (con Shift, o sempre da config).
- L'evento di cambio stagione di Serene Seasons è sul bus di GlitchCore, non su
  quello di NeoForge, e tiene lo stato precedente in una mappa statica mai svuotata.
- KubeJS legge `kubejs.bindings.txt` da ogni jar: un binding globale senza dipendere
  da KubeJS. Gli stage sono i tag del giocatore (`player.getTags()`).
- NeoForge 21.1.265 contiene MixinExtras 0.5.5.
- Farming for Blockheads non ha eventi né API per filtrare gli articoli per giocatore.

Non verificato:
- Versione di Parchment per 1.21.1 (il Maven reindirizza; la fisso nella fase 1).
- Se tiny-multiblock-lib è scaricabile da Modrinth per la compilazione (fase 2).
- Che l'ordine delle voci in una data map sia quello del file (test nella fase 2).
- Niente è stato provato in gioco: in questa fase non c'è codice.

Istanza `concept`: non toccata. Cartella del pack `farming-simulator`: solo letta.
Istanza `concept-dev`: solo letta (jar, config, script).

## 10 nov 2026 - fase 1: nucleo

Piano approvato dall'utente con tutte le scelte raccomandate.

### Progetto
- Base: modello ufficiale `NeoForgeMDKs/MDK-1.21.1-ModDevGradle` (letti `build.gradle`,
  `gradle.properties`, `neoforge.mods.toml`). Da lì: ModDevGradle 2.0.148, Parchment
  2024.11.17 per 1.21.1, NeoForge 21.1.265.
- Gradle Wrapper generato con il Gradle 9.5.1 già presente in `~/.gradle` (il modello
  usa 9.2.1; con 9.5.1 funziona tutto, nessun avviso).
- Dipendenze di compilazione dal Maven di Modrinth: Serene Seasons `pHEgQQUE`,
  Selling Bin `e5VBKVsh`; GlitchCore `S2TfWrZR` solo a runtime in sviluppo. Per
  compilare contro `sereneseasons.api.season` GlitchCore non serve.
- Source set separato `gametest`: fa parte della mod in sviluppo, non entra nel jar.
  Contiene anche un piccolo datapack di prova (grano = 25 nella data map di Selling Bin).
- Interruttori per provare l'avvio senza le altre mod:
  `gradlew runGameTestServer -Pwith_optional_mods=false` e `-Pwith_serene_seasons=false`.

### Comandi
- `gradlew build`: compila, test JUnit, compila i GameTest, produce il jar.
- `gradlew runGameTestServer`: server dedicato di sviluppo con Serene Seasons e
  Selling Bin veri, esegue i GameTest ed esce.

### Scelte fatte scrivendo il codice
- Plugin dei mixin nel pacchetto `bootstrap`, non in `mixin`: Mixin rifiuta di
  caricare classi normali da un pacchetto di mixin, e la classe di supporto
  `OptionalModMixins` viene caricata dopo che il pacchetto è registrato.
- `FarmSimAPI.getSeasonName()` in più rispetto al piano: restituisce `SPRING`,
  `SUMMER`, `AUTUMN`, `WINTER`, gli stessi testi di `FS_STAGIONI` in `fs_tabella.js`.
- `FarmSimAPI.isSeasonKnown()`: falso nei menu e mentre i dati si caricano prima che
  il mondo parta (il caso in cui `fs_stagione.js` oggi usa la primavera di riserva).
- Sul client senza server integrato la stagione si legge dal livello del giocatore,
  tramite un gancio installato dalla classe client (`ClientLevelAccess`).
- Dopo la code review: se una fonte di prezzo lancia un'eccezione (codice di un'altra
  mod), il prezzo vale 0 e l'errore va nel log una volta sola, invece di far crashare
  chi ha chiesto il prezzo.

### Test in sviluppo
- JUnit: 16 test (calendario, sottostagioni, associazione mixin → mod), tutti passati.
- GameTest, server dedicato con Serene Seasons + Selling Bin: 3 su 3 passati.
  - cambio di stagione con `/season set`: il tracker lo vede, parte un solo evento con
    i valori giusti, l'API risponde con la stagione nuova; rimettere la stessa
    sottostagione non fa partire niente;
  - `/farmsim season`: rifiutato senza permessi, accettato con livello 2, tradotto
    anche sul server dedicato;
  - prezzo del grano letto da Selling Bin (25), 16 pezzi = 400, diamante 0.
- GameTest senza Selling Bin (`-Pwith_optional_mods=false`): 3 su 3 passati, prezzi 0.
  Unico avviso in più: NeoForge segnala la data map di prova di Selling Bin, che in
  quel caso non ha una mod che la legga. Viene dai dati di prova, non dal jar.
- Senza Serene Seasons (`-Pwith_serene_seasons=false`): il server non parte, messaggio
  "Mod farmsim_core requires sereneseasons 10.1 or above. Currently, sereneseasons is
  not installed".
- Nei log di sviluppo nessun avviso o errore di farmsim_core. Gli altri vengono da
  Selling Bin (datapack integrati tutti attivi nel server di prova), dalle refmap
  mancanti delle altre mod in sviluppo e da Minecraft.

### Prova in concept-dev (pack completo, client)
Jar copiato in `mods/`, tre script KubeJS temporanei (`zz_test_farmsim*.js`), avvio da
Prism con `--launch concept-dev --world "New World"`, `pauseOnLostFocus:false` durante
la prova. Script tolti e opzione rimessa a `true` alla fine.

Risultati:
- KubeJS: "Added bindings for script type STARTUP/CLIENT/SERVER from mod
  'farmsim_core': [FarmSim]". Negli script `typeof FarmSim` = `function`.
- All'avvio del mondo: "Season at server start: MID_SPRING".
- Primavera: grano 38, patate 25, limone 400, diamante 0. Uguali a
  `Currency.calculateValueFromSingleStack` di Selling Bin. 16 grano = 608.
- `/farmsim season` dalla console: "Season: Spring (Mid Spring), day 7 of 18. The
  season changes in 12 days." (cycleTicks 147865, giusto).
- `/season set early_summer`: evento `MID_SPRING -> EARLY_SUMMER`, cambio di stagione
  vero, ricevuto da uno script con `NativeEvents.onEvent`. Dopo il `/reload` automatico
  del pack: grano 25, patate 38. L'API segue i prezzi stagionali di KubeJS.
- Ritorno alla stagione originale (rimesso il valore esatto di `seasonCycleTicks`):
  secondo evento, prezzi di nuovo 38 e 25.
- Client: `FarmSim.getSeasonName()` = `SPRING`, prezzo del grano 38.
- Confronto degli avvisi e degli errori con il log dell'avvio precedente (senza la
  mod): 380 righe distinte in entrambi, nessuna nuova.
- Creato `config/farmsim_core-server.toml`.

Problema incontrato, non della mod:
- Per chiudere il gioco lo script chiamava `Client.stop()` subito dopo il salvataggio.
  Il gioco ha salvato tutto ("All dimensions are saved") e poi si è bloccato.
  Thread dump: il thread di rendering gira in
  `xaero.map.MapProcessor.waitForLoadingToFinish`, il thread del server aspetta un
  lock in `xaero.map.file.worldsave.WorldDataHandler.onServerWorldUnload`. È un
  blocco dentro Xaero's World Map 1.47.0; nel dump non c'è nessuna classe di
  farmsim_core. Processo terminato a mano dopo il salvataggio.
- Per le prossime prove: niente `Client.stop()`; salvare con
  `server.saveEverything(false, true, true)` e poi chiudere il processo.
- L'orologio delle stagioni del mondo di prova è rimasto indietro di circa 300 tick
  (15 secondi) per via del cambio e del ripristino.

Da sapere:
- La prova in concept-dev è stata fatta con il jar prima della correzione della code
  review (il `try/catch` in `PriceSources`). Dopo la correzione ho rifatto build, test
  JUnit e GameTest; in `mods/` c'è il jar definitivo. Il gioco con quel jar non l'ho riavviato.
- `server.log` di KubeJS viene riscritto a ogni `/reload`: le righe di una prova lunga
  vanno lette in `logs/latest.log`.
- Finché non c'è `/farmsim market` (fase 2), un giocatore senza permessi vede
  `/farmsim` tra i comandi ma non ha rami da usare.
- `license="MIT"` nel `neoforge.mods.toml` è provvisoria: la licenza si conferma nella
  fase 5, quando aggiungo anche il file `LICENSE`.
- NeoForge minimo dichiarato: 21.1.265, quello con cui compilo. Se vuoi un intervallo
  più largo va provato su una versione più vecchia (fase 5).

Non verificato:
- Client collegato a un server remoto (stagione letta dal livello del giocatore): il
  codice c'è, la prova richiede due processi.
- Il plugin dei mixin in gioco: senza mixin non viene interrogato. Lo prova la fase 2.
- Processors di Selling Bin che vogliono un mondo (per esempio l'età del vino): l'API
  chiede il prezzo senza cassa e senza giocatore, come fa lo slot di Selling Bin.

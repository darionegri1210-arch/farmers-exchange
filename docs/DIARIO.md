# Diario di sviluppo

> Documento storico: fino al 25 nov 2026 la mod si chiamava FarmSim Core (`farmsim_core`,
> `/farmsim`, `FarmSim`, `it.g4l1le07.farmsim`). Oggi è Farmers' Exchange
> (`farmers_exchange`, `/exchange`, `FarmersExchange`, `it.g4l1le07.farmersexchange`). I nomi
> di allora sono rimasti nel testo.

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

## 11-12 nov 2026 - fase 2: saturazione del mercato

### Verificato prima di scrivere
- tiny-multiblock-lib, la libreria dentro Selling Bin da cui `SellingBinBlockEntity`
  eredita: su Modrinth, MIT, versione 4.0.0 = `CuC8L52b`. Serve solo per compilare.
- NeoForge `AdvancedDataMapType` + `DataMapValueMerger`: il merger riceve le due voci e la
  loro origine (item o tag). Dopo un'unione il caricatore tiene solo l'origine della
  seconda voce, quindi la voce unita deve ricordarsi da sola se contiene una voce di item.
- `SavedData.Factory` accetta `DataFixTypes` null (aggiunta di NeoForge).
- Rete: `PayloadRegistrar.optional().playToClient(...)`; `hasChannel` sul collegamento
  del giocatore dice se il client ha la mod.
- tiny-multiblock-lib: piazzando il blocco centrale della cassa con `setBlock` la
  seconda metà si piazza da sola (`onPlace` → `place`).
- MixinExtras 0.5.5 è dentro NeoForge 21.1.265 ed è sul classpath di compilazione.
  `@WrapOperation` accetta qualunque accesso a campo, scritture comprese
  (`FieldAccessOperation.validate`: basta un `FieldInsnNode`).

### Strategia di test
Skill `testing-strategy` prima dei test: `docs/TEST.md` (unità per i conti, GameTest per
i collegamenti, gioco vero per confermare; cosa resta scoperto).

### Scritto
- Java puro: `SaturationParams`, `SaturationModel` (curva, recupero, inverso, giorni,
  somma in forma chiusa), `MarketState` (volume e riporto dei decimali per mercato),
  `SyncTracker` (cosa mandare ai client e quando).
- Minecraft: data map `farmsim_core:saturation` (`SaturationEntry`, `FarmSimDataMaps`),
  `MarketDirectory` (item → mercato, gruppi), `MarketSavedData`, `MarketManager`
  (vendita, preventivo, orologio, invii), pacchetto `MarketSyncPayload` + `SyncedMarket`
  lato client, config `saturation.*`, comandi `/farmsim market ...`, API.
- Selling Bin: mixin `@WrapOperation` sulla scrittura di `storedValue` in `sell(boolean)`
  (`SellingBinBlockEntityMixin` → `SellingBinHooks`). Il plugin dei mixin controlla prima
  la forma di `sell()` (una sola scrittura del campo): se non torna, il mixin resta fuori
  (`HookStatus` = UNSUPPORTED), errore chiaro nel log, avviso nel comando, nessun crash.

### Code review (skill code-review): trovati e corretti
1. **Grave.** Un mercato veniva dimenticato appena il prezzo tornava al 99,5%. Con la
   soglia 384 bastano meno di 4 pezzi venduti tra due passi di recupero (1000 tick) per
   restare sotto quel limite: una fattoria lenta con auto-vendita avrebbe venduto per
   sempre a prezzo pieno. Ora il mercato si dimentica solo con meno di 0,01 pezzi; ai
   giocatori e nei comandi sparisce comunque al 99,5%. Test: 3 pezzi ogni 1000 tick per
   30 giorni portano il prezzo all'80%.
2. Avevo usato `@Redirect` invece del `@WrapOperation` del piano. Con `@Redirect` due
   mod che toccano la stessa riga si scontrano; con `@WrapOperation` si annidano.
3. Una voce per item sostituiva tutta la voce del tag. Ora le voci si uniscono campo per
   campo, come nell'esempio del piano (D2).
4. Un preventivo dall'API con un conteggio assurdo (2 miliardi di pezzi) avrebbe bloccato
   il server per secondi. Ora vendita e preventivo usano la stessa funzione: pezzo per
   pezzo fino a 4096, poi il resto della curva in forma chiusa.
5. Comandi: i due pomodori comparivano come "Tomato, Tomato"; i numeri avevano sempre il
   punto; mancava un confronto diretto con "vendi tutto". Ora i nomi uguali si mostrano
   una volta con le mod, i numeri seguono la lingua del giocatore (il client la manda al
   server), e c'è la riga "Uno stack da 64 adesso rende: ...".
6. Mancava un test del pacchetto di rete e del lato client: nuovo `NetworkGameTests`.

### Debug: aggancio "NOT_APPLIED" dopo il passaggio a `@WrapOperation`
- Sintomo: i GameTest di vendita passavano (prezzi saturati), ma lo stato dell'aggancio
  restava NOT_APPLIED. Il controllo in `postApply` cercava in `sell()` una chiamata al
  gestore.
- Classe trasformata esportata con `-Dmixin.debug.export=true` e letta con `javap`:
  `sell(boolean)` chiama `wrapOperation$zzk000$farmsim_core$farmsim$applySaturation`, ed
  è stato generato `mixinextras$bridge$storedValue$36`.
- Causa: MixinExtras inserisce i `@WrapOperation` in una fase tardiva
  (`LateApplyingInjectorInfo`, `LateInjectionApplicatorExtension`), dopo il `postApply`
  della configurazione dei mixin, così più wrap della stessa operazione si annidano.
- Correzione: prima di applicare resta il controllo della forma; dopo, solo "gestore
  unito alla classe" (READY); la prima vendita che passa dall'aggancio lo conferma
  (APPLIED). GameTest: READY prima della vendita, APPLIED dopo.
- Prova di mutazione (aggancio che paga sempre il prezzo base): falliscono 4 GameTest su 17.

### Test finali
- JUnit: 77 su 77.
- GameTest con Serene Seasons e Selling Bin: 17 su 17. Senza Selling Bin: 12 su 12.

### Prova in concept-dev
Due giri con uno script temporaneo (`zz_test_farmsim*.js`, tolti alla fine): l'11 nov con
il jar prima della review, il 12 nov con il jar finale. Lo script genera la data map dei
parametri con il codice di `docs/KUBEJS.md` (45 prodotti). Risultati del secondo giro,
mondo in primavera:
- aggancio READY all'avvio, APPLIED dopo la prima vendita;
- grano (soglia 384), "vendi uno" tre volte: 38, 37, 38 (il riporto dei decimali alterna);
  "vendi tutto" sui 61 rimasti: 2229 invece di 2318. Ogni vendita uguale al preventivo
  dell'API;
- `/farmsim market minecraft:wheat` prima del secondo stack: "A stack of 64 now pays:
  21.91 Spur"; secondo stack venduto: 2191. Combacia;
- limoni (premium, soglia 128), 32 pezzi: 12132 invece di 12800 (90%);
- 64 pomodori di Farmer's Delight: il mercato `@pomodori` scende anche per quelli di
  Farm & Charm; il comando li mostra come "Tomato ([Let's Do] Farm & Charm, Farmer's
  Delight)";
- diamanti non venduti; la cassa paga in monete (3 cog in uscita, 2010 tenuti);
- tramoggia + auto-vendita, 16 patate: 396, uguale al preventivo;
- client: dopo l'intervallo di invio stessi valori del server (in float);
- client svuotato a mano, poi `/reload`: i 5 prodotti tornano col reinvio completo; i
  volumi sul server sono invariati;
- un giorno (`time add 24000`): grano da 128 a 95,5 pezzi, da 87,5% a 90%; client uguale;
- `market reset all`: 4 mercati; sul client tutto a 1;
- ora del giorno e stagione rimesse com'erano a fine prova.

Log: nessun avviso o errore nomina farmsim_core. Rispetto all'avvio precedente:
- primo giro: "The following mods have version differences ... farmsim_core (version
  0.1.0 -> 0.2.0)", messaggio di NeoForge alla prima apertura del mondo dopo
  l'aggiornamento; al giro dopo non c'è più;
- secondo giro: due righe dovute al `/reload` della prova, l'avviso noto di Bountiful sul
  decreto `fs_agricoltore` (c'è già all'avvio) e "Can't keep up! ... 17727 ms".

### Problemi incontrati (della prova, non della mod)
- Primo giro: lo script leggeva il client subito dopo le vendite, prima dell'intervallo di
  invio (5 s), e vedeva valori vecchi. Nel secondo giro aspetta 7 secondi.
- Secondo giro: Prism non era aperto, `prismlauncher.exe --launch` l'ha avviato e il
  comando è rimasto in attesa della sua chiusura, quindi il controllo della prova non è
  partito. La prova è finita in 3 minuti (alle 15:48); il gioco è rimasto aperto e fermo
  nel mondo per circa 50 minuti, finché l'utente ha chiesto. Il mondo di prova è avanzato
  di circa 3 giorni di gioco (resta a metà primavera). Per le prossime prove: avviare
  Prism staccato dal comando.
- Il gioco si è chiuso normalmente (chiusura della finestra), senza il blocco di Xaero's
  World Map visto nella fase 1.

### Osservazione sul pack (non della mod)
- Il `/reload` di KubeJS blocca il thread del server per circa 17,7 s: subito dopo il log
  dice "Can't keep up! ... Running 17727ms or 354 ticks behind". L'8 nov il diario del pack
  diceva che durante il reload il server continua a girare: alla fine non è così. Succede
  a ogni cambio di stagione (`fs_stagione.js` lancia `/reload`).

### Da sapere
- I parametri per fascia non sono nel pack: le righe da aggiungere sono in
  `docs/KUBEJS.md`. Senza, tutti i prodotti usano i valori di riserva (soglia 256,
  minimo 50%, recupero 25%).
- `/farmsim market <item>` mostra la stagione attuale, non "di stagione / fuori stagione"
  per il prodotto: quel dato arriva nella fase 3 (data map `seasons`, piano 9d).
- Sul client `getSellPrice` di uno stack è il prezzo unitario × quantità (il client non
  conosce volume e curva): esatto solo sul server. I tooltip della fase 3 mostrano il
  prezzo per unità.
- Un mercato tornato sopra il 99,5% sparisce dai comandi e dai pacchetti ma resta nel
  salvataggio finché il volume non scende sotto 0,01 pezzi (circa 40 giorni di gioco per
  1000 pezzi). `/farmsim market reset all` conta anche questi residui.
- La vendita vera usa il valore calcolato dalla cassa; preventivi e comandi chiedono il
  valore senza cassa e senza giocatore. Differirebbero solo con processors che dipendono
  dal mondo (età del vino); nel pack non ce ne sono.

### Non verificato
- I pulsanti veri della cassa cliccati da un giocatore: lo script chiama gli stessi
  metodi dei pulsanti (`sell(false)`, `sell(true)`, auto-vendita). Prova a mano dell'utente.
- Client collegato a un server remoto (due processi).
- Server dedicato vero con tutto il pack (solo il server dedicato di sviluppo dei GameTest).

## 12 nov 2026 - fase 3: prezzo nei tooltip

### Verificato prima di scrivere
- NeoForge `ItemTooltipEvent`: stack, lista delle righe (modificabile), flag, giocatore
  (può essere null), contesto. Parte da `EventHooks.onItemTooltip`, sul bus del gioco.
- Selling Bin aggiunge la sua riga in `SBTooltipEvents` (`@EventBusSubscriber`, solo client),
  all'indice 1, solo con Shift o con `always_show_selling_bin_price`.
- FML registra una classe `@EventBusSubscriber` che ha solo listener del bus del gioco con
  `register(classe)` (`AutomaticEventSubscriber`); il bus tiene i listener per oggetto
  registrato e `unregister(classe)` li toglie tutti (`EventBus` del bus 8.0.5). Quindi la
  riga di Selling Bin si toglie senza mixin e senza confrontare stringhe.
- Data map ai client (`NeoForgeEventHandler.onDpSync`): mandate all'ingresso e dopo ogni
  `/reload`, solo se hanno un codec di rete e il client le conosce; non sulle connessioni in
  memoria (singleplayer: il client legge il registro del server). Sul client arriva
  `DataMapsUpdatedEvent` con causa `CLIENT_SYNC`.
- `LanguageManager.getSelected()` dà il codice della lingua del client (`en_us`, `it_it`).
- Serene Seasons mostra "Fertile Seasons" quando l'id dell'oggetto sta nella sua tabella
  `seedSeasons`, riempita dai tag item `sereneseasons:*_crops` e anche dai tag blocco con lo
  stesso id (per questo l'oggetto grano mostra le stagioni della pianta di grano).

### Scelte (dal piano approvato) e motivi
- Una riga sempre visibile, dettagli con Shift: il prezzo che cala è il cuore del pack, il
  giocatore deve vederlo senza tasti; una sola riga non ingombra. Config client `SHIFT` per
  chi vuole tooltip puliti. Si cambia anche dal gioco (Mods → FarmSim Core → Config).
- La riga di Selling Bin sparisce: mostrava il prezzo senza saturazione.
- "Di stagione / fuori stagione" dalla data map `farmsim_core:seasons`, generata da KubeJS
  dalla tabella (righe in `docs/KUBEJS.md`).
- Anche la data map `saturation` va ai client: con parametri e moltiplicatore il client
  ricava il volume (la curva si inverte) e da lì prezzo dello stack e giorni al recupero,
  senza pacchetti nuovi.

### Scritto
- Comune (nessun tipo solo client, quindi provabile dai GameTest): `PriceInfo`,
  `PriceLines`, `PriceFormat`, `ClientMarket`, `MarketNames`, `SeasonsEntry`.
- Client: `PriceTooltip` (gestore dell'evento), `FarmSimClientConfig`, registrazione in
  `FarmSimClient`, `SellingBinTooltipReplacement` (in `FMLClientSetupEvent`).
- `MarketState.sale(...)`: la stessa aritmetica per vendite, preventivi e tooltip.

### Problemi trovati scrivendo e con la review
- Avevo messo il codec delle stagioni nell'enum pubblico `FarmSeason`: l'API sarebbe
  dipesa dalle librerie di Mojang e i test JUnit in Java puro non sarebbero più partiti.
  Spostato in `SeasonsEntry`.
- Il nuovo controllo d'isolamento ha segnalato `FarmSimMixinPlugin`, che contiene il nome
  della classe della cassa come stringa (da cercare nel bytecode). Le stringhe non caricano
  classi: il controllo ora le distingue dai riferimenti veri, e una prova verifica che veda
  davvero i riferimenti.
- Review: (1) un'eccezione nel gestore del tooltip, per esempio da un'altra mod, avrebbe
  fatto crashare il client al passaggio del mouse: ora l'errore va nel log una volta e la
  riga salta; (2) un client con la mod su un server con Selling Bin ma senza FarmSim Core
  avrebbe mostrato uno stack saturato: la saturazione conta sul client solo se il server ha
  mandato la sua config (`saturationActive`); (3) elenco dei nomi delle stagioni scritto
  due volte; (4) regola del test d'isolamento scritta due volte.
- Dopo la prima prova in gioco: con Shift la riga "Cresce in" ripeteva il "Fertile Seasons"
  di Serene Seasons su grano, patate e carote. Ora non compare per gli oggetti che Serene
  Seasons elenca già (stessa regola sua, letta dai tag per nome).

### Test
- JUnit: 91 su 91 (nuovi: `PriceInfoTest`, `ClassIsolationTest`, vendita da uno stato
  qualsiasi, nomi delle stagioni).
- GameTest: 25 su 25 con Selling Bin, 20 su 20 senza.
- Server dedicato: il server dei GameTest parte con il target `forgeserverdev` (server
  dedicato) e crea solo la config server: la parte client non viene caricata. Il controllo
  d'isolamento garantisce che nessuna classe comune nomini classi solo client.

### Prova in concept-dev (primo giro, jar 0.3.0 prima dell'ultima modifica)
Script temporaneo: data map generate come in `docs/KUBEJS.md`, vendite con l'API (128
grano, 64 pomodori di Farmer's Delight, 96 limoni), tooltip veri chiesti al client con
`getTooltipLines`, dettagli con Shift costruiti come fa il tooltip. Opzione
`always_show_selling_bin_price` di Selling Bin accesa per la prova (poi rimessa a false).
- Log: "Item tooltips: the price line of wd's Selling Bin is replaced by the FarmSim Core one".
- Grano (fuori stagione in primavera, saturo): "Sells for 0.33 Spur each · out of season ·
  market saturated -13%"; una sola riga di prezzo, nessuna riga di Selling Bin. Con Shift:
  prezzo pieno 0.38, "These 64 pieces: 20.76 Spur" (il server dice 2076: uguale), stagioni,
  "Back to 95% in 4 days".
- Pomodori: "-10%", con Shift "Market shared with: Tomato ([Let's Do] Farm & Charm)".
- Limoni (di stagione): "Sells for 3.14 Spur each · in season · market saturated -21%".
- Patate e carote: "in season", nessun calo. Diamante e monete: nessuna riga.
- Controprova: rimesso a mano il listener di Selling Bin, la sua riga "0.38 Spurs (1.52
  Sprockets)" ricompare sopra la nostra; tolto di nuovo, sparisce.
- Dopo l'azzeramento: niente "mercato saturo"; client senza prodotti saturi.
- `/farmsim market minecraft:wheat`: "Season: Spring, out of season (grows in Summer,
  Autumn)"; patate: "Season: Spring, in season".
- Creato `config/farmsim_core-client.toml` (`mode = "ALWAYS"`).
- Log: nessun avviso o errore della mod; unica riga nuova "version differences 0.2.0 ->
  0.3.0" (aggiornamento della mod sul mondo).

### Problema incontrato (non della mod)
- Il primo avvio non partiva: Prism mostrava la finestra "Poca memoria libera" e aspettava
  un clic. Prism assegna 4 GB a Minecraft (`MaxMemAlloc=4096`) e avvisa quando la RAM libera
  è meno di quella; con il demone di Gradle delle build ne restavano 3,5 GB. Fermato il
  demone (`gradlew --stop`), l'avvio è partito. Il controllo della prova aspettava il log e
  ha atteso a vuoto 8 minuti; Prism chiuso, nessun gioco era partito.
- Per le prove automatiche: avviare Prism staccato (`Start-Process`), fermare prima i demoni
  di Gradle, controllare dopo 20 secondi che il gioco sia partito e che la finestra di Prism
  non sia "Poca memoria libera".

### Prova in concept-dev (secondo giro, jar finale)
Stesso script, con i dettagli costruiti come fa ora il tooltip.
- Tutte le righe come al primo giro.
- Con Shift, grano, patate e carote non hanno più "Grows in" (Serene Seasons mostra già
  "Fertile Seasons"); pomodori e limoni sì ("Grows in: Summer"; "Spring, Summer, Autumn").
- Controprova con il listener di Selling Bin di nuovo riuscita.
- Log: rispetto all'avvio precedente nessuna riga nuova di avviso o errore (anche "version
  differences" non c'è più: il mondo era già stato salvato con la 0.3.0). Gioco chiuso
  normalmente, mondo salvato.
- Alla fine: script tolti, opzione di Selling Bin rimessa a `false`, `pauseOnLostFocus`
  rimesso a `true`.

### Non verificato
- L'aspetto a schermo (colori, Shift premuto davvero, lingua italiana): prova a mano.
  I testi italiani ci sono tutti (stesse chiavi dell'inglese) ma non li ho visti in gioco.
- Server dedicato vero (`gradlew runServer`): per avviarlo bisogna accettare l'EULA di
  Minecraft nel file `eula.txt` del server di sviluppo; non l'ho fatto senza il permesso
  dell'utente. Il server dei GameTest è dedicato e non lo richiede.
- Client collegato a un server remoto (due processi): la ricezione di pacchetti e data map
  è provata in singleplayer e nei GameTest.

## 12 nov 2026 - fase 4: licenze sul mercato di Farming for Blockheads

### Verificato prima di scrivere
- FFB 21.1.14 (decompilato con Vineflower): l'acquisto è prendere l'articolo dal cestino
  (`MarketBasketSlot`, slot 1). `mayPickup` chiede `MarketMenu.isReadyToBuy()`; anche
  `quickMoveStack(..., 1)` lo chiede. In `AbstractContainerMenu.doClick` di Minecraft
  clic, Shift+clic, tasti numerici, Q e doppio clic passano tutti da `mayPickup`. Quindi
  un solo punto da agganciare, sul server.
- La scelta di un'offerta arriva al server con `MarketPutInBasketMessage` →
  `selectMarketEntry`, che mette l'articolo nel cestino e sposta una moneta nel
  pagamento (con Shift fino a 64). Il campo `player` del menu è privato.
- La schermata del mercato disegna il suo segno "non acquistabile" quando c'è un'offerta
  scelta e `isReadyToBuy()` è falso sul client.
- NeoForge: `ContainerScreenEvent.Render.Foreground` arriva dopo slot ed etichette, con la
  posa già spostata sull'angolo della finestra; gli oggetti negli slot stanno fino a z 300
  (100 dello slot + 200 del numero), l'oggetto in mano da z 382. `fill()` disegna subito e
  spegne la trasparenza. `getSlotUnderMouse()` è pubblico. `PlayerContainerEvent.Open`
  parte dal server dopo il pacchetto che apre la schermata.
- MixinExtras 0.5.5: `@ModifyReturnValue` non è un iniettore "tardivo" (lo sono
  `@WrapOperation` e simili), quindi nel `postApply` del plugin la chiamata c'è già.
- Gli stage di KubeJS sono tag del giocatore (`player.getTags()`), già visto nella fase 0.

### Scelte (confermate dall'utente) e motivi
- Formato: una voce per oggetto (o per tag) nella data map `farmsim_core:market_license`,
  con `stage` e `name`. La licenza segue l'oggetto in qualunque offerta.
- Clic su un'offerta bloccata: si vede, si seleziona, mostra il prezzo, ma l'articolo non
  si prende. Un solo mixin, sul valore di ritorno di `isReadyToBuy()`, che gira sui due
  lati: il server decide, il client fa lo stesso conto per non mostrare acquisti che il
  server annullerebbe.
- Il client sa quali licenze ha il giocatore da un pacchetto (`license_sync`) mandato
  all'apertura del mercato, e di nuovo entro un secondo se cambiano col mercato aperto.
  Non usa i tag sincronizzati da KubeJS: così funziona anche senza KubeJS (`/tag`).
- Se FFB cambia: il plugin controlla metodo, campo `player` e `getSelectedRecipe` prima di
  applicare il mixin; se mancano il gioco parte, errore nel log e avviso in
  `/farmsim market`. Stessa regola già approvata per Selling Bin.

### Scritto
- Comune: `MarketLicense` (codec), data map in `FarmSimDataMaps`, `MarketLicenses`
  (chi può comprare cosa, senza nominare FFB), `LicenseSyncPayload`, `SyncedLicenses`.
- `compat/ffb`: `FfbCompat` (pacchetto all'apertura, nuovo invio se le licenze cambiano,
  controllo dell'aggancio all'avvio, riga nel log dopo ogni `/reload`), `FfbMarketHooks`.
- `mixin/ffb/MarketMenuMixin`; nel plugin un secondo tipo di aggancio (`ReturnValueHook`).
- `compat/ffb/client/MarketLockOverlay`: velo e lucchetto 8x8 (sprite nuovo) sulle offerte
  bloccate, riga "Serve la licenza: ..." nel tooltip dell'offerta e del cestino.

### Problemi trovati scrivendo e con la review
- Un client passato da un server con la mod a uno senza poteva tenere la data map vecchia
  e mostrare lucchetti che quel server non applica: ora il client mostra lucchetti solo
  se il server gli ha mandato le licenze.
- Review: (1) `FfbMarketHooks` nominava la classe delle offerte di FFB e intercettava solo
  le `RuntimeException`: con una FFB che la rinomina, ogni controllo avrebbe lanciato un
  errore non gestito. Ora legge le offerte come ricette di Minecraft e, se qualcosa non
  torna, rifiuta l'acquisto e lo scrive nel log una volta; (2) i lucchetti sul client:
  stessa protezione, in caso di errore si spengono senza crash; (3) `/farmsim market` non
  mostrava l'avviso delle licenze se la saturazione era spenta.

### Test
- JUnit: 99 su 99 (nuovi: aggancio del mercato in `HookInspectorTest`, regole per FFB in
  `ClassIsolationTest`, `SyncedLicensesTest`).
- GameTest: 30 su 30 con Selling Bin e FFB, 20 su 20 senza mod facoltative (le offerte
  di prova hanno la condizione `neoforge:mod_loaded`, quindi senza FFB nessun errore di
  ricetta nel log).
- Nome reale del gestore, preso da una classe esportata con `mixin.debug.export`:
  `modifyReturnValue$zzk000$farmsim_core$farmsim$requireLicense`, chiamato da tutti e due
  i `return` di `isReadyToBuy()`.

### Prova in concept-dev (due giri: jar prima della review, jar finale)
Script temporaneo con il codice di `docs/KUBEJS.md` cap. 3 (data map dalla tabella delle
licenze e offerte nella scheda "Con licenza"), un mercato vero messo accanto al giocatore
e aperto come un clic sul blocco, clic veri dal client (`handleInventoryMouseClick`),
screenshot con lo `Screenshot` di Minecraft. Risultati, uguali nei due giri:
- Log: "Market licenses: 11 items need one of 3 licenses"; aggancio `APPLIED`; 7 articoli
  Agricoltore, 3 Meccanizzato, 1 Impresa.
- Mercato aperto senza licenze: le 11 offerte hanno velo e lucchetto, "serve
  Agricoltore/Meccanizzato/Impresa" giusto per ognuna.
- Clic sull'offerta del limone: scelta sui due lati, il cestino mostra l'alberello, prezzo
  "2x Cog", segno rosso di FFB. Con 5 cog nel pagamento: clic e Shift+clic sul cestino non
  prendono niente, sul client e sul server; pagamento intatto, inventario intatto.
- Licenza data col mercato aperto: in 2 secondi il client la conosce, le 7 offerte
  Agricoltore si sbloccano, le altre 4 no. Clic sul cestino: alberello in mano, pagati 2 cog
  (5 → 3).
- `/farmsim market`: nessun avviso sulle licenze.
- Log: rispetto all'avvio di prima della fase nessuna riga nuova di avviso o errore (378
  righe distinte in entrambi). Al primo avvio la riga di NeoForge "version differences
  0.3.0 -> 0.4.0", come a ogni aggiornamento.
- Alla fine: mercato tolto, licenza del giocatore rimessa com'era, niente lasciato in
  inventario; script tolti, `pauseOnLostFocus` rimesso a `true`.

### Problemi incontrati (della prova, non della mod)
- `Start-Process` di PowerShell unisce gli argomenti senza virgolette: `--world New World`
  è arrivato come mondo "New" ("Failed to Quick Play"). Va passato
  `'--launch concept-dev --world "New World"'` in una stringa sola.
- Script di prova: in KubeJS `player.level` è una proprietà (il metodo `level()` non si
  chiama), `getClass()` non è permesso e `closeContainer()` si chiama `closeMenu()`.
  Per `getClass()` il primo passo è fallito dopo aver messo il mercato e si è ripetuto a
  ogni tick: 8 mercati intorno al giocatore e licenza tolta. Il giro dopo li ha tolti
  tutti (8 posizioni, tutte vuote prima) e alla fine ha rimesso la licenza. Ora ogni passo
  avanza prima di agire e un errore ferma lo script.
- In uno dei giri il gioco non si chiudeva: stallo tra Xaero's World Map (alla chiusura
  aspetta la sua lettura del mondo) e un mixin di Bountiful Fares su `getMapColor`, che
  chiede un chunk al server mentre il server si sta fermando. Il mondo era già salvato
  ("All dimensions are saved"): processo terminato. Non riguarda la mod.

### Osservazione sul pack (non della mod)
- Lo stallo Xaero + Bountiful Fares alla chiusura di un mondo può capitare anche ai
  giocatori, soprattutto chiudendo poco dopo l'ingresso. Da segnalare a chi cura il pack.
- Nel mercato di FFB un clic su un'offerta mette nel pagamento una sola moneta: per un
  prezzo di 2 o più monete serve Shift+clic. Vale per tutti gli articoli del pack.

### Non verificato
- Il tooltip "Serve la licenza: ..." passando il mouse: è lo stesso conto dei lucchetti
  (provato), ma il passaggio del mouse non si può simulare dallo script. Prova a mano.
- Client collegato a un server remoto (due processi) e server dedicato vero: come nelle
  fasi 2 e 3.
- Licenza di FFB: la mod cambia FFB con un mixin. FFB è "All Rights Reserved" e la sua
  pagina dei permessi non parla di mixin (fase 0, `RICERCA.md` cap. 6): da dire nella
  pagina della mod (fase 5) ed eventualmente da chiedere all'autore.

## 13 nov 2026 - fase 5: pronta per la pubblicazione (1.0.0)

### Scelte dell'utente
- Licenza MIT (proposta nel piano, confermata).
- Icona: covone di grano con moneta d'oro e freccia rossa in giù. Disegnata in pixel art
  32x32 da uno script (`tools/disegna_icona.py`) e ingrandita a 128x128 per la lista Mods
  e a 512x512 per le pagine. Approvata dall'utente il 14 nov 2026.
- `docs/PAGINA.md` in inglese e italiano.
- EULA di Minecraft accettata solo per il server di sviluppo della mod
  (`runs/server/eula.txt`, fuori dal repository), per provare un server dedicato vero.

### Fatto
- Versione 1.0.0; nome del jar `farmsim_core-neoforge-1.21.1-1.0.0.jar`.
- Build riproducibile: archivi senza date e con ordine fisso dei file. Due `clean build`
  danno lo stesso SHA-256.
- `LICENSE` (MIT) nel repository e dentro il jar (`LICENSE_farmsim_core`).
- Logo nella lista Mods (`logoFile`, `logoBlur=false` per la pixel art), descrizione
  tradotta con la chiave `fml.menu.mods.info.description.farmsim_core` (verificata nei
  sorgenti di `ModListScreen` di NeoForge).
- Traduzioni: 73 chiavi in `en_us` e in `it_it`, stesse chiavi; nessun testo per i
  giocatori scritto nel codice (solo numeri, separatori e nomi dei gruppi presi dai dati).
- `README.md`, `docs/PAGINA.md`, `docs/RILASCIO.md`, voce 1.0.0 nel `CHANGELOG.md`.
- Server di sviluppo in una cartella sua (`runs/server`) e `-Pjoin=host:porta` per il
  client: così si provano insieme, in due processi.

### Verificato
- JUnit 99/99; GameTest 30/30 con tutte le mod, 20/20 senza le facoltative.
- Senza Serene Seasons: "Mod farmsim_core requires sereneseasons 10.1 or above.
  Currently, sereneseasons is not installed", il server non parte.
- Server dedicato vero, comandato via RCON: `/farmsim season`, `/farmsim market`,
  `/farmsim market minecraft:wheat` (prezzo base 25, stack da 64 a 1357 con i dati di
  prova), `/season set mid_summer` (il grano passa "di stagione"), `stop`. Senza le mod
  facoltative: parte, il grano "non si vende".
- Client di sviluppo collegato al server da un altro processo: entrato ("Dev joined the
  game"), data map (anche `market_license` con un nome) e pacchetti ricevuti senza
  errori, uscita con "Server chiuso" all'arresto. Interfaccia in italiano.
- concept-dev con il jar 1.0.0: tooltip del grano "Sells for 0.38 Spur each" (senza
  stagione e senza licenze, perché nel pack mancano ancora le righe di KubeJS); lista Mods
  con icona nitida, "Version: 1.0.0", "License: MIT" e descrizione. Nel log solo righe
  nuove non della mod: due ritardi di Xaero all'avvio e l'avviso di NeoForge
  sull'aggiornamento 0.4.0 → 1.0.0.

### Problemi incontrati (della prova, non della mod)
- Il primo `runClient` si è fermato sulla schermata di benvenuto del primo avvio, che
  blocca l'ingresso automatico: `run/options.txt` preparato con `onboardAccessibility:false`.
- Avvisi solo dell'ambiente di sviluppo: senza Selling Bin, il datapack dei test ha una
  data map di Selling Bin ("Found data map file for non-existent data map type"); non è
  nel jar. Con `level-type=flat` senza impostazioni Minecraft scrive "No key layers".
- concept-dev, chiusura del mondo dopo 20 secondi: di nuovo lo stallo Xaero's World Map +
  Bountiful Fares (fase 4). Mondo già salvato, processo terminato.

### Non verificato
- Un client senza la mod su un server con la mod: i canali di rete sono facoltativi e le
  data map non obbligatorie, ma non c'era un client senza la mod da provare.
- Il passaggio del mouse su tooltip e lucchetti: prova a mano.

## 15 nov 2026 - verifica finale prima di continuare lo sviluppo

Richiesta dell'utente: eseguire i test necessari e dire quanto è pronta la mod.

### Eseguito
- `gradlew clean build --rerun-tasks`: nessun avviso del compilatore, JUnit 99/99.
  Due build pulite: stesso SHA-256 (`ce9198d1…`), identico al jar installato in concept-dev.
- GameTest: 30/30 con tutte le mod, 20/20 senza le facoltative; senza Serene Seasons il
  server non parte ("requires sereneseasons 10.1 or above"). Nessun avviso della mod.
- Server dedicato vero con un client con la mod (due processi): ingresso, comandi via RCON.
- Nuovo: client **senza** la mod sullo stesso server. Prima prova fallita per l'ambiente:
  con `loadedMods` vuoto ModDevGradle lascia le risorse della mod nel classpath, il gioco
  trova `neoforge.mods.toml` senza le classi e si ferma ("ClassNotFoundException:
  FarmSimMixinPlugin"). In un'installazione vera il jar semplicemente non c'è. Corretto con
  un source set vuoto (`withoutMod`) che dà alla run un classpath senza la mod: il client
  (lista mod senza farmsim_core) entra, resta collegato, nessun avviso o errore sui due
  lati, i comandi della mod funzionano sul server. Il server non manda pacchetti a chi non
  ha il canale.
- concept-dev, jar 1.0.0, data map generate come in `docs/KUBEJS.md` (45 prodotti per
  saturazione e stagioni, 11 articoli con licenza): aggancio di Selling Bin READY (APPLIED
  alla prima vendita) e del mercato APPLIED; vendite di grano "vendi uno" (38, 37, 38),
  "vendi tutto" 61 pezzi (2229 invece di 2318), poi tre stack (2191, 2076, 1985 su 2432),
  ognuna uguale al preventivo; dopo 256 pezzi moltiplicatore 0,8; tooltip del client "Sells
  for 0.3 Spur each · out of season · market saturated -20%"; `/farmsim market` "Wheat:
  80% of the price, 95% in 7 days"; stack da 64: 19,12 Spur sul server, 1911 sul client;
  dopo `time add 24000` volume 191,6, moltiplicatore 0,834 (-17%), tooltip aggiornato;
  diamanti non venduti. Pulizia: cassa tolta, mercati azzerati, ora e stagione rimesse. Log
  senza righe nuove di avviso o errore; gioco chiuso normalmente.

### Esito
Tutti i punti del "finito significa" del brief e i criteri di qualità sono verificati,
tranne le prestazioni (non misurate, minime per costruzione) e il passaggio del mouse su
tooltip e lucchetti (prova a mano).

## 15 nov 2026 - prezzo del vino con l'età (estensione della 1.0.0)

Richiesta: il vino di Vinery deve valere di più invecchiando (giovane = prezzo attuale, ×2,5
del costo a un anno, poi un po' di più con un tetto); età e prezzo nel tooltip; Vinery
facoltativa, senza crash se manca o cambia; la mod resta 1.0.0. Piano nella sezione 12 di
`PIANO.md`, approvato con la curva D14 e le 5 scelte raccomandate. In più, richiesto
all'approvazione: il tooltip con Shift dice dove invecchia il vino.

### Ricerca (javap sul jar di Vinery 1.5.6)
- Il processore dell'età di Selling Bin 1.6 cerca `core.components.WineYearComponent`;
  Vinery 1.5.6 l'ha spostata in `core.component`: da qui il `NoClassDefFoundError`.
- `WineYears.hasWineYear(ItemStack)`, `getWineAgeYears(ItemStack, Level)`: pubblici,
  statici, solo tipi di Minecraft. Anni = giorni / `daysPerYear` (scritto nel vino).
- Dove invecchia: con `ageOnlyInStorage = false` (default e pack) conta il tempo da quando il
  vino è nato, ovunque, anche in una cassa normale. Il bonus della cantina viene da
  `StorageBlockEntityMixin` di Vinery sui depositi di Foundation (portabottiglie, cassetta,
  scaffali, bottiglia posata): `storageRate` = `cellarAgingMultiplier` (1,5) se nel punto
  del deposito la luce del cielo è 0, altrimenti 100%. Le impostazioni si leggono da
  `PlatformHelper` (`isWineAgingEnabled`, `shouldWineAgeOnlyInStorage`,
  `getCellarAgingMultiplier`).

### Fatto
- Data map `farmsim_core:aging` (`AgingEntry`: `source`, `multipliers` da 1 a 100 valori
  sopra 0), sincronizzata ai client.
- `compat.vinery.VineryAgeAccess`: cerca per nome classi e metodi, in Java puro (tipi
  passati da fuori, provabile con classi finte); `VineryCompat` la usa e registra la fonte
  `vinery` in `AgePricing`. Nessuna classe della mod nomina Vinery (nuova regola in
  `ClassIsolationTest`).
- `AgePricing`: moltiplicatore dell'età prima della saturazione, in `SellingBinHooks`
  (vendita vera) e in `PriceSources.basePrice` (API, tooltip, comandi); livello: quello
  della cassa, l'overworld sul thread del server, quello del client sul client.
- Tooltip: "giovane" / "invecchiato N anni" nella riga del prezzo; con Shift prezzo da
  giovane e del prossimo anno (o "già al massimo"), dove invecchia, bonus della cantina.
- API `getAgeYears`, `getAgeMultiplier`; Vinery facoltativa in `neoforge.mods.toml`
  (`[1.5,)`); nell'ambiente di sviluppo Vinery 1.5.6 e Architectury 13.0.11
  (`-Pwith_vinery=false` per toglierla).
- `PriceSources` cattura anche `LinkageError`.

### Problemi trovati e risolti
- Primo giro di GameTest: 4 falliti. Il server dei GameTest attiva tutti i datapack
  disponibili, anche quelli integrati di Selling Bin: "Foods" dà 18 al miele, "Vinery Wine"
  dà 200 al vino con il processore rotto (`NoClassDefFoundError` dentro il test).
  Corretto con un pack dei test (`farmsim_test_packs/late`, id `zz_farmsim_core_tests`)
  che si applica dopo di loro (il server li abilita in ordine di id). Mai nel jar.
- Il `NoClassDefFoundError` arrivava fino al chiamante perché `PriceSources` catturava solo
  `RuntimeException`: ora anche `LinkageError` (tooltip e comandi non cadono se qualcuno
  attiva quel pack di Selling Bin).

### Test
- JUnit 114/114 (`AgeCurveTest`, `VineryAgeAccessTest`, regola su `net/satisfy/`).
- GameTest: 35/35 con tutte le mod, 32/32 senza Vinery, 22/22 senza le facoltative. Nel log
  senza Vinery: "Data map farmsim_core:aging: 1 item(s) take their age from 'vinery', which
  is not installed or could not be read. They sell at their base price."
- Code review del diff: nessun problema bloccante. Note: il tooltip calcola due volte il
  prezzo giovane (costo trascurabile); con config di Vinery diverse tra client e server il
  tooltip può mostrare un'età diversa da quella pagata (come il tooltip di Vinery).
- concept-dev, jar nuovo (SHA-256 `522dad36…`), data map generata da KubeJS: log "Vinery
  1.5.6 found: wine prices follow their age"; nessuna voce di età inutilizzabile; vino rosso
  di 0/23/24/48/72/96/120/240 giorni: anni 0/0/1/2/3/4/5/10, prezzo base
  462/462/770/847/924/1001/1078/1078; un altro vino del tag (cristel, 30 giorni) 770; vino
  mai fermentato -1 e 462. Vendite in una cassa vera: 462, 770, 1078 = preventivo; 16 vini
  di un anno 11696 = preventivo (12320 senza saturazione), mercato del vino rosso poi a 0,9.
  Righe del tooltip costruite sul server: giuste in tutti i casi, numeri col formato della
  lingua. Nessun errore nuovo nel log.
- Tooltip vero del client (script client temporaneo, `getTooltipLines` sul thread di render): sotto il nome "Sells for 4.62 Spur each · young", "7.7 ... · aged 1 year", "10.78 ... · aged 10 years", coerenti con "Age: 0/1/10" di Vinery. Le righe con Shift non si possono simulare da script: le ho controllate sul server.

### Non verificato
- Righe con Shift viste a schermo e testi in italiano a schermo (concept-dev è in inglese): prova a mano.
- Vino in un deposito al buio: il bonus della cantina è di Vinery, il tooltip legge solo la sua config.

## 16-17 nov 2026 - revisione dopo la prova in gioco (piano, sezione 13)

Richiesta in 9 punti dopo la prova del 16 nov; piano approvato il 17 nov con due correzioni
(id delle licenze in inglese; regola del moltiplicatore fuori stagione con un test). La
versione resta 1.0.0.

### Ricerca (javap sui jar)
- Numismatics 1.1.0: monete 1/8/16/64/512/4096 spur; icone nel font normale (U+F011-F016);
  banca `Numismatics.BANK.getAccount(Player)`, `getBalance()`, `deduct(int, false)` che
  rifiuta senza toccare il saldo se non basta.
- Farming for Blockheads 21.1.14: ogni modo di prendere dal cestino passa da
  `isReadyToBuy()` e poi da `onItemBought()`; Shift+clic ripete finché è pronto; scegliere
  un'offerta rimette in tasca il pagamento precedente e porta nel riquadro una moneta (la
  pila intera con Shift); `getDefaultPaymentComponent` ignora il `tooltip` della ricetta
  (lo usano i chiamanti).
- Selling Bin 1.6: la freccia chiama `getListOfCurrenciesFromValue(valute, valore, true)`;
  area del mouse 79-96 × 37-54 dal bordo.
- Vinery 1.5.6: tooltip effetto, riga vuota, "Age", riga vuota, "Days Left".
- KubeJS 2101.7.2: `PlayerKJS.kjs$getStages()`, `Stages.add(String)` (tag, pacchetto ai
  client, evento dello stage).

### Fatto (un commit per passo)
1. `5988ba4`: solo inglese nel jar, prezzi e percentuali interi, `group_name`, comandi.
2. `a00f2e8`, `15491dc`: due stili del prezzo provati con screen veri, scelto NUMBER;
   "Full price" tolto quando sembra uguale; riga "Age" di Vinery e righe vuote tolte;
   riga "Stored" della cassa; prezzo delle offerte FFB come valore.
3. `1f1c1a3`: moltiplicatore fuori stagione applicato dalla mod, senza `/reload`.
4. `13fdebc`: mercato pagato a valore, resto, banca di Numismatics con interruttore.
5. `bf37525`: licenze come articoli (`license_grant`), tasto destro, "Already owned".
6. Documenti (`KUBEJS.md` riscritto con i nomi inglesi dei file del pack, README, PAGINA,
   CHANGELOG, TEST), prova completa in concept-dev, revisione.

### Problemi trovati e risolti
- Gli screen delle varianti: nel secondo giro il giocatore di prova, messo in
  sopravvivenza per l'inventario, è stato ucciso da uno slime. Armatura recuperata da terra
  e rimessa addosso, creativa rimessa; persi i 3 oggetti originali degli slot 0-2 della
  hotbar (erano solo in memoria). Regola nuova: negli script di prova il giocatore resta in
  creativa e l'inventario di partenza va scritto nel log.
- JUnit non può caricare classi di Minecraft: il conto del moltiplicatore sta in
  `SeasonRule`, il piano di pagamento in `CoinPayment`, entrambi Java puro.
- Un pacchetto integrato di Selling Bin dà già un prezzo al biscotto: i valori del test
  fuori stagione stanno nel pacchetto dei test che si carica per ultimo.
- I test del mercato sovrascrivevano il riquadro del pagamento che FFB aveva appena
  riempito: ora contano tasca e riquadro.
- Revisione: sul client, prima che il server mandi le licenze (o con un server senza la
  mod), le licenze-oggetto risultavano "già tue" e il pagamento a valore valeva anche
  dove il server non lo applica. Ora il client segue la regola di FFB e non mette lucchetti
  finché il server non ha parlato.
- `KUBEJS.md`: la prima ricetta di `group_name` dava nomi diversi ai prodotti della cassa
  dello stesso gruppo (formaggi, succhi); la mod lo diceva nel log. Corretta con una
  tabella `FS_NOMI_GRUPPI`, provata in concept-dev senza avvisi.

### Test
- JUnit 130/130. GameTest 52/52 con tutte le mod, 25/25 senza le facoltative, 49/49 senza
  Vinery; senza Serene Seasons il server non parte e lo dice.
- concept-dev: vedi `docs/TEST.md`, "Revisione dopo la prova in gioco".

### Non verificato
- Le righe con Shift e l'aspetto a schermo dopo la scelta NUMBER (da script non si preme
  Shift; le righe sono provate nei GameTest).
- Le licenze-oggetto con le icone e le quest vere del pack (il pack non ha ancora gli
  oggetti): elenco delle prove a schermo in `docs/TEST.md`.

## 25 nov 2026 - nuovo nome e preparazione della Beta

Il pack lascerà il nome "Farming Simulator" (marchio); la mod diventa Farmers' Exchange.
Scelte dell'utente: mod id `farmers_exchange`, comando `/exchange`, oggetto KubeJS
`FarmersExchange`, package `it.g4l1le07.farmersexchange`; canale Beta.

### Fatto
- Rinomina completa con uno script (123 file spostati), nessuna compatibilità. Documenti
  storici lasciati col nome di allora, con una nota in testa.
- `KUBEJS.md`: ogni riga del pack da cambiare, e le sostituzioni pronte, provate in concept-dev.
- Code review: quattro correzioni (CHANGELOG, "Dalla 1.0.0 del 13 nov a quella pubblicata").
  Shift+clic: scelta dell'utente "solo il riquadro"; nuovo aggancio su `MarketMenu.clicked`.
- Checklist di `RILASCIO.md` rifatta tutta sul codice finale.
- CHANGELOG 1.0.0 unico, README, PAGINA con sette screen nuovi, bozza della issue per
  BlayTheNinth (`ISSUE-FFB.md`, non inviata).

### Note
- Nel log delle versioni precedenti "Numismatics found" usciva durante il caricamento delle
  mod: era la classe principale di Numismatics inizializzata dalla nostra. Ora all'avvio del
  server.
- Tasto Shift negli screen: un messaggio alla finestra in secondo piano non basta (GLFW lo
  rilascia se il sistema non dice che è premuto); serve agganciare lo stato della tastiera del
  solo thread del gioco.
- concept-dev rimessa com'era (jar e script vecchi): il pack deve ancora applicare la rinomina.

## 28 nov 2026 - domanda a BlayTheNinth inviata

Issue aperta dall'account darionegri1210-arch:
https://github.com/TwelveIterations/FarmingForBlockheads/issues/267

### Fatto
- Controllo della bozza: link del repository e dei file citati validi, metodi uguali al codice
  e al jar di FFB 21.1.14.
- Issue simili in FFB: nessuna sul permesso per add-on o mixin. Vicine: #148 (monete di altre
  mod; l'autore ha aggiunto `MarketPlaceRecipeEvent` e `MarketClearRecipeEvent` dalla 26.1) e
  #233 (campo `predicate` per giocatore, dalla 26.1).
- Bozza adattata con l'utente: cita #148 e #233; dalla 26.1 la mod userà quegli eventi e
  `predicate` invece dei mixin; il backport alla 1.21.1 resta un'opzione. Inviata con il
  modello "Request a Feature" (le issue libere sono disattivate). Testo in `ISSUE-FFB.md`.

### Note
- `gh` non è installato: issue creata dal browser, con la sessione GitHub dell'utente.
- La mod non si pubblica finché l'autore non risponde.

## 4 dic 2026 - niente crescita fuori stagione da macchine e altre mod

Richiesta: con Serene Seasons su `out_of_season_crop_behavior = 1` la farina d'ossa del
giocatore è bloccata fuori stagione, ma altre mod fanno crescere le colture chiamando la
crescita da sole. Piano approvato: agganci sui chiamanti più l'evento `BonemealEvent`.

### Ricerca (javap sui jar di concept-dev)
- Serene Seasons 10.1.0.9 non ha un'API: la regola è in `ModFertility.isCrop`,
  `isCropFertile` e nel privato `SeasonalCropGrowthHandler.isGlassAboveBlock`. La mod li
  chiama per riflessione (`SereneSeasonsFertility`); se mancano, la regola resta spenta e il
  log lo dice.
- Una sola chiamata a `performBonemeal` in: `FertilizerItem.useOn`,
  `FertilizedFarmlandBlock.applyBonemealEffect`, lambda di `FertilizedSoilBlock` (Farm &
  Charm 1.1.29); `WateringCanItem.useOnFertilizable` e `useOnGround` (Meadow 1.4.10);
  `RichSoilBlock.boostPlant` (Farmer's Delight 1.3.4); lambda di `FertilizerAction$Type.consume`
  (Slice & Dice 4.3.4).
- Dispenser: `BoneMealItem.growCrop` → `applyBonemeal` → `BonemealEvent`. Create 6.0.10: il
  deployer non chiama `performBonemeal`; usa l'oggetto con un giocatore finto e prima lancia
  `RightClickBlock`.

### Fatto
- `OutOfSeasonGrowth`: rifiuta `BonemealEvent` e dice ai mixin se la crescita può avvenire.
  Solo con behavior 1 e con `season.out_of_season_growth_guard` accesa (default).
- Sette mixin `@WrapOperation` sulla chiamata, protetti dal controllo del metodo come gli
  altri (`CallWrapHook` in `HookInspector`).
- Riga all'avvio del server: "Out-of-season growth guard: N/7 hooks active", con le mod che
  mancano o non sono supportate.
- Test: vedi `TEST.md`, ultima sezione. Code review: solo commenti dei mixin e il nome
  dell'aggancio "Meadow watering can (under water)" (`useOnGround` lavora sott'acqua, non su
  un'area di campo).
- Documenti: CHANGELOG, README (config e agganci), `KUBEJS.md` sezione 7 (con la nota sulle
  mod nuove), PAGINA, RILASCIO.

### Note
- Il primo giro in concept-dev non provava tre casi: l'annaffiatoio "ad area" vuole acqua,
  la Rich Soil Farmland fa crescere solo con umidità 7, l'irrigatore ha bisogno di più tempo.
  Secondo giro con quei tre sistemati.
- Fuori stagione il deployer perde la farina (lo decide Serene Seasons, come per il
  giocatore); il dispenser no.
- concept-dev: jar nuovo lasciato installato; script di prova tolti, `pauseOnLostFocus` di
  nuovo `true`, mondo chiuso dalla finestra (salvato).

## 4 dic 2026 - licenze delle mod agganciate per la crescita fuori stagione

| Mod | Licenza (ramo 1.21) | Chiedere |
|---|---|---|
| Farm & Charm | codice MIT, `resources` All Rights Reserved | no |
| Meadow | All Rights Reserved su tutto: niente copie, modifiche, ridistribuzione senza permesso scritto | sì |
| Farmer's Delight | MIT | no |
| Slice & Dice | codice MIT, `assets` All Rights Reserved (il `LICENSE.md` citato nel jar dà 404; quello vero è in `neoforge/1.21.x/`) | no |

Domanda per Meadow in `ISSUE-LETSDO.md`. Let's Do non accetta issue di questo tipo (solo
"Bug Report" e "Suggestion"; "for anything else" l'email hello@lets-do.ch): l'utente ha scelto
l'email, da inviare lui. Se la risposta è no si tolgono i due mixin di Meadow (log 5/5).
- Email inviata dall'utente il 4 dic 2026 alle 20:51 da g4l1le07@gmail.com (firmata G4l1le07, senza nome e senza
  link al repository). In attesa di risposta.

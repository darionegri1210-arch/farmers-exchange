# Come è provata la mod

Tre livelli. Più si sale, meno prove ci sono e più sono lente.

| Livello | Strumento | Comando | Cosa copre |
|---|---|---|---|
| Unità | JUnit 5, Java puro | `gradlew test` (dentro `gradlew build`) | conti: curva, recupero, arrotondamenti, calendario, controllo del bytecode |
| Integrazione | GameTest di NeoForge, server dedicato di sviluppo, Serene Seasons, Selling Bin e Farming for Blockheads veri | `gradlew runGameTestServer` | agganci alle altre mod, dati, comandi, salvataggio, rete |
| Gioco vero | istanza `concept-dev` con il pack | script KubeJS temporaneo + passi a mano | prezzi veri del pack, client, `/reload`, log |

Regola: tutto ciò che si può dire con un numero sta nel livello Unità. I GameTest
controllano che i pezzi siano collegati bene. Il gioco vero conferma.

Varianti dei GameTest:
- `gradlew runGameTestServer -Pwith_optional_mods=false`: senza Selling Bin, Farming for
  Blockheads e Vinery (i test della cassa, del mercato e del vino non vengono registrati,
  gli altri devono passare con prezzi 0);
- `gradlew runGameTestServer -Pwith_vinery=false`: senza Vinery soltanto (le voci di età
  restano al prezzo base, una riga di avviso nel log);
- `gradlew runGameTestServer -Pwith_serene_seasons=false`: il server non deve partire e
  deve dire che manca Serene Seasons.

## Stagioni (fase 1)

- Unità: calendario di `SeasonSnapshot` (giorni, cambi, durate rotte o enormi),
  sottostagioni, associazione mixin → mod facoltativa.
- GameTest: `/season set` visto dal tracker, un evento per cambio, nessun evento senza
  cambio; `/exchange season` solo per operatori e tradotto anche sul server.

## Saturazione (fase 2)

### Unità (`SaturationModelTest`, `MarketStateTest`, `SyncTrackerTest`, `HookInspectorTest`)

- Parametri non validi rifiutati; solo `min = 1` è esente.
- Curva: volume 0 (o negativo, o non numerico) → 1,0; a `threshold` metà del calo;
  tabella del piano (64, 256, 512, 1024 pezzi); sempre decrescente, mai sotto `min`.
- Recupero: 1, 3, 7 giorni; 0 giorni; `recovery = 0` e `= 1`; a passi = in un colpo.
- Inverso della curva; giorni al 95% e al 100% come nel piano; dopo quei giorni il
  moltiplicatore è davvero quello.
- Somma in forma chiusa (usata oltre 4096 pezzi) vicina alla somma pezzo per pezzo.
- Vendite: riporto dei decimali (scarto sotto 1 unità per prezzi da 1 a `Integer.MAX_VALUE`
  e migliaia di pezzi); prezzo 1 saturato lo stesso; prezzo 0 o esente senza traccia;
  preventivo identico alla vendita; vendita di 64 pezzi = 64 vendite da uno; conteggi
  assurdi (`Integer.MAX_VALUE` pezzi) risolti in meno di 2 secondi, senza overflow.
- Perché la mod esiste: uno stack rende meno di 64 volte il primo pezzo; dividere su due
  mercati e aspettare rendono di più (70% contro 80% del piano).
- Recupero dello stato: mercati dimenticati solo con volume quasi zero; una vendita lenta
  e continua (3 pezzi ogni 1000 tick per 30 giorni) satura comunque il mercato.
- Invio ai client: solo variazioni di almeno un millesimo, un invio per intervallo,
  mercati tornati pieni mandati una volta come 1 e poi dimenticati.
- Controllo del bytecode di Selling Bin: una sola scrittura del campo, metodo cambiato o
  sparito, gestore unito alla classe.

### Integrazione (`MarketGameTests`, `SellingBinGameTests`, `NetworkGameTests`, `PriceGameTests`)

- Data map: valori letti; voci per item e per tag unite campo per campo in qualunque
  ordine; riserva della config; pavimento globale; esenti; gruppi.
- Cassa di Selling Bin vera:
  - aggancio confermato da una vendita;
  - "vendi uno": pagato = preventivo, pezzo per pezzo;
  - "vendi tutto": pagato = preventivo e meno del prezzo pieno; un secondo stack rende meno;
  - tramoggia + auto-vendita: tutto venduto, pagato = preventivo.
- Le anteprime non registrano: valore di Selling Bin, slot, inserimento da tramoggia,
  API, `/exchange market`.
- Recupero: un giorno avanti → volume × 0,75; tempo indietro → niente; un mese → prezzo
  pieno per i giocatori; due mesi → mercato dimenticato.
- Salvataggio: scrittura e rilettura danno lo stesso stato e lo stesso preventivo.
- Comandi: `market` e `market <item>` per tutti; `market reset` solo operatori.
- Saturazione spenta da config: prezzo pieno, niente registrato.
- Rete: il pacchetto attraversa il suo codec; il lato client sostituisce (pacchetto
  completo) o aggiorna (solo le voci cambiate, 1 = di nuovo pieno).

Prova di mutazione (fatta a mano, 12 nov 2026): con l'aggancio che paga sempre il prezzo
base, 4 GameTest falliscono. I test di vendita quindi controllano davvero la saturazione.

### Gioco vero

- Script temporaneo in concept-dev: data map generata come in `docs/KUBEJS.md`, cassa
  piazzata, vendi uno / vendi tutto / tramoggia + auto-vendita, confronto con
  `/exchange market`, `/reload` con il client svuotato prima, un giorno di recupero,
  valori ricevuti dal client. Alla fine: mercato azzerato, ora e stagione rimesse, script tolto.
- A mano (utente): pulsanti della cassa, tramoggia con auto-vendita, comandi.
- Confronto di avvisi ed errori del log con l'avvio precedente.

## Tooltip (fase 3)

### Unità
- `PriceInfoTest`: di stagione / fuori stagione / sconosciuto; soglia del 99,5%; mai
  "-0%"; obiettivo del recupero (95% o prezzo pieno).
- `ClassIsolationTest`: legge le classi compilate e controlla che le classi solo client
  (`net.minecraft.client`, `com.mojang.blaze3d`, `net.neoforged.neoforge.client`) siano
  nominate solo nel pacchetto `client`, Selling Bin solo nel codice di compatibilità,
  Serene Seasons solo in `SereneSeasonsBridge`, e che il plugin dei mixin non nomini
  classi del gioco. Una prova interna verifica che il controllo veda davvero i riferimenti.
  È la garanzia strutturale per il server dedicato e per il gioco senza le mod facoltative.

### Integrazione (`TooltipGameTests`)
- Data map delle stagioni: lettura (maiuscole, ordine, doppioni), errori leggibili per
  stagioni sconosciute o liste vuote.
- `isInSeason` segue il calendario (`/season set`).
- `/exchange market <item>`: "di stagione" / "fuori stagione (cresce in ...)".
- Righe del tooltip: chiavi, ordine, colori (giallo/rosso), dettagli con Shift, recupero
  al 95% / al prezzo pieno / mai.
- Numeri: virgola in italiano, punto in inglese e in console.
- Vista del client: volume, prezzo dello stack e giorni al recupero entro 1 unità da quanto
  paga il server; mercato mai toccato = stesso prezzo dello stack del server.

### Gioco vero
- Script in concept-dev: tooltip veri chiesti al client (`getTooltipLines`) per prodotti
  saturi, di stagione, fuori stagione, in gruppo, non vendibili; nessuna riga di Selling
  Bin con la sua opzione "mostra sempre" accesa; controprova rimettendo il suo listener.

### Cosa resta scoperto

- Client collegato a un server remoto: la ricezione dei pacchetti e delle data map è
  provata in singleplayer (stesso codice) e nei GameTest, non con due processi.
- L'aspetto a schermo del tooltip (colori, Shift premuto davvero): prova a mano.
- Prestazioni: non misurate. Per costruzione: per tick un confronto dell'ora; per pezzo
  venduto una ricerca in mappa; il recupero ogni 1000 tick passa solo i mercati toccati.

## Licenze sul mercato (fase 4)

### Unità
- `HookInspectorTest`: il mercato si aggancia solo se `isReadyToBuy()` ha un corpo e se
  ci sono il campo `player` (di tipo `Player`) e `getSelectedRecipe()`: senza uno di questi
  il mixin farebbe crashare il gioco, quindi resta fuori. Dopo l'applicazione il gestore
  deve essere chiamato proprio da `isReadyToBuy()` (nome reale preso da una classe
  esportata con `mixin.debug.export`).
- `ClassIsolationTest`: Farming for Blockheads è nominato solo in `compat/ffb` e
  `mixin/ffb`; le sue classi client (e quelle di Minecraft) solo in `client` e
  `compat/ffb/client`.
- `SyncedLicensesTest`: il client non sa niente finché il server non parla (e allora non
  mostra lucchetti); ogni pacchetto sostituisce il precedente; uscendo dal server dimentica.

### Integrazione (`MarketLicenseGameTests`, solo con Farming for Blockheads)
Il datapack dei test vende tre zappe a 2 smeraldi: diamante (licenza "farmer", voce per
oggetto), oro (licenza "company", voce per tag), legno (libera). Il menu del mercato è
quello vero di FFB, con un giocatore finto.
- Data map: voce per oggetto e per tag, nome dato o nome di riserva (lo stage), stage
  vuoti, con spazi o mancanti rifiutati.
- Aggancio `APPLIED` dopo l'avvio del server.
- Offerta bloccata: si seleziona, il cestino mostra la zappa, `isReadyToBuy` è falso;
  clic, Shift+clic, tasti numerici e Q (con entrambi i pulsanti) e `quickMoveStack`
  non tolgono niente: nessun oggetto in mano, nell'inventario o a terra, nessuno
  smeraldo pagato. Con la licenza la stessa offerta si compra e costa 2 smeraldi.
- Ogni licenza apre solo le sue offerte; una licenza tolta blocca di nuovo; la regola del
  prezzo di FFB resta (1 smeraldo per un prezzo di 2 non basta).
- Pacchetto: contiene solo le licenze nominate dalla data map; codec andata e ritorno;
  il client lo applica.

### Gioco vero
- Script in concept-dev con il codice di `docs/KUBEJS.md` cap. 3: mercato vero, clic veri
  dal client, screenshot dei lucchetti; licenza data con il mercato aperto; confronto del
  log con l'avvio precedente.

### Cosa resta scoperto
- Il tooltip "Serve la licenza" col mouse sopra (stesso conto dei lucchetti, provato):
  prova a mano.
- Una FFB futura che cambia `MarketMenu`: provato solo sul bytecode costruito nei test
  JUnit (il mixin resta fuori, il gioco parte).
- Client e server in due processi: come nelle fasi 2 e 3.

## Età del vino (15 nov 2026)

### Unità (`AgeCurveTest`, `VineryAgeAccessTest`, `ClassIsolationTest`)
- Curva: moltiplicatore di ogni anno, tetto oltre l'ultimo valore, età sconosciuta = 1,
  lista di un valore, prezzi del vino del pack (462, 770, 847, 924, 1001, 1078),
  arrotondamento all'intero più vicino, niente overflow né prezzi negativi.
- Lettura di Vinery con classi finte al posto di Vinery e Minecraft: tutto presente; vino
  mai fermentato o livello sconosciuto (età -1); classe spostata (il problema la nomina,
  nessun errore alle chiamate); metodo con firma diversa (il problema dice quale);
  eccezione dentro Vinery (età -1, una sola riga nel log); config illeggibile (solo il
  suggerimento del tooltip diventa generico); suggerimento per ogni config di Vinery.
- Nessuna classe della mod nomina `net/satisfy/` (Vinery).

### Integrazione (`WineAgingGameTests` con Vinery e Selling Bin, `AgingGameTests` sempre)
- Vino rosso vero di 0, 23, 24, 48, 120, 240 giorni (`WineYears.setWineAgeDays`): anni,
  prezzo base dell'API e incasso della cassa vera uguali alla curva (462 ... 1078); 16 vini
  di un anno venduti insieme: incasso = preventivo, sotto 16 × 770 per la saturazione.
- Vino mai fermentato: età -1, prezzo base, nessuna età nel tooltip.
- Righe del tooltip: "giovane", "invecchiato", prezzo da giovane e del prossimo anno,
  tetto, dove invecchia, bonus 1,5 della cantina; senza Shift solo la riga principale.
- Data map: valori validi e non validi (lista vuota, zero, negativi, più di 100 anni).
- Oggetti con l'età da una mod assente (`no_such_mod`) o da Vinery quando manca: prezzo
  base; l'elenco delle voci inutilizzabili è quello scritto nel log.
- Il server dei GameTest attiva tutti i datapack, anche quelli integrati di Selling Bin
  ("Foods", "Vinery Wine" con il processore rotto): un pack dei test applicato dopo di loro
  (`exchange_test_packs/late`, id `zz_farmers_exchange_tests`) rimette i valori di prova.

Risultati: JUnit 114/114; GameTest 35/35 con tutte le mod, 32/32 senza Vinery, 22/22
senza le facoltative.

## Rilascio (fase 5)

Controlli prima di ogni versione, elencati in [RILASCIO.md](RILASCIO.md):
- build pulita e riproducibile (due build, stesso SHA-256);
- GameTest con e senza le mod facoltative; senza Serene Seasons il server non parte;
- server dedicato vero (`gradlew runServer`, cartella `runs/server`) comandato via RCON,
  con e senza le mod facoltative;
- un client di sviluppo collegato a quel server da un altro processo
  (`gradlew runClient -Pjoin=localhost:25565`): data map e pacchetti passano sulla rete
  vera. Copre quello che nelle fasi 2-4 restava "non verificato";
- concept-dev con il pack: log, tooltip, lista Mods.

Verifica finale del 15 nov 2026: anche un client **senza** la mod
(`gradlew runClientWithoutMod -Pjoin=localhost:25565`, classpath senza Farmers' Exchange) entra
nel server con la mod; e nel pack, con il jar 1.0.0, lo scenario completo: vendite al
Selling Bin, prezzo all'80% dopo 256 pezzi di grano, all'83% dopo un giorno, tooltip e
comandi uguali sul client e sul server.

Resta scoperto: il passaggio del mouse sui tooltip e sui lucchetti (prova a mano); le
prestazioni su un server con molti giocatori (non misurate).

## Revisione dopo la prova in gioco (16-17 nov 2026)

### Unità
- `CoinSplitTest`: monete dalla più grande, somma sempre giusta, casi limite.
- `CoinPaymentTest`: piano di pagamento (riquadro e tasca in ordine, solo quanto serve,
  resto, banca a passi interi, soldi che non bastano, prezzo 0).
- `SeasonRuleTest`: moltiplicatore fuori stagione, i prezzi interi del pack esatti
  (100 → 200, 200 → 300, 400 → 600, 1600 → 2500).

### Integrazione
- `TooltipGameTests`: una riga senza Shift, al massimo tre con Shift, numeri interi, campo
  `out_of_season_multiplier` della data map.
- `SellingBinGameTests`: cassa vera fuori stagione e di stagione per le quattro fasce, con la
  riga del tooltip; riga "Stored" della cassa; prezzo in un numero solo; "Full price"
  tolto quando sembra uguale.
- `MarketPaymentGameTests` (FFB e Selling Bin): resto, ordine riquadro/tasca, soldi che non
  bastano con ogni tipo di clic, Shift+clic (ripete solo col riquadro), banca finta e interruttore
  della config, offerta in grano con la regola di FFB, licenza comprata una volta sola con
  Shift+clic, licenza sul cursore che sparisce.
- `LicenseItemGameTests`: data map `license_grant`, motivi del lucchetto, tasto destro con
  l'evento vero.
- `MarketLicenseGameTests`: anche il saldo della banca passa nel pacchetto delle licenze.

### Gioco vero (concept-dev, jar `ad31a731…`, 17 nov)
Script KubeJS temporanei con le righe di `KUBEJS.md` sezioni 2, 3 e 5 (prezzi fissi,
moltiplicatore, `group_name`, oggetti licenza e loro offerte), giocatore in creativa:
- agganci: cassa, licenze, pagamento e testo del prezzo `APPLIED`, vendita `READY` fino
  alla prima vendita; nessun avviso della mod nel log;
- primavera: grano 200 (×2, fuori stagione), uva rossa 600 (×1,5), carota e limone di
  stagione; 1 grano venduto alla cassa vera per 200;
- tooltip veri del client: "Sells for 2 each · out of season" (più l'icona), vino "Sells
  for 35 each · aged 2 years" con l'effetto subito sopra "Days Left to Improve Quality",
  senza "Age" e senza righe vuote;
- mercato: prezzo dei semi scritto "32" (più l'icona); semi da 32 pagati con 1 cog, resto
  2 sprocket; Mechanized con "Requires the license: Farmer"; Farmer pagata con 6 crown,
  stage `license_farmer` subito (stage di KubeJS), oggetto sparito dal cursore a fine tick,
  poi "Already owned";
- banca di Numismatics attraverso l'adattatore della mod: 100 spur, semi da 32 pagati,
  restano 68; con 20 spur il mercato non è pronto;
- pulizia: inventario, stage e saldo della banca come prima.

### Prove a schermo da fare a mano
Con gli script del pack aggiornati (`KUBEJS.md`, sezioni 2, 3 e 5):
1. Tooltip senza Shift: grano in primavera "Sells for 2 (spur) each · out of season", carota
   "in season"; vino invecchiato "aged N years".
2. Tooltip con Shift: al massimo tre righe. Grano dopo averne venduti 4 stack: niente "Full
   price 2", solo "Market recovers to 95% in N days" e la pila. Vino: prezzo pieno o anno
   prossimo, pila, "Market: Red Wine". Nessuna riga "Age" di Vinery, nessuna riga vuota tra
   effetto e "Days Left".
3. Cassa: mouse sulla freccia, una riga "Stored: N (spur)".
4. Mercato: i prezzi delle offerte come valore ("32", "512"); semi pagati con un cog, resto
   in sprocket; Shift+clic compra una volta (ripete solo con le monete nel riquadro); con soldi che non
   bastano la croce rossa e niente acquisto.
5. Banca: monete solo in banca, l'acquisto funziona e il saldo scende; con
   `market.pay_from_bank = false` non compra.
6. Licenze (dopo la sezione 5 di `KUBEJS.md`, con le icone): Farmer comprata, la quest che
   controlla lo stage si completa, l'oggetto sparisce; di nuovo "Already owned"; Mechanized
   con "Requires the license: Farmer" finché manca; licenza avuta da una quest: tasto
   destro, messaggio verde; secondo tasto destro, messaggio rosso.
7. `/season set mid_summer`: entro un secondo il grano costa 1 nel tooltip e alla cassa,
   senza `/reload` (dopo aver tolto il reload automatico di `fs_season.js`).
8. Lingua: tutto in inglese.

Resta scoperto: il lancio a terra (Q) di una licenza appena comprata (il codice la cerca a
terra, nessun test), un client senza la mod sul mercato pagato a valore (il server decide;
il client mostra la regola di FFB).

## Rilascio Beta (25 nov 2026)

Esiti della checklist in [RILASCIO.md](RILASCIO.md). Test nuovi dopo la code review
(`MarketPaymentGameTests`): Shift+clic dalla tasca compra una volta, con 7 smeraldi nel
riquadro compra tre volte senza toccare la tasca, dalla banca prende un solo acquisto; gli
agganci `payment_charge` e `click` sono applicati.

### Gioco vero (concept-dev, copia del mondo, jar `ad125f47…`)
Script del pack con le sole sostituzioni di `KUBEJS.md`, "Rinomina":
- `FarmersExchange` esiste in startup, server e client, `FarmSim` non più; `/exchange` ha
  `market` e `season`, `/farmsim` non esiste; "saturation and seasons for 107 products", "11
  licensed offers, 3 license items", "Market licenses: 11 items need one of 3 licenses";
- "Numismatics found" adesso compare all'avvio del server, non mentre le mod si caricano;
- fuori stagione grano 200, uva rossa 600, limone 2500; 1 grano venduto alla cassa per 200;
- semi (32) con 1 cog: resto 2 sprocket; Shift+clic con 10 cog in tasca: 16 semi, restano 9
  cog e 2 sprocket; Shift+clic con 7 sprocket nel riquadro: 48 semi, ne resta 1; Shift+clic
  dalla banca con 1000 spur: 16 semi, restano 968;
- Mechanized "Requires the license: Farmer"; Farmer pagata 6 crown con Shift+clic: stage
  dato, oggetto sparito, poi "Already owned"; Enterprise "Requires the license: Mechanized";
- `/season set mid_summer`: evento di cambio stagione, grano 100 in due secondi, nessun reload;
- **Shift premuto davvero**: grano "Market recovers to 95% in 7 days" e "64 pieces: 101"; vino
  "Full price 20 · back to 95% in 6 days", "16 pieces: 267", "Market: Red Wine", senza righe
  vuote; limone con due righe. Screen in `docs/immagini/`.

Delle prove a mano del 17 nov restano da guardare a schermo solo il tasto destro su una
licenza avuta da una quest e il lancio a terra (Q) di una licenza appena comprata.

## Crescita fuori stagione da macchine e altre mod (4 dic 2026)

### Unità (`HookInspectorTest`)
- Il controllo dei sette agganci di crescita: una sola chiamata a
  `BonemealableBlock.performBonemeal` nel metodo giusto; nessuna, due, un'altra firma, un
  altro metodo o un metodo rinominato fanno restare fuori il mixin. Il metodo unito si trova
  col suo nome (`farmersexchange$guardGrowth`), distinto da quello della cassa.

### Integrazione (`GrowthGuardGameTests`, Serene Seasons vera, un batch per test)
Farina d'ossa senza giocatore (`BoneMealItem.growCrop`, come il dispenser) su carote, che per
Serene Seasons sono di primavera e autunno:
- la regola di Serene Seasons si trova (classi, campi, `isGlassAboveBlock`);
- estate, behavior 1: rifiutata, età 0, farina non consumata; `mayGrow` dice no;
- primavera: cresce; estate con vetro sopra: cresce; erba corta (senza tag) in estate: cresce;
- estate con behavior 0 o con la regola spenta in config: cresce.

Risultati: JUnit 133/133; GameTest 61/61 con tutte le mod, 58/58 senza Vinery, 33/33 senza
le facoltative (lì il log dice 0/7 agganci, "mod not installed").

### Gioco vero (concept-dev, `out_of_season_crop_behavior = 1` del pack)
Jar prima della code review (`c3205479…`); quello finale (`2aa471a2…`, build riproducibile)
cambia solo commenti e un nome nel log, ed è quello installato in concept-dev.
Script KubeJS temporaneo, area vuota accanto al giocatore (in creativa), due giri: estate
(carote fuori stagione) e primavera; alla fine blocchi, stagione e mano del giocatore come prima.
- Log: "Out-of-season growth guard: 7/7 hooks active".
- Estate: carote ferme (età 0) con dispenser (la farina resta nel dispenser), deployer di
  Create, Fertilizer, Fertilized Farmland (300 tick casuali), Fertilized Soil (8 colpi di
  forcone), annaffiatoio su coltura, Rich Soil Farmland bagnata (300 tick), irrigatore con
  concime liquido (9 carote, 700 tick, il serbatoio si svuota). Sotto il Greenhouse Glass del
  pack: cresce (età 7).
- Primavera: le stesse prove portano le carote a età 6-7; carota di controllo ferma.
- Deployer: in primavera passa da `BonemealEvent` (giocatore `DeployerFakePlayer`). In estate
  lo ferma già Serene Seasons: Create lancia `RightClickBlock` per il suo giocatore finto e il
  gestore di Serene Seasons rifiuta e consuma la farina, come per un giocatore (3 usate).
- Annaffiatoio sull'acqua (`useOnGround`): fa crescere alghe, che non hanno tag: crescono in
  entrambe le stagioni, come deve essere.
- Concime di Farming for Blockheads sulla farmland: diventa `fertilized_farmland_rich` in
  entrambe le stagioni, come prima.
- Nessuna riga nuova di avviso o errore della mod nel log.

Resta scoperto: le colture di mod con una crescita propria non in elenco (vedi `KUBEJS.md`,
sezione 7); l'irrigatore montato su una contraption di Create (stesso metodo, non provato).

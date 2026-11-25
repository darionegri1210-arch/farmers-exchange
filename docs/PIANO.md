# Piano di FarmSim Core

> Documento storico: fino al 25 nov 2026 la mod si chiamava FarmSim Core (`farmsim_core`,
> `/farmsim`, `FarmSim`, `it.g4l1le07.farmsim`). Oggi è Farmers' Exchange
> (`farmers_exchange`, `/exchange`, `FarmersExchange`, `it.g4l1le07.farmersexchange`). I nomi
> di allora sono rimasti nel testo.

Stato: **approvato il 10 novembre 2026**, con tutte le scelte raccomandate del capitolo 11.
Chi decide: G4l1le07. Le prove di ogni affermazione tecnica sono in `RICERCA.md`.

## 1. Cosa fa la mod

| Fase | Contenuto |
|---|---|
| 1 | Progetto, `SeasonTracker`, evento `FarmSeasonChangedEvent`, `/farmsim season`, `FarmSimAPI` |
| 2 | Saturazione del mercato sul Selling Bin, dati, stato salvato, sincronizzazione, `/farmsim market`, test |
| 3 | Tooltip con prezzo attuale, stagione e stato del mercato |
| 4 | (solo se confermi) licenze sul mercato di Farming for Blockheads |
| 5 | Traduzioni, documentazione, licenza, icona, pagina, versione 1.0.0 |

Vincoli: Minecraft 1.21.1, NeoForge 21.1.265, Java 21. Serene Seasons obbligatoria;
Selling Bin, Farming for Blockheads e KubeJS facoltative. Nessun prezzo dentro la mod:
i prezzi restano in `fs_tabella.js`.

---

## 2. Decisioni di architettura

### D1 - Dove agganciare la vendita

**Contesto.** Selling Bin calcola il valore una volta per chiamata di `sell()` e lo
somma per ogni pezzo nel ciclo. Tu vuoi il prezzo che cala pezzo per pezzo e la
vendita registrata una volta sola, quando avviene davvero.

| | A. Mixin nel ciclo di `sell` | B. Processor registrato | C. Mixin su `calculateValueFromSingleStack` |
|---|---|---|---|
| Prezzo per pezzo dentro lo stack | sì | no | no |
| Distingue vendita da anteprima | sì | no | no |
| Copre clic, "vendi tutto", auto-vendita | sì, un punto solo | sì | sì |
| Richiede di cambiare i dati del pack | no | sì (ogni item) | no |
| Resiste agli aggiornamenti di Selling Bin | dipende da `sell` | usa l'API ufficiale | dipende da un metodo stabile |

**Proposta: A.** `@WrapOperation` (MixinExtras, già dentro NeoForge) sulla scrittura
del campo `storedValue` in `SellingBinBlockEntity.sell`. Per ogni pezzo:

1. prezzo base del pezzo = nuovo valore − valore ancora nel campo;
2. se il mondo è lato server e la saturazione è attiva: chiedo al mercato il prezzo
   del pezzo e registro la vendita (un'operazione sola, così non possono divergere);
3. scrivo nel campo il vecchio valore + il prezzo saturato.

B resta scartata per i quattro motivi di `RICERCA.md` cap. 2. C farebbe vedere il
prezzo giusto ovunque ma non per pezzo, e mi toglierebbe il prezzo base.

**Conseguenze.**
- Il mixin dipende dalla forma di `sell()`. Se un aggiornamento di Selling Bin la
  cambia, l'iniezione non deve far crashare il gioco: la dichiaro non obbligatoria
  (`require = 0`) e all'avvio del server controllo se è stata applicata. Se no:
  un errore chiaro nel log ("versione di Selling Bin non supportata, saturazione
  disattivata") e il gioco continua con i prezzi normali.
- Il valore pagato e quello mostrato da `/farmsim market` vengono dalla stessa funzione.

### D2 - Formato dei parametri

**Contesto.** Servono `threshold`, `min`, `recovery_per_day` per item o per tag, con
un valore di riserva globale, leggibili a ogni vendita senza costo.

| | A. Data map NeoForge | B. Cartella di JSON propri |
|---|---|---|
| Item e tag | già gestiti | da scrivere (e i tag si risolvono dopo il caricamento) |
| Sovrapposizione di più pack, `replace`, `remove` | già gestiti | da scrivere |
| Invio al client | automatico | pacchetto mio |
| Lettura | `holder.getData(...)`, O(1) | cache mia |
| Generabile da KubeJS | sì, come `selling_bin_value` | sì |
| Valore di riserva globale | no: va nella config | sì, nello stesso posto |

**Proposta: A**, data map `farmsim_core:saturation`, con il valore di riserva nella
config server. È il meccanismo che il pack usa già per i prezzi, quindi `fs_mercato.js`
può generarla con le stesse tre righe. Unico compromesso: la riserva globale sta nella
config e non nel datapack.

File: `data/farmsim_core/data_maps/item/saturation.json`

```json
{
  "values": {
    "#c:crops":             { "threshold": 256, "min": 0.5, "recovery_per_day": 0.25 },
    "minecraft:wheat":      { "threshold": 384 },
    "bountifulfares:lemon": { "threshold": 128, "group": "agrumi" }
  }
}
```

| Campo | Tipo | Significato | Se manca |
|---|---|---|---|
| `threshold` | numero > 0 | pezzi venduti a cui il prezzo ha perso metà di quello che può perdere | riserva globale |
| `min` | 0..1 | moltiplicatore minimo | riserva globale |
| `recovery_per_day` | 0..1 | quota di volume che sparisce ogni giorno di gioco | riserva globale |
| `group` | testo | (facoltativo) prodotti con lo stesso gruppo condividono il volume | l'item fa mercato a sé |

Precedenza (realizzata nella fase 2, con un "merger" della data map): le voci che arrivano
allo stesso item si uniscono campo per campo. Un campo scritto per l'item batte lo stesso
campo arrivato da un tag, in qualunque ordine siano scritti; tra voci dello stesso tipo vince
l'ultima, anche tra pack diversi; i campi che nessuno dà vengono dalla config. Esempio:
`#c:crops {min 0.4}` + `minecraft:wheat {threshold 384}` = grano con soglia 384 e minimo 0,4.
Provato da un GameTest.

`group` è una mia aggiunta, vedi il capitolo 9.

### D3 - Come il SeasonTracker legge la stagione

| | A. Lettura periodica di `SeasonHelper` | B. Evento di GlitchCore |
|---|---|---|
| Dipendenze di compilazione | solo l'API di Serene Seasons | anche GlitchCore |
| Stagione all'apertura del mondo | sì | no |
| Cambio di mondo in singleplayer | corretto (stato azzerato a ogni avvio del server) | possibile evento falso |
| Ritardo | fino a 1 secondo | circa 1 secondo (parte ogni 20 tick) |
| Costo | una ricerca in mappa ogni 20 tick | nessuno |

**Proposta: A.** Ogni 20 tick del server leggo `SeasonHelper.getSeasonState(overworld)`
e confronto la sottostagione con l'ultima vista. Se è cambiata lancio
`FarmSeasonChangedEvent` sul bus NeoForge. Lo stato si azzera a ogni avvio del server.
Una sola classe (`SereneSeasonsBridge`) importa `sereneseasons.*`.

Sul client la stagione si legge allo stesso modo (Serene Seasons la sincronizza già).

### D4 - La curva del prezzo

Formula comune: `moltiplicatore = min + (1 − min) × f(volume / threshold)`, con
`f(0) = 1`. In entrambe le curve `threshold` è il volume a cui si è perso metà del margine.

- Iperbolica: `f(x) = 1 / (1 + x)`
- Esponenziale: `f(x) = 0,5^x`

Esempio con `threshold = 256`, `min = 0,5`, recupero 25% al giorno:

| Pezzi già venduti | Iperbolica | Esponenziale |
|---|---|---|
| 0 | 100% | 100% |
| 64 | 90% | 92% |
| 256 | 75% | 75% |
| 512 | 67% | 63% |
| 1024 | 60% | 53% |

Prezzo medio di uno stack da 64 venduto in un colpo (il prezzo cala durante lo stack):

| Volume di partenza | Iperbolica | Esponenziale |
|---|---|---|
| 0 | 94,7% | 96,0% |
| 256 | 73,6% | 73,0% |
| 1024 | 59,8% | 52,9% |

Vendere 1024 pezzi: tutti insieme rendono in media il 70% (iperbolica); 64 al giorno
per 16 giorni rendono l'80%. Aspettare conviene, senza essere obbligatorio.

Recupero (il volume perde il 25% al giorno):

| Dopo | Da 256 pezzi: volume → prezzo (iperb.) | Da 1024 pezzi: volume → prezzo (iperb.) |
|---|---|---|
| 0 giorni | 256 → 75% | 1024 → 60% |
| 1 giorno | 192 → 79% | 768 → 63% |
| 3 giorni | 108 → 85% | 432 → 69% |
| 7 giorni | 34 → 94% | 137 → 83% |

**Proposta: iperbolica.** Scende subito in modo visibile ma non precipita mai: anche
dopo vendite enormi ogni pezzo in più toglie poco, quindi non c'è un "muro". È anche
la più facile da spiegare: "a `threshold` pezzi hai perso metà del calo massimo".
L'esponenziale arriva al minimo più in fretta ed è più dura con chi vende molto.

### D5 - Il recupero

**Proposta.**
- Il volume cala di `recovery_per_day` del volume residuo per ogni giorno di gioco.
- Orologio: la differenza di `dayTime` dell'overworld tra un tick e l'altro, come fa
  Serene Seasons. Dormire fa passare la notte anche per il mercato; con
  `doDaylightCycle false` il mercato è fermo come le stagioni; `/time add 24000` vale
  un giorno (comodo per i test). Un salto all'indietro del tempo conta zero.
- Il recupero si applica a passi, ogni `recovery_interval_ticks` (default 1000, cioè
  24 volte al giorno). A ogni passo: `volume × (1 − recovery_per_day)^(tick trascorsi / 24000)`.
  Il risultato dopo un giorno è identico qualunque sia l'intervallo.
- Quando il moltiplicatore torna a 99,5% o più la voce viene cancellata: da lì è 100% esatto.
- "Giorni per tornare al 100%" in `/farmsim market` = giorni perché il moltiplicatore
  arrivi a 99,5%. Con la tabella sopra: 16 giorni da 256 pezzi, 21 da 1024. Il 95% arriva
  molto prima (8 e 12 giorni), quindi il comando mostra entrambi.

Costo per tick: una sottrazione e un confronto. Il ciclo sulle voci gira una volta
ogni 1000 tick e le voci sono al massimo quanti sono i prodotti venduti di recente.

Alternativa scartata: recupero a quota fissa (tot pezzi al giorno). Dà un numero di
giorni esatto ma punisce per mesi di gioco chi fa una vendita enorme una volta.

### D6 - Arrotondamento

Selling Bin lavora a interi. Con prezzi piccoli un arrotondamento per pezzo cancella
l'effetto (base 1 × 0,7 = 1).

**Proposta: riporto dei decimali.** Per ogni prodotto il mercato tiene la frazione non
pagata e la aggiunge al pezzo successivo. La somma pagata è sempre la parte intera
della somma esatta: l'errore totale resta sotto 1 unità (0,01 ¤) qualunque sia la quantità.
Con i prezzi del pack (25-600 unità a pezzo) la differenza per pezzo non si vede.

### D7 - Cosa mandare al client

Il client serve solo per i tooltip.

**Proposta.** Il server manda il **moltiplicatore già calcolato** per i soli prodotti
sotto il 100%. Il client non rifà nessun conto e non può sbagliare.
- All'ingresso: elenco completo (di solito poche voci).
- Poi: solo le voci la cui percentuale intera è cambiata, al massimo un pacchetto ogni
  `sync_interval_ticks` (default 100 = 5 secondi). Una vendita da 1 pezzo che non
  cambia la percentuale non manda niente.
- Dopo `reset` e dopo `/reload`: elenco completo.

Il prezzo base il client lo ha già (data map di Selling Bin), la stagione anche.

### D8 - KubeJS

- `FarmSimAPI` è una classe statica, raggiungibile con `Java.loadClass`.
- In più un file `kubejs.bindings.txt` nel jar crea il nome globale `FarmSim` negli script.
- Nessuna dipendenza da KubeJS, né a runtime né in compilazione.
- Stage (fase 4): `player.getTags().contains(stage)`.

---

## 3. Struttura del codice

Mod id `farmsim_core`, pacchetto `it.g4l1le07.farmsim`.

```
it.g4l1le07.farmsim
├─ FarmSimCore                    @Mod: registra config, data map, pacchetti, comandi
├─ api
│  ├─ FarmSimAPI                  facciata statica, documentata, usabile da KubeJS
│  ├─ FarmSeason, FarmSubSeason   enum miei (l'API non espone tipi di Serene Seasons)
│  └─ event.FarmSeasonChangedEvent
├─ season
│  ├─ SeasonTracker               unico punto che conosce la stagione; lancia l'evento
│  └─ SereneSeasonsBridge         unica classe che importa sereneseasons.*
├─ market
│  ├─ SaturationParams            record (threshold, min, recoveryPerDay)
│  ├─ SaturationModel             Java puro: curva, recupero, giorni al 100%
│  ├─ MarketState                 Java puro: volumi e riporti, vendita di n pezzi, reset
│  ├─ MarketSavedData             salvataggio NBT del MarketState
│  └─ MarketManager               servizio lato server: orologio, vendite, voci cambiate
├─ price
│  ├─ PriceSource                 interfaccia "prezzo base di uno stack"
│  └─ PriceSources                elenco delle fonti presenti
├─ data
│  └─ FarmSimDataMaps             data map `saturation` (e `seasons` nella fase 3)
├─ compat.sellingbin
│  ├─ SellingBinPriceSource       legge Currency.calculateValueFromSingleStack
│  └─ SellingBinHooks             chiamata dal mixin: prezzo del pezzo + registrazione
├─ bootstrap
│  ├─ FarmSimMixinPlugin          IMixinConfigPlugin con LoadingModList
│  └─ OptionalModMixins           Java puro: pacchetto del mixin → mod richiesta
├─ mixin                          solo classi mixin (Mixin vieta di caricarne altre da qui)
│  └─ sellingbin.SellingBinBlockEntityMixin
├─ network                        MarketSnapshotPayload, MarketUpdatePayload
├─ command.FarmSimCommands
├─ config.FarmSimConfig           server e client
└─ client                         (caricato solo sul client)
   ├─ FarmSimClient               @Mod(dist = CLIENT)
   ├─ ClientMarketCache           moltiplicatori ricevuti
   └─ TooltipHandler              fase 3
```

Regole:
- `SaturationModel` e `MarketState` non importano niente di Minecraft: si provano con JUnit.
- Le classi in `compat.*` e `mixin.*` di una mod facoltativa si caricano solo se quella
  mod c'è. Il plugin dei mixin ricava la mod dal nome del pacchetto del mixin
  (`mixin.sellingbin` → `selling_bin`) e chiede a `LoadingModList`.
- Niente classi client fuori da `client`. Il server dedicato non le carica mai.

`neoforge.mods.toml`: `sereneseasons` obbligatoria, `AFTER`, `BOTH`. `selling_bin`,
`farmingforblockheads`, `kubejs` facoltative, `AFTER`, `BOTH`. Senza Serene Seasons
NeoForge ferma l'avvio e mostra la sua schermata "manca la mod Serene Seasons".

---

## 4. Dati salvati e pacchetti

**Stato del mercato**: `SavedData` nell'overworld, file `data/farmsim_core_market.dat`.
Un mercato unico per mondo, condiviso da tutti i giocatori e da tutte le dimensioni.

```
version: 1
last_day_time: long        ultimo dayTime visto
pending_ticks: int         tick non ancora trasformati in recupero
entries: [ { key: "minecraft:wheat", volume: double, carry: double } ]
```

Il file si segna "da salvare" solo a una vendita o a un passo di recupero che cambia
qualcosa; lo scrive il salvataggio automatico del mondo. Chiavi di item spariti
vengono ignorate con una riga nel log.

**Pacchetti** (server → client): `farmsim_core:market_snapshot` (elenco completo
item → moltiplicatore) e `farmsim_core:market_update` (solo le voci cambiate).

---

## 5. Comandi

| Comando | Chi | Cosa mostra |
|---|---|---|
| `/farmsim season` | operatori | stagione, sottostagione, giorno, giorni al prossimo cambio |
| `/farmsim market` | tutti | prodotti sotto il 100%, dal più saturo, massimo 10 righe |
| `/farmsim market <item>` | tutti | prezzo base, stagione, saturazione, prezzo finale, giorni al 95% e al 100% |
| `/farmsim market reset <item>` | operatori | azzera un prodotto |
| `/farmsim market reset all` | operatori | azzera tutto |

La radice `/farmsim` non ha requisiti; i permessi stanno sui singoli rami.

---

## 6. Config

Server (`config/farmsim_core-server.toml`, NeoForge la manda da sola ai client):

| Chiave | Default | Significato |
|---|---|---|
| `saturation.enabled` | `true` | saturazione attiva |
| `saturation.global_min_multiplier` | `0.25` | pavimento assoluto: nessun dato può scendere sotto |
| `saturation.recovery_interval_ticks` | `1000` | ogni quanto si applica il recupero |
| `saturation.sync_interval_ticks` | `100` | intervallo minimo tra due invii ai client |
| `saturation.default_threshold` | `256` | riserva globale |
| `saturation.default_min` | `0.5` | riserva globale |
| `saturation.default_recovery_per_day` | `0.25` | riserva globale |
| `season.check_interval_ticks` | `20` | ogni quanto il tracker legge la stagione |

Client (`config/farmsim_core-client.toml`): modo del tooltip (fase 3).

---

## 7. API pubblica

```java
public final class FarmSimAPI {
    static FarmSeason getSeason();                       // stagione attuale (overworld)
    static FarmSubSeason getSubSeason();
    static boolean isSaturationEnabled();
    static double getSaturationMultiplier(ItemStack s);  // 1.0 = nessuna saturazione
    static int getBasePrice(ItemStack s);                // un pezzo, senza saturazione, in unità di Selling Bin
    static double getUnitSellPrice(ItemStack s);         // prossimo pezzo, con saturazione
    static long getSellPrice(ItemStack s);               // tutto lo stack venduto ora, pezzo per pezzo
    static long recordSale(MinecraftServer srv, ItemStack s);   // vendita fatta da un altro canale
}
```

Sul server i valori sono quelli veri; sul client quelli ricevuti dal server.
`recordSale` non è nelle tue richieste: serve se in futuro uno script KubeJS vende per
un'altra via (per esempio un Vendor) e vuole lo stesso mercato. Costa poche righe; se
non la vuoi la tolgo.

Da KubeJS: `FarmSim.getSaturationMultiplier('minecraft:wheat')`.

---

## 8. Test

Prima di scrivere i test della fase 2 uso la skill `testing-strategy`. Idea di partenza:

- **JUnit, Java puro** (`gradlew test`): curva monotòna e dentro i limiti; volume 0 → 1,0;
  volume enorme → `min`; pavimento globale; vendita di n pezzi = somma dei singoli;
  riporto dei decimali (somma pagata = parte intera della somma esatta); prezzo 0;
  prezzo vicino a `Integer.MAX_VALUE` senza overflow; recupero a passi = recupero in un
  colpo; cancellazione a 99,5%; giorni al 100%.
- **GameTest di NeoForge** nell'ambiente di sviluppo, con Selling Bin e Serene Seasons
  veri: cassa piazzata, vendita con `sell(false)`, `sell(true)`, auto-vendita con
  tramoggia; il valore in `storedValue` è uguale a quello dell'API; le anteprime
  (tooltip, slot, tramoggia che inserisce) non muovono il volume.
- **Avvio** client e server dedicato, con e senza le tre mod facoltative: log senza
  errori né avvisi nuovi.
- **Prova in concept-dev** a fine fase, più i passi precisi per te.

Costruzione con un comando: `gradlew build` (compila, esegue i test JUnit, produce il jar).

---

## 9. Dove non sono d'accordo con la richiesta

**a) "I prodotti di base saturano prima, quelli premium dopo".** Se la soglia è in
pezzi e il premium ha la soglia più alta, succede il contrario di quello che serve:
un limone vale 16 volte il grano, e con una soglia di 1024 pezzi il mercato dei limoni
non si satura mai (servirebbe vendere 1 sun). La saturazione colpirebbe solo chi
coltiva grano all'inizio e lascerebbe libero chi ha già le colture ricche.

Propongo di ragionare in **valore**: il mercato del premium è più "profondo" in
monete, ma la soglia in pezzi è più bassa.

| Fascia | Prezzo | `threshold` | Valore alla soglia | Vendendo 64 pezzi al giorno, ogni giorno |
|---|---|---|---|---|
| Base | 0,25 ¤ | 384 | 96 ¤ | prezzo medio 82% |
| Ortaggi | 0,5 ¤ | 256 | 128 ¤ | 77% |
| Frutta | 1 ¤ | 192 | 192 ¤ | 73% |
| Premium | 4 ¤ | 128 | 512 ¤ | 68% |

Così "il base satura prima" è vero in monete (96 ¤ contro 512 ¤) e nessuna coltura
sfugge. `min = 0,5` e recupero 25% per tutte. Sono numeri di partenza da tarare giocando.

**b) Dove stanno questi default.** La fascia di ogni prodotto è in `fs_tabella.js`.
Per non duplicarla, la data map `saturation` la genera KubeJS dalla tabella, come fa
già per i prezzi: circa 10 righe in `fs_mercato.js` e un campo in più in `FS_FASCE`.
La cartella del pack per me è in sola lettura: ti preparo le righe e le aggiungi tu,
oppure mi autorizzi a toccare quel file. La mod da sola (per chi la usa fuori dal tuo
pack) usa la riserva globale della config.

**c) Prodotti doppi.** Nella tabella ci sono due pomodori (Farmer's Delight e Farm & Charm),
due cipolle, due mais. Con un mercato per item basta alternarli per dimezzare la
saturazione. Per questo ho aggiunto il campo facoltativo `group`: i prodotti con lo
stesso gruppo condividono il volume. Anche questo lo genererebbe KubeJS.

**d) Tooltip "di stagione / fuori stagione".** La mod non può saperlo dai tag di Serene
Seasons (stanno sui semi) né dal prezzo. Propongo una seconda data map,
`farmsim_core:seasons` (item → stagioni), generata da KubeJS dalla tabella. Se per un
item manca, il tooltip salta quella parte. Si decide nella fase 3.

**e) Fase 4 e licenza di FFB.** Tecnicamente fattibile solo con mixin. La licenza di
FFB non li vieta e non li permette: vedi `RICERCA.md` cap. 6.

---

## 10. Rischi

| Rischio | Contromisura |
|---|---|
| Un aggiornamento di Selling Bin cambia `sell()` | prima di applicare il mixin il plugin controlla la forma di `sell()` (una sola scrittura di `storedValue`); se non torna il mixin resta fuori, errore chiaro nel log e avviso in `/farmsim market`, il gioco parte |
| MixinExtras inserisce `@WrapOperation` in una fase tardiva, dopo il plugin dei mixin | lo stato dell'aggancio passa a "confermato" alla prima vendita che ci passa (scoperto e risolto nella fase 2) |
| Per compilare il mixin servono le librerie annidate di Selling Bin | sono MIT: le prendo da Modrinth; se non ci sono, scrivo il mixin senza usare i tipi di Selling Bin (`@Coerce` o bersaglio per nome) |
| L'ordine delle voci nella data map non è quello che mi aspetto | test dedicato nella fase 2; il merger "item batte tag" copre il caso |
| `/reload` di KubeJS a ogni cambio stagione | lo stato del mercato è nel `SavedData`, non nei dati: non viene toccato |
| Auto-vendita a ogni tick | il gancio costa una ricerca in mappa per pezzo venduto, niente quando la cassa è vuota |
| Valori molto alti | conti in `double`/`long`, scrittura nel campo intero con saturazione a `Integer.MAX_VALUE` |

---

## 11. Decisioni che aspetto da te

Per ognuna c'è la mia raccomandazione. Se ti vanno tutte bene basta "ok al piano".

| # | Decisione | Raccomandato | Alternativa |
|---|---|---|---|
| 1 | Curva (D4) | iperbolica `1/(1+x)` | esponenziale `0,5^x` |
| 2 | Soglie per fascia (9a) | in valore: 384 / 256 / 192 / 128 pezzi | alla lettera: premium con soglia in pezzi più alta |
| 3 | Recupero (D5) | 25% del volume residuo al giorno | quota fissa di pezzi al giorno |
| 4 | Orologio del recupero (D5) | ora del giorno: dormire conta, come per le stagioni | tempo di gioco reale: dormire non conta |
| 5 | Formato dati (D2) | data map + riserva globale nella config | cartella di JSON propri con la riserva dentro |
| 6 | Arrotondamento (D6) | riporto dei decimali | arrotondamento pezzo per pezzo |
| 7 | Gruppi di prodotti (9c) | sì, campo `group` facoltativo | no, un mercato per item |
| 8 | Default per fascia (9b) | generati da KubeJS; ti do io le righe per `fs_mercato.js` | mi autorizzi a modificare quel file |
| 9 | `recordSale` nell'API (cap. 7) | sì | no |

Rimandate alla loro fase, ma ti anticipo la proposta:
- **Tooltip (fase 3)**: sostituire la riga di Selling Bin con la mia; una riga corta
  sempre visibile (prezzo attuale e percentuale se saturo), dettagli con Shift.
- **Licenza della mod (fase 5)**: MIT. È la più semplice per i modpack ed è la stessa
  di Selling Bin.

---

## 12. Estensione: prezzo del vino con l'età (proposta del 15 nov 2026)

**Approvata il 15 nov 2026**: curva della tabella D14 e le 5 scelte raccomandate. In più:
il tooltip con Shift dice dove invecchia il vino e quanto più in fretta in cantina.

**Contesto.** Il processore `wine_age_processor` di Selling Bin 1.6 cerca
`net.satisfy.vinery.core.components.WineYearComponent`; Vinery 1.5.6 l'ha spostata in
`core.component`, quindi `NoClassDefFoundError` appena si vende un vino con l'età o se ne
guarda il tooltip. Il pack l'ha tolto: oggi ogni vino vale 4,62 ¤ qualunque età abbia.
Richiesta: vino giovane al prezzo attuale, ×2,5 del costo a 1 anno, poi un po' di più ogni
anno fino a un tetto; età e prezzo nel tooltip; Vinery facoltativa; se manca o cambia,
nessun crash, errore chiaro nel log, vino al prezzo base. La mod resta 1.0.0 (non è
ancora pubblicata).

**Cosa offre Vinery 1.5.6** (javap sul jar di concept-dev):
- `net.satisfy.vinery.core.wine.WineYears`, metodi pubblici statici con soli tipi di
  Minecraft: `hasWineYear(ItemStack)`, `getWineAgeDays(ItemStack, Level)`,
  `getWineAgeYears(ItemStack, Level)`.
- Età in giorni = giorni di mondo (`Level.getGameTime() / 24000`) dal giorno in cui il vino
  è nato, più il bonus della cantina (deposito senza luce del cielo: ×1,5, config
  `cellarAgingMultiplier`). Anni = giorni / `daysPerYear` (24 nel pack; il valore è
  scritto nel vino quando nasce, nel componente che si è appena spostato).
- Il tooltip di Vinery mostra "Age: N" in anni interi.
- `getGameTime` è lo stesso su client e server: il tooltip calcola la stessa età della cassa.

### D9 - Dove entra l'età nel prezzo

Un moltiplicatore dell'età sul prezzo base, prima della saturazione:
`pagato = arrotonda(base × età) × saturazione` (con il riporto dei decimali di D6).
Una sola funzione, chiamata in due punti:
1. `SellingBinHooks`: la base del pezzo che manda la cassa (il prezzo del vino giovane,
   dalla data map di Selling Bin) passa per l'età, poi va al mercato. Livello: quello della
   cassa.
2. `PriceSources.basePrice(stack)`: API, tooltip, `/farmsim market` e KubeJS vedono lo stesso
   prezzo. Livello: l'overworld sul thread del server, quello del client sul client
   (`ClientLevelAccess`).

La saturazione resta per prodotto o gruppo: un vino di 3 anni e uno giovane dividono lo
stesso mercato (`vino_rosso` nel pack) e contano un pezzo ciascuno.

### D10 - Come leggere l'età senza dipendere da Vinery

| | A. Riflessione (`MethodHandle`) | B. `compileOnly` + chiamate dirette |
|---|---|---|
| Classe o metodo spostato | lo so all'avvio: errore chiaro, prezzo base | lo scopro alla prima chiamata (`NoClassDefFoundError` da catturare) |
| Riferimenti a Vinery nel jar | nessuno, solo nomi in stringhe in una classe | nel pacchetto `compat.vinery`, caricato solo con Vinery |
| Firme controllate dal compilatore | no: le controllano l'avvio e i GameTest | sì |
| Caso "Vinery cambiata" provabile con JUnit | sì, con classi finte | difficile |

**Proposta: A.** È proprio il caso "la classe cambia" della richiesta. All'avvio cerco
`WineYears` e i tre metodi con le firme attese. Se manca qualcosa: una riga ERROR ("Vinery
1.5.6: non trovo `WineYears.getWineAgeYears(ItemStack, Level)`, i vini si vendono al prezzo
base") e l'età vale 1. Anche le chiamate sono protette: un'eccezione dentro Vinery dà una
riga ERROR una volta sola, prezzo base, il gioco continua.
Senza Vinery ma con voci `aging` nei dati: una riga WARN all'avvio ("N voci di età, ma
Vinery non c'è: prezzo base"). Senza Vinery e senza voci: nessuna riga.
I GameTest compilano contro Vinery (solo nel loro source set) per creare vini con l'età:
se Vinery cambia le firme, se ne accorgono loro.

### D11 - I dati: data map `farmsim_core:aging`

`data/<namespace>/data_maps/item/aging.json`, chiavi item o tag come le altre:

```json
{ "values": { "#vinery:red_wine": { "source": "vinery", "multipliers": [1.0, 1.6667, 1.8333, 2.0, 2.1667, 2.3333] } } }
```

- `multipliers[n]` = moltiplicatore del prezzo base a `n` anni interi; oltre l'ultimo vale
  l'ultimo (il tetto). Da 1 a 100 valori, ognuno maggiore di 0.
- `source`: chi dà l'età. Per ora solo `vinery` (facoltativo, è il default): lascia spazio
  ad altre mod senza cambiare formato.
- Età non leggibile (Vinery assente o cambiata, vino senza componente dell'età, per
  esempio dalla modalità creativa): moltiplicatore 1, cioè prezzo base.
- Sincronizzata ai client (serve al tooltip), non obbligatoria per entrare nel server.
- Il pack la genera da KubeJS come saturazione e stagioni: la curva si cambia senza
  ricompilare la mod.

### D12 - Anni interi o giorno per giorno

| | A. Anni interi | B. Giorno per giorno |
|---|---|---|
| Coerenza con Vinery | stesso numero del suo "Age: N" | il prezzo cambia ogni giorno, Vinery mostra anni interi |
| Cosa leggo da Vinery | due metodi pubblici | anche `daysPerYear`, che sta solo nel componente appena spostato |
| Gioco | un salto di prezzo a ogni anno | sale piano, senza salti |

**Proposta: A.**

### D13 - Tooltip e API

```
Sells for 7.70 Spur each · 1 year old · market saturated -10%       sempre
  Full price: 7.70 Spur                                              con Shift, se saturo
  Young wine: 4.62 Spur · at 2 years: 8.47 Spur                      con Shift
  These 4 pieces: 27.72 Spur
```

- Vino di 0 anni: "· young"; al tetto la riga con Shift dice "price already at its peak".
- Traduzioni in inglese e italiano ("1 anno", "3 anni", "giovane").
- API: `getBasePrice` include l'età (documentato); in più `getAgeYears(ItemStack)` (−1 se
  non si sa) e `getAgeMultiplier(ItemStack)`, raggiungibili da KubeJS come `FarmSim`.

### D14 - Curva proposta

In multipli del costo degli ingredienti, come le regole del pack (lavorato ×1,5,
invecchiato ×2,5). Moltiplicatore della data map = multiplo / 1,5. Vino: costo 3,08 ¤
(0,4 bottiglie di succo + zucchero), uva cruda equivalente 2,18 ¤ (1,2 uve + zucchero).

| Anni | × costo | Data map | Prezzo vino | Rispetto all'uva cruda |
|---|---|---|---|---|
| 0 | 1,5 | 1,000 | 4,62 ¤ | ×2,1 |
| 1 | 2,5 | 1,667 | 7,70 ¤ | ×3,5 |
| 2 | 2,75 | 1,833 | 8,47 ¤ | ×3,9 |
| 3 | 3,0 | 2,000 | 9,24 ¤ | ×4,2 |
| 4 | 3,25 | 2,167 | 10,01 ¤ | ×4,6 |
| 5 e oltre | 3,5 | 2,333 | 10,78 ¤ | ×5,0 |

Tempo: 1 anno = 24 giorni = 8 ore di gioco (circa 5 ore e 20 in cantina). Tetto a 5 anni =
40 ore (circa 27 in cantina). Confronto: oolong ×2,0 sulle foglie crude, formaggio ×2,5:
da 1 anno in su il vino è il prodotto più redditizio del pack.

### D15 - Test

JUnit (Java puro):
- curva: anno 0, anno n, oltre l'ultimo (tetto), età sconosciuta = 1, lista di un valore,
  arrotondamento, prezzi vicini a `Integer.MAX_VALUE` senza overflow;
- lettura dell'età con classi finte: tutto presente; classe assente; metodo con firma
  diversa (il messaggio nomina il metodo); metodo che lancia (prezzo base, un solo log);
- `ClassIsolationTest`: nessuna classe della mod nomina `net/satisfy/vinery`.

GameTest con Vinery nell'ambiente di sviluppo:
- vini di 0, 24, 48 e 240 giorni (`WineYears.setWineAgeDays`) venduti in una cassa vera:
  `storedValue` = preventivo dell'API = base × curva (× saturazione);
- righe del tooltip: età, prezzo, "young", tetto;
- vino senza componente dell'età: prezzo base.

GameTest senza Vinery (`-Pwith_vinery=false`, e nel giro "senza facoltative"): un item con
voce `aging` nella data map di prova si vende al prezzo base; nel log la riga WARN, nessun
errore.

Poi prova in concept-dev con il jar nuovo e la data map scritta da KubeJS.

### Cosa cambia

- Mod: `compat.vinery` (lettura per riflessione e stato), curva in Java puro, data map
  `aging`, D9 in `SellingBinHooks` e `PriceSources`, righe del tooltip, API, traduzioni,
  `neoforge.mods.toml` (Vinery facoltativa), ambiente di sviluppo con Vinery 1.5.6 e
  Architectury, test, README, `docs/KUBEJS.md`, CHANGELOG (sotto 1.0.0), DIARIO, TEST.
- Pack: `fs_mercato.js` scrive `aging.json` per `#vinery:red_wine` e `#vinery:white_wine`.

### Rischi

| Rischio | Cosa faccio |
|---|---|
| Vinery cambia di nuovo nome o firma | controllo all'avvio, ERROR chiaro, prezzo base |
| Il tempo del client arriva qualche tick dopo | al cambio d'anno il tooltip può restare indietro un attimo; la cassa usa sempre il server |
| Foundation è dentro il jar di Vinery (jar-in-jar) | da verificare nell'ambiente di sviluppo; se non parte, la scarico a parte da Modrinth |
| Arrotondamento di base × età | intero più vicino: meno di 0,005 ¤ a pezzo |

### Decisioni che aspetto da te

Se ti vanno tutte bene basta "ok al piano".

| # | Decisione | Raccomandato | Alternativa |
|---|---|---|---|
| 1 | Curva (D14) | +0,25 l'anno dopo il primo, tetto a 5 anni (×3,5 del costo) | tetto più basso (3 anni, ×3,0) o più alto |
| 2 | Lettura dell'età (D10) | riflessione, controllo all'avvio | `compileOnly` e chiamate dirette |
| 3 | Passo del prezzo (D12) | anni interi, come Vinery | giorno per giorno |
| 4 | Dove sta la curva (D11) | data map generata da KubeJS | config della mod |
| 5 | API (D13) | aggiungo `getAgeYears` e `getAgeMultiplier` | solo `getBasePrice` con l'età |

## 13. Revisione dopo la prova in gioco del 16 nov 2026 (proposta)

Richiesta in 9 punti dopo la prova in gioco (screen in `farming-simulator/screens`, 16 nov):
solo inglese, prezzi interi, tooltip da rifare, stagione applicata dalla mod senza
`/reload`, pagamento a valore nel mercato di FFB, licenze come articoli del mercato, tooltip
della cassa di Selling Bin, due possibili bug, documenti. La mod resta 1.0.0 (non è
pubblicata).

### 13.1 Cosa ho verificato

- **Screen.**
  - I vini con Shift mostrano 8-10 righe: "Market shared with" elenca 12 vini con il nome della mod.
  - Il gruppo della lana in `/farmsim market` si chiama "Chambray Wool, Jacquard Wool, Linen, ...".
  - Le percentuali hanno un decimale ("99.2% of the price, 95% now").
  - La cassa mostra "Currencies: 0.78 Spurs, 0.1 Bevels, ...".
- **Bug (a), vini senza prezzo alle 16:19.**
  - In concept-dev il gioco è partito alle 16:20:29 (prima riga del log) e la sessione precedente era finita il 15 nov alle 23:50. Quindi gli screen 161908 e 161911 vengono da un'altra istanza, che non ho guardato (la concept è intoccabile).
  - In concept-dev i vini hanno il prezzo dal primo screen (16:22, entrato nel mondo alle 16:21:58).
  - Ipotesi: nell'altra istanza c'erano un jar o script del pack più vecchi, senza i prezzi del vino del 15 nov.
- **Bug (b), tè senza prezzo.** Non è della mod:
  - "Green Tea" è `herbalbrews:green_tea` (la bevanda; `herbalbrews:green_tea_block` è la tazza posata), le tazze sono di Bountiful Fares (`bountifulfares:*_tea_bottle`). Correzione del 18 nov: prima qui c'era l'id del blocco;
  - nessuno dei due è in `fs_tabella.js`, quindi Selling Bin non dà loro nessun valore;
  - del tè il pack prezza solo foglie e tè essiccati.
- **Numismatics 1.1.0** (licenza LGPL):
  - monete `spur` 1, `bevel` 8, `sprocket` 16, `cog` 64, `crown` 512, `sun` 4096 (enum `Coin`, campo `value`);
  - aggiunge al font normale di Minecraft le icone delle 6 monete, caratteri ``-`` (`assets/minecraft/font/default.json`). Le icone delle monete si possono quindi scrivere in qualunque testo (tooltip, chat, prezzo del mercato) senza codice di disegno, se Numismatics c'è sul client;
  - banca: `Numismatics.BANK.getAccount(player)` → `BankAccount.getBalance()` e `deduct(int, ...)`, in spur, lato server.
- **Farming for Blockheads:**
  - un'offerta costa `count` pezzi di un ingrediente;
  - il testo del prezzo viene da `FarmingForBlockheads.getDefaultPaymentComponent(Payment)`, usato dallo schermo del mercato, dal tooltip dell'offerta e da JEI (oppure dal campo `tooltip` del pagamento nella ricetta);
  - l'acquisto: `isReadyToBuy()` (già agganciato) poi `onItemBought()`, che toglie `count` pezzi dal riquadro del pagamento.
- **Selling Bin:** il tooltip "Currencies" sulla freccia della cassa viene da `Currency.getListOfCurrenciesFromValue(valute, valore in cassa, true)`, chiamato da `SellingBinScreen.render`.
- **Vinery:** la riga "Age: N" è la chiave `tooltip.vinery.age`; quella "Days Left to Improve Quality" è sua anche lei.
- **KubeJS** (`TagWrapperStages`): uno stage è un tag del giocatore; `Stages.add()` lo manda ai client e lancia gli eventi degli stage (li usano FTB Quests e XMod).
- **Pack:**
  - il `/reload` a ogni cambio di stagione (`fs_stagione.js`) rigenera i prezzi di Selling Bin (`fs_mercato.js`) **e anche i contratti di Bountiful** (`fs_contratti.js`: obiettivi di stagione comuni, fuori stagione rari e pagati di più);
  - se la mod applica la stagione ai prezzi, il reload serve ancora ai contratti.

### 13.2 Proposta, punto per punto

**1. Solo inglese.** `it_it.json` resta nel repository ma non va nel jar (escluso nel build). I
testi che oggi mostra il gioco sono già in inglese; README e documenti restano in italiano.

**2. Prezzi interi.**
- Nei conti restano i decimali; a schermo il prezzo si arrotonda all'intero più vicino, con il separatore delle migliaia ("2,759").
- Valgono anche per le percentuali ("90%", non "90.1%"), per la cassa e per i comandi.
- Per le cifre grandi due formati, da vedere a schermo (punto 3):
  - **A, un numero** con l'icona dello spur: `43 ●`, `2,759 ●`. Dove Numismatics manca, il nome della moneta più piccola ("43 Spur");
  - **B, monete miste** con le icone: `5 ◉ 3 ◎ 7 ●` (crown, cog, spur), dalla più grande, senza gli zeri.

**3. Tooltip.**
- Senza Shift una riga: prezzo · stagione oppure età · calo del mercato se c'è.
- Con Shift al massimo tre righe corte, scelte in quest'ordine:
  1. prezzo pieno e recupero ("Full 49 · 95% in 3 days") se il mercato è saturo, altrimenti per il vino il prezzo dell'anno dopo ("Next year 47");
  2. lo stack in mano ("64 pieces: 2,560"), se più di 1;
  3. il mercato del gruppo ("Market: Red wines").
- Spariscono "Ages anywhere, even in a chest" e l'elenco dei prodotti del gruppo. Il bonus della cantina diventa "Ages faster in a dark cellar" solo se non c'è altro da dire.
- **Nome del gruppo**: nuovo campo `group_name` nella data map `saturation` (testo o componente), per esempio `"group": "wool", "group_name": "Wool"`. Basta su una voce del gruppo. Se manca: la chiave di traduzione `farmsim_core.market_group.<id>`, poi l'id. Lo usano anche `/farmsim market` e `/farmsim market <item>`.
- **Doppioni:** "Fertile Seasons" di Serene Seasons resta suo (noi diciamo solo "in season / out of season", come oggi). Per l'età del vino c'è una scelta da fare (sotto).
- **Due varianti grafiche:** dopo il tuo ok costruisco le due (A e B qui sotto) dietro un'opzione temporanea della config client. Faccio uno screen vero di ognuna in concept-dev (grano saturo con Shift, vino invecchiato con Shift, stack, cassa, mercato FFB); scegli tu, l'altra la tolgo.

  ```
  Variante A (numero)                         Variante B (monete)
  Sells for 43 ● · out of season · -12%       Sells 5◎ 3● · out of season · ▼12%
    Full 49 ● · 95% in 3 days                   Full 6◎ 1● · 95% in 3 days
    64 pieces: 2,560 ●                          64 pcs: 5◉
    Market: Red wines                           Market: Red wines
  ```

**4. Stagione in tempo reale.**
- Nuovo moltiplicatore "fuori stagione": config server `season.out_of_season_multiplier` (default 1,5) e, per prodotto, campo facoltativo `out_of_season_multiplier` nella data map `seasons`.
- Il pack ha prezzi interi fissi di stagione e fuori stagione (base 1→2, ortaggi 2→3, frutta 4→6, premium 16→25): in `docs/KUBEJS.md` scrivo che il pack deve mettere per ogni prodotto `out_of_season_multiplier` = prezzo fuori stagione / prezzo di stagione (2 per la fascia base, 1,5 per gli ortaggi e la frutta, 1,5625 per i premium), così tooltip e cassa danno esattamente quei numeri. Un test lo verifica (GameTest: vendita vera alla cassa fuori stagione dei quattro casi, e prezzo del tooltip).
- La mod lo applica al prezzo base (vendita vera alla cassa, tooltip, comandi, API) prima di età e saturazione, leggendo la stagione ogni secondo come oggi. Prodotti senza stagioni nella data map: nessun cambio.
- Nel pack i prezzi di Selling Bin diventano fissi (sempre "di stagione"). Il `/reload` per i prezzi non serve più.
- Contratti (scelta dell'utente): il pack li gestisce in KubeJS con quattro decreti stagionali generati una volta sola, senza reload e senza mixin su Bountiful. Alla mod servono solo la stagione attuale e l'evento di cambio stagione leggibili da KubeJS: verificato in gioco il 16 nov e documentato in `docs/KUBEJS.md` ("Contratti stagionali senza /reload").
- La pagina dei valori di Selling Bin in JEI/EMI mostra il prezzo fisso: è sua, non la tocco.

**5. Pagamento a valore nel mercato di FFB.**
- Un'offerta pagata in monete vale `count × valore della moneta`. I valori delle monete si leggono dalla data map `selling_bin_currencies` che il pack già scrive, o da Numismatics: niente doppioni.
- "Pronto a comprare" se le monete nel riquadro del pagamento e in tasca (e in banca, se scelto) bastano. Si estende il mixin che c'è già su `isReadyToBuy`.
- All'acquisto un nuovo mixin su `onItemBought` addebita il valore al posto dei `count` pezzi FFB:
  - prima il riquadro del pagamento, poi le monete in tasca dalla più piccola, poi la banca;
  - il resto in monete grandi in tasca (a terra se è piena).
- Sicurezza e niente duplicazioni:
  - addebito solo sul server, nello stesso clic in cui il server ha appena verificato che i soldi bastano (stesso tick, stesso thread);
  - l'oggetto esce solo se l'addebito riesce;
  - Shift+clic passa dallo stesso punto.
- Il client fa lo stesso conto solo per non mostrare acquisti che il server rifiuterebbe. Il saldo della banca gli arriva con il pacchetto delle licenze, ogni secondo con il mercato aperto.
- Prezzo a schermo come valore, nel formato scelto al punto 2. Lo fa un mixin su `getDefaultPaymentComponent`, che copre schermo, tooltip e JEI; in alternativa, senza mixin, il pack scrive il testo nel campo `tooltip` del pagamento.
- `/negozio cambia` non servirà più.

**6. Licenze come articoli** (scelta sotto). Proposta consigliata, **voce di data map**:
- il pack registra con KubeJS un oggetto per licenza (`farmingsim:license_farmer`, `farmingsim:license_mechanized`, `farmingsim:license_enterprise`), con la sua icona; gli stage hanno gli stessi nomi (`license_farmer`, ...);
- la data map `farmsim_core:license_grant` dice quale stage dà, e se ne richiede un altro prima (`requires`);
- comprato al mercato: lo stage arriva subito (con l'API di KubeJS se c'è, così FTB Quests se ne accorge; altrimenti come tag) e l'oggetto sparisce;
- se arriva in altro modo (premio di una quest), tasto destro per attivarlo;
- chi ha già la licenza vede l'offerta con il lucchetto "Already owned" e il server rifiuta l'acquisto.

**7. Cassa di Selling Bin** (scelta sotto). Proposta consigliata: al posto delle 6 righe una sola, "Stored: 78 ●" (formato del punto 2). Un mixin piccolo su `getListOfCurrenciesFromValue`, solo sul client.

**8. I due bug.**
- (a) Chiuso: gli screen delle 16:19 erano di un'altra istanza, usata per errore (risposta dell'utente). Nessun lavoro.
- (b) È un dato del pack: in `docs/KUBEJS.md` elenco gli oggetti di tè e caffè senza prezzo (`herbalbrews:*_tea`, `coffee`, `milk_coffee`, `bountifulfares:*_tea_bottle`), da aggiungere a `FS_LAVORATI` se vuoi che si vendano.

**9. Documenti e prove.**
- `docs/KUBEJS.md` con tutto quello che il pack deve cambiare: prezzi fissi, ×4, `group_name`, valori delle monete, articoli-licenza, riga del pagamento, tè.
- Test, `CHANGELOG.md` (sotto 1.0.0) e alla fine l'elenco delle prove da fare a schermo.

### 13.3 Ordine dei lavori

Un commit per passo; dopo ogni passo build e test.
1. Solo inglese, prezzi interi, nome dei gruppi, comandi (`/farmsim market`) ripuliti.
2. Le due varianti del tooltip e della cassa → screen veri → la tua scelta → tolgo l'altra.
3. Stagione in tempo reale.
4. Pagamento a valore nel mercato (con la banca, se scelto).
5. Licenze come articoli.
6. Verifica dei bug, `docs/KUBEJS.md`, prova completa in concept-dev, code review, CHANGELOG, diario, elenco delle prove a schermo.

### 13.4 Mixin

Oggi due: Selling Bin `sell` e FFB `isReadyToBuy`. Dopo, fino a quattro di più, tutti
controllati dal plugin prima di applicarli (se la mod di destinazione cambia: il gioco parte,
la funzione si spegne, errore nel log):
- FFB `onItemBought` (addebito a valore);
- FFB `getDefaultPaymentComponent` (testo del prezzo; evitabile se lo scrive il pack);
- Selling Bin `Currency.getListOfCurrenciesFromValue` (cassa; solo se non scegli di lasciarla com'è).

### 13.5 Test

- **JUnit:**
  - arrotondamento e formati A/B, con le icone e senza;
  - scomposizione in monete e resto (casi limite: 0, prezzo esatto, solo monete grandi, tasca piena);
  - moltiplicatore di stagione;
  - nome del gruppo.
- **GameTest** (FFB e Selling Bin veri, monete di prova nella data map delle valute):
  - acquisto con monete miste e resto giusto;
  - soldi che non bastano, nessuna perdita;
  - Shift+clic;
  - licenza comprata una volta sola, prerequisito;
  - prezzo fuori stagione in vendita vera alla cassa;
  - righe del tooltip (al massimo 3 con Shift).
- **La banca di Numismatics** non si può provare nei GameTest senza portare Create nell'ambiente di sviluppo: la provo in concept-dev.
- **concept-dev:** prova completa con gli script del pack aggiornati in una copia temporanea.

### 13.6 Rischi

| Rischio | Cosa faccio |
|---|---|
| Duplicazione di monete o articoli | addebito solo sul server nello stesso clic; GameTest su ogni modo di prendere dal cestino |
| Icone delle monete senza Numismatics sul client | uso le icone solo se Numismatics è caricata; altrimenti il nome della moneta |
| Addebito in banca non annullabile | solo se lo scegli; prima la tasca, poi la banca |
| Arrotondare prezzi piccoli (0,6 → 1) | dopo il ×4 il minimo è 1; i conti restano esatti |

### 13.7 Scelte

Decise dall'utente il 16 nov 2026:

| # | Scelta | Motivo dato dall'utente |
|---|---|---|
| 1 | Licenze: data map `license_grant` + oggetti registrati dal pack | ogni licenza ha la sua icona; la mod non si lega al pack e resta riutilizzabile |
| 2 | Età del vino nella nostra riga; tolgo la riga "Age" di Vinery | una riga sola con prezzo ed età, senza doppioni |
| 3 | Banca di Numismatics: sì, dopo le monete in tasca, con interruttore nella config del server | chi ha messo i soldi in banca si aspetta di pagare senza ritirarli; se dà problemi si spegne |
| 4 | Cassa di Selling Bin: una riga "Stored: 78" nel formato dei tooltip | pulita; le monete miste sarebbero un altro elenco da leggere |
| 5 | Contratti: niente `/reload` e niente mixin su Bountiful; li gestisce il pack in KubeJS (quattro decreti stagionali generati una volta, quello giusto messo all'apertura della bacheca) | alla mod basta che stagione ed evento siano leggibili da KubeJS: verificato e documentato |
| 6 | Bug (a), vini senza prezzo alle 16:19: chiuso | screen fatti per errore in un'altra istanza |

Piano approvato il 17 nov 2026 con due correzioni (già riportate sopra): ID e stage delle
licenze in inglese (`license_farmer`, `license_mechanized`, `license_enterprise`); regola
del moltiplicatore fuori stagione per i prezzi interi del pack, con un test.

# Cosa deve fare il pack (KubeJS)

La mod non contiene prezzi, fasce né licenze: li prende dal pack, che li genera con KubeJS
dalle sue tabelle. Qui c'è quello che il pack deve scrivere, file per file. I nomi sono
quelli del pack al 17 nov 2026 (`kubejs/server_scripts/fs_table.js`, `fs_market.js`,
`fs_licenses.js`, `fs_shop.js`, `fs_season.js`; `kubejs/startup_scripts/fs_blocks.js`).

Senza queste righe la mod funziona lo stesso: usa i valori di riserva della config del server
(saturazione 256 / 0,5 / 0,25, fuori stagione ×1,5) e non mette lucchetti.

| Sezione | Cosa | Stato nel pack |
|---|---|---|
| 1 | Saturazione, stagioni, licenze del mercato, età del vino | fatto |
| 2 | Prezzi fissi in Selling Bin, moltiplicatore fuori stagione | da fare |
| 3 | Nome dei mercati condivisi (`group_name`) | da fare |
| 4 | Mercato di FFB pagato a valore | niente da cambiare; `/exchange` si può togliere dopo la sezione 5 |
| 5 | Licenze come articoli del mercato | da fare (oggetti, data map, offerte, quest) |
| 6 | Tè e caffè senza prezzo | da decidere |

## 1. Già nel pack

Le quattro data map che la mod legge, generate in `ServerEvents.generateData('last', ...)`:

| Data map | Funzione | File |
|---|---|---|
| `farmers_exchange:saturation` | `fsGeneraSaturazione()`: i parametri della fascia (`FS_FASCE[...].saturazione`) per ogni prodotto, `group` per i prodotti con lo stesso nome | `fs_market.js` |
| `farmers_exchange:seasons` | `fsGeneraStagioniProdotti()`: le stagioni della tabella | `fs_market.js` |
| `farmers_exchange:aging` | `fsGeneraEtaVini()`: i moltiplicatori del vino per anno, da `FS_VINI.prezzi` | `fs_market.js` |
| `farmers_exchange:market_license` | `fsGeneraLicenzeMercato()`: lo stage di ogni articolo di `FS_ARTICOLI_LICENZA` | `fs_licenses.js` |

Note che valgono ancora:
- Le data map arrivano anche ai giocatori (servono ai tooltip e ai lucchetti). I volumi
  venduti non stanno nelle data map ma nel salvataggio del mondo: un `/reload` non li tocca.
- Il processore `wine_age_processor` di Selling Bin non va usato (va in errore con Vinery 1.5.6).
- Una licenza del mercato segue l'oggetto: se lo stesso oggetto fosse in vendita anche in
  un'altra scheda, avrebbe il lucchetto anche lì.
- Lo stage di una licenza è un tag del giocatore: va bene quello dato da FTB Quests tramite
  KubeJS, e per le prove anche `/tag <giocatore> add license_farmer`.

## 2. Prezzo fuori stagione senza `/reload` (17 nov 2026)

Da qui la stagione la applica la mod, nel momento in cui il prezzo serve: vendita alla
cassa, tooltip, `/exchange market`, API. Il pack non deve più rigenerare i prezzi di Selling
Bin a ogni cambio di stagione.

Il conto della mod: prezzo di Selling Bin × moltiplicatore fuori stagione, arrotondato
all'unità; poi età (vino) e saturazione. Di stagione il moltiplicatore è 1.

### 2a. `kubejs/server_scripts/fs_market.js`, prezzi fissi

In `fsGeneraMercato` il valore di ogni coltura è sempre quello di stagione:

```js
  fsColture().forEach(riga => {
    valori.values[riga.prodotto] = { base_value: Math.round(fsPrezzoBase(riga) * FS_MERCATO.unitaPerMoneta), processors: [] }
  })
```

### 2b. `kubejs/server_scripts/fs_market.js`, il moltiplicatore nella data map delle stagioni

**Regola:** per ogni prodotto `out_of_season_multiplier` = prezzo fuori stagione / prezzo di
stagione. Così tooltip e cassa danno esattamente i prezzi interi del pack.

```js
function fsGeneraStagioniProdotti() {
  let mappa = { values: {} }
  FS_TABELLA.forEach(riga => {
    mappa.values[riga.prodotto] = {
      seasons: riga.stagioni.map(s => s.toLowerCase()),
      out_of_season_multiplier: fsPrezzoFuoriStagione(riga) / fsPrezzoBase(riga)
    }
  })
  return mappa
}
```

Con le fasce di oggi (`FS_FASCE`):

| Fascia | Di stagione | Fuori stagione | `out_of_season_multiplier` | Nella data map di Selling Bin |
|---|---|---|---|---|
| base | 1 ¤ | 2 ¤ | 2 | 100 → la cassa paga 200 |
| ortaggi | 2 ¤ | 3 ¤ | 1.5 | 200 → 300 |
| frutta | 4 ¤ | 6 ¤ | 1.5 | 400 → 600 |
| premium | 16 ¤ | 25 ¤ | 1.5625 | 1600 → 2500 |

Note:
- Una riga con il suo `fuoriStagione` ha il suo moltiplicatore, calcolato dalla stessa
  formula. Anche una frazione periodica (5 / 3) va bene: la mod arrotonda all'unità e il
  risultato è il prezzo intero giusto.
- Un prodotto senza `out_of_season_multiplier` usa quello della config del server
  (`season.out_of_season_multiplier`, 1,5). Un prodotto senza voce in `seasons.json` non
  cambia mai prezzo.
- Il moltiplicatore deve stare tra 0 (escluso) e 100: fuori da lì la voce viene scartata con
  un errore nel log.
- Il test `SellingBinGameTests.outOfSeasonTheBinPaysThePricesOfThePack` della mod vende alla
  cassa vera un pezzo di ognuna delle quattro fasce, di stagione e fuori stagione, e controlla
  prezzo pagato e riga del tooltip.
- Il `/reload` automatico di `fs_season.js` serviva ai prezzi e ai contratti. Per i prezzi non
  serve più; quando anche i contratti passano ai decreti stagionali (sezione "Contratti
  stagionali senza `/reload`" qui sotto) si può togliere.
- Da uno script: `FarmersExchange.getSeasonMultiplier('minecraft:wheat')` dice il moltiplicatore di
  adesso; `FarmersExchange.getBasePrice(...)` lo comprende già.

## 3. Nome dei mercati condivisi (17 nov 2026)

Prodotti con lo stesso `group` dividono un mercato. Il tooltip (con Shift) e `/exchange market`
lo chiamano con il campo `group_name` della data map `saturation`; senza, con la chiave
`farmers_exchange.market_group.<group>` o l'id del gruppo scritto per esteso ("Red wine" da
`red_wine`). Basta il nome su una voce del gruppo.

In `fs_market.js`, `fsGeneraSaturazione()`, dove si mette `group`:

```js
    if (quanti[riga.nome] > 1) {
      voce.group = riga.nome.toLowerCase().replace(/[^a-z0-9]+/g, '_')
      voce.group_name = riga.nome
    }
```

I prodotti della cassa fuori tabella hanno nomi diversi nello stesso gruppo ("Goat Cheese
Wheel", "Sheep Cheese Wheel"): il nome del gruppo va scritto a parte. In `fs_table.js`:

```js
// Nomi dei mercati condivisi della cassa (mod Farmers' Exchange, campo group_name)
const FS_NOMI_GRUPPI = {
  wool: 'Wool', red_wine: 'Red Wine', white_wine: 'White Wine',
  cheese: 'Cheese Wheels', cheese_slice: 'Cheese Slices', grape_juice: 'Grape Juice'
}
```

e in `fsGeneraSaturazione()`, per i prodotti della cassa:

```js
    if (v.gruppo) {
      voce.group = v.gruppo
      if (FS_NOMI_GRUPPI[v.gruppo]) voce.group_name = FS_NOMI_GRUPPI[v.gruppo]
    }
```

Note:
- Se due voci dello stesso gruppo hanno nomi diversi, la mod tiene quello della voce con
  l'id più basso e lo scrive nel log (WARN "Saturation group 'cheese': ... the group keeps
  ..."): è il segnale che un nome va sistemato.
- Un gruppo senza nome in `FS_NOMI_GRUPPI` si chiama con il suo id scritto per esteso
  ("Grape juice").
- `group_name` può essere anche un componente di testo (`{ translate: '...' }`).

## 4. Mercato di Farming for Blockheads pagato a valore (17 nov 2026)

Non serve cambiare niente: le offerte di `fs_shop.js` restano `payment: { ingredient: { item:
'numismatics:spur' }, count: N }` (`fsPagamento`). La mod:
- legge il valore di un'offerta come `count` × valore della moneta, dalla data map
  `selling_bin_currencies` che `fs_market.js` genera già da `FS_MONETE` (100 = 1 spur);
- mostra il prezzo come valore nel formato dei tooltip ("512" con l'icona dello spur), nel
  mercato, nel tooltip dell'offerta e in JEI;
- accetta qualunque moneta per quel valore: prima il riquadro del pagamento, poi la tasca
  dalla moneta più piccola, poi la banca di Numismatics. Il resto torna in monete grandi;
- tutto sul server, nello stesso clic: niente duplicazioni (provato in GameTest con ogni modo
  di prendere dal cestino).

Note:
- La banca si spegne dalla config del server: `market.pay_from_bank = false` in
  `config/farmers_exchange-server.toml` (o nella copia in `serverconfig/` del mondo).
- Le offerte pagate con qualcosa che non è una moneta restano come le fa FFB (le cose esatte
  nel riquadro del pagamento).
- Il commento in testa a `fs_licenses.js` ("quelle nel conto in banca di Numismatics NON
  contano") vale solo per `/exchange` e per le quest, non più per il mercato.
- `/exchange` serve oggi alle quest delle licenze, che vogliono un solo tipo di moneta.
  Quando le licenze passano al mercato (sezione 5) si può togliere (`PIANO-USCITA.md`, punto 4).

## 5. Licenze come articoli del mercato (17 nov 2026)

Ogni licenza diventa un oggetto del pack con la sua icona, in vendita nel mercato. Comprato,
dà lo stage subito e sparisce; arrivato in un altro modo (premio di una quest), si attiva con
il tasto destro. Chi ha già la licenza vede l'offerta con il lucchetto e "Already owned"; chi
non ha quella prima vede "Requires the license: …". Lo stage passa da `Stages.add` di KubeJS:
scattano gli eventi degli stage e FTB Quests se ne accorge.

### 5a. `kubejs/startup_scripts/fs_blocks.js`, i tre oggetti

```js
StartupEvents.registry('item', event => {
  ;['farmer', 'mechanized', 'enterprise'].forEach(nome => {
    event.create(`farmingsim:license_${nome}`)
      .texture(`farmingsim:item/license_${nome}`)
      .maxStackSize(1)
  })
})
```

Nomi in `kubejs/assets/farmingsim/lang/en_us.json` (`"item.farmingsim.license_farmer":
"Farmer License"`, ...), icone 16×16 in `kubejs/assets/farmingsim/textures/item/`. Gli oggetti
nuovi richiedono il riavvio del gioco, non basta `/reload`.

### 5b. `kubejs/server_scripts/fs_licenses.js`, oggetto, prezzo, licenza richiesta

In `FS_LICENZE` (i prezzi sono quelli delle quest di oggi, 6 crown, 20 crown, 10 sun: da
confermare):

```js
const FS_LICENZE = {
  farmer: { stage: 'license_farmer', nome: 'farmingsim.license.farmer', item: 'farmingsim:license_farmer', prezzo: 3072 },
  mechanized: { stage: 'license_mechanized', nome: 'farmingsim.license.mechanized', item: 'farmingsim:license_mechanized', prezzo: 10240, richiede: 'farmer' },
  enterprise: { stage: 'license_enterprise', nome: 'farmingsim.license.enterprise', item: 'farmingsim:license_enterprise', prezzo: 40960, richiede: 'mechanized' }
}
```

In fondo al file, accanto a `fsGeneraLicenzeMercato()`:

```js
// Licenze come oggetti (mod Farmers' Exchange, data map farmers_exchange:license_grant): quale stage
// da' l'oggetto e quale serve prima.
function fsGeneraLicenzeOggetto() {
  let mappa = { values: {} }
  Object.keys(FS_LICENZE).forEach(k => {
    let l = FS_LICENZE[k]
    let voce = { stage: l.stage }
    if (l.richiede) voce.requires = FS_LICENZE[l.richiede].stage
    mappa.values[l.item] = voce
  })
  return mappa
}
```

e nel `ServerEvents.generateData('last', ...)` che c'è già:

```js
  event.text('farmers_exchange:data_maps/item/license_grant.json', JSON.stringify(fsGeneraLicenzeOggetto(), null, 2))
```

### 5c. `kubejs/server_scripts/fs_shop.js`, le offerte

In `fsArticoliNegozio()`, accanto agli articoli con licenza:

```js
  // Le licenze stesse (fs_licenses.js): lucchetto "Already owned" e prerequisiti li mette Farmers' Exchange
  Object.keys(FS_LICENZE).forEach(k => aggiungi({
    preset: 'licensed', categoria: `${FS_NEGOZIO.namespace}:licensed`, item: FS_LICENZE[k].item,
    quantita: 1, prezzo: FS_LICENZE[k].prezzo
  }))
```

### 5d. FTB Quests

Le quest delle licenze (capitolo "Licenses") possono:
- sparire: le licenze si comprano al mercato;
- oppure dare l'oggetto della licenza come premio al posto dello stage (si attiva con il
  tasto destro).

Un premio "stage" continua a funzionare come prima. Le quest che controllano uno stage se ne
accorgono anche quando la licenza arriva dal mercato.

## 6. Tè e caffè senza prezzo

Il bug (b) del 16 nov è un dato del pack: queste bevande non sono in `fs_table.js`, quindi
Selling Bin non dà loro un valore. Il pack prezza solo foglie e tè essiccati. Da aggiungere a
`FS_LAVORATI` se devono vendersi (id verificati nei jar di concept-dev):
- Let's Do HerbalBrews: `herbalbrews:green_tea`, `black_tea`, `oolong_tea`,
  `hibiscus_tea`, `lavender_tea`, `rooibos_tea`, `yerba_mate_tea`, `coffee`, `milk_coffee`
  (le bevande; gli id `herbalbrews:*_block` sono le tazze posate, non vanno prezzati);
- Bountiful Fares: `bountifulfares:green_tea_bottle`, `black_tea_bottle`,
  `chamomile_tea_bottle`, `bellflower_tea_bottle`, `honeysuckle_tea_bottle`,
  `torchflower_tea_bottle`.

## Usare la mod dagli script

In ogni script esiste `FarmersExchange` (senza `Java.loadClass`):

```js
FarmersExchange.getSeasonName()                              // 'SPRING', 'SUMMER', 'AUTUMN', 'WINTER'
FarmersExchange.isSeasonKnown()                              // false finche' il mondo non e' partito
FarmersExchange.getBasePrice('minecraft:wheat')              // un pezzo, con stagione ed eta', senza saturazione
FarmersExchange.getSeasonMultiplier('minecraft:wheat')       // 1 di stagione, fuori stagione quello della data map o della config
FarmersExchange.getSaturationMultiplier('minecraft:wheat')   // 1 = prezzo pieno
FarmersExchange.getAgeYears(stack)                           // anni interi di un vino, -1 se non si sa
FarmersExchange.getAgeMultiplier(stack)                      // quanto l'eta' moltiplica il prezzo base
FarmersExchange.getUnitSellPrice('minecraft:wheat')          // prossimo pezzo
FarmersExchange.getSellPrice('64x minecraft:wheat')          // tutto lo stack, pezzo per pezzo
FarmersExchange.recordSale('16x minecraft:wheat')            // vendita fatta da uno script: registra e dice quanto paga
FarmersExchange.recordSale('16x minecraft:wheat', 30)        // lo stesso, con un prezzo base scelto dallo script
```

I prezzi sono nelle unità di Selling Bin (nel pack 100 = 1 ¤).

`recordSale` non toglie gli oggetti e non dà le monete: lo fa lo script. Funziona solo
negli script server.

L'evento di cambio stagione si ascolta da uno script server o da uno startup script:

```js
NativeEvents.onEvent(Java.loadClass('it.g4l1le07.farmersexchange.api.event.FarmSeasonChangedEvent'), e => {
  if (e.isSeasonChange()) console.info(`Stagione: ${e.getOldSeason()} -> ${e.getNewSeason()}`)
})
```

## Contratti stagionali senza `/reload`

Il pack gestisce i contratti di Bountiful da sé: quattro decreti stagionali generati una
volta sola; quando un giocatore apre la bacheca, lo script mette il decreto della stagione
corrente e toglie i contratti vecchi non presi. Dalla mod servono solo la stagione attuale
e l'evento di cambio stagione, entrambi leggibili da uno script server.

```js
// kubejs/server_scripts/...: stagione attuale, per esempio quando si apre la bacheca
let stagione = FarmersExchange.isSeasonKnown() ? FarmersExchange.getSeasonName() : null   // 'SPRING' ... 'WINTER'

// Cambio di stagione (facoltativo: per esempio un annuncio in chat)
NativeEvents.onEvent(Java.loadClass('it.g4l1le07.farmersexchange.api.event.FarmSeasonChangedEvent'), e => {
  if (!e.isSeasonChange()) return               // cambio di sottostagione: niente
  let nuova = String(e.getNewSeason())          // 'SUMMER'
  e.getServer().tell(Text.green(`Season: ${nuova}`))
})
```

Cosa garantisce la mod (verificato in concept-dev il 16 nov 2026, script server temporaneo):
- l'evento arriva sul thread del server entro un secondo dal cambio (la mod legge la
  stagione ogni 20 tick, config `season.check_interval_ticks`), anche con `/season set`;
- arriva **una volta sola** per cambio anche dopo uno o più `/reload`: KubeJS toglie gli
  ascoltatori `NativeEvents` di uno script quando lo ricarica (`ScriptType.unload`);
- dentro l'evento `FarmersExchange.getSeasonName()` dice già la stagione nuova;
- `isSeasonChange()` è falso quando cambia solo la sottostagione (per esempio da inizio a
  metà estate); `getOldSubSeason()` / `getNewSubSeason()` danno la sottostagione;
- l'evento **non** parte all'apertura di un mondo: a quel punto la stagione si legge con
  `FarmersExchange.getSeasonName()` (`isSeasonKnown()` è falso prima che il mondo parta, per esempio
  dentro `ServerEvents.generateData`).

Risultato della prova: `MID_SPRING -> EARLY_SUMMER` (cambio di stagione, letta `SUMMER`),
poi un `/reload` del pack, poi `EARLY_SUMMER -> MID_SUMMER` (solo sottostagione) e
`MID_SUMMER -> EARLY_AUTUMN` (letta `AUTUMN`): una riga per evento, mai doppia. Nello stesso
log un `/reload` del pack durava circa 17 secondi.

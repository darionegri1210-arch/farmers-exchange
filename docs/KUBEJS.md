# Righe da aggiungere al pack (KubeJS)

La mod non contiene prezzi né fasce: li prende dal pack. Perché ogni coltura abbia la
saturazione della sua fascia, KubeJS deve generare la data map `farmsim_core:saturation`
dalla tabella delle colture, come fa già per i prezzi di Selling Bin.

Senza queste righe la mod funziona lo stesso: usa per tutto i valori di riserva della
config (`threshold` 256, `min` 0,5, `recovery_per_day` 0,25).

Sono due modifiche, in due file del pack. Le ho provate in concept-dev l'11 nov 2026
dentro uno script temporaneo (stesso codice, nomi diversi).

## 1. `kubejs/server_scripts/fs_tabella.js`

In `FS_FASCE` ogni fascia riceve i suoi parametri di saturazione:

```js
// Prezzi da contratti/PREZZI-PROPOSTA.md, sezione 2 (¤ per pezzo).
// saturazione: parametri del mercato per FarmSim Core (docs/PIANO.md della mod, cap. 9).
//   threshold        pezzi venduti a cui il prezzo ha perso meta' del calo massimo
//   min              moltiplicatore minimo (0,5 = mai sotto meta' prezzo)
//   recovery_per_day quota di volume che sparisce ogni giorno di gioco
const FS_FASCE = {
  base: { nome: 'Base', prezzo: 0.25, saturazione: { threshold: 384, min: 0.5, recovery_per_day: 0.25 } },
  ortaggi: { nome: 'Ortaggi', prezzo: 0.5, saturazione: { threshold: 256, min: 0.5, recovery_per_day: 0.25 } },
  frutta: { nome: 'Frutta', prezzo: 1, saturazione: { threshold: 192, min: 0.5, recovery_per_day: 0.25 } },
  premium: { nome: 'Premium', prezzo: 4, saturazione: { threshold: 128, min: 0.5, recovery_per_day: 0.25 } }
}
```

## 2. `kubejs/server_scripts/fs_mercato.js`

In fondo al file:

```js
// Saturazione del mercato (mod FarmSim Core): una voce per prodotto, con i parametri
// della sua fascia. I prodotti con lo stesso nome (pomodori, cipolle e mais esistono in
// due mod) dividono un solo mercato: altrimenti basterebbe alternarli.
function fsGeneraSaturazione() {
  let quanti = {}
  FS_TABELLA.forEach(riga => { quanti[riga.nome] = (quanti[riga.nome] || 0) + 1 })
  let mappa = { values: {} }
  FS_TABELLA.forEach(riga => {
    let s = FS_FASCE[riga.fascia].saturazione
    let voce = { threshold: s.threshold, min: s.min, recovery_per_day: s.recovery_per_day }
    if (quanti[riga.nome] > 1) voce.group = riga.nome.toLowerCase().replace(/[^a-z0-9]+/g, '_')
    mappa.values[riga.prodotto] = voce
  })
  return mappa
}

// Stagioni dei prodotti (mod FarmSim Core): il tooltip e /farmsim market dicono se un
// prodotto e' di stagione o fuori stagione. Le stagioni sono quelle della tabella.
function fsGeneraStagioniProdotti() {
  let mappa = { values: {} }
  FS_TABELLA.forEach(riga => {
    mappa.values[riga.prodotto] = { seasons: riga.stagioni.map(s => s.toLowerCase()) }
  })
  return mappa
}

ServerEvents.generateData('last', event => {
  let mappa = fsGeneraSaturazione()
  event.text('farmsim_core:data_maps/item/saturation.json', JSON.stringify(mappa, null, 2))
  let stagioni = fsGeneraStagioniProdotti()
  event.text('farmsim_core:data_maps/item/seasons.json', JSON.stringify(stagioni, null, 2))
  console.info(`[FS] FarmSim Core: saturazione e stagioni per ${Object.keys(mappa.values).length} prodotti`)
})
```

Note:
- I file generati sono `data/farmsim_core/data_maps/item/saturation.json` e `seasons.json`.
  Si rigenerano a ogni `/reload`, quindi anche a ogni cambio di stagione; la mod se ne
  accorge e rilegge i parametri. I volumi venduti non si toccano: stanno nel salvataggio
  del mondo. Entrambe le data map arrivano anche ai giocatori (servono ai tooltip).
- Senza `seasons.json` il tooltip mostra prezzo e mercato ma non "di stagione / fuori stagione".
- I gruppi che nascono dalla tabella di oggi: `pomodori`, `cipolle`, `mais`.
- Un parametro diverso per una sola coltura: aggiungi alla riga della tabella un campo
  (per esempio `saturazione: { threshold: 64 }`) e usalo nella funzione al posto di
  quello della fascia. Per ora non serve.

## 3. Licenze nel mercato di Farming for Blockheads (fase 4)

Gli articoli di `FS_ARTICOLI_LICENZA` entrano nel mercato di FFB, in una scheda "Con
licenza". Tutti li vedono; chi non ha lo stage vede il lucchetto e non può prendere
l'articolo dal cestino (il blocco è sul server). Prezzi e licenze restano dove sono oggi,
in `fs_licenze.js`: il mercato e la data map si generano da lì.

### 3a. `kubejs/server_scripts/fs_licenze.js`, in fondo al file

```js
// Licenze nel mercato di Farming for Blockheads (mod FarmSim Core): la data map dice quale
// stage serve per ogni articolo. Il lucchetto e il blocco dell'acquisto li mette la mod.
function fsGeneraLicenzeMercato() {
  let mappa = { values: {} }
  FS_ARTICOLI_LICENZA.forEach(a => {
    let licenza = FS_LICENZE[a.licenza]
    mappa.values[a.item] = { stage: licenza.stage, name: licenza.nome }
  })
  return mappa
}

ServerEvents.generateData('last', event => {
  let mappa = fsGeneraLicenzeMercato()
  event.text('farmsim_core:data_maps/item/market_license.json', JSON.stringify(mappa, null, 2))
  console.info(`[FS] FarmSim Core: ${Object.keys(mappa.values).length} articoli con licenza nel mercato`)
})
```

### 3b. `kubejs/server_scripts/fs_negozio.js`, tre aggiunte

In `FS_NEGOZIO.presetPrezzo` il preset delle licenze:

```js
  presetPrezzo: { semi: 8, alberelli: 64, concime: 16, serra: 16, animali: 64, licenze: 64 }
```

In `fsArticoliNegozio()`, subito prima di `return articoli`:

```js
  // Articoli con licenza (fs_licenze.js): il lucchetto lo mette FarmSim Core
  FS_ARTICOLI_LICENZA.forEach(a => aggiungi({
    preset: 'licenze', categoria: `${FS_NEGOZIO.namespace}:licenze`, item: a.item,
    quantita: a.quantita, prezzo: a.prezzo
  }))
```

In `ServerEvents.generateData('after_mods', ...)`, dopo la scheda "Animali":

```js
  let licenze = { tooltip: { text: 'Con licenza' }, icon: { id: 'minecraft:paper' }, sortIndex: 40 }
  event.text(`${ns}:market_categories/licenze.json`, JSON.stringify(licenze, null, 2))
```

Note:
- Il file generato è `data/farmsim_core/data_maps/item/market_license.json`, una voce per
  oggetto (`"bountifulfares:lemon_sapling": { "stage": "license_farmer", "name":
  { "translate": "farmingsim.license.farmer" } }`). La licenza segue l'oggetto: se lo stesso oggetto fosse in vendita
  anche in un'altra scheda, avrebbe il lucchetto anche lì.
- Lo stage è un tag del giocatore: va bene quello dato da FTB Quests tramite KubeJS, e
  per le prove anche `/tag <giocatore> add license_farmer`.
- Il prezzo nel mercato è quello di `FS_ARTICOLI_LICENZA`, pagato con un solo tipo di
  moneta come gli altri articoli (`fsPagamento`): 128 ¤ = 2 cog, 64 ¤ = 1 cog, 8 ¤ = 1
  bevel, 16 ¤ = 1 sprocket, 256 ¤ = 4 cog.
- Nel mercato di FFB un clic su un'offerta mette nel riquadro del pagamento una moneta
  sola; per un prezzo di 2 o più monete serve Shift+clic (o metterle a mano). È il
  comportamento normale di FFB, uguale per tutti gli articoli.
- `/negozio` continua a funzionare come prima. Se gli articoli si comprano solo al
  mercato, `/negozio compra` si può togliere; `/negozio cambia` serve ancora alle quest.

## 4. Età del vino (15 nov 2026)

La data map `farmsim_core:aging` per i vini di Vinery. Nel pack è già fatto.

### 4a. `kubejs/server_scripts/fs_tabella.js`, in `FS_VINI`

```js
const FS_VINI = {
  eta: [1.5, 2.5, 2.75, 3.0, 3.25, 3.5],   // multipli del costo per anno, l'ultimo e' il tetto
  tipi: [ ... ]
}
```

e nel prezzo del vino giovane (`fs_mercato.js`, `fsPrezziCassa`) `costo * FS_VINI.eta[0]`
al posto di `costo * 1.5`.

### 4b. `kubejs/server_scripts/fs_mercato.js`, accanto alla saturazione

```js
function fsGeneraEtaVini() {
  let mappa = { values: {} }
  let moltiplicatori = FS_VINI.eta.map(m => m / FS_VINI.eta[0])
  FS_VINI.tipi.forEach(v => {
    mappa.values[v.prodotto] = { source: 'vinery', multipliers: moltiplicatori }
  })
  return mappa
}
```

e in `ServerEvents.generateData('last', ...)`:

```js
event.text('farmsim_core:data_maps/item/aging.json', JSON.stringify(fsGeneraEtaVini(), null, 2))
```

Il processore `wine_age_processor` di Selling Bin non va usato (va in errore con Vinery 1.5.6).

## 5. Prezzo fuori stagione senza `/reload` (17 nov 2026)

Da qui la stagione la applica la mod, nel momento in cui il prezzo serve: vendita alla
cassa, tooltip, `/farmsim market`, API. Il pack non deve più rigenerare i prezzi di Selling
Bin a ogni cambio di stagione.

Il conto della mod: prezzo di Selling Bin × moltiplicatore fuori stagione, arrotondato
all'unità; poi età (vino) e saturazione. Di stagione il moltiplicatore è 1.

### 5a. `kubejs/server_scripts/fs_market.js`, prezzi fissi

In `fsGeneraMercato` il valore di ogni coltura è sempre quello di stagione:

```js
  fsColture().forEach(riga => {
    valori.values[riga.prodotto] = { base_value: Math.round(fsPrezzoBase(riga) * FS_MERCATO.unitaPerMoneta), processors: [] }
  })
```

### 5b. `kubejs/server_scripts/fs_market.js`, il moltiplicatore nella data map delle stagioni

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
- Da uno script: `FarmSim.getSeasonMultiplier('minecraft:wheat')` dice il moltiplicatore di
  adesso; `FarmSim.getBasePrice(...)` lo comprende già.

## Usare la mod dagli script

In ogni script esiste `FarmSim` (senza `Java.loadClass`):

```js
FarmSim.getSeasonName()                              // 'SPRING', 'SUMMER', 'AUTUMN', 'WINTER'
FarmSim.isSeasonKnown()                              // false finche' il mondo non e' partito
FarmSim.getBasePrice('minecraft:wheat')              // un pezzo, con stagione ed eta', senza saturazione
FarmSim.getSeasonMultiplier('minecraft:wheat')       // 1 di stagione, fuori stagione quello della data map o della config
FarmSim.getSaturationMultiplier('minecraft:wheat')   // 1 = prezzo pieno
FarmSim.getAgeYears(stack)                           // anni interi di un vino, -1 se non si sa
FarmSim.getAgeMultiplier(stack)                      // quanto l'eta' moltiplica il prezzo base
FarmSim.getUnitSellPrice('minecraft:wheat')          // prossimo pezzo
FarmSim.getSellPrice('64x minecraft:wheat')          // tutto lo stack, pezzo per pezzo
FarmSim.recordSale('16x minecraft:wheat')            // vendita fatta da uno script: registra e dice quanto paga
FarmSim.recordSale('16x minecraft:wheat', 30)        // lo stesso, con un prezzo base scelto dallo script
```

I prezzi sono nelle unità di Selling Bin (nel pack 100 = 1 ¤).

`recordSale` non toglie gli oggetti e non dà le monete: lo fa lo script. Funziona solo
negli script server.

L'evento di cambio stagione si ascolta da uno script server o da uno startup script:

```js
NativeEvents.onEvent(Java.loadClass('it.g4l1le07.farmsim.api.event.FarmSeasonChangedEvent'), e => {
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
let stagione = FarmSim.isSeasonKnown() ? FarmSim.getSeasonName() : null   // 'SPRING' ... 'WINTER'

// Cambio di stagione (facoltativo: per esempio un annuncio in chat)
NativeEvents.onEvent(Java.loadClass('it.g4l1le07.farmsim.api.event.FarmSeasonChangedEvent'), e => {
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
- dentro l'evento `FarmSim.getSeasonName()` dice già la stagione nuova;
- `isSeasonChange()` è falso quando cambia solo la sottostagione (per esempio da inizio a
  metà estate); `getOldSubSeason()` / `getNewSubSeason()` danno la sottostagione;
- l'evento **non** parte all'apertura di un mondo: a quel punto la stagione si legge con
  `FarmSim.getSeasonName()` (`isSeasonKnown()` è falso prima che il mondo parta, per esempio
  dentro `ServerEvents.generateData`).

Risultato della prova: `MID_SPRING -> EARLY_SUMMER` (cambio di stagione, letta `SUMMER`),
poi un `/reload` del pack, poi `EARLY_SUMMER -> MID_SUMMER` (solo sottostagione) e
`MID_SUMMER -> EARLY_AUTUMN` (letta `AUTUMN`): una riga per evento, mai doppia. Nello stesso
log un `/reload` del pack durava circa 17 secondi.

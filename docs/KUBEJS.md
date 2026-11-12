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

## Usare la mod dagli script

In ogni script esiste `FarmSim` (senza `Java.loadClass`):

```js
FarmSim.getSeasonName()                              // 'SPRING', 'SUMMER', 'AUTUMN', 'WINTER'
FarmSim.isSeasonKnown()                              // false finche' il mondo non e' partito
FarmSim.getBasePrice('minecraft:wheat')              // un pezzo, senza saturazione
FarmSim.getSaturationMultiplier('minecraft:wheat')   // 1 = prezzo pieno
FarmSim.getUnitSellPrice('minecraft:wheat')          // prossimo pezzo
FarmSim.getSellPrice('64x minecraft:wheat')          // tutto lo stack, pezzo per pezzo
FarmSim.recordSale('16x minecraft:wheat')            // vendita fatta da uno script: registra e dice quanto paga
FarmSim.recordSale('16x minecraft:wheat', 30)        // lo stesso, con un prezzo base scelto dallo script
```

I prezzi sono nelle unità di Selling Bin (nel pack 100 = 1 ¤).

`recordSale` non toglie gli oggetti e non dà le monete: lo fa lo script. Funziona solo
negli script server.

L'evento di cambio stagione si ascolta da uno startup script:

```js
NativeEvents.onEvent(Java.loadClass('it.g4l1le07.farmsim.api.event.FarmSeasonChangedEvent'), e => {
  if (e.isSeasonChange()) console.info(`Stagione: ${e.getOldSeason()} -> ${e.getNewSeason()}`)
})
```

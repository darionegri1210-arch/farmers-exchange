# Pagina per Modrinth e CurseForge (bozza)

Testo pronto da incollare: prima in inglese (il pubblico delle due piattaforme), poi la
stessa descrizione in italiano. Le due piattaforme accettano Markdown; su CurseForge le
tabelle vanno controllate nell'anteprima.

## Dati del progetto

| Campo | Valore proposto |
|---|---|
| Nome | Farmers' Exchange |
| Slug | `farmers-exchange` |
| Sorgenti | https://github.com/darionegri1210-arch/farmers-exchange |
| Segnalazioni | https://github.com/darionegri1210-arch/farmers-exchange/issues |
| Canale | **Beta** (Modrinth: "Beta"; CurseForge: "Beta") |
| Riassunto (EN) | A seasonal market for farming modpacks: prices drop when you flood the market, recover over time and rise out of season. Pays Farming for Blockheads in any coins. |
| Riassunto (IT) | Un mercato stagionale per modpack agricoli: i prezzi scendono se inondi il mercato, risalgono col tempo e salgono fuori stagione. Farming for Blockheads si paga con qualunque moneta. |
| Icona | `docs/icona-512.png` (512x512, pixel art) |
| Licenza | MIT |
| Ambiente | server: richiesta; client: facoltativa (consigliata: senza, niente prezzi nei tooltip né lucchetti) |
| Versioni | Minecraft 1.21.1, NeoForge 21.1.265+ |
| Dipendenze | Serene Seasons (obbligatoria); wd's Selling Bin, Farming for Blockheads, Create: Numismatics, [Let's Do] Vinery, KubeJS (facoltative) |
| Categorie Modrinth | Economy, Game Mechanics (da confermare sul sito) |
| Categorie CurseForge | Farming, Server Utility (da confermare sul sito) |
| Galleria | da `docs/immagini/`, nell'ordine: `tooltip-vino-shift.png`, `tooltip-grano.png`, `tooltip-grano-shift.png`, `mercato-prezzo.png`, `licenza-richiesta.png`, `licenza-gia-tua.png`, `cassa.png` |
| Didascalie | wine with Shift; price out of season; a saturated market with Shift; offers priced in any coins; a license that needs another one; a license you own; the stored value of the bin |
| File | `farmers_exchange-neoforge-1.21.1-1.0.0.jar`, changelog dalla voce 1.0.0 di `CHANGELOG.md` |

---

## English

**Farmers' Exchange turns selling crops into a market.** Sell a lot of the same product and
its price drops, piece by piece. Stop selling it and the price climbs back, day after
day. One market per world, shared by every player.

Made for a farming modpack, usable in any pack: prices and parameters come
from data packs, the mod ships none.

### Features

- **Market saturation** on the Selling Bin of *wd's Selling Bin*: every piece sold weighs on
  the market of that product, so the price already drops inside a stack sold in one go.
  Works with "sell one", "sell all" and auto-sell, hoppers included.
- **Recovery over time**: every in-game day a share of the sold volume fades away (25% by
  default). Sleeping counts, a frozen daylight cycle freezes the market too.
- **Seasonal prices**: out of its season a product sells for more (a multiplier per
  product, or one for all), from the moment the season changes: no `/reload`.
- **No out-of-season shortcuts**: when Serene Seasons stops crops out of season
  (`out_of_season_crop_behavior = 1`), dispensers, Create deployers and the fertilizers,
  watering cans, rich soils and sprinklers of other mods cannot grow them either. Same rule
  as Serene Seasons: greenhouses and untagged crops work as before. Can be switched off.
- **Price in every tooltip**: one line with the price per piece (a whole number with the
  coin icon of *Numismatics*), *in season* / *out of season* or the age of a wine, and how
  saturated the market is. Hold Shift for at most three more: full price and recovery, what
  the stack in your hand would pay, the shared market.
- **The *Farming for Blockheads* market paid by value**: an offer priced in coins takes any
  coins worth as much (payment slot, then inventory, then the *Numismatics* bank if the
  server allows it) and gives change. A shift-click buys once with all of that and repeats
  only with the coins in the payment slot. The server does the sums, in the same click.
- **Licenses**: items tied to a license show a padlock and cannot be bought without it.
  Licenses can be items themselves: bought at the market they are granted at once (KubeJS
  stage events fire, so FTB Quests notices), obtained elsewhere they work with a right
  click. "Already owned" and "Requires the license" on the padlock.
- **Shared markets**: products in the same group (say, two tomatoes from two mods) share
  one market, so alternating them does not dodge saturation.
- **API for KubeJS and Java**: season, prices, saturation, sales made by scripts
  (`FarmersExchange.recordSale('16x minecraft:wheat')`) and a season change event.

### How the price moves

```
multiplier = min + (1 - min) / (1 + volume / threshold)
```

With the defaults (threshold 256, min 0.5): fresh market 100%, after 256 pieces 75%,
after 768 pieces 62.5%, never below 50%. Each in-game day 25% of the volume fades.

### For modpack makers

Item data maps, by item or tag, in any data pack (KubeJS can generate them):

```json
// data/farmers_exchange/data_maps/item/saturation.json
{ "values": { "minecraft:wheat": { "threshold": 384, "min": 0.5, "recovery_per_day": 0.25 } } }

// data/farmers_exchange/data_maps/item/seasons.json
{ "values": { "minecraft:wheat": { "seasons": ["summer", "autumn"], "out_of_season_multiplier": 2 } } }

// data/farmers_exchange/data_maps/item/market_license.json
{ "values": { "bountifulfares:lemon_sapling": { "stage": "license_farmer", "name": "Farmer" } } }

// data/farmers_exchange/data_maps/item/license_grant.json
{ "values": { "mypack:license_mechanized": { "stage": "license_mechanized", "requires": "license_farmer" } } }
```

Licenses are player tags, so KubeJS stages (and FTB Quests stage rewards through KubeJS)
work out of the box; `/tag <player> add license_farmer` works too. A fifth data map,
`aging`, prices wine of *[Let's Do] Vinery* by its age. Full format, config and API: see
the README in the [source repository](https://github.com/darionegri1210-arch/farmers-exchange).

### Commands

- `/exchange market`: saturated markets (everyone).
- `/exchange market <item>`: base price, market state, current price, what a stack pays,
  season, recovery (everyone).
- `/exchange market reset <item>|all` and `/exchange season`: operators.

### Requirements

| Mod | |
|---|---|
| NeoForge 21.1.265+ for Minecraft 1.21.1 | required |
| Serene Seasons 10.1+ | required (the game tells you clearly when it is missing) |
| wd's Selling Bin 1.6+ | optional: prices and saturation |
| Farming for Blockheads 21.1+ | optional: market paid by value, licenses |
| Create: Numismatics 1.1+ | optional: coin icons in prices, the bank pays at the market |
| KubeJS 2101+ | optional: `FarmersExchange` in every script |

Install it on the server; on clients it is recommended. A client without the mod can still
join: it buys and sells under the same rules, it just sees no prices in tooltips and no
padlocks.

### Compatibility notes

Farmers' Exchange changes the *Farming for Blockheads* market and the *wd's Selling Bin* when
they are installed, with six small mixins, each on one spot: the sell loop and the stored
value tooltip of the bin; the purchase check, the payment, the click and the price text of
the market. Seven more wrap the one growth call of *Farm & Charm* (Fertilizer, Fertilized
Farmland, Fertilized Soil), *Meadow* (Watering Can), *Farmer's Delight* (Rich Soil) and
*Slice & Dice* (Sprinkler), so that they respect the seasons; the server log says how many
are active ("Out-of-season growth guard: 7/7 hooks active"). Before applying them it checks that the spot looks as expected: if a future
version of those mods changes it, the game still starts, that feature goes back to the
original behaviour and the log says so.

If something looks wrong on the market or in the bin while Farmers' Exchange is installed,
please [report it here](https://github.com/darionegri1210-arch/farmers-exchange/issues) first, not to the authors of those mods.

This is a beta: it has automatic tests and has been played in one pack, on one machine.

### License

MIT: include it in your modpacks, change it, share it. The other mods belong to their
authors.

---

## Italiano

**Farmers' Exchange trasforma la vendita dei raccolti in un mercato.** Vendi tanto dello stesso
prodotto e il suo prezzo scende, pezzo per pezzo. Smetti di venderlo e il prezzo risale,
giorno dopo giorno. Un mercato per mondo, uguale per tutti i giocatori.

Nata per un modpack agricolo, va bene in qualunque pack: prezzi e parametri
vengono dai datapack, la mod non ne contiene.

### Cosa fa

- **Saturazione del mercato** sul Selling Bin di *wd's Selling Bin*: ogni pezzo venduto pesa
  sul mercato di quel prodotto, quindi il prezzo cala già dentro uno stack venduto in un
  colpo. Vale per "vendi uno", "vendi tutto" e auto-vendita, anche con le tramogge.
- **Recupero col tempo**: ogni giorno di gioco sparisce una quota del volume venduto (25%
  di default). Dormire conta; se il ciclo del giorno è fermo, si ferma anche il mercato.
- **Prezzi di stagione**: fuori stagione un prodotto vale di più (un moltiplicatore per
  prodotto, o uno per tutti), da quando cambia la stagione: niente `/reload`.
- **Niente scorciatoie fuori stagione**: se Serene Seasons ferma le colture fuori stagione
  (`out_of_season_crop_behavior = 1`), non le fanno crescere nemmeno dispenser, deployer di
  Create e concimi, annaffiatoi, terricci e irrigatori di altre mod. Stessa regola di Serene
  Seasons: serre e colture senza tag come prima. Si può spegnere.
- **Prezzo in ogni tooltip**: una riga con il prezzo al pezzo (un numero intero con l'icona
  della moneta di *Numismatics*), *di stagione* / *fuori stagione* o l'età del vino, e
  quanto è saturo il mercato. Con Shift al massimo altre tre: prezzo pieno e recupero,
  quanto rende lo stack in mano, il mercato condiviso.
- **Il mercato di *Farming for Blockheads* pagato a valore**: un'offerta in monete accetta
  qualunque moneta dello stesso valore (riquadro del pagamento, poi tasca, poi banca di
  *Numismatics* se il server lo permette) e dà il resto. Uno Shift+clic compra una volta con
  tutto questo e ripete solo con le monete nel riquadro. I conti li fa il server, nello stesso clic.
- **Licenze**: gli oggetti legati a una licenza hanno un lucchetto e non si comprano senza.
  Le licenze possono essere oggetti: comprate al mercato arrivano subito (con gli eventi
  degli stage di KubeJS, quindi FTB Quests se ne accorge), avute in altro modo si attivano
  con il tasto destro. "Already owned" e "Requires the license" sul lucchetto.
- **Mercati condivisi**: i prodotti dello stesso gruppo (per esempio due pomodori di due
  mod) dividono un solo mercato, così alternarli non aggira la saturazione.
- **API per KubeJS e Java**: stagione, prezzi, saturazione, vendite fatte dagli script
  (`FarmersExchange.recordSale('16x minecraft:wheat')`) e un evento al cambio di stagione.

### Come si muove il prezzo

```
moltiplicatore = min + (1 - min) / (1 + volume / threshold)
```

Con i valori di default (threshold 256, min 0,5): mercato vuoto 100%, dopo 256 pezzi 75%,
dopo 768 pezzi 62,5%, mai sotto 50%. Ogni giorno di gioco il volume perde il 25%.

### Per chi fa modpack

Tre data map sugli oggetti, per oggetto o per tag, in qualunque datapack (anche generate
da KubeJS):

```json
// data/farmers_exchange/data_maps/item/saturation.json
{ "values": { "minecraft:wheat": { "threshold": 384, "min": 0.5, "recovery_per_day": 0.25 } } }

// data/farmers_exchange/data_maps/item/seasons.json
{ "values": { "minecraft:wheat": { "seasons": ["summer", "autumn"], "out_of_season_multiplier": 2 } } }

// data/farmers_exchange/data_maps/item/market_license.json
{ "values": { "bountifulfares:lemon_sapling": { "stage": "license_farmer", "name": "Farmer" } } }

// data/farmers_exchange/data_maps/item/license_grant.json
{ "values": { "mypack:license_mechanized": { "stage": "license_mechanized", "requires": "license_farmer" } } }
```

Le licenze sono tag del giocatore: gli stage di KubeJS (e i premi "stage" di FTB Quests
tramite KubeJS) funzionano subito, e anche `/tag <giocatore> add license_farmer`. Una
quinta data map, `aging`, dà al vino di *[Let's Do] Vinery* il prezzo per la sua età.
Formato completo, config e API: README nel [repository dei sorgenti](https://github.com/darionegri1210-arch/farmers-exchange).

### Comandi

- `/exchange market`: mercati saturi (tutti).
- `/exchange market <oggetto>`: prezzo base, stato del mercato, prezzo attuale, quanto
  rende uno stack, stagione, recupero (tutti).
- `/exchange market reset <oggetto>|all` e `/exchange season`: operatori.

### Requisiti

| Mod | |
|---|---|
| NeoForge 21.1.265+ per Minecraft 1.21.1 | obbligatoria |
| Serene Seasons 10.1+ | obbligatoria (se manca, il gioco lo dice chiaramente) |
| wd's Selling Bin 1.6+ | facoltativa: prezzi e saturazione |
| Farming for Blockheads 21.1+ | facoltativa: mercato pagato a valore, licenze |
| Create: Numismatics 1.1+ | facoltativa: icone delle monete nei prezzi, la banca paga al mercato |
| KubeJS 2101+ | facoltativa: `FarmersExchange` in ogni script |

Va installata sul server; sui client è consigliata. Un client senza la mod entra lo
stesso: compra e vende con le stesse regole, solo non vede prezzi nei tooltip né lucchetti.

### Compatibilità

Farmers' Exchange cambia il mercato di *Farming for Blockheads* e la cassa di *wd's Selling
Bin* quando ci sono, con sei piccoli mixin, ognuno su un solo punto: il ciclo di vendita e il
tooltip del valore della cassa; il controllo dell'acquisto, il pagamento, il clic e il testo
del prezzo del mercato. Altri sette avvolgono l'unica chiamata di crescita di *Farm & Charm*
(Fertilizer, Fertilized Farmland, Fertilized Soil), *Meadow* (Watering Can), *Farmer's
Delight* (Rich Soil) e *Slice & Dice* (irrigatore), perché rispettino le stagioni; il log del
server dice quanti sono attivi ("Out-of-season growth guard: 7/7 hooks active"). Prima di
applicarli controlla che quel punto sia come se lo aspetta:
se una versione futura di quelle mod lo cambia, il gioco parte lo stesso, quella funzione
torna come in origine e il log lo dice.

Se con Farmers' Exchange installata qualcosa non va nel mercato o nella cassa,
[segnalalo prima qui](https://github.com/darionegri1210-arch/farmers-exchange/issues), non agli autori di quelle mod.

È una beta: ha test automatici ed è stata giocata in un pack solo, su un solo computer.

### Licenza

MIT: puoi includerla nei tuoi modpack, modificarla e condividerla. Le altre mod restano dei
loro autori.

---

## Prima di pubblicare

- Caricare l'icona `docs/icona-512.png` e gli screenshot.
- Sorgenti e segnalazioni: https://github.com/darionegri1210-arch/farmers-exchange (nei campi "Source" e "Issues" dei due siti).
- Farming for Blockheads è "All Rights Reserved" e la sua pagina dei permessi non parla di
  mixin. Farmers' Exchange non ne contiene il codice e ne cambia quattro metodi mentre il gioco
  gira. Serve un sì esplicito dell'autore (BlayTheNinth): domanda inviata il 28 nov 2026,
  [issue #267](https://github.com/TwelveIterations/FarmingForBlockheads/issues/267) (testo in
  [ISSUE-FFB.md](ISSUE-FFB.md)).
- Le dipendenze sulle due piattaforme: Serene Seasons "required"; Selling Bin, Farming for
  Blockheads, Numismatics, Vinery e KubeJS "optional".
- Canale: caricare il file come **Beta**, non come Release.
- Controllare sui due siti che il nome "Farmers' Exchange" e lo slug `farmers-exchange` siano
  liberi.

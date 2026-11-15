# Pagina per Modrinth e CurseForge (bozza)

Testo pronto da incollare: prima in inglese (il pubblico delle due piattaforme), poi la
stessa descrizione in italiano. Le due piattaforme accettano Markdown; su CurseForge le
tabelle vanno controllate nell'anteprima.

## Dati del progetto

| Campo | Valore proposto |
|---|---|
| Nome | FarmSim Core |
| Slug | `farmsim-core` |
| Riassunto (EN) | Market saturation for farming modpacks: prices drop when a crop floods the market and recover day by day. Seasonal tooltips, licensed market offers. |
| Riassunto (IT) | Saturazione del mercato per modpack agricoli: il prezzo scende se una coltura inonda il mercato e risale giorno dopo giorno. Tooltip stagionali, articoli con licenza. |
| Icona | `docs/icona-512.png` (512x512, pixel art) |
| Licenza | MIT |
| Ambiente | server: richiesta; client: facoltativa (consigliata: senza, niente prezzi nei tooltip né lucchetti) |
| Versioni | Minecraft 1.21.1, NeoForge 21.1.265+ |
| Dipendenze | Serene Seasons (obbligatoria); wd's Selling Bin, Farming for Blockheads, KubeJS (facoltative) |
| Categorie Modrinth | Economy, Game Mechanics (da confermare sul sito) |
| Categorie CurseForge | Farming, Server Utility (da confermare sul sito) |
| Galleria | `docs/immagini/mercato-lucchetti.png`, `mercato-offerta-bloccata.png`, `mercato-con-licenza.png`; da aggiungere: un tooltip con il prezzo e uno con Shift |
| File | `farmsim_core-neoforge-1.21.1-1.0.0.jar`, changelog dalla voce 1.0.0 di `CHANGELOG.md` |

---

## English

**FarmSim Core turns selling crops into a market.** Sell a lot of the same product and
its price drops, piece by piece. Stop selling it and the price climbs back, day after
day. One market per world, shared by every player.

Made for the *Farming Simulator* modpack, usable in any pack: prices and parameters come
from data packs, the mod ships none.

### Features

- **Market saturation** on the Selling Bin of *wd's Selling Bin*: every piece sold weighs on
  the market of that product, so the price already drops inside a stack sold in one go.
  Works with "sell one", "sell all" and auto-sell, hoppers included.
- **Recovery over time**: every in-game day a share of the sold volume fades away (25% by
  default). Sleeping counts, a frozen daylight cycle freezes the market too.
- **Price in every tooltip**: current price per piece, *in season* / *out of season*
  (from *Serene Seasons*) and how saturated the market is. Hold Shift for the full price,
  what the stack in your hand would pay, the growing seasons and the days until the price
  recovers.
- **Licensed offers on the *Farming for Blockheads* market**: items tied to a license show
  a padlock and cannot be bought without it. The check runs on the server; the padlocks
  update within a second when a license is granted.
- **Shared markets**: products in the same group (say, two tomatoes from two mods) share
  one market, so alternating them does not dodge saturation.
- **API for KubeJS and Java**: season, prices, saturation, sales made by scripts
  (`FarmSim.recordSale('16x minecraft:wheat')`) and a season change event.

### How the price moves

```
multiplier = min + (1 - min) / (1 + volume / threshold)
```

With the defaults (threshold 256, min 0.5): fresh market 100%, after 256 pieces 75%,
after 768 pieces 62.5%, never below 50%. Each in-game day 25% of the volume fades.

### For modpack makers

Three item data maps, by item or tag, in any data pack (KubeJS can generate them):

```json
// data/farmsim_core/data_maps/item/saturation.json
{ "values": { "minecraft:wheat": { "threshold": 384, "min": 0.5, "recovery_per_day": 0.25 } } }

// data/farmsim_core/data_maps/item/seasons.json
{ "values": { "minecraft:wheat": { "seasons": ["summer", "autumn"] } } }

// data/farmsim_core/data_maps/item/market_license.json
{ "values": { "bountifulfares:lemon_sapling": { "stage": "farmer_license", "name": "Farmer" } } }
```

Licenses are player tags, so KubeJS stages (and FTB Quests stage rewards through KubeJS)
work out of the box; `/tag <player> add farmer_license` works too. Full format, config
and API: see the README in the source repository.

### Commands

- `/farmsim market`: saturated markets (everyone).
- `/farmsim market <item>`: base price, market state, current price, what a stack pays,
  season, recovery (everyone).
- `/farmsim market reset <item>|all` and `/farmsim season`: operators.

### Requirements

| Mod | |
|---|---|
| NeoForge 21.1.265+ for Minecraft 1.21.1 | required |
| Serene Seasons 10.1+ | required (the game tells you clearly when it is missing) |
| wd's Selling Bin 1.6+ | optional: prices and saturation |
| Farming for Blockheads 21.1+ | optional: licensed market offers |
| KubeJS 2101+ | optional: `FarmSim` in every script |

Install it on the server; on clients it is recommended. A client without the mod can still
join: it buys and sells under the same rules, it just sees no prices in tooltips and no
padlocks.

### Compatibility notes

FarmSim Core uses two small mixins, each on one spot: the sell loop of *wd's Selling Bin*
and the purchase check of the *Farming for Blockheads* market. Before applying them it
checks that the spot looks as expected: if a future version of those mods changes it,
the game still starts, the feature is switched off and the log says so clearly.

### License

MIT: include it in your modpacks, change it, share it. The other mods belong to their
authors.

---

## Italiano

**FarmSim Core trasforma la vendita dei raccolti in un mercato.** Vendi tanto dello stesso
prodotto e il suo prezzo scende, pezzo per pezzo. Smetti di venderlo e il prezzo risale,
giorno dopo giorno. Un mercato per mondo, uguale per tutti i giocatori.

Nata per il modpack *Farming Simulator*, va bene in qualunque pack: prezzi e parametri
vengono dai datapack, la mod non ne contiene.

### Cosa fa

- **Saturazione del mercato** sul Selling Bin di *wd's Selling Bin*: ogni pezzo venduto pesa
  sul mercato di quel prodotto, quindi il prezzo cala già dentro uno stack venduto in un
  colpo. Vale per "vendi uno", "vendi tutto" e auto-vendita, anche con le tramogge.
- **Recupero col tempo**: ogni giorno di gioco sparisce una quota del volume venduto (25%
  di default). Dormire conta; se il ciclo del giorno è fermo, si ferma anche il mercato.
- **Prezzo in ogni tooltip**: prezzo attuale al pezzo, *di stagione* / *fuori stagione*
  (da *Serene Seasons*) e quanto è saturo il mercato. Con Shift: prezzo pieno, quanto rende
  lo stack che hai in mano, stagioni in cui cresce, giorni per tornare al prezzo.
- **Articoli con licenza nel mercato di *Farming for Blockheads***: gli oggetti legati a una
  licenza hanno un lucchetto e non si comprano senza. Il controllo è sul server; i
  lucchetti si aggiornano entro un secondo quando arriva la licenza.
- **Mercati condivisi**: i prodotti dello stesso gruppo (per esempio due pomodori di due
  mod) dividono un solo mercato, così alternarli non aggira la saturazione.
- **API per KubeJS e Java**: stagione, prezzi, saturazione, vendite fatte dagli script
  (`FarmSim.recordSale('16x minecraft:wheat')`) e un evento al cambio di stagione.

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
// data/farmsim_core/data_maps/item/saturation.json
{ "values": { "minecraft:wheat": { "threshold": 384, "min": 0.5, "recovery_per_day": 0.25 } } }

// data/farmsim_core/data_maps/item/seasons.json
{ "values": { "minecraft:wheat": { "seasons": ["summer", "autumn"] } } }

// data/farmsim_core/data_maps/item/market_license.json
{ "values": { "bountifulfares:lemon_sapling": { "stage": "licenza_agricoltore", "name": "Agricoltore" } } }
```

Le licenze sono tag del giocatore: gli stage di KubeJS (e i premi "stage" di FTB Quests
tramite KubeJS) funzionano subito, e anche `/tag <giocatore> add licenza_agricoltore`.
Formato completo, config e API: README nel repository dei sorgenti.

### Comandi

- `/farmsim market`: mercati saturi (tutti).
- `/farmsim market <oggetto>`: prezzo base, stato del mercato, prezzo attuale, quanto
  rende uno stack, stagione, recupero (tutti).
- `/farmsim market reset <oggetto>|all` e `/farmsim season`: operatori.

### Requisiti

| Mod | |
|---|---|
| NeoForge 21.1.265+ per Minecraft 1.21.1 | obbligatoria |
| Serene Seasons 10.1+ | obbligatoria (se manca, il gioco lo dice chiaramente) |
| wd's Selling Bin 1.6+ | facoltativa: prezzi e saturazione |
| Farming for Blockheads 21.1+ | facoltativa: articoli con licenza |
| KubeJS 2101+ | facoltativa: `FarmSim` in ogni script |

Va installata sul server; sui client è consigliata. Un client senza la mod entra lo
stesso: compra e vende con le stesse regole, solo non vede prezzi nei tooltip né lucchetti.

### Compatibilità

FarmSim Core usa due piccoli mixin, ognuno su un solo punto: il ciclo di vendita di
*wd's Selling Bin* e il controllo dell'acquisto del mercato di *Farming for Blockheads*.
Prima di applicarli controlla che quel punto sia come se lo aspetta: se una versione
futura di quelle mod lo cambia, il gioco parte lo stesso, la funzione si spegne e il log
lo dice chiaramente.

### Licenza

MIT: puoi includerla nei tuoi modpack, modificarla e condividerla. Le altre mod restano dei
loro autori.

---

## Prima di pubblicare

- Caricare l'icona `docs/icona-512.png` e gli screenshot.
- Aggiungere il link al repository dei sorgenti, se diventa pubblico (README, formato dei
  dati, API).
- Farming for Blockheads è "All Rights Reserved" e la sua pagina dei permessi non parla di
  mixin. FarmSim Core non ne contiene il codice e ne cambia un metodo mentre il gioco gira.
  Prima di pubblicare conviene scrivere due righe all'autore (BlayTheNinth) per avere un sì
  esplicito.
- Le dipendenze sulle due piattaforme: Serene Seasons "required"; Selling Bin, Farming for
  Blockheads e KubeJS "optional".

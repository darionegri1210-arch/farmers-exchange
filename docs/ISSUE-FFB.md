# Bozza della issue per Farming for Blockheads

Da incollare in https://github.com/TwelveIterations/FarmingForBlockheads/issues (indirizzo
preso dal jar di FFB 21.1.14). Non è stata inviata. Contiene il link ai sorgenti e alla cartella
dei mixin sul mercato, che l'autore vorrà guardare.

Finché non arriva un sì, la mod non si pubblica (vedi [RILASCIO.md](RILASCIO.md)).

## Titolo

```
Is it OK for an add-on to mixin into the market? (1.21.1, NeoForge)
```

## Testo

```markdown
Hi Blay,

I wrote a small NeoForge 1.21.1 mod called Farmers' Exchange (MIT, source at https://github.com/darionegri1210-arch/farmers-exchange, not released yet) that can hook into the market of Farming for Blockheads. FFB is All Rights Reserved and your permissions page doesn't mention add-ons or mixins, so I'd like to ask before I release anything.

The mod is about selling crops: prices drop when you sell a lot of one product and come back over time. FFB is an optional dependency. When it is installed, the mod does two things on the market:

- offers priced in coins can be paid with any coins worth the same, and the player gets change back;
- a pack can tie an item to a license (a player tag). Without it the offer shows a padlock and the item stays in the basket.

These are the hooks, all on 21.1.14 (code: https://github.com/darionegri1210-arch/farmers-exchange/tree/main/src/main/java/it/g4l1le07/farmersexchange/mixin/ffb):

| Target | What it does |
|---|---|
| `MarketMenu.isReadyToBuy()` | `@ModifyReturnValue`: false without the license; for coin offers, true when the player's coins (or Numismatics bank account) cover the price |
| `MarketMenu.onItemBought()` | `@Inject` at HEAD, cancelled for coin offers only: takes the price by value and gives change instead of removing the offer's coins |
| `MarketMenu.clicked(...)` | `@Inject` at HEAD and RETURN: only notes when a click starts and ends, so a shift-click doesn't spend everything the player owns |
| `FarmingForBlockheads.getDefaultPaymentComponent(Payment)` | `@Inject` at HEAD, cancelled for coin offers only: shows the price as one number |

The padlocks are drawn from NeoForge's container screen event. Offers that aren't paid in coins are left alone.

The mod contains no FFB code or assets and doesn't bundle your jar; I compile against it from Modrinth Maven. Before applying a hook it checks that the method still looks the way it expects. If it doesn't, the hook stays out, the market works as usual and the log says it's my mod that needs an update. The mod page says clearly that it changes the market when FFB is installed, and asks people to report problems to me first.

Are you OK with me publishing this? If you would rather not have mixins on the market, tell me and I'll ship without those hooks. And if you would ever consider an event or API for "can this player buy this offer" and "the player paid for this offer", I'd gladly switch to it and test it.

Thanks for the mod!

G4l1le07
```

## Perché è scritta così

- Dice cosa tocca la mod, metodo per metodo: è quello che l'autore deve valutare.
- La domanda è una sola e chiara, con un'uscita facile (togliere gli agganci) e una proposta
  (un evento nelle sue API).
- Se la risposta è no: si toglie il pacchetto `mixin/ffb` e `compat/ffb` dalla configurazione
  dei mixin; il resto della mod (saturazione, stagioni, tooltip, cassa) non ne dipende.

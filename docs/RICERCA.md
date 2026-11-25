# Fase 0 - Ricerca

> Documento storico: fino al 25 nov 2026 la mod si chiamava FarmSim Core (`farmsim_core`,
> `/farmsim`, `FarmSim`, `it.g4l1le07.farmsim`). Oggi è Farmers' Exchange
> (`farmers_exchange`, `/exchange`, `FarmersExchange`, `it.g4l1le07.farmersexchange`). I nomi
> di allora sono rimasti nel testo.

Data: 10 novembre 2026. Nessuna riga di codice della mod è stata scritta.

Tutto quello che segue viene dai jar dell'istanza `concept-dev`, decompilati con
Vineflower 1.11.1 (scaricato da Maven Central, SHA-1 verificato), più il jar
`neoforge-21.1.265-universal.jar` di Prism. Dove ho usato una pagina web lo dico.
I nomi di classi e metodi sono quelli reali: a runtime NeoForge 1.21.1 usa i nomi
Mojang, quindi coincidono con quelli che vedrà il compilatore.

Jar letti:

| Mod | File | Classi |
|---|---|---|
| Serene Seasons 10.1.0.9 | `SereneSeasons-neoforge-1.21.1-10.1.0.9.jar` | 54 |
| GlitchCore 2.1.0.2 | `GlitchCore-neoforge-1.21.1-2.1.0.2.jar` | 56 |
| wd's Selling Bin 1.6 | `selling_bin-1.6-NEOFORGE-1.21.1.jar` | 44 |
| Farming for Blockheads 21.1.14 | `farmingforblockheads-neoforge-1.21.1-21.1.14.jar` | 70 |
| KubeJS 2101.7.2 build 381 | `kubejs-neoforge-2101.7.2-build.381.jar` | 877 |
| NeoForge 21.1.265 | solo `DataMapLoader` e il pacchetto `registries.datamaps` | 12 |

Ambiente: JDK 21.0.12 (Oracle) già installato in `C:\Program Files\Java\jdk-21.0.12`,
`java` nel PATH. Git 2.55. Gradle non è installato a livello di sistema: non serve,
il progetto userà il Gradle Wrapper.

---

## 1. Serene Seasons

### Leggere la stagione

API pubblica nel pacchetto `sereneseasons.api.season`:

```java
ISeasonState SeasonHelper.getSeasonState(Level level)   // funziona su server e su client
```

`ISeasonState` espone: `getSeason()`, `getSubSeason()`, `getTropicalSeason()`,
`getDay()`, `getSeasonCycleTicks()`, `getDayDuration()`, `getSubSeasonDuration()`,
`getSeasonDuration()`, `getCycleDuration()`.

- `Season`: `SPRING, SUMMER, AUTUMN, WINTER`.
- `Season.SubSeason`: 12 valori da `EARLY_SPRING` a `LATE_WINTER`, ognuno con `getSeason()`.
- Sul server lo stato viene da un `SavedData` chiamato `seasons` (un intero,
  `SeasonCycleTicks`). La lettura è una ricerca in una mappa più un oggetto piccolo:
  costa niente, si può fare una volta al secondo senza problemi.
- Sul client lo stato viene da un contatore sincronizzato dal server
  (`SyncSeasonCyclePacket`, inviato a ogni ingresso e poi circa una volta al secondo).
  Quindi il tooltip può leggere la stagione sul client senza un mio pacchetto.

Nota: `getSeasonState` sul server chiama `SeasonHelper.dataProvider`, che viene
assegnato in `SereneSeasons.init()`. Prima dell'avvio del server non ha senso chiamarlo.

### Evento di cambio stagione

Esiste, ma **non è un evento NeoForge**:

```java
sereneseasons.api.season.SeasonChangedEvent.Standard   // (Level, SubSeason prev, SubSeason new)
sereneseasons.api.season.SeasonChangedEvent.Tropical
```

Estende `glitchcore.event.Event` e parte da `glitchcore.event.EventManager.fire(...)`.
Ci si iscrive con `EventManager.addListener(Consumer<T>)`, che ricava il tipo
dell'evento dal parametro generico del lambda.

Quando parte: dentro `SeasonHandler.sendSeasonUpdate(level)`, solo sul server, per
ogni dimensione con le stagioni attive, circa ogni 20 tick in cui il tempo è avanzato,
e subito dopo `/season set`. Parte a ogni cambio di **sottostagione**.

Tre limiti, visti nel codice:

1. Il valore precedente sta in una mappa statica (`prevServerSeasonCycleTicks`) con
   chiave la dimensione, mai svuotata. In singleplayer, chiudendo un mondo e aprendone
   un altro nella stessa sessione, il primo aggiornamento confronta la stagione del
   mondo nuovo con quella del mondo vecchio: può partire un evento falso.
2. All'apertura di un mondo non parte nessun evento: chi ascolta non conosce la
   stagione iniziale finché non la legge da sé.
3. Usarlo richiede di compilare contro GlitchCore, che non è un'API pensata per altre mod.

Conclusione: l'evento è utilizzabile ma fragile. Per il `SeasonTracker` propongo di
leggere `SeasonHelper` a intervalli (vedi PIANO, decisione D3).

### Altro di utile

- Comando esistente: `/season get` e `/season set <sottostagione>`.
- Config: `sub_season_duration` (nel pack 6 giorni), `day_duration`,
  `progress_season_while_offline`, lista delle dimensioni.
- La stagione avanza con la differenza di `level.getDayTime()` tra un tick e l'altro:
  dormire fa avanzare la stagione, `doDaylightCycle false` la ferma.
- Tag delle colture: `sereneseasons:spring_crops` ecc. stanno su semi e alberelli,
  non sui prodotti (il grano non ha tag, i semi di grano sì). Per sapere se un
  **prodotto** è di stagione i tag non bastano: la fonte è `fs_tabella.js`.

---

## 2. wd's Selling Bin

### Come calcola il valore

Un solo metodo, usato ovunque:

```java
// com.wdiscute.sellingbin.bin.Currency
static int calculateValueFromSingleStack(ItemStack is, @Nullable BlockEntity be, @Nullable Player player)
```

1. legge la voce della data map `selling_bin:selling_bin_value` (`base_value` + `processors`);
2. se un processor risponde `canSell == false` il valore è 0;
3. parte da `base_value` e somma `processor.addValue(...)` di ogni processor;
4. moltiplica per `selling_bin_multiplier` (config server) e **tronca** a intero.

È il valore di **un pezzo**. Le data map sono sincronizzate al client (`synced(..., true)`),
quindi lo stesso metodo funziona anche sul client.

Chi lo chiama (ricerca su tutto il jar):

| Dove | Scopo | È una vendita? |
|---|---|---|
| `SellingBinBlockEntity.sell` | valore del pezzo da vendere | **sì** |
| `SellingBinBlockEntity.canPlaceItemThroughFace` | la tramoggia può inserire? (valore > 0) | no |
| `SellingBinItemSlot.mayPlace` | lo slot accetta l'oggetto? | no |
| `SellingBinBlock.useItemOn` | clic col prodotto in mano: lo mette nella cassa | no |
| `SBTooltipEvents.tooltipEvent` | riga di prezzo nel tooltip | no |
| `SellingBinJeiPlugin`, `SellingBinSellingEmiRecipe` | pagine JEI/EMI | no |

### Come e quando paga

Tutte le vendite passano da **un solo metodo**:

```java
// com.wdiscute.sellingbin.bin.SellingBinBlockEntity
public void sell(boolean all) {
   int value = Currency.calculateValueFromSingleStack(this.getItem(0), this);   // UNA volta
   ...
   if (value > 0) {
      while (this.getItem(0).getCount() > 0) {
         processors.forEach(o -> o.onSellStart(this.getItem(0)));
         this.storedValue += value;                                             // paga un pezzo
         if (nessun processor annulla) this.getItem(0).shrink(1);
         processors.forEach(o -> o.onSellComplete(this.getItem(0)));
         if (!all) { this.forceUpdate(); return; }
      }
      this.forceUpdate();
   }
}
```

Chi chiama `sell`:

| Via | Codice | Lato |
|---|---|---|
| Pulsante "vendi uno" | `SellingBinMenu.clickMenuButton`, id 67 → `sell(false)` | server |
| Pulsante "vendi tutto" | id 68 → `sell(true)` | server |
| Auto-vendita | `SellingBinBlock.getTicker` → `tick()` → `sell(true)` a ogni tick, solo se `instaSell` | server |

- La schermata manda solo un pacchetto (`handleInventoryButtonClick`): `sell` non gira sul client.
- Il ticker è registrato solo sul server (`level.isClientSide() ? null : ...`).
- **Tramogge**: inseriscono nello slot 0 (da ogni lato tranne sotto) ed estraggono le
  monete dallo slot 1 (da sotto). Non vendono: la vendita avviene con l'auto-vendita
  attiva o con un clic. Quindi "vendita con tramoggia" = tramoggia + auto-vendita.
- Il valore pagato si accumula in `storedValue` (intero); `update()` lo trasforma in
  monete nello slot di uscita e tiene il resto.

Punto importante per la saturazione: **il valore è calcolato una volta per chiamata**,
prima del ciclo. Con "vendi tutto" o con l'auto-vendita tutti i pezzi dello stack
prendono lo stesso prezzo.

### Il sistema dei processors

Esiste ed è registrabile da altre mod. Lo conferma anche la wiki della mod
(github.com/wdiscute/Selling-Bin/wiki): "registry-based, extend AbstractProcessor".

- Registro NeoForge: `SellingBin.SELLING_BIN_REGISTRY`, chiave `selling_bin:selling_bin`, sincronizzato.
- Registrazione: `DeferredRegister.create(SellingBin.SELLING_BIN_REGISTRY, "<modid>")`.
- Classe base `com.wdiscute.sellingbin.processors.AbstractProcessor`:

```java
abstract MapCodec<? extends AbstractProcessor> codec();
abstract DeferredHolder<AbstractProcessor, AbstractProcessor> getRegistryHolder();
abstract boolean showDescriptionOnEmi();
abstract List<Component> getDescription();
abstract int addValue(int baseValue, int currentValue, ItemStack stack, BlockEntity be, Player player);
boolean canSell(ItemStack stack, @Nullable BlockEntity be, @Nullable Player player);   // default true
boolean shouldCancelShrink(ItemStack stack);                                           // default false
void onSellStart(ItemStack stack);                                                     // default vuoto
void onSellComplete(ItemStack stack);                                                  // default vuoto
```

- Contesto disponibile in `addValue`: stack, block entity (può essere null), giocatore
  (può essere null). Il mondo si ricava da uno dei due, se c'è. La quantità venduta non c'è.
- `onSellStart` / `onSellComplete` ricevono **solo lo stack**: niente mondo, niente cassa, niente giocatore.
- Un processor vale solo per gli item che lo elencano nella data map:
  `"processors": [{ "type": "selling_bin:food_processor" }]`.

Perché **non basta** per la saturazione:

1. `addValue` è chiamato una volta per `sell()`, non per pezzo: dentro uno stack il
   prezzo non potrebbe scendere. È proprio il comportamento che non vuoi.
2. `addValue` è chiamato anche da tooltip, JEI, slot e tramogge: non distingue una
   vendita da un'anteprima.
3. Gli unici ganci per pezzo (`onSellStart/Complete`) non hanno contesto.
4. Ogni item dovrebbe elencare il mio processor: `fs_mercato.js` scrive `processors: []`,
   andrebbe cambiato e la saturazione dipenderebbe dai dati del pack.

### Dove inserire il moltiplicatore

Nel ciclo di `sell`, sull'istruzione `this.storedValue += value`. È l'unico punto che:

- viene eseguito **una volta per ogni pezzo venduto**;
- viene eseguito **solo per vendite vere** (mai da tooltip, JEI, slot, tramogge);
- copre le tre vie (uno, tutto, auto-vendita) con una sola modifica;
- gira solo sul server.

In quel punto lo stack non è ancora stato ridotto (`shrink(1)` viene dopo), quindi
`getItem(0)` dice quale prodotto si sta vendendo. La differenza tra il nuovo valore e
quello ancora nel campo è il prezzo base del pezzo: non serve leggere variabili locali.

Tecnica: mixin su `SellingBinBlockEntity.sell` con `@WrapOperation` di MixinExtras
sulla scrittura del campo `storedValue` (in `sell` ce n'è una sola). MixinExtras 0.5.5
è dentro NeoForge 21.1.265 (`META-INF/jarjar/mixinextras-neoforge-0.5.5.jar`), quindi
non aggiunge dipendenze. Dettagli nel PIANO, decisione D1.

`Currency.calculateValueFromSingleStack` resta intatto: continua a dare il prezzo base
(già stagionale), che mi serve per `/farmsim market` e per l'API.

### Tooltip

Sì, la mod mostra già il prezzo. `SBTooltipEvents.tooltipEvent` (evento NeoForge
`ItemTooltipEvent`, solo client):

- solo con **Shift** premuto, oppure sempre se `always_show_selling_bin_price = true`
  (config client; in concept-dev è `false`);
- inserisce alla riga 1 un testo grigio scuro tipo `0.25 Spur`, e tra parentesi il
  totale dello stack;
- il numero è il valore diviso per il valore della moneta, formato `#.##`.

Quel prezzo è quello base: con la saturazione attiva sarebbe sbagliato. Nella fase 3
va sostituito o corretto (proposta nel PIANO).

### Altri dettagli

- Server dedicato: `Currency` importa una classe client (`I18n`) ma la usa solo in un
  metodo di visualizzazione. La mod è fatta per i server, non è un problema mio.
- La mod contiene tre librerie annidate (jar-in-jar): `wdUtils 1.8`,
  `fancytabsections 6.2`, `tiny-multiblock-lib 4.0.0`. `SellingBinBlockEntity` estende
  `AbstractMultiBlockEntity` di tiny-multiblock-lib: per compilare un mixin che usa
  quel tipo servono anche loro. Da risolvere nella fase 2 (vedi Rischi nel PIANO).

---

## 3. Farming for Blockheads (serve solo per la fase 4)

### Dove nasce la lista degli articoli

Costruttore di `net.blay09.mods.farmingforblockheads.menu.MarketMenu`, su server e client:

```java
this.recipes = level.getRecipeManager()
      .getAllRecipesFor(ModRecipes.marketRecipeType)
      .stream()
      .filter(r -> MarketPresetRegistry.isRecipeEnabled(r.value(), alwaysIncludedPresets))
      .toList();
```

Poi `updateFilteredRecipes()` (ricerca e categoria) riempie `filteredRecipes` e
`updateListingSlots()` assegna le ricette ai 12 `MarketListingSlot`.
Il filtro non riceve il giocatore: non c'è un punto previsto per nascondere un
articolo a un giocatore sì e a un altro no.

### Dove avviene l'acquisto (server)

1. Il client clicca un `MarketListingSlot` → `MarketMenu.clicked` manda `MarketPutInBasketMessage(recipeId, stack)`.
2. Server: `MarketPutInBasketMessage.handle` → `marketMenu.selectMarketEntry(recipeId, stack)`:
   imposta `selectedRecipe` e sposta il pagamento dall'inventario allo slot di pagamento.
3. `slotsChanged` mette il risultato nello slot del cestino.
4. Il giocatore prende dal cestino: `MarketBasketSlot.mayPickup` → `menu.isReadyToBuy()`;
   `onTake` → `menu.onItemBought()` toglie il pagamento. Anche lo shift-clic
   (`quickMoveStack`, indice 1) controlla `isReadyToBuy()`.

Punti per il blocco lato server (fase 4):

- `MarketMenu.selectMarketEntry` in testa: se l'articolo è bloccato per quel giocatore, esce;
- `MarketMenu.isReadyToBuy`: se l'articolo selezionato è bloccato, risponde `false`.

Due punti perché il secondo protegge anche se il primo viene aggirato.

Lucchetto a schermo: `MarketScreen` (client). L'API pubblica
(`FarmingForBlockheadsAPI`) ha solo `getMarketCategory` e `getMarketRecipeType`:
nessun evento per l'acquisto o per la lista. Per la fase 4 servono mixin.

Formato degli articoli (già noto dal diario del pack): ricetta `farmingforblockheads:market`
con `result`, `category`, `preset`, `payment`, `icon`, `sortIndex`.

---

## 4. KubeJS

### Esporre un'API Java agli script

Due strade, entrambe **senza dipendere da KubeJS** in compilazione.

**a) Classe statica con `Java.loadClass`.** Il filtro delle classi
(`dev.latvian.mods.kubejs.plugin.ClassFilter.isAllowed0`) permette tutto ciò che non
è vietato in modo esplicito. La lista dei divieti (`kubejs.classfilter.txt`) contiene
`java.lang`, `java.io`, `java.net`, `net.neoforged.fml` e simili: il mio pacchetto
`it.g4l1le07.farmsim` non c'è. Il pack lo fa già con `sereneseasons.api.season.SeasonHelper`.

```js
const FarmSim = Java.loadClass('it.g4l1le07.farmsim.api.FarmSimAPI')
```

**b) Binding globale con `kubejs.bindings.txt`.** `KubeJSPlugins.loadMod` cerca in
ogni jar di mod un file `kubejs.bindings.txt` (classe `ModResourceBindings`). Formato
di una riga:

```
<tipo script> <nome> <classe> [campo o metodo statico | <init>]
```

Tipi: `*`, `all`, `common`, `startup_or_client`, `startup_or_server`, `startup`, `server`, `client`.
Con tre campi il binding è la classe stessa (metodi statici chiamabili), come fa
KubeJS con `Utils`. Quindi basta un file di una riga nel mio jar:

```
* FarmSim it.g4l1le07.farmsim.api.FarmSimAPI
```

e negli script esiste `FarmSim` senza `Java.loadClass`. Senza KubeJS il file è ignorato.

C'è anche la strada del plugin (`kubejs.plugins.txt` + classe che implementa
`KubeJSPlugin`, con `registerBindings`, `registerEvents`...). Richiede di compilare
contro KubeJS e per ora non dà niente in più: non la propongo.

Eventi: KubeJS può ascoltare eventi NeoForge con `NativeEvents.onEvent(classe, handler)`
(`NativeEventWrapper`). Il mio `FarmSeasonChangedEvent` sarà quindi ascoltabile dagli
script. In futuro `fs_stagione.js` potrebbe usarlo al posto del controllo ogni 200 tick.

### Leggere gli stage da Java senza dipendenza

`PlayerMixin.kjs$getStages()` crea gli stage con `StageEvents.create(player)`:

```java
StageCreationEvent event = new StageCreationEvent(player);
NeoForge.EVENT_BUS.post(event);
return event.getPlayerStages() == null ? new TagWrapperStages(player) : event.getPlayerStages();
```

`TagWrapperStages` è un involucro sui **tag dell'entità**:

```java
has(stage)  ->  player.getTags().contains(stage)
add(stage)  ->  player.addTag(stage)
```

Nel pack nessuno sostituisce l'implementazione (la mod Game Stages non c'è; FTB XMod
Compat usa quella di KubeJS, vedi diario del 9 nov). Quindi da Java:

```java
boolean haLicenza = player.getTags().contains("licenza_agricoltore");
```

Funziona anche senza KubeJS (lo stage si può dare con `/tag @p add licenza_agricoltore`)
e anche sul client, perché KubeJS sincronizza gli stage nei tag del giocatore locale
(`SyncStagesPayload` → `replace`).

Limite: se un'altra mod fornisce stage propri con `StageCreationEvent`, i tag non
valgono più. Per coprire quel caso si può aggiungere un ponte opzionale che, solo con
KubeJS presente, chiama `StageEvents.get(player).has(stage)`. Lo valuto nella fase 4.

---

## 5. Data map di NeoForge (per il formato dei parametri)

Letto `net.neoforged.neoforge.registries.DataMapLoader`:

- file in `data/<namespace della mappa>/data_maps/item/<nome>.json`;
- le chiavi possono essere item o tag (`#namespace:tag`); un tag viene espanso su tutti i suoi item;
- i file di più pack si applicano in ordine; `"replace": true` azzera quelli precedenti;
- dentro un file le voci si applicano in ordine: se un item compare due volte (per tag
  e per nome) **vince l'ultima**, a meno che la mappa non definisca un proprio "merger"
  (`AdvancedDataMapType`), che riceve anche l'origine di ogni valore (tag o item);
- `synced(codec, obbligatoria)` manda la mappa ai client al login e dopo `/reload`;
- lettura: `holder.getData(tipo)`, una ricerca in una `IdentityHashMap`;
- dopo ogni caricamento parte `DataMapsUpdatedEvent` (causa `SERVER_RELOAD` o `CLIENT_SYNC`).

È lo stesso meccanismo che Selling Bin usa per i prezzi e che `fs_mercato.js` già genera.

---

## 6. Licenze

| Mod | Licenza | Fonte | Cosa posso fare |
|---|---|---|---|
| wd's Selling Bin | MIT | `neoforge.mods.toml`, Modrinth | Dipendere, compilare contro, mixin: tutto permesso |
| tiny-multiblock-lib, wdUtils, fancytabsections | MIT | `neoforge.mods.toml` dei jar annidati | Compilare contro: permesso |
| KubeJS | LGPL-3.0 | `neoforge.mods.toml` | Uso facoltativo a runtime: permesso. Non la copio e non la includo |
| Serene Seasons | All Rights Reserved | `neoforge.mods.toml`, Modrinth, file LICENSE su GitHub | Vedi sotto |
| GlitchCore | All Rights Reserved | `neoforge.mods.toml` | Non mi serve se leggo la stagione con `SeasonHelper` |
| Farming for Blockheads | All Rights Reserved + pagina dei permessi | file `LICENSE_Farming for Blockheads` nel jar, mods.twelveiterations.com/permissions | Vedi sotto |

**Serene Seasons.** "All Rights Reserved" vieta di copiare, modificare e ridistribuire
la mod. La mia mod non fa nessuna delle tre cose: usa solo le classi pubbliche del
pacchetto `api` e dichiara la dipendenza. In compilazione il jar si scarica dal Maven
di Modrinth (`compileOnly`), non finisce nel mio jar né nel repository. È quello che
fanno tutte le mod compatibili con Serene Seasons. Nessun mixin su Serene Seasons.

**Selling Bin.** MIT: mixin e dipendenza senza limiti. Sorgente pubblico
(github.com/wdiscute/Selling-Bin), jar su Modrinth e CurseForge.

**Farming for Blockheads.** La pagina dei permessi permette i modpack, vieta di
ricaricare i file e dice che le versioni modificate non vanno pubblicate. **Non parla
di addon né di mixin.** Un mixin non ridistribuisce codice di FFB: lo cambia in
memoria sul computer di chi installa entrambe le mod. È pratica comune, ma non è
scritto che sia permesso. Se confermi la fase 4 propongo di: scrivere in chiaro nella
pagina della mod che cambia il mercato di FFB quando è presente, e mandare due righe a
BlayTheNinth prima di pubblicare.

**KubeJS.** Con `kubejs.bindings.txt` e i tag del giocatore non serve nemmeno compilare contro KubeJS.

Risposta breve: sì, puoi dipendere da tutte e usare mixin su Selling Bin; su FFB il
mixin è tecnicamente possibile e in pratica tollerato, ma è una zona grigia da dichiarare.

---

## 7. Strumenti per il progetto

- ModDevGradle: ultima versione sul Maven di NeoForge **2.0.148** (letto da `maven-metadata.xml`).
- NeoForge 21.1.265, la stessa dell'istanza.
- Parchment per 1.21.1: il Maven risponde con un reindirizzamento che non ho seguito;
  la versione esatta la fisso all'inizio della fase 1.
- Dipendenze di compilazione dal Maven di Modrinth (`maven.modrinth:<progetto>:<id versione>`):
  Serene Seasons 10.1.0.9 = `pHEgQQUE`, Selling Bin 1.6 = `e5VBKVsh`.
- Test in gioco automatici: GameTest di NeoForge nell'ambiente di sviluppo, con
  Serene Seasons e Selling Bin caricati solo a runtime.

---

## 8. Cose che non esistono o sono diverse da come le avevi descritte

1. **Selling Bin non ricalcola il prezzo per pezzo.** Il valore è fisso per ogni
   chiamata di `sell`. Il calo "durante lo stack" va aggiunto con un mixin; con i
   soli processors non si ottiene.
2. **L'evento di cambio stagione non è sul bus NeoForge** ma su quello di GlitchCore,
   con i limiti del capitolo 1.
3. **"Vendita con tramoggia" non è una via di vendita distinta**: la tramoggia carica,
   l'auto-vendita vende.
4. **I tag di Serene Seasons non dicono se un prodotto è di stagione** (stanno sui semi).
   Per la riga "di stagione / fuori stagione" del tooltip serve un dato in più, che
   propongo di far generare a KubeJS da `fs_tabella.js` (vedi PIANO).
5. **Gli stage di KubeJS sono tag del giocatore**: non serve nessuna API di KubeJS per leggerli.

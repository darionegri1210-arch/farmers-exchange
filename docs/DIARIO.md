# Diario di sviluppo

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

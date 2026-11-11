# Come è provata la mod

Tre livelli. Più si sale, meno prove ci sono e più sono lente.

| Livello | Strumento | Comando | Cosa copre |
|---|---|---|---|
| Unità | JUnit 5, Java puro | `gradlew test` (dentro `gradlew build`) | conti: curva, recupero, arrotondamenti, calendario |
| Integrazione | GameTest di NeoForge, server dedicato di sviluppo, Serene Seasons e Selling Bin veri | `gradlew runGameTestServer` | agganci alle altre mod, dati, comandi, salvataggio |
| Gioco vero | istanza `concept-dev` con il pack | script KubeJS temporaneo + passi a mano | prezzi veri del pack, client, log |

Regola: tutto ciò che si può dire con un numero sta nel livello Unità. I GameTest
controllano solo che i pezzi siano collegati bene. Il gioco vero conferma.

## Saturazione (fase 2)

### Unità

`SaturationParams`
- rifiuta `threshold` ≤ 0, infinito o non numerico; `min` e `recovery_per_day` fuori da 0..1.

`SaturationModel`
- volume 0 (o negativo, o non numerico) → 1,0; a `threshold` → metà del calo; tabella del
  piano (64, 256, 512, 1024 pezzi);
- sempre decrescente, mai sotto `min`, mai sopra 1; `min = 1` → sempre 1;
- recupero: 1, 3, 7 giorni; 0 giorni; `recovery = 0` (mai) e `= 1` (subito);
- recupero a passi = recupero in un colpo (24 passi da un'ora = 1 giorno);
- `volumeAt` è l'inverso di `multiplier`;
- `daysUntil`: già arrivato → 0; valori del piano (16 giorni da 256 pezzi, 21 da 1024);
  senza recupero → mai; dopo quei giorni il moltiplicatore è davvero quello.

`MarketState`
- primo pezzo a prezzo pieno; ogni vendita aggiunge 1 al volume;
- riporto dei decimali: la somma pagata dista meno di 1 unità dalla somma esatta, per
  prezzi da 1 a `Integer.MAX_VALUE` e per migliaia di pezzi;
- prezzo 1: la saturazione si vede lo stesso (con l'arrotondamento per pezzo no);
- prezzo 0 o negativo: paga 0, non registra; mercato esente: prezzo pieno, non registra;
- `quote(n)` = somma di `n` vendite, identica all'unità, anche con volumi frazionari;
  `quote` non cambia lo stato;
- uno stack venduto insieme rende meno di `n ×` il primo prezzo; dividere su due
  mercati rende di più (è il motivo per cui la mod esiste);
- mercati separati non si toccano; stessa chiave = stesso volume (gruppi);
- `recover`: abbassa i volumi, cancella i mercati tornati al 99,5%, dice se è cambiato
  qualcosa; `reset`, `resetAll`; `restore` scarta numeri rotti.

`SyncTracker`
- manda una voce solo se il moltiplicatore cambia di almeno un millesimo;
- un mercato tornato pieno viene mandato una volta come 1,0 e poi dimenticato;
- non più di un invio per intervallo; l'elenco completo contiene solo i mercati sotto il 100%.

### Integrazione (GameTest)

- Data map `saturation`: valori letti; l'item batte il tag anche se scritto prima; i
  campi mancanti prendono la riserva della config; due item con lo stesso `group`
  condividono il volume.
- Cassa di Selling Bin vera:
  - "vendi uno": pagato = preventivo dell'API per 1 pezzo; volume +1;
  - "vendi tutto": pagato = preventivo per `n` pezzi, minore di `n ×` prezzo base;
  - tramoggia + auto-vendita: tutto venduto, pagato = preventivo, volume = `n`.
- Le anteprime non registrano: valore di Selling Bin, slot, inserimento da tramoggia,
  API, `/farmsim market`.
- Recupero: un giorno avanti (`dayTime` + 24000) → volume × 0,75; tempo indietro → niente.
- Salvataggio: scrittura e rilettura danno lo stesso stato.
- Comandi: `market` e `market <item>` per tutti; `market reset` solo operatori.
- Saturazione spenta da config: prezzo pieno, nessuna registrazione.
- Il gancio su Selling Bin risulta applicato.
- Senza Selling Bin (`-Pwith_optional_mods=false`): la mod parte, prezzi 0.

### Gioco vero

- Script temporaneo in concept-dev: prezzi del pack, vendita di uno stack in una cassa,
  confronto con `/farmsim market`, un giorno di recupero, valore ricevuto dal client.
  Alla fine: mercato azzerato, ora e stagione rimesse com'erano, script tolto.
- A mano (utente): pulsanti della cassa, tramoggia con auto-vendita.
- Confronto di avvisi ed errori del log con l'avvio precedente.

### Cosa resta scoperto

- Ricezione dei pacchetti su un client collegato a un server remoto: i GameTest non
  hanno client. Si vede solo in gioco (in singleplayer il pacchetto passa comunque).
- Prestazioni: non misurate. Per costruzione: per tick una sottrazione e un confronto;
  per pezzo venduto una ricerca in mappa.

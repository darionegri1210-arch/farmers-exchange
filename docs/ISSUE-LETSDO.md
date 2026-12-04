# Domanda agli autori di Let's Do (Meadow, Farm & Charm)

**Email inviata il 4 dic 2026 alle 20:51 a hello@lets-do.ch** (dall'utente, dall'indirizzo
g4l1le07@gmail.com, firmata G4l1le07). In attesa di risposta. Non è una issue: il repository delle
issue di Let's Do (https://github.com/Let-s-Do-Collection/Let-s-Do-Collection/issues/new/choose)
ha solo i modelli "Bug Report" e "Suggestion", manda le domande sul Discord e indica
quell'email "for anything else". Controllo del 4 dic 2026: nessuna issue che chieda permessi
per add-on o mixin (cercati mixin, addon, permission, license); `CONTRIBUTING.md` non ne parla.
Scelta dell'utente: email.

## Perché serve (controllo del 4 dic 2026)

| Mod | Licenza (file nel repository, ramo 1.21.1) | Agganci nostri |
|---|---|---|
| Meadow | "All Rights Reserved", Copyright (c) 2022-2026 Satisfy, per tutti i file. Vieta di copiare, modificare, ridistribuire senza permesso scritto; modpack ammessi se scaricano da Modrinth/CurseForge | `WateringCanItem.useOnFertilizable`, `useOnGround` |
| Farm & Charm | Codice MIT (Copyright (c) 2024 satisfy); solo le cartelle `resources` sono All Rights Reserved | `FertilizerItem.useOn`, `FertilizedFarmlandBlock.applyBonemealEffect`, lambda di `FertilizedSoilBlock.applyBoneMealEffect` |

La licenza di Meadow non parla di mixin né di add-on, ma "modified" senza permesso scritto può
comprendere un mixin che cambia il suo codice mentre il gioco gira: come per FFB, si chiede.
Farm & Charm per il codice è MIT, quindi non serve; è nella stessa domanda solo per
trasparenza, perché gli autori sono gli stessi e la licenza di Meadow è diventata più stretta
(prima, nel commit `cf8192e`, era MIT per il codice come Farm & Charm).

## Oggetto

```
Permission question: Farmers' Exchange add-on mixins into Meadow (1.21.1, NeoForge)
```

## Testo (email in testo semplice)

Testo inviato, uguale a questo. Firmato G4l1le07. Senza il link al
repository: l'utente di GitHub contiene nome e cognome.

```text
Hi satisfy and the Let's Do team,

I'm writing by email because this isn't a bug report or a suggestion.

I wrote a small NeoForge 1.21.1 mod called Farmers' Exchange (MIT license, not released yet). Meadow's license is All Rights Reserved and says the code may not be modified without written permission, so I'd like to ask before I release anything.

One feature of the mod: when Serene Seasons is set to "Can't grow" (out_of_season_crop_behavior = 1), crops out of season don't grow from bone meal used by machines and other mods either, not only from the player's bone meal. Meadow and Farm & Charm are optional dependencies. When they are installed, the mod wraps the single BonemealableBlock.performBonemeal call in these methods (MixinExtras @WrapOperation) and skips it only for a crop that Serene Seasons considers out of season and not under greenhouse glass:

- Meadow: WateringCanItem.useOnFertilizable and WateringCanItem.useOnGround
- Farm & Charm: FertilizerItem.useOn, FertilizedFarmlandBlock.applyBonemealEffect and the lambda in FertilizedSoilBlock.applyBoneMealEffect

Nothing else changes: in season, under glass or for untagged plants the call runs as usual. The mod contains no Let's Do code or assets and doesn't bundle your jars. Before applying a hook it checks that the method still has exactly that one call; if not, the hook stays out and the log says so. The whole feature can be turned off in the config. I'm happy to send the source of these mixins if you'd like to look at them.

Farm & Charm's code is MIT, so I believe those hooks are fine, but I list them so you know about them. The question is about Meadow: are you OK with me publishing the mod with these two mixins? If you'd rather not, just tell me and I'll ship without them.

Thanks for the mods!

G4l1le07
```

## Se la risposta è no

Si tolgono `meadow.WateringCanCropMixin` e `meadow.WateringCanAreaMixin` dalla configurazione
dei mixin e la voce Meadow da `OutOfSeasonGrowth`: il log dirà 5/5 agganci. L'annaffiatoio di
Meadow tornerebbe ad aggirare la stagione; nel pack resterebbe da decidere se tenerlo.

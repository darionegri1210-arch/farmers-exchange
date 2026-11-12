package it.g4l1le07.farmsim.market;

import it.g4l1le07.farmsim.market.MarketDirectory.Market;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** How markets are named to players, in commands and tooltips. */
public final class MarketNames {
    private static final int NAMES_SHOWN = 3;

    private MarketNames() {
    }

    /**
     * A market by the names of what sells on it. Products of a group often share a name (two
     * mods, one tomato): each name is shown once, with the mods behind it when it stands for
     * more than one item.
     */
    public static Component of(Market market) {
        List<Item> items = market.items();
        if (items.isEmpty()) {
            return Component.literal(market.name());
        }
        Map<String, List<Item>> byName = new LinkedHashMap<>();
        for (Item item : items) {
            byName.computeIfAbsent(new ItemStack(item).getHoverName().getString(), text -> new ArrayList<>()).add(item);
        }
        MutableComponent text = Component.empty();
        int shown = 0;
        for (List<Item> sameName : byName.values()) {
            if (shown == NAMES_SHOWN) {
                text.append(", ...");
                break;
            }
            if (shown > 0) {
                text.append(", ");
            }
            text.append(new ItemStack(sameName.getFirst()).getHoverName());
            if (sameName.size() > 1) {
                text.append(sameName.stream().map(MarketNames::modName).collect(Collectors.joining(", ", " (", ")")));
            }
            shown++;
        }
        return text;
    }

    /** The other products of a shared market, each with its mod: "Tomato (Farm & Charm)". */
    public static Component others(Market market, Item shown) {
        MutableComponent text = Component.empty();
        boolean first = true;
        for (Item item : market.items()) {
            if (item == shown) {
                continue;
            }
            if (!first) {
                text.append(", ");
            }
            text.append(new ItemStack(item).getHoverName()).append(" (" + modName(item) + ")");
            first = false;
        }
        return text;
    }

    /** True when other products sell on the same market as this one. */
    public static boolean isShared(Market market) {
        return market.items().size() > 1;
    }

    private static String modName(Item item) {
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return ModList.get().getModContainerById(namespace)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(namespace);
    }
}

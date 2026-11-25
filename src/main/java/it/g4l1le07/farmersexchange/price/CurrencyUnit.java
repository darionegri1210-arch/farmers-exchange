package it.g4l1le07.farmersexchange.price;

import net.minecraft.world.item.Item;

/**
 * The smallest coin of the installed selling mod, used to show prices to players.
 *
 * @param item  the coin
 * @param value what one coin is worth, in price units
 */
public record CurrencyUnit(Item item, int value) {
}

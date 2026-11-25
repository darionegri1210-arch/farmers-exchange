package it.g4l1le07.farmersexchange.compat.ffb;

import net.minecraft.world.entity.player.Player;

/** A bank the market can take money from when the coins at hand are not enough. Server side only. */
public interface MarketBank {
    /** What the player's account holds, in units of the selling mod; 0 without an account. */
    long balance(Player player);

    /** The smallest amount the bank pays out, in units; 0 when it cannot pay at all. */
    long step();

    /**
     * Takes {@code units} from the player's account: a whole number of steps.
     *
     * @return true when the money left the account, false when nothing changed
     */
    boolean withdraw(Player player, long units);
}

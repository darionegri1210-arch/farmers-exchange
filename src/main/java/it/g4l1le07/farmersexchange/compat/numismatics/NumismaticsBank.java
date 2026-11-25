package it.g4l1le07.farmersexchange.compat.numismatics;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.compat.ffb.MarketBank;
import it.g4l1le07.farmersexchange.price.CurrencyUnit;
import it.g4l1le07.farmersexchange.price.PriceSources;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * The personal bank account of Numismatics (Create add-on), reached by reflection: Numismatics
 * needs Create, which the development environment of this mod does not carry, and a change in
 * Numismatics must not stop the game. Checked against Numismatics 1.1.0:
 * {@code Numismatics.BANK.getAccount(Player)} gives a {@code BankAccount} (null without one),
 * {@code getBalance()} its spurs, {@code deduct(int, false)} takes spurs only when there are enough
 * and says whether it did.
 *
 * <p>Amounts are converted with the value the selling mod gives to {@code numismatics:spur}: without
 * that coin among the currencies the bank pays nothing.
 */
public final class NumismaticsBank implements MarketBank {
    public static final String MOD_ID = "numismatics";
    private static final String SPUR = "numismatics:spur";

    private final Object manager;
    private final MethodHandle getAccount;
    private final MethodHandle getBalance;
    private final MethodHandle deduct;
    private boolean failureLogged;

    private NumismaticsBank(Object manager, MethodHandle getAccount, MethodHandle getBalance, MethodHandle deduct) {
        this.manager = manager;
        this.getAccount = getAccount;
        this.getBalance = getBalance;
        this.deduct = deduct;
    }

    /** The bank when Numismatics is installed and looks like the version this was written for; null otherwise. */
    @Nullable
    public static MarketBank create() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return null;
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> numismatics = Class.forName("dev.ithundxr.createnumismatics.Numismatics");
            Class<?> managerClass = Class.forName("dev.ithundxr.createnumismatics.content.backend.GlobalBankManager");
            Class<?> account = Class.forName("dev.ithundxr.createnumismatics.content.backend.BankAccount");
            Object manager = lookup.findStaticGetter(numismatics, "BANK", managerClass).invoke();
            MethodHandle getAccount = lookup.findVirtual(managerClass, "getAccount", MethodType.methodType(account, Player.class));
            MethodHandle getBalance = lookup.findVirtual(account, "getBalance", MethodType.methodType(int.class));
            MethodHandle deduct = lookup.findVirtual(account, "deduct", MethodType.methodType(boolean.class, int.class, boolean.class));
            FarmersExchange.LOGGER.info("Numismatics found: the Farming for Blockheads market can take money from the bank");
            return new NumismaticsBank(manager, getAccount, getBalance, deduct);
        } catch (Throwable e) {
            FarmersExchange.LOGGER.error("Could not reach the bank of Numismatics: the market takes only coins", e);
            return null;
        }
    }

    @Override
    public long balance(Player player) {
        long spur = step();
        if (spur <= 0) {
            return 0;
        }
        try {
            Object account = getAccount.invoke(manager, player);
            return account == null ? 0 : Math.max(0, (int) getBalance.invoke(account)) * spur;
        } catch (Throwable e) {
            logOnce(e);
            return 0;
        }
    }

    @Override
    public long step() {
        for (CurrencyUnit coin : PriceSources.coins()) {
            if (BuiltInRegistries.ITEM.getKey(coin.item()).toString().equals(SPUR)) {
                return coin.value();
            }
        }
        return 0;
    }

    @Override
    public boolean withdraw(Player player, long units) {
        long spur = step();
        if (spur <= 0 || units <= 0 || units % spur != 0 || units / spur > Integer.MAX_VALUE) {
            return false;
        }
        try {
            Object account = getAccount.invoke(manager, player);
            return account != null && (boolean) deduct.invoke(account, (int) (units / spur), false);
        } catch (Throwable e) {
            logOnce(e);
            return false;
        }
    }

    private void logOnce(Throwable e) {
        if (!failureLogged) {
            failureLogged = true;
            FarmersExchange.LOGGER.error("The bank of Numismatics failed: the market takes only coins until it works again", e);
        }
    }
}

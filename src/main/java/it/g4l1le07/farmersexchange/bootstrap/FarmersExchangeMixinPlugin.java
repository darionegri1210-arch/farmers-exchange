package it.g4l1le07.farmersexchange.bootstrap;

import it.g4l1le07.farmersexchange.bootstrap.HookInspector.FieldWriteHook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.Hook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.Member;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.ReturnValueHook;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * Decides which mixins go in. Runs before any game class is loaded: keep it free of Minecraft
 * types.
 *
 * <ul>
 *   <li>The mixins of an optional mod apply only when that mod is installed.</li>
 *   <li>A mixin that hooks one precise spot of another mod applies only when that spot looks as
 *       expected. If the other mod changed, the mixin is left out and {@link HookStatus} says so:
 *       the game starts and the feature is reported as inactive, instead of crashing.</li>
 * </ul>
 */
public final class FarmersExchangeMixinPlugin implements IMixinConfigPlugin {
    /** Mixin class, relative to the mixin package, to the spot it needs. */
    private static final Map<String, Hook> HOOKS = Map.of(
            "sellingbin.CurrencyMixin", new ReturnValueHook(
                    HookStatus.SELLING_BIN_STORED,
                    "getListOfCurrenciesFromValue", "(Ljava/util/List;IZ)Ljava/util/List;",
                    List.of(),
                    "farmersexchange$storedLine"),
            "ffb.FarmingForBlockheadsMixin", new ReturnValueHook(
                    HookStatus.FFB_PAYMENT_TEXT,
                    "getDefaultPaymentComponent", "(Lnet/blay09/mods/farmingforblockheads/api/Payment;)Lnet/minecraft/network/chat/Component;",
                    List.of(),
                    "farmersexchange$priceByValue"),
            "sellingbin.SellingBinBlockEntityMixin", new FieldWriteHook(
                    HookStatus.SELLING_BIN_SELL,
                    "sell", "(Z)V",
                    "com/wdiscute/sellingbin/bin/SellingBinBlockEntity", "storedValue", "I",
                    "farmersexchange$applySaturation"),
            "ffb.MarketMenuClickMixin", new ReturnValueHook(
                    HookStatus.FFB_CLICK,
                    "clicked", "(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V",
                    List.of(),
                    "farmersexchange$clickStarts"),
            "ffb.MarketMenuPaymentMixin", new ReturnValueHook(
                    HookStatus.FFB_PAYMENT_CHARGE,
                    "onItemBought", "()V",
                    List.of(Member.field("player", "Lnet/minecraft/world/entity/player/Player;"),
                            Member.method("getSelectedRecipe", "()Lnet/minecraft/world/item/crafting/RecipeHolder;"),
                            Member.method("slotsChanged", "(Lnet/minecraft/world/Container;)V")),
                    "farmersexchange$chargeByValue"),
            "ffb.MarketMenuMixin", new ReturnValueHook(
                    HookStatus.FFB_MARKET_LICENSE,
                    "isReadyToBuy", "()Z",
                    List.of(Member.field("player", "Lnet/minecraft/world/entity/player/Player;"),
                            Member.method("getSelectedRecipe", "()Lnet/minecraft/world/item/crafting/RecipeHolder;")),
                    "farmersexchange$readyToBuy"));

    private String mixinPackage = "";

    @Override
    public void onLoad(String mixinPackage) {
        this.mixinPackage = mixinPackage.endsWith(".") ? mixinPackage : mixinPackage + ".";
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String modId = OptionalModMixins.requiredMod(mixinPackage, mixinClassName);
        if (modId != null && LoadingModList.get().getModFileById(modId) == null) {
            return false;
        }
        Hook hook = hookOf(mixinClassName);
        if (hook == null) {
            return true;
        }
        boolean matches;
        try {
            ClassNode target = MixinService.getService().getBytecodeProvider().getClassNode(targetClassName);
            matches = switch (hook) {
                case FieldWriteHook write -> HookInspector.matches(target, write);
                case ReturnValueHook value -> HookInspector.matches(target, value);
            };
        } catch (ClassNotFoundException | IOException e) {
            matches = false;
        }
        HookStatus.set(hook.id(), matches ? HookStatus.State.READY : HookStatus.State.UNSUPPORTED);
        return matches;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        Hook hook = hookOf(mixinClassName);
        if (hook == null) {
            return;
        }
        HookStatus.State state = switch (hook) {
            // The wrap itself goes in later (MixinExtras late phase); the first sale confirms it.
            case FieldWriteHook write -> HookInspector.handlerMerged(targetClass, write) ? HookStatus.State.READY : HookStatus.State.NOT_APPLIED;
            case ReturnValueHook value -> HookInspector.handlerCalled(targetClass, value) ? HookStatus.State.APPLIED : HookStatus.State.NOT_APPLIED;
        };
        HookStatus.set(hook.id(), state);
    }

    private Hook hookOf(String mixinClassName) {
        return mixinClassName.startsWith(mixinPackage) ? HOOKS.get(mixinClassName.substring(mixinPackage.length())) : null;
    }
}

package it.g4l1le07.farmersexchange.bootstrap;

import it.g4l1le07.farmersexchange.bootstrap.HookInspector.CallWrapHook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.FieldWriteHook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.Hook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.Member;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.ReturnValueHook;
import java.io.IOException;
import java.util.HashMap;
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
    private static final Map<String, Hook> HOOKS = hooks();

    private static final String BONEMEALABLE = "net/minecraft/world/level/block/BonemealableBlock";
    private static final String PERFORM_BONEMEAL = "performBonemeal";
    private static final String PERFORM_BONEMEAL_TYPE =
            "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V";
    private static final String GUARD_HANDLER = "farmersexchange$guardGrowth";

    private static Map<String, Hook> hooks() {
        Map<String, Hook> hooks = new HashMap<>(marketAndBinHooks());
        hooks.put("farmandcharm.FertilizerItemMixin", growthHook(HookStatus.GROWTH_FERTILIZER,
                "useOn", "(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"));
        hooks.put("farmandcharm.FertilizedFarmlandBlockMixin", growthHook(HookStatus.GROWTH_FERTILIZED_FARMLAND,
                "applyBonemealEffect", "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"));
        hooks.put("farmandcharm.FertilizedSoilBlockMixin", growthHook(HookStatus.GROWTH_FERTILIZED_SOIL,
                "lambda$applyBoneMealEffect$0", "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V"));
        hooks.put("meadow.WateringCanCropMixin", growthHook(HookStatus.GROWTH_WATERING_CAN,
                "useOnFertilizable", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)Z"));
        hooks.put("meadow.WateringCanAreaMixin", growthHook(HookStatus.GROWTH_WATERING_CAN_AREA,
                "useOnGround", "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/entity/player/Player;)Z"));
        hooks.put("farmersdelight.RichSoilBlockMixin", growthHook(HookStatus.GROWTH_RICH_SOIL,
                "boostPlant", "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/server/level/ServerLevel;)Z"));
        hooks.put("sliceanddice.FertilizerActionMixin", growthHook(HookStatus.GROWTH_SPRINKLER,
                "consume$lambda$0", "(Lcom/possible_triangle/sliceanddice/api/sprinkler/SprinkleContext;Lnet/minecraft/core/BlockPos;)Lkotlin/Unit;"));
        return Map.copyOf(hooks);
    }

    /** A wrap of the one call to performBonemeal in a method of another mod. */
    private static CallWrapHook growthHook(String id, String method, String descriptor) {
        return new CallWrapHook(id, method, descriptor, BONEMEALABLE, PERFORM_BONEMEAL, PERFORM_BONEMEAL_TYPE, GUARD_HANDLER);
    }

    private static Map<String, Hook> marketAndBinHooks() {
        return Map.of(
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
    }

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
                case CallWrapHook wrap -> HookInspector.matches(target, wrap);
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
            case FieldWriteHook write -> HookInspector.handlerMerged(targetClass, write.handlerName()) ? HookStatus.State.READY : HookStatus.State.NOT_APPLIED;
            case CallWrapHook wrap -> HookInspector.handlerMerged(targetClass, wrap.handlerName()) ? HookStatus.State.READY : HookStatus.State.NOT_APPLIED;
            case ReturnValueHook value -> HookInspector.handlerCalled(targetClass, value) ? HookStatus.State.APPLIED : HookStatus.State.NOT_APPLIED;
        };
        HookStatus.set(hook.id(), state);
    }

    private Hook hookOf(String mixinClassName) {
        return mixinClassName.startsWith(mixinPackage) ? HOOKS.get(mixinClassName.substring(mixinPackage.length())) : null;
    }
}

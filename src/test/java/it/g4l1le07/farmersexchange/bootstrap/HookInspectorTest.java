package it.g4l1le07.farmersexchange.bootstrap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.g4l1le07.farmersexchange.bootstrap.HookInspector.CallWrapHook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.FieldWriteHook;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.Member;
import it.g4l1le07.farmersexchange.bootstrap.HookInspector.ReturnValueHook;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** The checks that decide whether the classes we hook still look like the versions we know. */
class HookInspectorTest {
    private static final String BIN = "com/example/Bin";
    private static final FieldWriteHook HOOK =
            new FieldWriteHook("test", "sell", "(Z)V", BIN, "storedValue", "I", "farmersexchange$applySaturation");

    @Test
    void exactlyOneWriteOfTheFieldMatches() {
        assertTrue(HookInspector.matches(binWith(method("sell", "(Z)V", 1)), HOOK));
    }

    @Test
    void aChangedMethodDoesNotMatch() {
        assertFalse(HookInspector.matches(binWith(method("sell", "(Z)V", 0)), HOOK), "no write");
        assertFalse(HookInspector.matches(binWith(method("sell", "(Z)V", 2)), HOOK), "two writes: which one is the sale?");
        assertFalse(HookInspector.matches(binWith(method("sell", "()V", 1)), HOOK), "other parameters");
        assertFalse(HookInspector.matches(binWith(method("sellAll", "(Z)V", 1)), HOOK), "renamed");
        assertFalse(HookInspector.matches(binWith(), HOOK), "method gone");
    }

    @Test
    void writesOfOtherFieldsDoNotCount() {
        MethodNode sell = method("sell", "(Z)V", 1);
        sell.instructions.insert(new FieldInsnNode(Opcodes.PUTFIELD, BIN, "soundCooldown", "I"));
        sell.instructions.insert(new FieldInsnNode(Opcodes.PUTFIELD, "com/example/Other", "storedValue", "I"));
        sell.instructions.insert(new FieldInsnNode(Opcodes.GETFIELD, BIN, "storedValue", "I"));
        assertTrue(HookInspector.matches(binWith(sell), HOOK));

        MethodNode longValue = method("sell", "(Z)V", 0);
        longValue.instructions.insert(new FieldInsnNode(Opcodes.PUTFIELD, BIN, "storedValue", "J"));
        assertFalse(HookInspector.matches(binWith(longValue), HOOK), "the field changed type");
    }

    @Test
    void theMergedHandlerIsFoundUnderTheNameMixinGivesIt() {
        // the name MixinExtras 0.5.5 gave it in a real run (see docs/DIARIO.md)
        MethodNode handler = new MethodNode(Opcodes.ACC_PRIVATE, "wrapOperation$zzk000$farmers_exchange$farmersexchange$applySaturation",
                "(L" + BIN + ";ILcom/llamalad7/mixinextras/injector/wrapoperation/Operation;)V", null, null);
        assertTrue(HookInspector.handlerMerged(binWith(method("sell", "(Z)V", 1), handler), HOOK.handlerName()));
    }

    @Test
    void noHandlerNoHook() {
        assertFalse(HookInspector.handlerMerged(binWith(method("sell", "(Z)V", 1)), HOOK.handlerName()), "untouched class");
        MethodNode stranger = new MethodNode(Opcodes.ACC_PRIVATE, "wrapOperation$zzk000$othermod$applyDiscount", "()V", null, null);
        assertFalse(HookInspector.handlerMerged(binWith(method("sell", "(Z)V", 1), stranger), HOOK.handlerName()), "another mod's handler");
    }

    // ------------------------------------------------------------ return value hook (market)

    private static final String MENU = "com/example/Menu";
    private static final String PLAYER = "Lnet/minecraft/world/entity/player/Player;";
    private static final String SELECTED = "()Lnet/minecraft/world/item/crafting/RecipeHolder;";
    private static final ReturnValueHook READY = new ReturnValueHook("test", "isReadyToBuy", "()Z",
            List.of(Member.field("player", PLAYER), Member.method("getSelectedRecipe", SELECTED)), "farmersexchange$requireLicense");

    @Test
    void theMarketMatchesWhenTheMethodAndEverythingTheMixinUsesAreThere() {
        assertTrue(HookInspector.matches(menu(true, true, ready()), READY));
    }

    @Test
    void aChangedMarketDoesNotMatch() {
        assertFalse(HookInspector.matches(menu(false, true, ready()), READY), "the player field is gone: the mixin would crash the game");
        assertFalse(HookInspector.matches(menu(true, false, ready()), READY), "the selected offer cannot be read");
        assertFalse(HookInspector.matches(menu(true, true), READY), "the method is gone");

        MethodNode otherParameters = new MethodNode(Opcodes.ACC_PUBLIC, "isReadyToBuy", "(I)Z", null, null);
        otherParameters.instructions.add(new InsnNode(Opcodes.ICONST_1));
        otherParameters.instructions.add(new InsnNode(Opcodes.IRETURN));
        assertFalse(HookInspector.matches(menu(true, true, otherParameters), READY), "other parameters");

        MethodNode noBody = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "isReadyToBuy", "()Z", null, null);
        assertFalse(HookInspector.matches(menu(true, true, noBody), READY), "abstract");

        ClassNode playerOfAnotherType = menu(false, true, ready());
        playerOfAnotherType.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "player", "Ljava/util/UUID;", null, null));
        assertFalse(HookInspector.matches(playerOfAnotherType, READY), "the player field changed type");
    }

    @Test
    void theReturnValueHandlerMustBeCalledByTheHookedMethod() {
        // the name MixinExtras 0.5.5 gave it in a real run, called at both returns (see docs/DIARIO.md)
        String merged = "modifyReturnValue$zzk000$farmers_exchange$farmersexchange$requireLicense";
        MethodNode hooked = ready();
        hooked.instructions.insertBefore(hooked.instructions.getLast(),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, MENU, merged, "(Z)Z", false));
        assertTrue(HookInspector.handlerCalled(menu(true, true, hooked), READY));

        assertFalse(HookInspector.handlerCalled(menu(true, true, ready()), READY), "untouched class");
        MethodNode elsewhere = new MethodNode(Opcodes.ACC_PUBLIC, "clicked", "()V", null, null);
        elsewhere.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, MENU, merged, "(Z)Z", false));
        elsewhere.instructions.add(new InsnNode(Opcodes.RETURN));
        assertFalse(HookInspector.handlerCalled(menu(true, true, ready(), elsewhere), READY), "called from another method");
        MethodNode stranger = ready();
        stranger.instructions.insertBefore(stranger.instructions.getLast(),
                new MethodInsnNode(Opcodes.INVOKESTATIC, "com/example/Other", merged, "(Z)Z", false));
        assertFalse(HookInspector.handlerCalled(menu(true, true, stranger), READY), "a method of another class with the same name");
    }

    private static ClassNode menu(boolean playerField, boolean selectedMethod, MethodNode... methods) {
        ClassNode node = new ClassNode();
        node.name = MENU;
        if (playerField) {
            node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "player", PLAYER, null, null));
        }
        if (selectedMethod) {
            MethodNode selected = new MethodNode(Opcodes.ACC_PUBLIC, "getSelectedRecipe", SELECTED, null, null);
            selected.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
            selected.instructions.add(new InsnNode(Opcodes.ARETURN));
            node.methods.add(selected);
        }
        for (MethodNode method : methods) {
            node.methods.add(method);
        }
        return node;
    }

    /** {@code boolean isReadyToBuy() { return true; }} */
    private static MethodNode ready() {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "isReadyToBuy", "()Z", null, null);
        method.instructions.add(new InsnNode(Opcodes.ICONST_1));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        return method;
    }

    // ------------------------------------------------------------ call wrap hook (growth out of season)

    private static final String CROP = "net/minecraft/world/level/block/BonemealableBlock";
    private static final String GROW = "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/util/RandomSource;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V";
    private static final CallWrapHook FERTILIZE = new CallWrapHook("test", "useOn", "(I)V", CROP, "performBonemeal", GROW,
            "farmersexchange$guardGrowth");

    @Test
    void exactlyOneGrowthCallMatches() {
        assertTrue(HookInspector.matches(binWith(fertilizer("useOn", "(I)V", 1)), FERTILIZE));
    }

    @Test
    void aChangedFertilizerDoesNotMatch() {
        assertFalse(HookInspector.matches(binWith(fertilizer("useOn", "(I)V", 0)), FERTILIZE), "no growth call");
        assertFalse(HookInspector.matches(binWith(fertilizer("useOn", "(I)V", 2)), FERTILIZE), "two calls: the wrap would change both");
        assertFalse(HookInspector.matches(binWith(fertilizer("useOn", "()V", 1)), FERTILIZE), "other parameters");
        assertFalse(HookInspector.matches(binWith(fertilizer("use", "(I)V", 1)), FERTILIZE), "renamed");

        MethodNode otherCall = fertilizer("useOn", "(I)V", 0);
        otherCall.instructions.insert(new MethodInsnNode(Opcodes.INVOKEINTERFACE, CROP, "isBonemealSuccess", GROW, true));
        otherCall.instructions.insert(new MethodInsnNode(Opcodes.INVOKEINTERFACE, CROP, "performBonemeal", "()V", true));
        assertFalse(HookInspector.matches(binWith(otherCall), FERTILIZE), "other methods or another signature");
    }

    @Test
    void theGrowthHandlerIsFoundByItsOwnName() {
        MethodNode handler = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC,
                "wrapOperation$zzk000$farmers_exchange$farmersexchange$guardGrowth", "()V", null, null);
        assertTrue(HookInspector.handlerMerged(binWith(fertilizer("useOn", "(I)V", 1), handler), FERTILIZE.handlerName()));
        assertFalse(HookInspector.handlerMerged(binWith(fertilizer("useOn", "(I)V", 1), handler), HOOK.handlerName()),
                "the growth handler is not the saturation one");
    }

    /** A method that calls {@code performBonemeal} the given number of times. */
    private static MethodNode fertilizer(String name, String descriptor, int calls) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, descriptor, null, null);
        for (int i = 0; i < calls; i++) {
            method.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, CROP, "performBonemeal", GROW, true));
        }
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        return method;
    }

    // ------------------------------------------------------------ helpers (Selling Bin)

    private static ClassNode binWith(MethodNode... methods) {
        ClassNode node = new ClassNode();
        node.name = BIN;
        for (MethodNode method : methods) {
            node.methods.add(method);
        }
        return node;
    }

    /** A method that writes {@code storedValue} the given number of times. */
    private static MethodNode method(String name, String descriptor, int writes) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, descriptor, null, null);
        for (int i = 0; i < writes; i++) {
            method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            method.instructions.add(new InsnNode(Opcodes.ICONST_1));
            method.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, BIN, "storedValue", "I"));
        }
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        return method;
    }
}

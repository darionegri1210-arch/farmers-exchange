package it.g4l1le07.farmsim.bootstrap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.g4l1le07.farmsim.bootstrap.HookInspector.FieldWriteHook;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** The check that decides whether the Selling Bin still looks like the version we hook. */
class HookInspectorTest {
    private static final String BIN = "com/example/Bin";
    private static final FieldWriteHook HOOK =
            new FieldWriteHook("test", "sell", "(Z)V", BIN, "storedValue", "I", "farmsim$applySaturation");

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
        MethodNode handler = new MethodNode(Opcodes.ACC_PRIVATE, "wrapOperation$zzk000$farmsim_core$farmsim$applySaturation",
                "(L" + BIN + ";ILcom/llamalad7/mixinextras/injector/wrapoperation/Operation;)V", null, null);
        assertTrue(HookInspector.handlerMerged(binWith(method("sell", "(Z)V", 1), handler), HOOK));
    }

    @Test
    void noHandlerNoHook() {
        assertFalse(HookInspector.handlerMerged(binWith(method("sell", "(Z)V", 1)), HOOK), "untouched class");
        MethodNode stranger = new MethodNode(Opcodes.ACC_PRIVATE, "wrapOperation$zzk000$othermod$applyDiscount", "()V", null, null);
        assertFalse(HookInspector.handlerMerged(binWith(method("sell", "(Z)V", 1), stranger), HOOK), "another mod's handler");
    }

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

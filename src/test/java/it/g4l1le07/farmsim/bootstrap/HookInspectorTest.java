package it.g4l1le07.farmsim.bootstrap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.g4l1le07.farmsim.bootstrap.HookInspector.FieldWriteHook;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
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
    void appliedWhenTheMethodCallsTheHandler() {
        MethodNode hooked = method("sell", "(Z)V", 0);
        // Mixin keeps the handler name inside the name it generates
        hooked.instructions.insert(new MethodInsnNode(Opcodes.INVOKESPECIAL, BIN, "redirect$zab000$farmsim_core$farmsim$applySaturation", "(L" + BIN + ";I)V", false));
        assertTrue(HookInspector.isApplied(binWith(hooked), HOOK));
    }

    @Test
    void notAppliedWhenTheCallIsMissingOrElsewhere() {
        assertFalse(HookInspector.isApplied(binWith(method("sell", "(Z)V", 1)), HOOK), "untouched method");
        assertFalse(HookInspector.isApplied(binWith(), HOOK), "method gone");

        MethodNode other = method("update", "()V", 0);
        other.instructions.insert(new MethodInsnNode(Opcodes.INVOKESPECIAL, BIN, "redirect$zab000$farmsim$applySaturation", "()V", false));
        assertFalse(HookInspector.isApplied(binWith(method("sell", "(Z)V", 1), other), HOOK), "handler called from another method");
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

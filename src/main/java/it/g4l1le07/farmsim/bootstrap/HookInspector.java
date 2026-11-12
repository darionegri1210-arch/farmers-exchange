package it.g4l1le07.farmsim.bootstrap;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Looks at the bytecode of a hook target. Only ASM types: usable before the game loads. */
final class HookInspector {
    /**
     * A hook that replaces the one write of a field inside a method.
     *
     * @param id          key in {@link HookStatus}
     * @param method      name of the method that contains the write
     * @param descriptor  descriptor of that method
     * @param fieldOwner  internal name of the class that declares the field
     * @param field       name of the field
     * @param fieldType   descriptor of the field
     * @param handlerName name of the mixin handler; Mixin keeps it inside the name it gives the
     *                    handler once merged into the target
     */
    record FieldWriteHook(String id, String method, String descriptor, String fieldOwner, String field, String fieldType, String handlerName) {
    }

    private HookInspector() {
    }

    /** True when the untouched target has exactly the one field write the hook replaces. */
    static boolean matches(ClassNode target, FieldWriteHook hook) {
        MethodNode method = find(target, hook);
        if (method == null) {
            return false;
        }
        int writes = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction.getOpcode() == Opcodes.PUTFIELD && instruction instanceof FieldInsnNode write
                    && write.owner.equals(hook.fieldOwner()) && write.name.equals(hook.field()) && write.desc.equals(hook.fieldType())) {
                writes++;
            }
        }
        return writes == 1;
    }

    /**
     * True when the mixin handler was merged into the target. The call to it is not there yet:
     * MixinExtras inserts {@code @WrapOperation}s in a late phase, after the mixin configs are done
     * with the class, so that several wraps of the same operation can nest.
     */
    static boolean handlerMerged(ClassNode target, FieldWriteHook hook) {
        for (MethodNode method : target.methods) {
            if (method.name.contains(hook.handlerName())) {
                return true;
            }
        }
        return false;
    }

    private static MethodNode find(ClassNode target, FieldWriteHook hook) {
        for (MethodNode method : target.methods) {
            if (method.name.equals(hook.method()) && method.desc.equals(hook.descriptor())) {
                return method;
            }
        }
        return null;
    }
}

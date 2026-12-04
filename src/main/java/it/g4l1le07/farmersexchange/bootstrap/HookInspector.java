package it.g4l1le07.farmersexchange.bootstrap;

import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Looks at the bytecode of a hook target. Only ASM types: usable before the game loads. */
final class HookInspector {
    /** A spot in a class of another mod that one of our mixins hooks. */
    sealed interface Hook permits FieldWriteHook, ReturnValueHook, CallWrapHook {
        /** Key in {@link HookStatus}. */
        String id();
    }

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
    record FieldWriteHook(String id, String method, String descriptor, String fieldOwner, String field, String fieldType,
                          String handlerName) implements Hook {
    }

    /**
     * A hook whose handler is called from inside the method: a return value modifier, or an
     * inject at the head that may cancel the method.
     *
     * @param id          key in {@link HookStatus}
     * @param method      name of the method
     * @param descriptor  descriptor of the method
     * @param shadows     fields and methods of the target the mixin uses; Mixin stops the game when
     *                    one is missing, so they are checked first
     * @param handlerName name of the mixin handler, kept by Mixin inside the merged name
     */
    record ReturnValueHook(String id, String method, String descriptor, List<Member> shadows, String handlerName) implements Hook {
    }

    /**
     * A hook that wraps the one call of a method inside another method.
     *
     * @param id          key in {@link HookStatus}
     * @param method      name of the method that contains the call
     * @param descriptor  descriptor of that method
     * @param callOwner   internal name of the class or interface of the called method
     * @param callName    name of the called method
     * @param callType    descriptor of the called method
     * @param handlerName name of the mixin handler, kept by Mixin inside the merged name
     */
    record CallWrapHook(String id, String method, String descriptor, String callOwner, String callName, String callType,
                        String handlerName) implements Hook {
    }

    /** A field or a method the target must declare. */
    record Member(boolean field, String name, String descriptor) {
        static Member field(String name, String descriptor) {
            return new Member(true, name, descriptor);
        }

        static Member method(String name, String descriptor) {
            return new Member(false, name, descriptor);
        }
    }

    private HookInspector() {
    }

    /** True when the untouched target has exactly the one field write the hook replaces. */
    static boolean matches(ClassNode target, FieldWriteHook hook) {
        MethodNode method = find(target, hook.method(), hook.descriptor());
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

    /** True when the untouched target has exactly the one call the hook wraps. */
    static boolean matches(ClassNode target, CallWrapHook hook) {
        MethodNode method = find(target, hook.method(), hook.descriptor());
        if (method == null) {
            return false;
        }
        int calls = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals(hook.callOwner())
                    && call.name.equals(hook.callName()) && call.desc.equals(hook.callType())) {
                calls++;
            }
        }
        return calls == 1;
    }

    /** True when the untouched target has the method, with a body, and everything the mixin uses. */
    static boolean matches(ClassNode target, ReturnValueHook hook) {
        MethodNode method = find(target, hook.method(), hook.descriptor());
        if (method == null || (method.access & Opcodes.ACC_ABSTRACT) != 0 || method.instructions.size() == 0) {
            return false;
        }
        return hook.shadows().stream().allMatch(member -> member.field()
                ? findField(target, member.name(), member.descriptor()) != null
                : find(target, member.name(), member.descriptor()) != null);
    }

    /**
     * True when the mixin handler was merged into the target. The call to it is not there yet:
     * MixinExtras inserts {@code @WrapOperation}s in a late phase, after the mixin configs are done
     * with the class, so that several wraps of the same operation can nest.
     */
    static boolean handlerMerged(ClassNode target, String handlerName) {
        for (MethodNode method : target.methods) {
            if (method.name.contains(handlerName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when the hooked method calls the handler. A return value modifier goes in together with
     * the mixin, so the call is already there when the mixin plugin looks.
     */
    static boolean handlerCalled(ClassNode target, ReturnValueHook hook) {
        MethodNode method = find(target, hook.method(), hook.descriptor());
        if (method == null) {
            return false;
        }
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals(target.name) && call.name.contains(hook.handlerName())) {
                return true;
            }
        }
        return false;
    }

    private static MethodNode find(ClassNode target, String name, String descriptor) {
        for (MethodNode method : target.methods) {
            if (method.name.equals(name) && method.desc.equals(descriptor)) {
                return method;
            }
        }
        return null;
    }

    private static FieldNode findField(ClassNode target, String name, String descriptor) {
        for (FieldNode field : target.fields) {
            if (field.name.equals(name) && field.desc.equals(descriptor)) {
                return field;
            }
        }
        return null;
    }
}

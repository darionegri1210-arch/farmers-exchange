package it.g4l1le07.farmsim.bootstrap;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether the hooks into other mods are in place. Written by the mixin plugin while classes
 * load, read by the rest of the mod to report an unsupported version instead of failing.
 */
public final class HookStatus {
    /** The per-piece price hook in the sell loop of wd's Selling Bin. */
    public static final String SELLING_BIN_SELL = "selling_bin.sell";

    public enum State {
        /** The target mod is not installed, or its class was never looked at. */
        ABSENT,
        /** The target class does not look like the version this mod was written for. */
        UNSUPPORTED,
        /** The target looks right; the hook goes in when the class loads. */
        READY,
        /** The class loaded and the hook is in place. */
        APPLIED,
        /** The class loaded but the hook is not there (another mod changed the same spot). */
        NOT_APPLIED;

        /** False once it is certain that the hook is missing. */
        public boolean usable() {
            return this == READY || this == APPLIED;
        }
    }

    private static final Map<String, State> STATES = new ConcurrentHashMap<>();

    private HookStatus() {
    }

    public static State get(String hook) {
        return STATES.getOrDefault(hook, State.ABSENT);
    }

    static void set(String hook, State state) {
        STATES.put(hook, state);
    }
}

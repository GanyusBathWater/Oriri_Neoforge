package net.ganyusbathwater.oririmod.util;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Thread-local authorization context for legitimate administrative / Creative-mode block edits
 * and direct player mining of a ForcefieldEmitterBlock itself inside a Protection Forcefield.
 */
public final class ForcefieldProtectionContext {

    private static final ThreadLocal<Integer> CREATIVE_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Integer> PLAYER_ACTION_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<BlockPos> AUTHORIZED_EMITTER_BREAK_POS = new ThreadLocal<>();

    private ForcefieldProtectionContext() {
    }

    public static void pushCreative() {
        CREATIVE_DEPTH.set(CREATIVE_DEPTH.get() + 1);
    }

    public static void popCreative() {
        int next = CREATIVE_DEPTH.get() - 1;
        if (next <= 0) {
            CREATIVE_DEPTH.remove();
        } else {
            CREATIVE_DEPTH.set(next);
        }
    }

    public static void pushPlayerAction() {
        PLAYER_ACTION_DEPTH.set(PLAYER_ACTION_DEPTH.get() + 1);
    }

    public static void popPlayerAction() {
        int next = PLAYER_ACTION_DEPTH.get() - 1;
        if (next <= 0) {
            PLAYER_ACTION_DEPTH.remove();
        } else {
            PLAYER_ACTION_DEPTH.set(next);
        }
    }

    public static void pushEmitterBreak(BlockPos emitterPos) {
        AUTHORIZED_EMITTER_BREAK_POS.set(emitterPos.immutable());
    }

    public static void popEmitterBreak() {
        AUTHORIZED_EMITTER_BREAK_POS.remove();
    }

    public static boolean isAuthorized(@Nullable BlockPos targetPos) {
        if (CREATIVE_DEPTH.get() > 0) {
            return true;
        }
        BlockPos allowedEmitter = AUTHORIZED_EMITTER_BREAK_POS.get();
        return allowedEmitter != null && allowedEmitter.equals(targetPos);
    }

    public static boolean isPlayerActionAuthorized() {
        return PLAYER_ACTION_DEPTH.get() > 0;
    }
}

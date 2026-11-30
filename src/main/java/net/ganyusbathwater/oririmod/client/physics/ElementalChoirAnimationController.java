package net.ganyusbathwater.oririmod.client.physics;

import net.ganyusbathwater.oririmod.entity.custom.PatientiaEntity;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * 100% procedural animation controller for the Elemental Choir weapon (both player item and Patientia boss).
 * - Continuous orbit angle integration (never snaps when speeding up, slowing down, or finishing a slash)
 * - Alternating left-to-right and right-to-left horizontal slashes with zero boomerang snap
 * - Smooth blend in/out for the buzzsaw special / defensive attack
 * - Immune to tick freezes, multi-pass/multiplayer frame sharing, and client/server double-trigger desyncs
 */
public final class ElementalChoirAnimationController {

    private ElementalChoirAnimationController() {}

    public static final long SWING_DURATION_MS = 500L;

    // Patientia telegraphed melee slash timeline (total 1750ms = 35 ticks, matches PatientiaMeleeAttackGoal):
    //   0..160ms     : Gather 4 swords into blade formation at starting side
    //   160..1000ms  : Hold poised for ~1s while ground 180-deg AoE indicator warns the player
    //   1000..1200ms : Briefly cock slightly backwards (anticipation windup synced with arm/body)
    //   1200..1480ms : Explosive slash through across the 180-deg danger zone (hit at ~1300ms / tick 26)
    //   1480..1750ms : Hold heading and fan cleanly back into 4-sword ring (zero boomerang)
    public static final long BOSS_SWING_DURATION_MS = 1750L;
    private static final float BOSS_GATHER_END_MS = 160.0F;
    private static final float BOSS_HOLD_END_MS = 1000.0F;
    private static final float BOSS_RECOIL_END_MS = 1200.0F;
    private static final float BOSS_SLASH_END_MS = 1480.0F;
    private static final float BOSS_RECOIL_DEG = 26.0F;

    private static final float IDLE_ORBIT_DEG_PER_SEC = 90.0F;           // 360 deg every 4.0s
    private static final float BOSS_CAST_ORBIT_DEG_PER_SEC = 210.0F;     // Energized upright orbit during non-buzzsaw magic casts
    private static final float SPECIAL_ORBIT_DEG_PER_SEC = 960.0F;       // Fast player buzzsaw spin (~2.67 rev/s)
    private static final float BOSS_SPECIAL_ORBIT_DEG_PER_SEC = 1080.0F; // Ferocious boss buzzsaw spin (3.0 rev/s)

    private static final Map<Player, ChoirState> STATES = new WeakHashMap<>();
    private static final Map<PatientiaEntity, ChoirState> BOSS_STATES = new WeakHashMap<>();

    private static final class ChoirState {
        long lastFrameMs = -1L;
        float orbitAngleDeg = 0.0F;

        // Smooth special-attack buzzsaw blend [0..1]
        float specialBlend = 0.0F;

        // Active swing attack state
        long swingStartMs = -1L;
        boolean swingRight = false;
        float swingStartYawRad = 0.0F;
        boolean swingStartYawCaptured = false;

        // Patientia attack-state & melee combo tracking
        int lastAttackType = PatientiaEntity.ATTACK_NONE;
        int lastMeleeSeq = 0;
        int bossComboIndex = 0;
    }

    private static ChoirState getOrCreate(Player player) {
        return STATES.computeIfAbsent(player, p -> new ChoirState());
    }

    private static ChoirState getOrCreateBoss(PatientiaEntity boss) {
        return BOSS_STATES.computeIfAbsent(boss, b -> new ChoirState());
    }

    private static boolean isPatientiaBuzzsawAttack(int attackType) {
        return attackType == PatientiaEntity.ATTACK_DEFENSIVE
                || attackType == PatientiaEntity.ATTACK_GIANT_SLICE;
    }

    private static boolean isPatientiaMagicCast(int attackType) {
        return attackType == PatientiaEntity.ATTACK_MAGIC_PROJECTILE
                || attackType == PatientiaEntity.ATTACK_MAGIC_CIRCLES
                || attackType == PatientiaEntity.ATTACK_HEAVENLY_EXEC;
    }

    /**
     * Triggered locally on left-click swing. Alternates left/right sweep cleanly with zero controller locking.
     */
    public static void triggerSwing(Player player, boolean isRightSweep) {
        if (player == null) return;
        ChoirState state = getOrCreate(player);
        state.swingStartMs = Util.getMillis();
        state.swingRight = isRightSweep;
        state.swingStartYawCaptured = false;
    }

    /**
     * Triggered via network sync for remote players in multiplayer, alternating sweep direction automatically.
     */
    public static void triggerRemoteSwing(Player player) {
        if (player == null) return;
        ChoirState state = getOrCreate(player);
        state.swingStartMs = Util.getMillis();
        state.swingRight = !state.swingRight;
        state.swingStartYawCaptured = false;
    }

    /**
     * Applies procedural bone transforms to the player's Elemental Choir model every render call.
     */
    public static void applyAnimation(Player player, Item choirItem,
                                      Function<String, GeoBone> boneFinder,
                                      float partialTick) {
        GeoBone weapons = boneFinder.apply("weapons");
        GeoBone attackFolder = boneFinder.apply("animation_folder_attack");
        GeoBone earth = boneFinder.apply("earth_sword");
        GeoBone fire = boneFinder.apply("fire_sword");
        GeoBone water = boneFinder.apply("water_sword");
        GeoBone nature = boneFinder.apply("nature_sword");

        if (weapons == null || attackFolder == null) {
            return;
        }

        long nowMs = Util.getMillis();

        // Inventory / GUI / dropped item preview (no player context): gentle clean idle spin
        if (player == null) {
            float guiAngle = (float) ((nowMs * 0.09D) % 360.0D);
            resetBone(attackFolder);
            resetBone(earth);
            resetBone(fire);
            resetBone(water);
            resetBone(nature);
            setBoneFromBlockbench(weapons, 0.0F, guiAngle, 0.0F, 0.0F, 0.0F, 0.0F);
            return;
        }

        ChoirState state = getOrCreate(player);
        float dtSec = advanceFrameTime(state, nowMs);
        boolean isSpecialActive = player.isUsingItem() && player.getUseItem().is(choirItem);
        float headRot = Mth.lerp(partialTick, player.yHeadRotO, player.getYHeadRot());
        float aimYawRad = (180.0F - headRot) * Mth.DEG_TO_RAD;

        applyChoirPose(state, weapons, attackFolder, earth, fire, water, nature,
                nowMs, dtSec, isSpecialActive, SWING_DURATION_MS, IDLE_ORBIT_DEG_PER_SEC, SPECIAL_ORBIT_DEG_PER_SEC, aimYawRad, false);
    }

    /**
     * Applies procedural sword bone transforms to the Patientia boss model every render call.
     * Skips overriding when Patientia is defeated so her choreographed {@code patientia_defeat}
     * sword animation plays untouched.
     */
    public static void applyPatientiaAnimation(PatientiaEntity boss,
                                               Function<String, GeoBone> boneFinder) {
        if (boss == null || boss.isDefeated()) {
            return;
        }

        GeoBone weapons = boneFinder.apply("weapons");
        GeoBone attackFolder = boneFinder.apply("animation_folder_attack");
        GeoBone earth = boneFinder.apply("earth_sword");
        GeoBone fire = boneFinder.apply("fire_sword");
        GeoBone water = boneFinder.apply("water_sword");
        GeoBone nature = boneFinder.apply("nature_sword");

        if (weapons == null || attackFolder == null) {
            return;
        }

        long nowMs = Util.getMillis();
        ChoirState state = getOrCreateBoss(boss);
        float dtSec = advanceFrameTime(state, nowMs);

        int attackType = boss.getAttackType();
        boolean isBuzzsawActive = isPatientiaBuzzsawAttack(attackType);
        boolean isMeleeAttack = (attackType == PatientiaEntity.ATTACK_MELEE_RIGHT || attackType == PatientiaEntity.ATTACK_MELEE_LEFT);
        float baseOrbitSpeed = isPatientiaMagicCast(attackType) ? BOSS_CAST_ORBIT_DEG_PER_SEC : IDLE_ORBIT_DEG_PER_SEC;

        int meleeSeq = boss.getMeleeSeq();
        if (isMeleeAttack && meleeSeq != state.lastMeleeSeq) {
            state.lastMeleeSeq = meleeSeq;
            state.bossComboIndex = boss.getMeleeComboIndex();
            state.swingStartMs = nowMs;
            state.swingRight = (attackType == PatientiaEntity.ATTACK_MELEE_RIGHT);
            state.swingStartYawCaptured = false;
        } else if (attackType != state.lastAttackType && isBuzzsawActive) {
            // Immediately yield any interrupted melee swing to the buzzsaw pose (e.g. defensive proc)
            state.swingStartMs = -1L;
            state.swingStartYawCaptured = false;
        }
        state.lastAttackType = attackType;

        // GeoEntityRenderer already aligns the model with yBodyRot, so local forward (-Z) is weapons' rest yaw
        float aimYawRad = weapons.getInitialSnapshot().getRotY();
        long scaledBossDurationMs = Math.max(400L, Math.round(BOSS_SWING_DURATION_MS * PatientiaEntity.getMeleeTimeScale(state.bossComboIndex)));

        applyChoirPose(state, weapons, attackFolder, earth, fire, water, nature,
                nowMs, dtSec, isBuzzsawActive, scaledBossDurationMs, baseOrbitSpeed, BOSS_SPECIAL_ORBIT_DEG_PER_SEC, aimYawRad, true);
    }

    private static float advanceFrameTime(ChoirState state, long nowMs) {
        float dtSec = (state.lastFrameMs < 0L)
                ? 0.0F
                : Mth.clamp((nowMs - state.lastFrameMs) / 1000.0F, 0.0F, 0.05F);
        state.lastFrameMs = nowMs;
        return dtSec;
    }

    private static void applyChoirPose(ChoirState state,
                                       GeoBone weapons, GeoBone attackFolder,
                                       GeoBone earth, GeoBone fire, GeoBone water, GeoBone nature,
                                       long nowMs, float dtSec,
                                       boolean isSpecialActive,
                                       long swingDurationMs,
                                       float baseOrbitDegPerSec,
                                       float specialOrbitDegPerSec,
                                       float aimYawRad,
                                       boolean bossTelegraphedSlash) {
        // 1. Evaluate Special Attack (buzzsaw fan + high-speed orbit)
        float specialRate = isSpecialActive ? (dtSec / 0.30F) : -(dtSec / 0.25F);
        state.specialBlend = Mth.clamp(state.specialBlend + specialRate, 0.0F, 1.0F);
        float specialEase = smoothStep(state.specialBlend);

        // 2. Evaluate Active Left/Right Swing Attack
        float swordFormBlend = 0.0F;
        boolean swingActive = false;
        long swingElapsedMs = 0L;
        float swingProgress = 0.0F;

        float bossScale = bossTelegraphedSlash ? PatientiaEntity.getMeleeTimeScale(state.bossComboIndex) : 1.0F;
        float bossGatherEndMs = (state.bossComboIndex > 0) ? 0.0F : (BOSS_GATHER_END_MS * bossScale);
        float bossHoldEndMs = BOSS_HOLD_END_MS * bossScale;
        float bossRecoilEndMs = BOSS_RECOIL_END_MS * bossScale;
        float bossSlashEndMs = BOSS_SLASH_END_MS * bossScale;

        if (state.swingStartMs >= 0L) {
            long elapsed = nowMs - state.swingStartMs;
            if (elapsed >= 0L && elapsed < swingDurationMs) {
                swingActive = true;
                swingElapsedMs = elapsed;
                swingProgress = (float) elapsed / (float) swingDurationMs;
                if (bossTelegraphedSlash) {
                    // Gather into blade formation on Swing 1 (stay locked in formation on combo follow-ups),
                    // then smoothly fan back into 4-sword ring after slashEndMs on the final swing
                    float inFactor = (bossGatherEndMs <= 0.0F) ? 1.0F : Mth.clamp(elapsed / bossGatherEndMs, 0.0F, 1.0F);
                    float outDenom = Math.max(1.0F, swingDurationMs - bossSlashEndMs);
                    float outFactor = Mth.clamp((swingDurationMs - elapsed) / outDenom, 0.0F, 1.0F);
                    swordFormBlend = smoothStep(Math.min(inFactor, outFactor));
                } else {
                    // Snappy gather into slash fan (0..14%), hold formation through slash (14..78%),
                    // then smoothly fan back into the 4-sword ring (78..100%)
                    float inFactor = Mth.clamp(swingProgress / 0.14F, 0.0F, 1.0F);
                    float outFactor = Mth.clamp((1.0F - swingProgress) / 0.22F, 0.0F, 1.0F);
                    swordFormBlend = smoothStep(Math.min(inFactor, outFactor));
                }
            } else {
                state.swingStartMs = -1L;
                state.swingStartYawCaptured = false;
            }
        }

        // If a swing is active, smoothly yield special pose so they never fight over the same bones
        float effectiveSpecial = specialEase * (1.0F - swordFormBlend);

        // 3. Compute Unified Root Y Rotation (weapons and animation_folder_attack share pivot [0, 17, 0])
        float weaponsInitY = weapons.getInitialSnapshot().getRotY();
        float finalWeaponsYawRad;

        if (swingActive) {
            if (!state.swingStartYawCaptured) {
                state.swingStartYawRad = weaponsInitY - state.orbitAngleDeg * Mth.DEG_TO_RAD;
                state.swingStartYawCaptured = true;
            }

            if (bossTelegraphedSlash) {
                float elapsedF = (float) swingElapsedMs;
                float startDeg = state.swingRight ? 0.0F : -180.0F;
                float recoilDeg = state.swingRight ? BOSS_RECOIL_DEG : (-180.0F - BOSS_RECOIL_DEG);
                float endDeg = state.swingRight ? -180.0F : 0.0F;

                float sweepDeg;
                if (elapsedF < bossHoldEndMs) {
                    // Hold poised at the starting edge while ground half-circle AoE warns the player
                    float holdSpan = Math.max(1.0F, bossHoldEndMs - bossGatherEndMs);
                    float holdP = Mth.clamp((elapsedF - bossGatherEndMs) / holdSpan, 0.0F, 1.0F);
                    float tremor = Mth.sin(elapsedF * 0.055F) * 1.4F * holdP;
                    sweepDeg = startDeg + tremor;
                } else if (elapsedF < bossRecoilEndMs) {
                    // Brief backward anticipation turn before slashing
                    float recoilP = (elapsedF - bossHoldEndMs) / Math.max(1.0F, bossRecoilEndMs - bossHoldEndMs);
                    sweepDeg = Mth.lerp(smoothStep(recoilP), startDeg, recoilDeg);
                } else if (elapsedF < bossSlashEndMs) {
                    // Fast explosive slash through the 180-deg frontal danger zone
                    float slashP = (elapsedF - bossRecoilEndMs) / Math.max(1.0F, bossSlashEndMs - bossRecoilEndMs);
                    sweepDeg = Mth.lerp(easeInOutCubic(slashP), recoilDeg, endDeg);
                } else {
                    // Hold heading cleanly while fanning back into the 4-sword ring (zero boomerang)
                    sweepDeg = endDeg;
                }

                float targetSlashYawRad = aimYawRad - sweepDeg * Mth.DEG_TO_RAD;
                if (bossGatherEndMs > 0.0F && elapsedF < bossGatherEndMs) {
                    float gatherEase = smoothStep(elapsedF / bossGatherEndMs);
                    float deltaRad = Mth.wrapDegrees((targetSlashYawRad - state.swingStartYawRad) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                    finalWeaponsYawRad = state.swingStartYawRad + deltaRad * gatherEase;
                } else {
                    finalWeaponsYawRad = targetSlashYawRad;
                }
            } else {
                // Complete the full 180-degree slash during the first 80% of the swing, then hold
                // heading cleanly during the final 20% while the swords fan back into their ring (zero boomerang!)
                float slashP = Mth.clamp(swingProgress / 0.80F, 0.0F, 1.0F);
                float sweepEase = smoothStep(slashP);
                float sweepDeg = state.swingRight
                        ? Mth.lerp(sweepEase, 0.0F, -180.0F)   // Right-to-left sweep
                        : Mth.lerp(sweepEase, -180.0F, 0.0F);  // Left-to-right sweep

                float targetSlashYawRad = aimYawRad - sweepDeg * Mth.DEG_TO_RAD;

                // Shortest-arc gather from pre-swing orbit into slash start during first 14%
                float gatherEase = smoothStep(Mth.clamp(swingProgress / 0.14F, 0.0F, 1.0F));
                float deltaRad = Mth.wrapDegrees((targetSlashYawRad - state.swingStartYawRad) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                finalWeaponsYawRad = state.swingStartYawRad + deltaRad * gatherEase;
            }

            // Keep orbitAngleDeg synchronized so idle orbit resumes seamlessly from the ending angle
            state.orbitAngleDeg = wrap360((weaponsInitY - finalWeaponsYawRad) * Mth.RAD_TO_DEG);
        } else {
            float omega = Mth.lerp(effectiveSpecial, baseOrbitDegPerSec, specialOrbitDegPerSec);
            state.orbitAngleDeg = wrap360(state.orbitAngleDeg + omega * dtSec);
            finalWeaponsYawRad = weaponsInitY - state.orbitAngleDeg * Mth.DEG_TO_RAD;
        }

        weapons.setRotX(weapons.getInitialSnapshot().getRotX());
        weapons.setRotY(finalWeaponsYawRad);
        weapons.setRotZ(weapons.getInitialSnapshot().getRotZ());
        weapons.setPosX(0.0F);
        weapons.setPosY(0.0F);
        weapons.setPosZ(0.0F);

        // Unified Y rotation lives on 'weapons', so keep 'animation_folder_attack' cleanly at rest
        resetBone(attackFolder);

        // 4. Individual Sword Bones (blending Idle floating bob + Special Buzzsaw + Normal Slash)
        float bobPhase = (float) ((nowMs * 0.0032D) % (Math.PI * 2.0D));
        float idleWeight = (1.0F - swordFormBlend) * (1.0F - effectiveSpecial);

        // Earth Sword
        applySwordPose(earth,
                0.0F, 0.0F, 0.0F,
                0.0F, Mth.sin(bobPhase) * 1.1F * idleWeight, 0.0F,
                0.0F, 0.0F, -90.0F, 5.0F, -13.0F, 0.0F, effectiveSpecial,
                0.0F, 0.0F, 110.0F, -35.0F, 6.0F, 0.0F, swordFormBlend);

        // Fire Sword
        applySwordPose(fire,
                0.0F, 0.0F, 0.0F,
                0.0F, Mth.sin(bobPhase + Mth.HALF_PI) * 1.1F * idleWeight, 0.0F,
                -90.0F, 0.0F, 0.0F, 0.0F, -13.0F, -5.0F, effectiveSpecial,
                0.0F, 90.0F, 110.0F, -21.0F, -1.0F, 15.0F, swordFormBlend);

        // Water Sword (preserves baked rest rotation [0, -90, 0] via initialSnapshot)
        applySwordPose(water,
                0.0F, 0.0F, 0.0F,
                0.0F, Mth.sin(bobPhase + Mth.PI) * 1.1F * idleWeight, 0.0F,
                90.0F, 0.0F, 0.0F, -5.0F, -13.0F, 0.0F, effectiveSpecial,
                110.0F, 0.0F, 0.0F, -5.0F, -13.0F, 0.0F, swordFormBlend);

        // Nature Sword
        applySwordPose(nature,
                0.0F, 0.0F, 0.0F,
                0.0F, Mth.sin(bobPhase + Mth.PI * 1.5F) * 1.1F * idleWeight, 0.0F,
                90.0F, 0.0F, 0.0F, 0.0F, -13.0F, 5.0F, effectiveSpecial,
                0.0F, -90.0F, 110.0F, -21.0F, -8.0F, -14.0F, swordFormBlend);
    }

    private static void applySwordPose(GeoBone bone,
                                       float idleRx, float idleRy, float idleRz,
                                       float idlePx, float idlePy, float idlePz,
                                       float specRx, float specRy, float specRz,
                                       float specPx, float specPy, float specPz, float specW,
                                       float atkRx, float atkRy, float atkRz,
                                       float atkPx, float atkPy, float atkPz, float atkW) {
        if (bone == null) return;
        float rx = idleRx + specRx * specW + atkRx * atkW;
        float ry = idleRy + specRy * specW + atkRy * atkW;
        float rz = idleRz + specRz * specW + atkRz * atkW;
        float px = idlePx + specPx * specW + atkPx * atkW;
        float py = idlePy + specPy * specW + atkPy * atkW;
        float pz = idlePz + specPz * specW + atkPz * atkW;
        setBoneFromBlockbench(bone, rx, ry, rz, px, py, pz);
    }

    /**
     * Applies Blockbench-convention degrees [rx, ry, rz] and position [px, py, pz] offsets
     * onto a GeoBone while preserving its initialSnapshot rest pose.
     * GeckoLib negates X/Y rotations in BakedAnimationsAdapter, while RenderUtil.translateMatrixToBone
     * already negates posX at render time (so posX is passed with its original Blockbench sign).
     */
    private static void setBoneFromBlockbench(GeoBone bone,
                                              float rxDeg, float ryDeg, float rzDeg,
                                              float px, float py, float pz) {
        var init = bone.getInitialSnapshot();
        bone.setRotX(init.getRotX() - rxDeg * Mth.DEG_TO_RAD);
        bone.setRotY(init.getRotY() - ryDeg * Mth.DEG_TO_RAD);
        bone.setRotZ(init.getRotZ() + rzDeg * Mth.DEG_TO_RAD);
        bone.setPosX(px);
        bone.setPosY(py);
        bone.setPosZ(pz);
    }

    private static void resetBone(GeoBone bone) {
        if (bone == null) return;
        var init = bone.getInitialSnapshot();
        bone.setRotX(init.getRotX());
        bone.setRotY(init.getRotY());
        bone.setRotZ(init.getRotZ());
        bone.setPosX(0.0F);
        bone.setPosY(0.0F);
        bone.setPosZ(0.0F);
    }

    private static float wrap360(float deg) {
        float r = deg % 360.0F;
        return r < 0.0F ? r + 360.0F : r;
    }

    private static float smoothStep(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float easeInOutCubic(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t < 0.5F
                ? 4.0F * t * t * t
                : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3.0) * 0.5F;
    }
}

package net.ganyusbathwater.oririmod.events;

import net.ganyusbathwater.oririmod.OririMod;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniaEntity;
import net.ganyusbathwater.oririmod.entity.custom.PandemoniusEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import java.util.List;

/**
 * Prevents Ender Pearls from functioning inside an active Pandemonius arena.
 */
@EventBusSubscriber(modid = OririMod.MOD_ID)
public class PandemoniusArenaEvents {

    @SubscribeEvent
    public static void onEnderPearlTeleport(EntityTeleportEvent.EnderPearl event) {
        if (!(event.getPlayer().level() instanceof ServerLevel sl)) return;
        Vec3 target = new Vec3(event.getTargetX(), event.getTargetY(), event.getTargetZ());
        Vec3 playerPos = event.getPlayer().position();

        if (isInsidePandemoniusArena(sl, target) || isInsidePandemoniusArena(sl, playerPos)) {
            event.setCanceled(true);
            sl.playSound(null, event.getPlayer().blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 0.8F, 1.5F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.x, target.y + 0.5D, target.z,
                    12, 0.3D, 0.3D, 0.3D, 0.04D);
        }
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownEnderpearl pearl)) return;
        if (!(pearl.level() instanceof ServerLevel sl)) return;

        if (isInsidePandemoniusArena(sl, pearl.position())) {
            event.setCanceled(true);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pearl.getX(), pearl.getY(), pearl.getZ(),
                    10, 0.25D, 0.25D, 0.25D, 0.04D);
            pearl.discard();
        }
    }

    private static boolean isInsidePandemoniusArena(ServerLevel level, Vec3 pos) {
        AABB search = new AABB(pos.x - 64, pos.y - 24, pos.z - 64, pos.x + 64, pos.y + 24, pos.z + 64);
        List<PandemoniusEntity> bosses = level.getEntitiesOfClass(PandemoniusEntity.class, search,
                b -> b.isAlive() && !b.isDormant());
        for (PandemoniusEntity boss : bosses) {
            if (boss.getArenaBounds().contains(pos)) {
                return true;
            }
        }
        List<PandemoniaEntity> verticalBosses = level.getEntitiesOfClass(PandemoniaEntity.class, search,
                b -> b.isAlive() && !b.isDormant());
        for (PandemoniaEntity boss : verticalBosses) {
            if (boss.getArenaBounds().contains(pos)) {
                return true;
            }
        }
        return false;
    }
}

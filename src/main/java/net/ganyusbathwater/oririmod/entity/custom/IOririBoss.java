package net.ganyusbathwater.oririmod.entity.custom;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.UUID;

public interface IOririBoss {
    String TAG_BOSS_SUMMONER_UUID = "BossSummonerUUID";
    String TAG_SUMMONED_MOBS = "SummonedMobUUIDs";

    void healFromSoulTithe();
    boolean isDefeated();

    static void trackSummonedMob(Entity boss, Entity summon, List<UUID> tracked) {
        if (summon == null) return;
        tracked.add(summon.getUUID());
        summon.getPersistentData().putUUID(TAG_BOSS_SUMMONER_UUID, boss.getUUID());
    }

    static void despawnSummonedMobs(ServerLevel sl, Entity boss, List<UUID> tracked) {
        for (UUID uuid : tracked) {
            Entity e = sl.getEntity(uuid);
            if (e != null && e.isAlive()) {
                sl.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(),
                        12, 0.35, 0.35, 0.35, 0.04);
                e.discard();
            }
        }
        tracked.clear();

        UUID bossId = boss.getUUID();
        for (Mob m : sl.getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(72.0),
                mob -> mob.isAlive() && mob.getPersistentData().hasUUID(TAG_BOSS_SUMMONER_UUID)
                        && mob.getPersistentData().getUUID(TAG_BOSS_SUMMONER_UUID).equals(bossId))) {
            sl.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + m.getBbHeight() * 0.5, m.getZ(),
                    12, 0.35, 0.35, 0.35, 0.04);
            m.discard();
        }
    }

    static void saveSummonedMobs(CompoundTag tag, List<UUID> tracked) {
        if (tracked.isEmpty()) return;
        ListTag list = new ListTag();
        for (UUID uuid : tracked) {
            list.add(NbtUtils.createUUID(uuid));
        }
        tag.put(TAG_SUMMONED_MOBS, list);
    }

    static void loadSummonedMobs(CompoundTag tag, List<UUID> tracked) {
        tracked.clear();
        if (!tag.contains(TAG_SUMMONED_MOBS, Tag.TAG_LIST)) return;
        ListTag list = tag.getList(TAG_SUMMONED_MOBS, Tag.TAG_INT_ARRAY);
        for (int i = 0; i < list.size(); i++) {
            tracked.add(NbtUtils.loadUUID(list.get(i)));
        }
    }
}

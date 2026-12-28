package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.network.packet.SyncBeastSensePacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

/**
 * Серверный менеджер заклинания «Животные чувства» (Beast Sense) и особенности «Искатель духов».
 * Переносит камеру заклинателя в согласного неагрессивного зверя или друида,
 * оставляя тело заклинателя ослеплённым и оглушённым.
 */
public final class BeastSenseManager {

    public static final String NBT_ACTIVE = "DndBeastSenseActive";
    public static final String NBT_TARGET_UUID = "DndBeastSenseTargetUuid";
    public static final String NBT_EXPIRY = "DndBeastSenseExpiry";
    public static final String NBT_MIRROR = "DndBeastSenseMirror";
    public static final String NBT_BLIND_BODY = "DndBeastSenseBlindBody";
    private static final String NBT_LAST_SYNC_HASH = "DndBeastSenseSyncHash";
    private static final ThreadLocal<Boolean> STOPPING = ThreadLocal.withInitial(() -> false);

    private BeastSenseManager() {}

    public static void executeBeastSense(
            ServerPlayer caster,
            Spell spell,
            List<LivingEntity> targets,
            int durationTicks,
            String targetFilter,
            boolean blindDeafenCaster,
            boolean mirrorSenses) {
        if (caster == null) return;

        // Повторное применение переводит обратно в тело и снимает концентрацию.
        if (caster.getPersistentData().getBoolean(NBT_ACTIVE)) {
            stopBeastSense(caster, true);
            return;
        }

        LivingEntity chosen = null;
        if (targets != null) {
            for (LivingEntity candidate : targets) {
                if (candidate == null || !candidate.isAlive() || candidate == caster) continue;
                if (matchesFilter(caster, candidate, targetFilter)) {
                    chosen = candidate;
                    break;
                }
            }
        }

        if (chosen == null) {
            caster.displayClientMessage(Component.translatable("message.dndmod.beast_sense_invalid_target"), true);
            return;
        }

        CompoundTag nbt = caster.getPersistentData();
        nbt.putBoolean(NBT_ACTIVE, true);
        nbt.putUUID(NBT_TARGET_UUID, chosen.getUUID());
        nbt.putLong(NBT_EXPIRY, caster.level().getGameTime() + Math.max(20, durationTicks));
        nbt.putBoolean(NBT_MIRROR, mirrorSenses);
        nbt.putBoolean(NBT_BLIND_BODY, blindDeafenCaster);

        if (spell != null && spell.isRequiresConcentration()) {
            ConcentrationManager.startConcentration(caster, spell);
        }

        syncState(caster, chosen, mirrorSenses, true);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.25F);
        CombatLogManager.logAndSync(
                "[Заклинание] Животные чувства: связь установлена с " + chosen.getName().getString() + ".", caster);
    }

    private static boolean matchesFilter(ServerPlayer caster, LivingEntity candidate, String filter) {
        String safe = filter != null ? filter.trim().toUpperCase(java.util.Locale.ROOT) : "WILLING_BEAST_OR_DRUID";
        if ("ANY_CREATURE".equals(safe)) {
            return true;
        }
        if ("ANY_ALLY".equals(safe)) {
            return !(candidate instanceof Enemy) && !(candidate instanceof Mob m && m.getTarget() == caster);
        }
        // WILLING_BEAST_OR_DRUID
        if (candidate instanceof Enemy) {
            return false;
        }
        if (candidate instanceof Mob mob && mob.getTarget() == caster) {
            return false;
        }
        if (candidate instanceof Animal || candidate instanceof WaterAnimal || candidate instanceof AmbientCreature) {
            return true;
        }
        if (candidate instanceof ServerPlayer otherPlayer) {
            CharacterData otherData = CharacterCapability.getCharacterData(otherPlayer);
            return otherData != null && otherData.isCharacterCreated() && otherData.getCharacterClass() == CharacterClass.DRUID;
        }
        return false;
    }

    public static void tickServer(ServerPlayer player) {
        if (player == null) return;
        CompoundTag nbt = player.getPersistentData();
        if (!nbt.getBoolean(NBT_ACTIVE)) {
            return;
        }

        if (player.level().getGameTime() > nbt.getLong(NBT_EXPIRY)
                || player.getPersistentData().getBoolean("IsInDeathSaves")
                || ModEffects.isIncapacitated(player)) {
            stopBeastSense(player, true);
            return;
        }

        if (!nbt.hasUUID(NBT_TARGET_UUID)) {
            stopBeastSense(player, true);
            return;
        }

        UUID targetUuid = nbt.getUUID(NBT_TARGET_UUID);
        Entity entity = player.serverLevel().getEntity(targetUuid);
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || target.level() != player.level()) {
            stopBeastSense(player, true);
            return;
        }

        if (player.distanceToSqr(target) > (128.0 * 128.0)) {
            stopBeastSense(player, true);
            return;
        }

        if (player.tickCount % 10 == 0) {
            syncState(player, target, nbt.getBoolean(NBT_MIRROR), false);
        }
    }

    public static void stopBeastSense(ServerPlayer player, boolean endConcentration) {
        if (player == null || Boolean.TRUE.equals(STOPPING.get())) {
            return;
        }
        CompoundTag nbt = player.getPersistentData();
        if (!nbt.getBoolean(NBT_ACTIVE) && !nbt.getBoolean(NBT_BLIND_BODY)) {
            return;
        }
        STOPPING.set(true);
        try {
            nbt.remove(NBT_ACTIVE);
            nbt.remove(NBT_TARGET_UUID);
            nbt.remove(NBT_EXPIRY);
            nbt.remove(NBT_MIRROR);
            nbt.remove(NBT_BLIND_BODY);
            nbt.remove(NBT_LAST_SYNC_HASH);

            PacketDistributor.sendToPlayer(player, new SyncBeastSensePacket(-1, false, false, false, false));
            CombatLogManager.logAndSync("[Заклинание] Животные чувства: связь прервана, возврат в тело.", player);

            if (endConcentration && "beast_sense".equals(nbt.getString("ActiveConcentrationSpell"))) {
                ConcentrationManager.terminateConcentration(player);
            }
        } finally {
            STOPPING.set(false);
        }
    }

    private static void syncState(ServerPlayer caster, LivingEntity target, boolean mirrorSenses, boolean force) {
        boolean blind = mirrorSenses && !ModEffects.canSee(target);
        boolean deaf = mirrorSenses && !ModEffects.canHear(target);
        boolean darkvision = mirrorSenses && hasTargetDarkvision(target);

        int hash = target.getId() * 8 + (blind ? 4 : 0) + (deaf ? 2 : 0) + (darkvision ? 1 : 0);
        CompoundTag nbt = caster.getPersistentData();
        if (force || nbt.getInt(NBT_LAST_SYNC_HASH) != hash) {
            nbt.putInt(NBT_LAST_SYNC_HASH, hash);
            PacketDistributor.sendToPlayer(caster, new SyncBeastSensePacket(
                    target.getId(), true, blind, deaf, darkvision));
        }
    }

    private static boolean hasTargetDarkvision(LivingEntity target) {
        if (target instanceof net.minecraft.world.entity.animal.Cat
                || target instanceof net.minecraft.world.entity.animal.Fox
                || target instanceof net.minecraft.world.entity.animal.Wolf
                || target instanceof net.minecraft.world.entity.animal.Ocelot
                || target instanceof net.minecraft.world.entity.ambient.Bat
                || target instanceof net.minecraft.world.entity.animal.axolotl.Axolotl) {
            return true;
        }
        if (target instanceof ServerPlayer other) {
            CharacterData data = CharacterCapability.getCharacterData(other);
            return data != null && data.isCharacterCreated() && data.getCharacterSubrace().hasDarkvision();
        }
        return false;
    }
}

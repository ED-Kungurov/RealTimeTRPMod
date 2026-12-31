package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class LayOnHandsSpell extends Spell {
    public LayOnHandsSpell() {
        super(
                "lay_on_hands",
                "Наложение рук (Lay on Hands)",
                MagicSchool.ABJURATION,
                0, // Level 0 (cantrip/feature, no slots required)
                false, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                13.5, // Touch range = 13.5 feet (4.5 blocks)
                null, // Damage type
                Set.of(CharacterClass.PALADIN)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }

        if (data.getCharacterClass() != CharacterClass.PALADIN) {
            player.displayClientMessage(Component.translatable("message.dndmod.must_be_paladin"), true);
            return false;
        }

        // БАГФИКС: «Наложение рук» блокировалось и тратило заряд LayOnHandsUsed даже в режиме Творчества.
        // ПРИЧИНА: Отсутствовала проверка isCreative() в canCast() и перед записью LayOnHandsUsed в cast().
        if (!player.isCreative() && com.dndmod.dndmod.event.ModEvents.getPersistedData(player).getBoolean("LayOnHandsUsed")) {
            player.displayClientMessage(Component.translatable("message.dndmod.lay_on_hands_used"), true);
            return false;
        }

        if (data.getLevel() < 1) {
            player.displayClientMessage(Component.translatable("message.dndmod.paladin_level_1"), true);
            return false;
        }

        return true;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int paladinLevel = casterData.getLevel();
        int healAmount = paladinLevel * 5;

        // Perform healing on the target
        target.heal((float) healAmount);

        int curedCount = 0;

        // Check negative effects: poison, wither, exhaustion
        boolean targetHasPoison = target.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
        boolean targetHasWither = target.hasEffect(net.minecraft.world.effect.MobEffects.WITHER);
        boolean targetHasExhaustion = target.getPersistentData().contains("ExhaustionLevel") 
                && target.getPersistentData().getInt("ExhaustionLevel") > 0;

        int effectsToCure = 0;
        if (targetHasPoison) effectsToCure++;
        if (targetHasWither) effectsToCure++;
        if (targetHasExhaustion) effectsToCure++;

        if (effectsToCure > 0) {
            float casterMaxHp = caster.getMaxHealth();
            // Paladin cannot spend HP when their HP is less than half of their max HP, rounded up to the nearest integer.
            int minHp = (int) Math.ceil(casterMaxHp / 2.0);
            float casterCurrentHp = caster.getHealth();

            // Calculate how many effects we can afford to cure (5 HP per effect, and cannot drop below minHp)
            int maxAffordable = 0;
            if (casterCurrentHp > minHp) {
                maxAffordable = (int) ((casterCurrentHp - minHp) / 5.0f);
            }

            int actualCureCount = Math.min(effectsToCure, maxAffordable);

            if (actualCureCount > 0) {
                int curedRemaining = actualCureCount;
                if (targetHasPoison && curedRemaining > 0) {
                    target.removeEffect(net.minecraft.world.effect.MobEffects.POISON);
                    curedRemaining--;
                    curedCount++;
                }
                if (targetHasWither && curedRemaining > 0) {
                    target.removeEffect(net.minecraft.world.effect.MobEffects.WITHER);
                    curedRemaining--;
                    curedCount++;
                }
                if (targetHasExhaustion && curedRemaining > 0) {
                    // БАГФИКС: Снятие истощения через Lay on Hands не синхронизировалось с клиентом.
                    // ПРИЧИНА: Значение записывалось напрямую через getPersistentData().putInt(...) в обход DamageRelations.setStatusTick(...).
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, com.dndmod.dndmod.util.NbtKeys.EXHAUSTION_LEVEL, 0);
                    curedRemaining--;
                    curedCount++;
                }

                // Caster pays 5 HP per cured effect
                int hpCost = curedCount * 5;
                caster.setHealth(caster.getHealth() - hpCost);
            }
        }

        // Play sounds
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.ZOMBIE_VILLAGER_CONVERTED, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        // Spawn particles
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    target.getX(), target.getY() + 1.0, target.getZ(),
                    15, 0.4, 0.4, 0.4, 0.15);
        }

        // Set cooldown / flag as used (outside creative)
        if (!caster.isCreative()) {
            com.dndmod.dndmod.event.ModEvents.getPersistedData(caster).putBoolean("LayOnHandsUsed", true);
        }

        // Combat Log entries
        String logMsg = "Наложение рук: Паладин " + caster.getName().getString() + " восстановил " + healAmount + " хитов " +
                (target == caster ? "себе" : "существу " + target.getName().getString()) + ".";
        if (curedCount > 0) {
            logMsg += " Снято негативных эффектов: " + curedCount + " по цене " + (curedCount * 5) + " ОЗ паладина.";
        }
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer sp && sp != caster) {
            CombatLogManager.logAndSync(logMsg, sp);
        }
    }
}

package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.TempHpManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class RallySpell extends Spell {
    public RallySpell() {
        super(
                "rally",
                "Сплочение (Rally)",
                MagicSchool.EVOCATION,
                0, // Cantrip-like level so it doesn't need spell slots
                true, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                60.0, // Range = 60 feet (20 blocks)
                DamageType.FORCE,
                Set.of(CharacterClass.WARRIOR)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        if (!com.dndmod.dndmod.effect.ModEffects.canSee(target) || !com.dndmod.dndmod.effect.ModEffects.canHear(target)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.target_blind_or_deaf"), true);
            return;
        }

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 0.8f);
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.5f);

        // Particles around target
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    target.getX(), target.getY() + 1.0, target.getZ(),
                    15, 0.4, 0.4, 0.4, 0.1);
        }

        // Roll superiority die
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        int dieSize = casterData != null ? casterData.getNextSuperiorityDieSize() : 8;
        if (dieSize <= 0) dieSize = 8;
        
        int rollVal = WeaponManager.roll(dieSize);
        int chaMod = casterData != null ? casterData.getAbilityModifier(AbilityType.CHARISMA) : 0;
        int totalTempHp = rollVal + chaMod;
        if (totalTempHp < 0) {
            totalTempHp = 0;
        }

        // Apply Absorption effect and Temp HP
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.ABSORPTION,
                72000, // 1 hour
                0,
                false,
                false,
                true
        ));

        if (target instanceof Player targetPlayer) {
            TempHpManager.addTempHp(targetPlayer, (float) totalTempHp);
        } else {
            // For non-players, absorption amount can also be set via setAbsorptionAmount
            float current = target.getAbsorptionAmount();
            if (totalTempHp > current) {
                target.setAbsorptionAmount((float) totalTempHp);
            }
        }

        String logMsg = "Сплочение: Потрачена кость превосходства. Дружественное существо " + target.getName().getString() + 
                " получает " + totalTempHp + " временных хитов (1d" + dieSize + " [" + rollVal + "] + Харизма " + chaMod + ").";
        
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer sp) {
            CombatLogManager.logAndSync(logMsg, sp);
        }
    }
}

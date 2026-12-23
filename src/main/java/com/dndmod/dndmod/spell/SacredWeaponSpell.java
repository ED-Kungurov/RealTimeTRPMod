package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class SacredWeaponSpell extends Spell {
    public SacredWeaponSpell() {
        super(
                "sacred_weapon",
                "Священное оружие (Sacred Weapon)",
                MagicSchool.EVOCATION,
                0, // Level 0
                true, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                0.0, // Self range
                null, // Damage type
                Set.of(CharacterClass.PALADIN)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        ItemStack mainHand = caster.getMainHandItem();
        if (mainHand.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.need_weapon_in_hand"), true);
            return;
        }

        long expiry = caster.level().getGameTime() + 1200; // 1 minute
        caster.getPersistentData().putBoolean("SacredWeaponActive", true);
        caster.getPersistentData().putLong("SacredWeaponExpiry", expiry);

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);

        // Particles
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    20, 0.5, 0.5, 0.5, 0.1);
        }

        String logMsg = "Божественный канал: " + caster.getName().getString() + " использует Священное оружие. Оружие наполняется позитивной энергией на 1 минуту.";
        CombatLogManager.logAndSync(logMsg, caster);
    }
}

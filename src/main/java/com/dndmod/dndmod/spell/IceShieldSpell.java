package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

/**
 * Заклинание Ледяной щит (Ice shield).
 * 4 уровень, Воплощение.
 * Накладывается на себя. Требует светящуюся пыль (Glowstone Dust) в качестве материального компонента.
 * Придает сопротивление к урону огнем.
 * При ударе противника в ближнем бою наносит ему 2d8 урона холодом.
 */
public class IceShieldSpell extends Spell {
    public IceShieldSpell() {
        super(
                "ice_shield",
                "Ледяной щит (Ice shield)",
                MagicSchool.EVOCATION,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.GLOWSTONE_DUST, 1),
                0, // Emerald cost
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit / self cast
                null, // Saving throw
                0.0, // Self range
                DamageType.COLD,
                Set.of(CharacterClass.WIZARD)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Звуковой эффект наложения заклинания льда
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        // Устанавливаем время действия (10 минут = 12000 тиков)
        long durationTicks = 12000;
        long expiry = caster.level().getGameTime() + durationTicks;
        caster.getPersistentData().putLong("IceShieldExpiry", expiry);

        // Синхронизируем состояние щита со всеми отслеживающими игроками
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                caster, new com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket(caster.getId(), false, true)
        );

        CombatLogManager.logAndSync("Spell [Ice shield]: Вы наложили на себя Ледяной щит (сопротивление огню, 2d8 урона холодом при ударе в ближнем бою) на 10 минут.", caster);
    }
}

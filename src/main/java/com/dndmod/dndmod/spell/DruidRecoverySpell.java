package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

public class DruidRecoverySpell extends Spell {
    public DruidRecoverySpell() {
        super(
                "druid_recovery",
                "Восстановление друида (Druid Recovery)",
                MagicSchool.EVOCATION,
                1, // Level 1 Spell
                false, // Verbal (S only)
                true,  // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true,  // Guaranteed hit
                null,  // Saving throw
                0.0,   // Range = Touch/Self
                null,  // Damage type
                Set.of(CharacterClass.DRUID)
        );
    }

    @Override
    public boolean isBonusAction() {
        return true;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        String activeShape = caster.getPersistentData().getString("ActiveWildShape");
        if (activeShape.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.must_be_wild_shape"), true);
            return;
        }

        int diceCount = castLevel > 0 ? castLevel : 1;
        int healAmount = 0;
        for (int i = 0; i < diceCount; i++) {
            healAmount += com.dndmod.dndmod.weapon.WeaponManager.roll(8);
        }

        int currentHp = (int) caster.getHealth();
        int maxHp = caster.getPersistentData().getInt("WildShapeMaxHp");
        if (maxHp <= 0) {
            // Fallback to player's max health if maxHp tag is missing or 0
            maxHp = (int) caster.getMaxHealth();
        }
        int newHp = Math.min(maxHp, currentHp + healAmount);

        caster.setHealth(newHp);
        caster.getPersistentData().putInt("WildShapeHp", newHp);

        int slimeStage = caster.getPersistentData().getInt("SlimeStage");
        // Sync shape health to client
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, 
            new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                caster.getId(),
                activeShape,
                newHp,
                maxHp,
                slimeStage,
                0
            )
        );

        // Sound effects
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                0.6f, 1.0f);

        // Particles
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    caster.getX(), caster.getY() + 0.5, caster.getZ(),
                    15, 0.4, 0.4, 0.4, 0.1);
        }

        String logMsg = "Восстановление друида: " + caster.getName().getString() + " использует ячейку " + diceCount + " уровня и восстанавливает " + healAmount + " ОЗ в облике " + activeShape + ".";
        CombatLogManager.logAndSync(logMsg, caster);
    }
}

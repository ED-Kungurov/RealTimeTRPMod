package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class ReduceSpell extends Spell {

    public ReduceSpell() {
        super(
                "reduce",
                "Уменьшение (Reduce)",
                MagicSchool.TRANSMUTATION,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.IRON_NUGGET, 3), 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit (buff)
                null, // No saving throw
                45.0, // 15 blocks = 45 feet
                DamageType.FORCE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.CHORUS_FRUIT_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.5f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.5f);

        CompoundTag casterTag = caster.getPersistentData();
        ListTag targetList = new ListTag();

        for (LivingEntity target : targets) {
            // Apply scale modifier (-0.33333333D multiplier base -> 2/3 size)
            var scaleAttr = target.getAttribute(Attributes.SCALE);
            if (scaleAttr != null) {
                scaleAttr.removeModifier(SpellRegistry.REDUCE_SCALE_MOD_ID);
                scaleAttr.removeModifier(SpellRegistry.ENLARGE_SCALE_MOD_ID);
                scaleAttr.addOrUpdateTransientModifier(new AttributeModifier(
                        SpellRegistry.REDUCE_SCALE_MOD_ID,
                        -0.3333333333333333D,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                ));
            }

            // Set tags
            CompoundTag targetTag = target.getPersistentData();
            targetTag.remove("EnlargedBySpell");
            targetTag.remove("EnlargeCaster");
            targetTag.putBoolean("ReducedBySpell", true);
            targetTag.putString("ReduceCaster", caster.getStringUUID());

            targetList.add(StringTag.valueOf(target.getStringUUID()));

            // Send particles on server
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.PORTAL,
                        target.getX(), target.getY() + 0.5, target.getZ(),
                        20,
                        0.4, 0.4, 0.4,
                        0.05
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            if (target instanceof ServerPlayer targetPlayer) {
                targetPlayer.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.dndmod.reduced_size"), true);
            }

            CombatLogManager.logAndSync("Spell [Reduce]: Уменьшен размер " + target.getName().getString() + ".", caster);
        }

        casterTag.put("ReduceTargets", targetList);

        // Start concentration
        SpellRegistry.startConcentration(caster, this);
    }
}

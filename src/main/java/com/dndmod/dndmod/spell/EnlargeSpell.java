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

public class EnlargeSpell extends Spell {

    public EnlargeSpell() {
        super(
                "enlarge",
                "Увеличение (Enlarge)",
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

        // Play growth/magical sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 0.5f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.CHORUS_FRUIT_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 0.8f);

        CompoundTag casterTag = caster.getPersistentData();
        ListTag targetList = new ListTag();

        for (LivingEntity target : targets) {
            // Apply scale modifier (+0.5D multiplier base -> 1.5x)
            var scaleAttr = target.getAttribute(Attributes.SCALE);
            if (scaleAttr != null) {
                scaleAttr.removeModifier(SpellRegistry.REDUCE_SCALE_MOD_ID);
                scaleAttr.removeModifier(SpellRegistry.ENLARGE_SCALE_MOD_ID);
                scaleAttr.addOrUpdateTransientModifier(new AttributeModifier(
                        SpellRegistry.ENLARGE_SCALE_MOD_ID,
                        0.5D,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                ));
            }

            // Set tags
            CompoundTag targetTag = target.getPersistentData();
            targetTag.remove("ReducedBySpell");
            targetTag.remove("ReduceCaster");
            targetTag.putBoolean("EnlargedBySpell", true);
            targetTag.putString("EnlargeCaster", caster.getStringUUID());

            targetList.add(StringTag.valueOf(target.getStringUUID()));

            // Send particles on server
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        20,
                        0.4, 0.8, 0.4,
                        0.05
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            if (target instanceof ServerPlayer targetPlayer) {
                targetPlayer.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.dndmod.enlarged_size"), true);
            }

            CombatLogManager.logAndSync("Spell [Enlarge]: Увеличен размер " + target.getName().getString() + ".", caster);
        }

        casterTag.put("EnlargeTargets", targetList);

        // Start concentration
        SpellRegistry.startConcentration(caster, this);
    }
}

package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class CrusadersMantleSpell extends Spell {
    public CrusadersMantleSpell() {
        super(
                "crusaders_mantle",
                "Мантия крестоносца (Crusader's mantle)",
                MagicSchool.EVOCATION,
                3, // Level 3
                true, // Verbal: true
                false, // Somatic: false
                false, // Material: false
                ItemStack.EMPTY, 0,
                true, // Concentration: true
                false, // Ritual
                true, // Target-specific validation in cast
                null,
                0.0, // Self (0.0 feet)
                null,
                Set.of(CharacterClass.PALADIN)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        caster.getPersistentData().putInt("CrusadersMantleDuration", 1200); // 1 minute (1200 ticks)

        // Sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.EVOKER_PREPARE_ATTACK, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        String logMsg = String.format("Spell [Crusader's mantle]: %s призывает Мантию крестоносца (радиус ауры 15 блоков).",
                caster.getName().getString());
        CombatLogManager.logAndSync(logMsg, caster);
    }

    public static ServerPlayer getCrusadersMantleCasterNearby(LivingEntity entity) {
        if (entity.level().isClientSide()) return null;
        for (net.minecraft.world.entity.player.Player p : entity.level().players()) {
            if (p instanceof ServerPlayer sp) {
                if ("crusaders_mantle".equals(sp.getPersistentData().getString("ActiveConcentrationSpell"))) {
                    double dist = entity.distanceTo(sp);
                    if (dist <= 15.0) {
                        return sp;
                    }
                }
            }
        }
        return null;
    }

    public static boolean isNonHostile(LivingEntity entity, net.minecraft.world.entity.player.Player caster) {
        if (entity == caster) return true;
        if (entity instanceof net.minecraft.world.entity.player.Player) return true;
        
        if (entity instanceof net.minecraft.world.entity.animal.Animal || entity instanceof net.minecraft.world.entity.npc.Villager) {
            return true;
        }
        
        if (entity instanceof net.minecraft.world.entity.Mob mob) {
            LivingEntity target = mob.getTarget();
            if (target != null) {
                if (target instanceof net.minecraft.world.entity.player.Player) return false;
                if (target instanceof net.minecraft.world.entity.animal.Animal || target instanceof net.minecraft.world.entity.npc.Villager) return false;
            }
            if (entity instanceof net.minecraft.world.entity.monster.Monster) {
                return false;
            }
            return true;
        }
        
        return false;
    }
}

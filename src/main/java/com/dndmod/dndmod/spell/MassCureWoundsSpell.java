package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class MassCureWoundsSpell extends Spell {
    public MassCureWoundsSpell() {
        super(
                "mass_cure_wounds",
                "Множественное лечение ран (Mass Cure Wounds)",
                MagicSchool.EVOCATION,
                5, // Level 5
                true, // Verbal
                true, // Somatic
                false, // Material: false
                ItemStack.EMPTY, 0,
                false, // Concentration
                false, // Ritual
                false, // Guaranteed hit
                null, // Saving throw stat: null
                90.0, // 90 feet range (30 blocks)
                DamageType.FORCE, // Damage type: not used for healing, fallback
                Set.of(CharacterClass.BARD, CharacterClass.DRUID, CharacterClass.CLERIC)
        );
    }

    @Override
    public boolean isHealingSpell() {
        return true;
    }

    private boolean isUndeadOrConstruct(LivingEntity entity) {
        if (entity.isInvertedHealAndHarm()) return true;
        if (entity instanceof net.minecraft.world.entity.animal.IronGolem) return true;
        if (entity instanceof net.minecraft.world.entity.animal.SnowGolem) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        return path.contains("golem") || path.contains("undead");
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.SPHERE; }
    @Override
    public double getAoESizeFeet() { return 45.0; } // 15 blocks * 3 = 45 feet

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        Vec3 origin;
        if (targetBlockPos != null) {
            origin = Vec3.atCenterOf(targetBlockPos);
        } else if (!targets.isEmpty()) {
            origin = targets.get(0).position();
        } else {
            origin = caster.position();
        }

        // Spawn visual explosion particles at the center of the sphere
        try {
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                // Play sound at the center of the spell
                serverLevel.playSound(null, origin.x, origin.y, origin.z,
                        net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.2f, 1.3f);
                
                // Spawn a burst of green HAPPY_VILLAGER particles
                for (int i = 0; i < 40; i++) {
                    double theta = caster.getRandom().nextDouble() * Math.PI * 2;
                    double phi = Math.acos(caster.getRandom().nextDouble() * 2.0 - 1.0);
                    double radius = caster.getRandom().nextDouble() * 2.0;
                    double px = origin.x + radius * Math.sin(phi) * Math.cos(theta);
                    double py = origin.y + radius * Math.sin(phi) * Math.sin(theta);
                    double pz = origin.z + radius * Math.cos(phi);
                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                            px, py, pz,
                            1, 0, 0, 0, 0
                    );
                }
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, caster.getLookAngle());

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);

        List<LivingEntity> eligible = new java.util.ArrayList<>();
        for (LivingEntity target : aoeTargets) {
            if (target == null || target.isRemoved() || !target.isAlive()) continue;
            if (isUndeadOrConstruct(target)) continue;

            // Exclude hostile monsters
            if (target instanceof net.minecraft.world.entity.monster.Enemy || target instanceof net.minecraft.world.entity.monster.Monster) {
                continue;
            }

            // Exclude neutral mobs targeting players or peaceful entities
            if (target instanceof net.minecraft.world.entity.Mob mob) {
                LivingEntity attackTarget = mob.getTarget();
                if (attackTarget != null) {
                    if (attackTarget instanceof Player || !(attackTarget instanceof net.minecraft.world.entity.monster.Enemy || attackTarget instanceof net.minecraft.world.entity.monster.Monster)) {
                        continue;
                    }
                }
            }

            eligible.add(target);
        }

        // Sort by health percentage ascending
        eligible.sort((e1, e2) -> {
            double p1 = (double) e1.getHealth() / e1.getMaxHealth();
            double p2 = (double) e2.getHealth() / e2.getMaxHealth();
            return Double.compare(p1, p2);
        });

        // Limit to 6 targets
        List<LivingEntity> finalTargets = eligible.subList(0, Math.min(6, eligible.size()));

        int dice = 3 + (castLevel - 5);
        int rollSum = 0;
        for (int i = 0; i < dice; i++) {
            rollSum += WeaponManager.roll(8);
        }
        int totalHeal = rollSum + mod;

        // Log the cast event
        CombatLogManager.logAndSync("Spell Mass Cure Wounds: Множественное лечение ран (Восстановление " + dice + "d8 + " + mod + " = " + totalHeal + " ОЗ)", caster);

        if (!finalTargets.isEmpty()) {
            StringBuilder targetsLog = new StringBuilder("Цели заклинания: ");
            for (int i = 0; i < finalTargets.size(); i++) {
                LivingEntity target = finalTargets.get(i);
                int targetRollSum = rollSum;
                if (target.getPersistentData().getBoolean("BeaconOfHopeActive")) {
                    targetRollSum = dice * 8;
                }
                int targetTotalHeal = targetRollSum + mod;
                int actualHeal = Spell.healTarget(caster, target, targetTotalHeal, this, castLevel);

                // Spawn healing particles (HAPPY_VILLAGER and HEART)
                try {
                    if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                target.getX(), target.getY() + 1.0, target.getZ(),
                                10, 0.3, 0.5, 0.3, 0.1
                        );
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.HEART,
                                target.getX(), target.getY() + 1.2, target.getZ(),
                                3, 0.2, 0.3, 0.2, 0.05
                        );
                    }
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }

                // Play sound per target
                caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.2f);

                targetsLog.append(target.getName().getString()).append(" (+").append(actualHeal).append(" ОЗ)");
                if (i < finalTargets.size() - 1) {
                    targetsLog.append(", ");
                }
            }
            CombatLogManager.logAndSync(targetsLog.toString(), caster);
        }
    }
}

package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.util.ServerTickScheduler;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ScorchingRaySpell extends Spell {

    public ScorchingRaySpell() {
        super(
                "scorching_ray",
                "Палящий луч (Scorching Ray)",
                MagicSchool.EVOCATION,
                2,
                true, true, false, null, 0,
                false, false, false, null,
                180.0,
                DamageType.FIRE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    public boolean canLearnBy(CharacterData data) {
        if (data == null) return false;
        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.CLERIC) {
            return SubclassIdentifiers.LIGHT_DOMAIN.equals(data.getCharacterSubclass());
        }
        if (cls == CharacterClass.WARLOCK) {
            return SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass());
        }
        return getAllowedClasses().contains(cls);
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        int beams = 3 + (castLevel - 2);
        List<LivingEntity> resolvedTargets = new ArrayList<>();
        Vec3 resolvedBlockTargetPos = null;

        if (targets != null && !targets.isEmpty()) {
            resolvedTargets.addAll(targets);
        } else {
            double rangeBlocks = getSpellRange(caster, this);
            HitResult hit = SpellRaycastHelper.findTarget(caster, rangeBlocks);
            if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target) {
                for (int i = 0; i < beams; i++) {
                    resolvedTargets.add(target);
                }
            } else if (targetBlockPos != null) {
                resolvedBlockTargetPos = Vec3.atCenterOf(targetBlockPos);
            } else {
                resolvedBlockTargetPos = hit.getLocation();
            }
        }

        for (int i = 0; i < beams; i++) {
            final int beamIndex = i;
            final LivingEntity finalTarget = (!resolvedTargets.isEmpty()) ? resolvedTargets.get(Math.min(i, resolvedTargets.size() - 1)) : null;
            final Vec3 finalPos = (finalTarget != null)
                    ? finalTarget.getEyePosition()
                    : (resolvedBlockTargetPos != null ? resolvedBlockTargetPos : caster.getEyePosition().add(caster.getLookAngle().scale(60.0)));
            int delayTicks = i * 5;
            if (delayTicks == 0) {
                if (caster.isAlive()) {
                    fireRay(caster, finalTarget, finalPos, beamIndex, data);
                }
            } else {
                ServerTickScheduler.schedule(delayTicks, () -> {
                    if (caster.isAlive() && !caster.isRemoved()) {
                        fireRay(caster, finalTarget, finalPos, beamIndex, data);
                    }
                });
            }
        }
    }

    private void fireRay(ServerPlayer caster, LivingEntity target, Vec3 targetPos, int rayIndex, CharacterData data) {
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 1.2f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8f, 1.1f);

        try {
            Vec3 start = caster.getEyePosition().subtract(0, 0.2, 0);
            double dist = start.distanceTo(targetPos);
            int steps = (int) Math.max(1, dist * 3);
            for (int j = 0; j <= steps; j++) {
                Vec3 point = start.lerp(targetPos, (double) j / steps);
                double rx = (caster.getRandom().nextDouble() - 0.5) * 0.1;
                double ry = (caster.getRandom().nextDouble() - 0.5) * 0.1;
                double rz = (caster.getRandom().nextDouble() - 0.5) * 0.1;
                caster.serverLevel().sendParticles(ParticleTypes.FLAME, point.x + rx, point.y + ry, point.z + rz, 1, 0.0, 0.0, 0.0, 0.0);
            }
        } catch (Exception e) {
            DnDMod.LOGGER.error("Failed to spawn Scorching Ray beam particles", e);
        }

        if (target == null || !target.isAlive()) return;

        SpellCombatHelper.SpellAttackOutcome outcome = SpellCombatHelper.performSpellAttack(
                caster, data, target, "Scorching Ray (Луч " + (rayIndex + 1) + ")", null);
        if (outcome.hit()) {
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0f, 1.2f);
            SpellCombatHelper.spawnImpactParticles(caster, target, ParticleTypes.FLAME, 15, 0.2, 0.1);
            SpellCombatHelper.spawnImpactParticles(caster, target, ParticleTypes.LAVA, 4, 0.2, 0.0);

            int diceCount = outcome.critical() ? 4 : 2;
            int dmg = 0;
            for (int k = 0; k < diceCount; k++) {
                dmg += WeaponManager.roll(6);
            }
            dmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, dmg);
            target.invulnerableTime = 0;
            SpellCombatHelper.applySpellDamage(caster, target, this, DamageType.FIRE, dmg, outcome.critical());
        }
    }
}

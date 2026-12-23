package com.dndmod.dndmod.spell.helper;

import com.dndmod.dndmod.spell.Spell;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Общий рейкаст целей (существ и блоков) для заклинаний и клиентского наведения.
 */
public final class SpellRaycastHelper {

    public record TargetResult(LivingEntity target, Vec3 endPos) {}

    private SpellRaycastHelper() {}

    public static HitResult findTarget(Player player, double rangeBlocks) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 endPos = eyePos.add(lookVec.scale(rangeBlocks));

        BlockHitResult blockHit = player.level().clip(new ClipContext(
                eyePos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 hitTarget = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : endPos;

        AABB searchArea = new AABB(eyePos, hitTarget).inflate(1.0);
        List<Entity> entities = player.level().getEntities(
                player, searchArea, entity -> entity instanceof LivingEntity && entity.isPickable());

        LivingEntity closestEntity = null;
        double closestDist = hitTarget.distanceToSqr(eyePos);
        Vec3 closestHitVec = null;

        for (Entity entity : entities) {
            Optional<Vec3> clipResult = entity.getBoundingBox().inflate(entity.getPickRadius()).clip(eyePos, hitTarget);
            if (clipResult.isPresent()) {
                double dist = eyePos.distanceToSqr(clipResult.get());
                if (dist < closestDist) {
                    closestDist = dist;
                    closestEntity = (LivingEntity) entity;
                    closestHitVec = clipResult.get();
                }
            }
        }

        return closestEntity != null ? new EntityHitResult(closestEntity, closestHitVec) : blockHit;
    }

    public static TargetResult resolveSingleTarget(Player caster, Spell spell, List<LivingEntity> targets, BlockPos targetBlockPos) {
        if (targets != null && !targets.isEmpty()) {
            LivingEntity first = targets.get(0);
            return new TargetResult(first, first.getEyePosition());
        }
        if (targetBlockPos != null) {
            return new TargetResult(null, Vec3.atCenterOf(targetBlockPos));
        }
        double rangeBlocks = Spell.getSpellRange(caster, spell);
        if (rangeBlocks <= 0.0) rangeBlocks = 5.0;
        HitResult hit = findTarget(caster, rangeBlocks);
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
            return new TargetResult(living, living.getEyePosition());
        }
        return new TargetResult(null, hit.getLocation());
    }
}

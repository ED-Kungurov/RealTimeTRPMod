package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.character.MobAbilityScores;
import com.dndmod.dndmod.character.MobStats;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

@Mixin(FireworkRocketEntity.class)
public class FireworkRocketMixin {

    @Shadow
    @Nullable
    private LivingEntity attachedToEntity;

    @Shadow
    private List<FireworkExplosion> getExplosions() {
        throw new AssertionError();
    }

    @Inject(method = "dealExplosionDamage", at = @At("HEAD"), cancellable = true)
    private void onDealExplosionDamage(CallbackInfo ci) {
        FireworkRocketEntity rocket = (FireworkRocketEntity) (Object) this;
        List<FireworkExplosion> list = this.getExplosions();

        // Only modify behavior if shot from a crossbow
        if (!rocket.isShotAtAngle()) {
            return;
        }

        // Cancel vanilla explosion damage handling
        ci.cancel();

        if (list.isEmpty()) {
            return;
        }

        // 1d6 per star (max 7d6)
        int numStars = Math.min(7, list.size());
        int damageRoll = 0;
        List<Integer> rolls = new ArrayList<>();
        for (int i = 0; i < numStars; i++) {
            int r = WeaponManager.roll(6);
            rolls.add(r);
            damageRoll += r;
        }

        // Increased radius: 8.0 blocks (vanilla is 5.0)
        double radius = 8.0D;
        double maxDistSqr = radius * radius;
        Vec3 explosionPos = rocket.position();

        // Determine shooter DC (8 + prof + dexMod of player, or flat 14 if mob/null)
        Entity owner = rocket.getOwner();
        int dc = 14;
        String shooterName = "Crossbow Firework";
        if (owner instanceof Player player) {
            shooterName = player.getName().getString();
            CharacterData shooterData = CharacterCapability.getCharacterData(player);
            if (shooterData != null && shooterData.isCharacterCreated()) {
                dc = 8 + shooterData.getProficiencyBonus() + shooterData.getAbilityModifier(AbilityType.DEXTERITY);
            }
        } else if (owner != null) {
            shooterName = owner.getName().getString();
        }

        // Find targets in inflated bounding box
        List<LivingEntity> targets = rocket.level().getEntitiesOfClass(
                LivingEntity.class,
                rocket.getBoundingBox().inflate(radius)
        );

        for (LivingEntity target : targets) {
            // Apply saving throw/damage if target is attached, or within the radius distance check
            if (target == this.attachedToEntity || rocket.distanceToSqr(target) <= maxDistSqr) {
                // Raycast block collision check (same as vanilla line-of-sight check)
                boolean hasLineOfSight = false;
                for (int i = 0; i < 2; i++) {
                    Vec3 targetCheckPos = new Vec3(target.getX(), target.getY(0.5D * (double) i), target.getZ());
                    HitResult hitresult = rocket.level().clip(new net.minecraft.world.level.ClipContext(
                            explosionPos, targetCheckPos, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, rocket
                    ));
                    if (hitresult.getType() == HitResult.Type.MISS) {
                        hasLineOfSight = true;
                        break;
                    }
                }

                if (hasLineOfSight) {
                    boolean saveSucceeded = false;
                    String saveRollDisplay = "";
                    int saveValue = 0;
                    int dexMod = 0;
                    int saveProfBonus = 0;
                    boolean isPlayer = target instanceof ServerPlayer;

                    boolean hasEvasion = false;
                    if (isPlayer) {
                        ServerPlayer targetPlayer = (ServerPlayer) target;
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData != null && targetData.isCharacterCreated()) {
                            if (targetData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION)) {
                                hasEvasion = true;
                            }
                            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                    targetPlayer,
                                    AbilityType.DEXTERITY,
                                    DamageType.FIRE,
                                    true,
                                    dc
                            );
                            int saveRoll = saveRollResult.getFinalRoll();
                            dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                            boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                            saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                            saveValue = saveRoll + dexMod + saveProfBonus;
                            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                            WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);

                            saveRollDisplay = saveRollResult.getFormattedRolls();
                            if (saveRollResult.isCritSuccess()) saveRollDisplay += " (Критический успех!)";
                            else if (saveRollResult.isCritFailure()) saveRollDisplay += " (Критический провал!)";
                        }
                    } else {
                        // Mob saving throw
                        MobAbilityScores mobScores = MobStats.getMobScores(target);
                        if (mobScores != null) {
                            dexMod = mobScores.getModifier(AbilityType.DEXTERITY);
                        }
                        int saveRoll = target.getRandom().nextInt(20) + 1;
                        saveValue = saveRoll + dexMod;
                        saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);

                        saveRollDisplay = String.valueOf(saveRoll);
                        if (saveRoll == 20) saveRollDisplay += " (Критический успех!)";
                        else if (saveRoll == 1) saveRollDisplay += " (Критический провал!)";
                    }

                    // Apply damage (half damage rounded up on success)
                    int finalDamage;
                    if (hasEvasion) {
                        finalDamage = saveSucceeded ? 0 : (damageRoll + 1) / 2;
                    } else {
                        finalDamage = saveSucceeded ? (damageRoll + 1) / 2 : damageRoll;
                    }
                    target.hurt(rocket.damageSources().fireworks(rocket, owner), (float) finalDamage);

                    // Sync and format combat log
                    String saveResultStr;
                    if (hasEvasion) {
                        saveResultStr = saveSucceeded ? "Success (No Damage due to Evasion)" : "Failed (Half Damage due to Evasion)";
                    } else {
                        saveResultStr = saveSucceeded ? "Success (Half Damage)" : "Failed (Full Damage)";
                    }
                    StringBuilder sb = new StringBuilder();
                    sb.append("Crossbow Firework Explosion (Shooter: ").append(shooterName).append(")\n");
                    sb.append("Dexterity Saving Throw: ").append(saveRollDisplay).append(" + ").append(dexMod).append(" (Dex)");
                    if (isPlayer && saveProfBonus > 0) {
                        sb.append(" + ").append(saveProfBonus).append(" (Prof)");
                    }
                    sb.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                    sb.append("Result: ").append(saveResultStr).append("\n\n");
                    sb.append("Damage Roll:\n").append(rolls.toString()).append(" (").append(numStars).append("d6) = ").append(damageRoll);
                    if (hasEvasion) {
                        if (saveSucceeded) {
                            sb.append(" -> 0 (Evasion Success)");
                        } else {
                            sb.append(" / 2 (Evasion Failure) = ").append(finalDamage);
                        }
                    } else if (saveSucceeded) {
                        sb.append(" / 2 = ").append(finalDamage);
                    }
                    sb.append("\n\nFinal Damage: ").append(finalDamage);

                    String logStr = sb.toString();
                    if (isPlayer) {
                        CombatLogManager.logAndSync(logStr, (ServerPlayer) target);
                    }
                    if (owner instanceof ServerPlayer) {
                        if (owner != target) {
                            CombatLogManager.logAndSync(logStr, (ServerPlayer) owner);
                        }
                    }
                }
            }
        }
    }
}

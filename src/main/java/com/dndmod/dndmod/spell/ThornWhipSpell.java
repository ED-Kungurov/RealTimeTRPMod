package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CreatureSize;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.CombatSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class ThornWhipSpell extends Spell {
    public ThornWhipSpell() {
        super(
                "thorn_whip",
                "Терновый кнут (Thorn Whip)",
                MagicSchool.TRANSMUTATION,
                0, // Cantrip
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.SWEET_BERRIES, 1), 0,
                false, // Concentration
                false, // Ritual
                false, // Guaranteed hit (needs attack roll)
                null, // Saving throw
                45.0, // 45 feet = 15 blocks
                DamageType.PIERCING,
                Set.of(CharacterClass.DRUID)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        LivingEntity target = null;
        Vec3 endPos = null;

        if (targets != null && !targets.isEmpty()) {
            target = targets.get(0);
            endPos = target.getEyePosition();
        } else if (targetBlockPos != null) {
            endPos = Vec3.atCenterOf(targetBlockPos);
        } else {
            double rangeBlocks = getSpellRange(caster, this);
            net.minecraft.world.phys.HitResult hit = com.dndmod.dndmod.spell.helper.SpellRaycastHelper.findTarget(caster, rangeBlocks);
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.ENTITY) {
                target = (LivingEntity) ((net.minecraft.world.phys.EntityHitResult) hit).getEntity();
                endPos = target.getEyePosition();
            } else {
                endPos = hit.getLocation();
            }
        }

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        // Swoosh cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.LEASH_KNOT_PLACE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        // Visual green particles vine/whip animation
        try {
            Vec3 start = caster.getEyePosition().subtract(0, 0.2, 0);
            double dist = start.distanceTo(endPos);
            int steps = (int) Math.max(1, dist * 2);
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                Vec3 point = start.lerp(endPos, t);
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        point.x, point.y, point.z,
                        1,
                        0.0, 0.0, 0.0,
                        0.0
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        if (target != null && target.isAlive()) {
            // Spell attack roll
            AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
            int mod = data.getAbilityModifier(spellcastingStat);
            int prof = data.getProficiencyBonus();
            boolean hasLucky = (data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);

            RollType rollType = RollType.NORMAL;
            if (caster.getPersistentData().getInt("ViciousMockeryTicks") > 0) {
                rollType = RollType.DISADVANTAGE;
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(caster, "ViciousMockeryTicks", 0);
            }
            rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomAttackRollModifiers(caster, target, rollType, false);
            D20RollResult rollResult = WeaponManager.rollD20(caster, rollType, hasLucky, WeaponManager.RollContext.ATTACK, true);
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)) {
                rollResult = rollResult.withCritSuccess(true);
            }
            int attackValue = rollResult.getFinalRoll() + mod + prof;

            // Resolve AC
            int targetAC;
            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                int dexMod = targetData != null ? targetData.getAbilityModifier(AbilityType.DEXTERITY) : 0;
                // ФИКС БАГА: Убран двойной бонус +5 КД от Shield (CombatSystem.calculateAC уже прибавляет +5).
                targetAC = CombatSystem.calculateAC(targetPlayer, dexMod);
            } else {
                var targetMobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                targetAC = targetMobScores != null ? targetMobScores.getArmorClass() : 10 + target.getArmorValue();
            }

            boolean isHit = rollResult.isCritSuccess() || (!rollResult.isCritFailure() && attackValue >= targetAC);

            if (!isHit && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PORTENT) && !data.getPortentRolls().isEmpty()) {
                int newRoll = data.checkAndApplyPortent(caster, rollResult.getFinalRoll() - rollResult.getAuraBonus() - rollResult.getInspirationBonus(), prof + mod + rollResult.getAuraBonus() + rollResult.getInspirationBonus(), targetAC, rollResult.isCritFailure());
                if (newRoll != -1) {
                    rollResult = rollResult.withPortentRoll(newRoll);
                    attackValue = newRoll + prof + mod;
                    isHit = true;
                }
            }

            boolean isCritical = rollResult.isCritSuccess();

            // Sync attack roll to client
            int leftValue = attackValue;
            int rightValue = -1;
            if (rollResult.getType() != com.dndmod.dndmod.weapon.RollType.NORMAL) {
                int r1 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll1() : rollResult.getRoll1();
                int r2 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll2() : rollResult.getRoll2();
                int chosenRoll = rollResult.getFinalRoll() - rollResult.getAuraBonus();
                int otherRoll = (chosenRoll == r1) ? r2 : r1;
                
                int bonuses = rollResult.getAuraBonus() + prof + mod;
                leftValue = chosenRoll + bonuses;
                rightValue = otherRoll + bonuses;
            }
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster, 
                    new com.dndmod.dndmod.network.packet.SyncAttackRollPacket(leftValue, rightValue, isHit));

            StringBuilder sb = new StringBuilder();
            sb.append("Spell Attack [Thorn Whip]: ");
            sb.append(rollResult.getFormattedRolls());
            sb.append(" + ").append(prof).append(" (Prof) + ").append(mod).append(" (").append(spellcastingStat.getDisplayName()).append(") = ").append(attackValue);
            sb.append(" vs AC ").append(targetAC).append(" -> ").append(isHit ? (isCritical ? "КРИТ!" : "Попадание!") : "Промах!");
            CombatLogManager.logAndSync(sb.toString(), caster);

            if (isHit) {
                // Impact sound
                caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.ARROW_HIT, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.2f);

                int diceCount = 1;
                int playerLvl = data.getLevel();
                if (playerLvl >= 5 && playerLvl < 11) {
                    diceCount = 2;
                } else if (playerLvl >= 11) {
                    diceCount = 3;
                }

                if (isCritical) {
                    diceCount *= 2;
                }

                int dmg = 0;
                for (int i = 0; i < diceCount; i++) {
                    dmg += WeaponManager.roll(6);
                }
                dmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, dmg);

                // Flag target for spell damage
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "PIERCING");
                target.getPersistentData().putString("SpellName", getName());
                target.getPersistentData().putBoolean("LastAttackWasCritical", isCritical);
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) dmg);

                // Pull effect: if size <= LARGE
                if (CreatureSize.get(target).ordinal() <= CreatureSize.LARGE.ordinal()) {
                    Vec3 pullVec = caster.position().subtract(target.position()).multiply(1, 0, 1);
                    double dist = pullVec.length();
                    if (dist > 0.1) {
                        pullVec = pullVec.normalize();
                        double strength = Math.min(1.2, dist * 0.3);
                        target.setDeltaMovement(pullVec.x * strength, 0.25, pullVec.z * strength);
                        target.hurtMarked = true;
                        CombatLogManager.logAndSync("Терновый кнут: цель притянута к заклинателю.", caster);
                    }
                }
            }
        }
    }
}

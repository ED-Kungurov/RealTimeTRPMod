package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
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
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class IceKnifeSpell extends Spell {

    public IceKnifeSpell() {
        super(
                "ice_knife",
                "Ледяной кинжал (Ice Knife)",
                MagicSchool.CONJURATION,
                1, // Level 1
                false, // Verbal (S, M only)
                true, // Somatic
                false, // Material (custom checked in IceKnifeSpell)
                new ItemStack(Items.ICE), 0, // Default display material
                false, // Concentration
                false, // Ritual
                false, // Needs attack roll
                AbilityType.DEXTERITY, // Saving throw
                90.0, // 90 feet (30 blocks)
                DamageType.COLD,
                Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.SORCERER)
        );
    }

    private boolean isIceKnifeMaterial(ItemStack stack) {
        return stack.is(Items.ICE) || stack.is(Items.PACKED_ICE) || stack.is(Items.BLUE_ICE) ||
               stack.is(Items.WATER_BUCKET) || isWaterBottle(stack);
    }

    private boolean isWaterBottle(ItemStack stack) {
        if (stack.is(Items.POTION)) {
            net.minecraft.world.item.alchemy.PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            if (contents != null && contents.potion().isPresent()) {
                return contents.potion().get().is(net.minecraft.world.item.alchemy.Potions.WATER);
            }
        }
        return false;
    }

    private ItemStack getReplacement(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) {
            return new ItemStack(Items.BUCKET);
        } else if (isWaterBottle(stack)) {
            return new ItemStack(Items.GLASS_BOTTLE);
        }
        return null; // Ice is shrunk by 1
    }

    @Override
    public boolean canCast(net.minecraft.world.entity.player.Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }

        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return true;
        }

        if (!hasMaterial(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.ice_knife_no_water"), true);
            return false;
        }

        return true;
    }

    private boolean hasMaterial(net.minecraft.world.entity.player.Player player) {
        // 1. Check active inventory
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isIceKnifeMaterial(stack)) {
                return true;
            }
        }

        // 2. Check layout 0 NBT if active layout is not 0
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            String key = "DndHotbarNormal";
            if (tag.contains(key, 9)) {
                net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stack = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (!stack.isEmpty() && isIceKnifeMaterial(stack)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void consumeMaterials(net.minecraft.world.entity.player.Player player) {
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return;
        }

        // Find and consume from active inventory first
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isIceKnifeMaterial(stack)) {
                ItemStack replacement = getReplacement(stack);
                if (replacement != null) {
                    player.getInventory().setItem(i, replacement);
                } else {
                    stack.shrink(1);
                }
                return;
            }
        }

        // If not found in active inventory, find and consume from layout 0 NBT
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            String key = "DndHotbarNormal";
            if (tag.contains(key, 9)) {
                net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stack = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (!stack.isEmpty() && isIceKnifeMaterial(stack)) {
                            ItemStack replacement = getReplacement(stack);
                            if (replacement != null) {
                                net.minecraft.nbt.Tag savedTag = replacement.saveOptional(player.registryAccess());
                                if (savedTag instanceof net.minecraft.nbt.CompoundTag newCTag) {
                                    itemTag.put("Item", newCTag);
                                } else {
                                    itemTag.remove("Item");
                                }
                            } else {
                                stack.shrink(1);
                                if (stack.isEmpty()) {
                                    itemTag.remove("Item");
                                } else {
                                    net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
                                    if (savedTag instanceof net.minecraft.nbt.CompoundTag newCTag) {
                                        itemTag.put("Item", newCTag);
                                    }
                                }
                            }
                            tag.put(key, list);

                            // Sync layout 0 cache to client
                            if (player instanceof ServerPlayer sp) {
                                java.util.List<net.minecraft.world.item.ItemStack> layout0Items = new java.util.ArrayList<>();
                                for (int k = 0; k < 9; k++) {
                                    layout0Items.add(com.dndmod.dndmod.event.ModEvents.getNormalHotbarItem(player, k));
                                }
                                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, 
                                        new com.dndmod.dndmod.network.packet.SyncLayout0CachePacket(layout0Items));
                            }
                            return;
                        }
                    }
                }
            }
        }
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        // Determine target position/entity
        LivingEntity target = null;
        Vec3 explosionCenter;

        if (targets != null && !targets.isEmpty()) {
            target = targets.get(0);
            explosionCenter = target.position();
        } else if (targetBlockPos != null) {
            explosionCenter = Vec3.atCenterOf(targetBlockPos);
        } else {
            explosionCenter = caster.position().add(caster.getLookAngle().scale(5.0));
        }

        // Swoosh cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.TRIDENT_THROW, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.3f);

        // Visual snowball line animation
        try {
            Vec3 start = caster.getEyePosition().subtract(0, 0.2, 0);
            Vec3 end = target != null ? target.getEyePosition() : explosionCenter;
            double dist = start.distanceTo(end);
            int steps = (int) Math.max(1, dist * 2);
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                Vec3 point = start.lerp(end, t);
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL,
                        point.x, point.y, point.z,
                        1,
                        0.0, 0.0, 0.0,
                        0.0
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        boolean isHit = false;
        boolean isCritical = false;

        // Perform attack roll if there is an target entity
        if (target != null) {
            AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
            int mod = data.getAbilityModifier(spellcastingStat);
            int prof = data.getProficiencyBonus();
            boolean hasLucky = (data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);

            RollType rollType = RollType.NORMAL;
            if (caster.getPersistentData().getInt("ViciousMockeryTicks") > 0) {
                rollType = RollType.DISADVANTAGE;
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(caster, "ViciousMockeryTicks", 0);
            }
            if (WeaponManager.hasCloseRangeRangedDisadvantage(caster, target)) {
                rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.combineRollType(rollType, false, true);
            }
            rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomAttackRollModifiers(caster, target, rollType, true);
            D20RollResult rollResult = WeaponManager.rollD20(caster, rollType, hasLucky, WeaponManager.RollContext.ATTACK, true);
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)) {
                rollResult = rollResult.withCritSuccess(true);
            }
            int attackValue = rollResult.getFinalRoll() + mod + prof;

            int targetAC;
            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                int dexMod = targetData != null ? targetData.getAbilityModifier(AbilityType.DEXTERITY) : 0;
                // ФИКС БАГА: Убран двойной бонус +5 КД от Shield (CombatSystem.calculateAC уже прибавляет +5 при ShieldSpellTicks > 0).
                targetAC = CombatSystem.calculateAC(targetPlayer, dexMod);
            } else {
                var targetMobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                targetAC = targetMobScores != null ? targetMobScores.getArmorClass() : 10 + target.getArmorValue();
            }

            isHit = rollResult.isCritSuccess() || (!rollResult.isCritFailure() && attackValue >= targetAC);

            if (!isHit && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PORTENT) && !data.getPortentRolls().isEmpty()) {
                int newRoll = data.checkAndApplyPortent(caster, rollResult.getFinalRoll() - rollResult.getAuraBonus() - rollResult.getInspirationBonus(), prof + mod + rollResult.getAuraBonus() + rollResult.getInspirationBonus(), targetAC, rollResult.isCritFailure());
                if (newRoll != -1) {
                    rollResult = rollResult.withPortentRoll(newRoll);
                    attackValue = newRoll + prof + mod;
                    isHit = true;
                }
            }

            isCritical = rollResult.isCritSuccess();

            // Sync attack roll to client for HUD rendering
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
            sb.append("Spell Attack [Ice Knife]: ");
            sb.append(rollResult.getFormattedRolls());
            sb.append(" + ").append(prof).append(" (Prof) + ").append(mod).append(" (").append(spellcastingStat.getDisplayName()).append(") = ").append(attackValue);
            sb.append(" vs AC ").append(targetAC).append(" -> ").append(isHit ? (isCritical ? "КРИТ!" : "Попадание!") : "Промах!");
            CombatLogManager.logAndSync(sb.toString(), caster);

            if (isHit) {
                // Glass impact sound
                caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.5f);

                int diceCount = isCritical ? 2 : 1;
                int piercingDmg = 0;
                for (int i = 0; i < diceCount; i++) {
                    piercingDmg += WeaponManager.roll(10);
                }

                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "PIERCING");
                target.getPersistentData().putString("SpellName", getName());
                target.getPersistentData().putBoolean("LastAttackWasCritical", isCritical);
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) piercingDmg);
            }
        }

        // Schedule cold explosion exactly 10 ticks (500ms) later
        final LivingEntity finalTarget = target;
        com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
            if (!caster.isAlive() || caster.isRemoved()) return;
            Vec3 finalExplosionCenter = finalTarget != null ? finalTarget.position() : explosionCenter;
                
                // Explode particles and sounds
                try {
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL,
                            finalExplosionCenter.x, finalExplosionCenter.y + 0.5, finalExplosionCenter.z,
                            45,
                            1.0, 0.5, 1.0,
                            0.15
                    );
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.CLOUD,
                            finalExplosionCenter.x, finalExplosionCenter.y + 0.5, finalExplosionCenter.z,
                            25,
                            0.7, 0.5, 0.7,
                            0.08
                    );
                    caster.level().playSound(null, finalExplosionCenter.x, finalExplosionCenter.y, finalExplosionCenter.z,
                            net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                            1.5f, 0.7f);
                    caster.level().playSound(null, finalExplosionCenter.x, finalExplosionCenter.y, finalExplosionCenter.z,
                            net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.PLAYERS,
                            0.8f, 1.4f);
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }

                // 2-block radius (6.0 feet / 2.0 blocks)
                net.minecraft.world.phys.AABB aabb = new net.minecraft.world.phys.AABB(
                        finalExplosionCenter.x - 2.0, finalExplosionCenter.y - 1.0, finalExplosionCenter.z - 2.0,
                        finalExplosionCenter.x + 2.0, finalExplosionCenter.y + 2.0, finalExplosionCenter.z + 2.0
                );
                List<LivingEntity> areaEntities = caster.level().getEntitiesOfClass(LivingEntity.class, aabb);

                AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
                int mod = data.getAbilityModifier(spellcastingStat);
                int prof = data.getProficiencyBonus();
                int dc = 8 + mod + prof;

                // Cold damage: 2d6 + 1d6 per upcast level above 1
                int diceCount = 2 + (castLevel - 1);
                int baseColdDmg = 0;
                for (int i = 0; i < diceCount; i++) {
                    baseColdDmg += WeaponManager.roll(6);
                }

                CombatLogManager.logAndSync("Spell Ice Knife (Explosion): Шаровой взрыв с центром в " + BlockPos.containing(finalExplosionCenter) + " (Спасбросок Ловкости СЛ " + dc + ", Урон " + diceCount + "d6 = " + baseColdDmg + ")", caster);

                for (LivingEntity entity : areaEntities) {
                    if (entity.position().distanceTo(finalExplosionCenter) <= 2.0) {
                        boolean saveSucceeded;
                        int saveRoll;
                        int saveValue;
                        int targetDexMod = 0;
                        int targetProfBonus = 0;
                        String rollFormatted = "";
                        boolean hasEvasion = false;

                        boolean hasEldritchStrikeDisadv = false;
                        if (caster instanceof ServerPlayer serverCaster) {
                            hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(entity, serverCaster);
                        }

                        if (entity instanceof ServerPlayer targetPlayer) {
                            if (hasEldritchStrikeDisadv) {
                                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                            }
                            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.DEXTERITY, DamageType.COLD, true, dc);
                            saveRoll = saveRollResult.getFinalRoll();
                            rollFormatted = saveRollResult.getFormattedRolls();
                            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
                            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

                            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                            if (targetData != null) {
                                targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE)) {
                                    targetProfBonus = targetData.getProficiencyBonus();
                                }
                                if (targetData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION)) {
                                    hasEvasion = true;
                                }
                            }
                            saveValue = saveRoll + targetDexMod + targetProfBonus;
                            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                            WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);
                        } else {
                            int r1 = WeaponManager.roll(20);
                            saveRoll = r1;
                            rollFormatted = String.valueOf(r1);
                            if (hasEldritchStrikeDisadv) {
                                int r2 = WeaponManager.roll(20);
                                saveRoll = Math.min(r1, r2);
                                rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
                            }
                            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
                            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

                            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(entity);
                            if (mobScores != null) {
                                targetDexMod = mobScores.getModifier(AbilityType.DEXTERITY);
                            }
                            saveValue = saveRoll + targetDexMod;
                            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                            saveSucceeded = com.dndmod.dndmod.weapon.WeaponManager.checkMobSave(entity, AbilityType.DEXTERITY, saveSucceeded);
                        }

                        int finalDmg;
                        if (hasEvasion) {
                            finalDmg = saveSucceeded ? 0 : (int) Math.ceil(baseColdDmg / 2.0);
                        } else {
                            finalDmg = saveSucceeded ? 0 : baseColdDmg;
                        }

                        CombatLogManager.logAndSync("  -> " + entity.getName().getString() + " (Ловкость: " + rollFormatted + " + " + targetDexMod + " + " + targetProfBonus + " = " + saveValue + ") -> " + (saveSucceeded ? "Успех! (0 урона)" : "Провал! (" + finalDmg + " урона холодом)"), caster);

                        if (finalDmg > 0) {
                            entity.getPersistentData().putBoolean("IsSpellDamage", true);
                            entity.getPersistentData().putString("SpellPrimaryDamageType", "COLD");
                            entity.getPersistentData().putString("SpellName", getName());
                            entity.getPersistentData().putBoolean("LastAttackWasCritical", false);
                            entity.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
                        }
                    }
                }
        });
    }
}

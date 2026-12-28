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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.block.Block;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

public class PolymorphSpell extends Spell {

    public PolymorphSpell() {
        super(
                "polymorph",
                "Превращение (Polymorph)",
                MagicSchool.TRANSMUTATION,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                true, // Material (but handled dynamically in canCast/consumeMaterials)
                ItemStack.EMPTY, 0,
                true, // Requires Concentration
                false, // Ritual
                false, // Not guaranteed hit (requires save)
                AbilityType.WISDOM,
                30.0, // 30 blocks
                null,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (player.isCreative()) return true;
        if (!super.canCast(player, data)) return false;

        if ("sheep".equals(player.getPersistentData().getString("ActiveWildShape"))) {
            player.displayClientMessage(Component.translatable("message.dndmod.sheep_restricted"), true);
            return false;
        }

        // If player has focus, they don't need wool. If not, they must have wool.
        if (hasSpellcastingFocus(player)) {
            return true;
        }

        // Check if player has any wool
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(net.minecraft.tags.ItemTags.WOOL)) {
                return true;
            }
        }
        
        // Scan layouts
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
        for (int layout = 0; layout <= 2; layout++) {
            if (layout == activeLayout) continue;
            String key = switch (layout) {
                case 1 -> "DndHotbarAction";
                case 2 -> "DndHotbarBonus";
                default -> "DndHotbarNormal";
            };
            if (tag.contains(key, 9)) {
                net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (!stackInLayout.isEmpty() && stackInLayout.is(net.minecraft.tags.ItemTags.WOOL)) {
                            return true;
                        }
                    }
                }
            }
        }

        player.displayClientMessage(Component.translatable("message.dndmod.missing_material", Component.translatable("item.minecraft.white_wool")), true);
        return false;
    }

    private static DyeColor getWoolColor(ItemStack stack) {
        if (stack.isEmpty()) return DyeColor.WHITE;
        String path = stack.getItem().builtInRegistryHolder().key().location().getPath();
        for (DyeColor color : DyeColor.values()) {
            if (path.startsWith(color.getName() + "_wool")) {
                return color;
            }
        }
        return DyeColor.WHITE;
    }

    private static DyeColor findAndConsumeWool(Player player) {
        if (player.isCreative()) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(net.minecraft.tags.ItemTags.WOOL)) {
                    return getWoolColor(stack);
                }
            }
            return DyeColor.WHITE;
        }

        // Scan inventory for wool
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(net.minecraft.tags.ItemTags.WOOL)) {
                DyeColor color = getWoolColor(stack);
                stack.shrink(1);
                return color;
            }
        }

        // Scan NBT layouts for wool
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
        for (int layout = 0; layout <= 2; layout++) {
            if (layout == activeLayout) continue;

            String key = switch (layout) {
                case 1 -> "DndHotbarAction";
                case 2 -> "DndHotbarBonus";
                default -> "DndHotbarNormal";
            };
            if (tag.contains(key, 9)) {
                net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (!stackInLayout.isEmpty() && stackInLayout.is(net.minecraft.tags.ItemTags.WOOL)) {
                            DyeColor color = getWoolColor(stackInLayout);
                            stackInLayout.shrink(1);
                            if (stackInLayout.isEmpty()) {
                                itemTag.remove("Item");
                            } else {
                                CompoundTag savedTag = (CompoundTag) stackInLayout.saveOptional(player.registryAccess());
                                itemTag.put("Item", savedTag);
                            }
                            tag.put(key, list);
                            return color;
                        }
                    }
                }
            }
        }

        return DyeColor.WHITE;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        LivingEntity target = targets.get(0);
        // ФИКС БАГА: Ранее PolymorphSpell блокировал применение Превращения на самого себя захардкоженным сообщением.
        // ПРИЧИНА СБОЯ: Запрет мешал реализации способности «Перевёртыш» (Школа Преобразования, 10 ур.) и добровольному самопревращению по правилам D&D 5e.
        boolean selfCast = (target == caster);

        if (!selfCast) {
            // Spell DC
            CharacterData casterData = CharacterCapability.getCharacterData(caster);
            int dc = 8;
            if (casterData != null) {
                int mod = casterData.getAbilityModifier(SpellRegistry.getSpellcastingAbility(casterData.getCharacterClass()));
                int prof = casterData.getProficiencyBonus();
                dc = 8 + mod + prof;
            }

            // Target rolls Wisdom saving throw
            boolean saveSucceeded = false;
            int saveValue = 0;
            int targetWisMod = 0;
            int targetProfBonus = 0;
            String rollFormatted = "";

            boolean hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, caster);
            boolean hasMagicalAmbushDisadv = com.dndmod.dndmod.character.ClassFeatureMechanicsManager.isHiddenForMagicalAmbush(caster, target);
            boolean hasDisadv = hasEldritchStrikeDisadv || hasMagicalAmbushDisadv;
            String ambushTag = hasMagicalAmbushDisadv ? " [Магическая засада]" : "";

            if (target instanceof ServerPlayer targetPlayer) {
                if (hasDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                        targetPlayer, AbilityType.WISDOM, DamageType.FORCE, true, dc
                );
                int saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                CharacterData tData = CharacterCapability.getCharacterData(targetPlayer);
                if (tData != null) {
                    targetWisMod = tData.getAbilityModifier(AbilityType.WISDOM);
                    if (tData.hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE)) {
                        targetProfBonus = tData.getProficiencyBonus();
                    }
                }
                saveValue = saveRoll + targetWisMod + targetProfBonus;
                saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);
            } else {
                int r1 = WeaponManager.roll(20);
                int saveRoll = r1;
                rollFormatted = String.valueOf(r1);
                if (hasDisadv) {
                    int r2 = WeaponManager.roll(20);
                    saveRoll = Math.min(r1, r2);
                    rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
                }
                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                if (mobScores != null) {
                    targetWisMod = mobScores.getModifier(AbilityType.WISDOM);
                }
                saveValue = saveRoll + targetWisMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                saveSucceeded = WeaponManager.checkMobSave(target, AbilityType.WISDOM, saveSucceeded);
            }

            String saveBreakdown = rollFormatted + " + " + targetWisMod + " (Wis) + " + targetProfBonus + " (Prof) = " + saveValue;

            if (saveSucceeded) {
                String resultMsg = "Превращение: " + target.getName().getString() +
                        " преуспел в спасброске Мудрости (" + saveBreakdown + " vs СЛ " + dc + "). Заклинание не подействовало." + ambushTag;
                CombatLogManager.logAndSync(resultMsg, caster);
                return;
            }

            String resultMsg = "Превращение: " + target.getName().getString() +
                    " провалил спасбросок Мудрости (" + saveBreakdown + " vs СЛ " + dc + ") и превратился в овцу!" + ambushTag;
            CombatLogManager.logAndSync(resultMsg, caster);
        } else {
            CombatLogManager.logAndSync(
                    "Превращение: " + caster.getName().getString() + " добровольно превратился в овцу!",
                    caster);
        }

        // Consume material and get color
        // ФИКС БАГА: Превращение расходовало шерсть из инвентаря даже при наличии заклинательной фокусировки.
        // ПРИЧИНА СБОЯ: canCast проверял hasSpellcastingFocus(caster), а cast() безусловно вызывал findAndConsumeWool(caster).
        DyeColor color = hasSpellcastingFocus(caster) ? DyeColor.WHITE : findAndConsumeWool(caster);

        // Apply Polymorph
        if (target instanceof ServerPlayer targetPlayer) {
            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                // Apply "sheep" shape
                com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo sheepForm = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm("sheep");
                if (sheepForm != null) {
                    com.dndmod.dndmod.event.WildShapeManager.applyWildShape(targetPlayer, targetData, sheepForm);
                    
                    // Store color and caster details
                    targetPlayer.getPersistentData().putInt("PolymorphColor", color.getId());
                    targetPlayer.getPersistentData().putUUID("PolymorphCaster", caster.getUUID());
                    
                    // Sync
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(targetPlayer, new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                            targetPlayer.getId(),
                            "sheep",
                            sheepForm.maxHp(),
                            sheepForm.maxHp(),
                            color.getId(),
                            0
                    ));
                }
            }
        } else {
            // Target is a mob: save its NBT and replace it with a sheep
            CompoundTag mobNbt = new CompoundTag();
            target.saveWithoutId(mobNbt);

            // Fetch original stats
            int intel = 2;
            int wis = 10;
            int cha = 5;
            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                intel = mobScores.getFinalScore(AbilityType.INTELLIGENCE);
                wis = mobScores.getFinalScore(AbilityType.WISDOM);
                cha = mobScores.getFinalScore(AbilityType.CHARISMA);
            }

            // Create Sheep
            Sheep sheep = net.minecraft.world.entity.EntityType.SHEEP.create(target.level());
            if (sheep != null) {
                sheep.setPos(target.getX(), target.getY(), target.getZ());
                sheep.setXRot(target.getXRot());
                sheep.setYRot(target.getYRot());
                sheep.yHeadRot = target.yHeadRot;
                sheep.yBodyRot = target.yBodyRot;
                sheep.setDeltaMovement(target.getDeltaMovement());
                
                // Store original NBT and attributes on sheep
                sheep.getPersistentData().put("PolymorphedMobNbt", mobNbt);
                sheep.getPersistentData().putString("PolymorphedMobType", target.getType().builtInRegistryHolder().key().location().toString());
                sheep.getPersistentData().putInt("PolymorphedIntel", intel);
                sheep.getPersistentData().putInt("PolymorphedWis", wis);
                sheep.getPersistentData().putInt("PolymorphedCha", cha);
                sheep.getPersistentData().putUUID("PolymorphedCasterUuid", caster.getUUID());
                
                // Set sheep color
                sheep.setColor(color);
                
                // Remove original and add sheep
                target.level().addFreshEntity(sheep);
                target.discard();

                // Store target on caster NBT
                caster.getPersistentData().putString("PolymorphTarget", sheep.getUUID().toString());
            }
        }

        // Store target on caster NBT (for players, we also store target UUID)
        if (target instanceof ServerPlayer targetPlayer) {
            caster.getPersistentData().putString("PolymorphTarget", targetPlayer.getUUID().toString());
        }

        caster.getPersistentData().putInt("PolymorphDuration", 72000); // 1 hour = 72000 ticks
        SpellRegistry.startConcentration(caster, this);
    }

    public static void revertPolymorph(LivingEntity target) {
        if (target == null) return;
        CompoundTag tag = target.getPersistentData();
        if (target instanceof ServerPlayer player) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null) {
                com.dndmod.dndmod.event.WildShapeManager.revertWildShape(player, data);
            }
            tag.remove("PolymorphCaster");
        } else if (target instanceof Sheep sheep) {
            revertSheepMob(sheep, 0.0f, null);
        }
    }

    public static void revertSheepMob(Sheep sheep, float excessDmg, net.minecraft.world.damagesource.DamageSource source) {
        if (sheep.level().isClientSide()) return;
        CompoundTag tag = sheep.getPersistentData();
        if (tag.contains("PolymorphedMobNbt")) {
            CompoundTag mobNbt = tag.getCompound("PolymorphedMobNbt");
            String mobTypeStr = tag.getString("PolymorphedMobType");
            net.minecraft.world.entity.EntityType<?> type = net.minecraft.world.entity.EntityType.byString(mobTypeStr).orElse(null);
            if (type != null) {
                net.minecraft.world.entity.Entity entity = type.create(sheep.level());
                if (entity instanceof LivingEntity mob) {
                    mob.load(mobNbt);
                    mob.setPos(sheep.getX(), sheep.getY(), sheep.getZ());
                    mob.setXRot(sheep.getXRot());
                    mob.setYRot(sheep.getYRot());
                    mob.yHeadRot = sheep.yHeadRot;
                    mob.yBodyRot = sheep.yBodyRot;
                    mob.setDeltaMovement(sheep.getDeltaMovement());
                    
                    tag.remove("PolymorphedCasterUuid");
                    tag.remove("PolymorphedMobNbt");

                    sheep.level().addFreshEntity(mob);
                    
                    if (excessDmg > 0.0f && source != null) {
                        mob.hurt(source, excessDmg);
                    }
                    
                    sheep.discard();
                }
            }
        }
    }
}

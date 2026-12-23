package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class IceStormSpell extends Spell {

    public IceStormSpell() {
        super(
                "ice_storm",
                "Град (Ice Storm)",
                MagicSchool.EVOCATION,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                false, // Material (custom checked in canCast/consumeMaterials)
                new ItemStack(Items.WATER_BUCKET), 0, // default display
                false, // Concentration
                false, // Ritual
                false, // Guaranteed hit (targets make saving throw)
                AbilityType.DEXTERITY, // Saving throw
                450.0, // 450 feet = 150 blocks range
                DamageType.COLD,
                Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.SORCERER, CharacterClass.CLERIC, CharacterClass.PALADIN)
        );
    }

    private boolean isIceStormMaterial(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || isWaterBottle(stack);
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
        return null;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.CYLINDER; }
    @Override
    public double getAoESizeFeet() { return 30.0; } // Radius 10 blocks = 30 feet
    @Override
    public double getAoEHeightFeet() { return 60.0; } // Height 20 blocks = 60 feet

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) return false;

        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.CLERIC) {
            if (!com.dndmod.dndmod.character.SubclassIdentifiers.TEMPEST_DOMAIN.equals(data.getCharacterSubclass())) return false;
        } else if (cls == CharacterClass.PALADIN) {
            if (!com.dndmod.dndmod.character.SubclassIdentifiers.OATH_OF_ANCIENTS.equals(data.getCharacterSubclass())) return false;
        } else if (!Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.SORCERER).contains(cls)) {
            return false;
        }

        // Check spellcasting focus
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return true;
        }

        if (!hasMaterial(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.ice_storm_no_water"), true);
            return false;
        }

        return true;
    }

    private boolean hasMaterial(Player player) {
        // 1. Check active inventory
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isIceStormMaterial(stack)) {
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
                        if (!stack.isEmpty() && isIceStormMaterial(stack)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void consumeMaterials(Player player) {
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return;
        }

        // Find and consume from active inventory first
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isIceStormMaterial(stack)) {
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
                        if (!stack.isEmpty() && isIceStormMaterial(stack)) {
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
                                java.util.List<ItemStack> layout0Items = new java.util.ArrayList<>();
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
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        Vec3 origin;
        if (targetBlockPos != null) {
            origin = Vec3.atCenterOf(targetBlockPos);
        } else if (!targets.isEmpty()) {
            origin = targets.get(0).position();
        } else {
            double maxDist = getSpellRange(caster, this);
            origin = caster.getEyePosition().add(caster.getLookAngle().scale(maxDist));
        }

        // Spawn visual ice storm particles and sounds
        try {
            for (int i = 0; i < 80; i++) {
                double rx = origin.x + (caster.getRandom().nextDouble() - 0.5) * 20.0;
                double rz = origin.z + (caster.getRandom().nextDouble() - 0.5) * 20.0;
                double ry = origin.y + caster.getRandom().nextDouble() * 20.0;
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL,
                        rx, ry, rz,
                        1,
                        0.1, 0.1, 0.1,
                        0.0
                );
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.CLOUD,
                        rx, ry, rz,
                        1,
                        0.2, 0.2, 0.2,
                        0.02
                );
            }
            caster.level().playSound(null, origin.x, origin.y, origin.z,
                    net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                    2.0f, 0.5f);
            caster.level().playSound(null, origin.x, origin.y, origin.z,
                    net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                    0.7f, 1.5f);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, caster.getLookAngle());

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        // Bludgeoning damage: 2d8 base + 1d8 per level above 4
        int bludgeoningDice = 2 + Math.max(0, castLevel - 4);
        int baseBludgeoning = 0;
        for (int i = 0; i < bludgeoningDice; i++) {
            baseBludgeoning += WeaponManager.roll(8);
        }

        // Cold damage: 4d6 base
        int baseCold = 0;
        for (int i = 0; i < 4; i++) {
            baseCold += WeaponManager.roll(6);
        }
        baseCold = Spell.modifyDamageWithEmpoweredEvocation(caster, this, baseCold);

        CombatLogManager.logAndSync("Spell Ice Storm: Ледяной шторм в точке " + (targetBlockPos != null ? targetBlockPos.toShortString() : "неизвестно") + 
            " (Спасбросок Ловкости СЛ " + dc + ", Дробящий урон " + bludgeoningDice + "d8 = " + baseBludgeoning + 
            ", Урон холодом 4d6 = " + baseCold + ")", caster);

        java.util.Map<LivingEntity, Integer> coldDamageToApply = new java.util.HashMap<>();

        for (LivingEntity target : aoeTargets) {
            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetDexMod = 0;
            int targetProfBonus = 0;
            String rollFormatted = "";
            boolean hasEvasion = false;

            boolean hasEldritchStrikeDisadv = false;
            if (caster instanceof ServerPlayer serverCaster) {
                hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, serverCaster);
            }

            if (target instanceof Player targetPlayer) {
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

                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                if (mobScores != null) {
                    targetDexMod = mobScores.getModifier(AbilityType.DEXTERITY);
                }
                saveValue = saveRoll + targetDexMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                saveSucceeded = com.dndmod.dndmod.weapon.WeaponManager.checkMobSave(target, AbilityType.DEXTERITY, saveSucceeded);
            }

            boolean isSculpted = Spell.shouldSculpt(target, caster);
            if (isSculpted) {
                saveSucceeded = true;
            }

            int finalBludgeoning;
            int finalCold;
            if (isSculpted) {
                finalBludgeoning = 0;
                finalCold = 0;
            } else if (hasEvasion) {
                finalBludgeoning = saveSucceeded ? 0 : (int) Math.ceil(baseBludgeoning / 2.0);
                finalCold = saveSucceeded ? 0 : (int) Math.ceil(baseCold / 2.0);
            } else {
                finalBludgeoning = saveSucceeded ? (int) Math.ceil(baseBludgeoning / 2.0) : baseBludgeoning;
                finalCold = saveSucceeded ? (int) Math.ceil(baseCold / 2.0) : baseCold;
            }

            String saveResultText;
            if (isSculpted) {
                saveResultText = "Авто-успех (0 урона из-за Построения заклинаний)";
            } else if (hasEvasion) {
                saveResultText = saveSucceeded ? "Успех (0 урона из-за Увёртливости)" : "Провал (половина урона из-за Увёртливости)";
            } else {
                saveResultText = saveSucceeded ? "Успех (половина урона)" : "Провал (полный урон)";
            }

            String saveLog = "Спасбросок [" + target.getName().getString() + "]: " + rollFormatted + 
                    " + " + targetDexMod + " (Dex) + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " + saveResultText + 
                    " (Дробящий: " + finalBludgeoning + ", Холод: " + finalCold + ")";
            CombatLogManager.logAndSync(saveLog, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(saveLog, targetPlayer);
            }

            if (finalBludgeoning > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "BLUDGEONING");
                target.getPersistentData().putString("SpellName", getName());
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalBludgeoning);
            }

            if (finalCold > 0) {
                coldDamageToApply.put(target, finalCold);
            }
        }

        // Schedule cold damage phase exactly 10 ticks (500ms) later
        if (!coldDamageToApply.isEmpty()) {
            com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                if (!caster.isAlive() || caster.isRemoved()) return;
                for (java.util.Map.Entry<LivingEntity, Integer> entry : coldDamageToApply.entrySet()) {
                    LivingEntity target = entry.getKey();
                    int coldDmg = entry.getValue();
                    if (target != null && target.isAlive() && !target.isRemoved()) {
                        try {
                            caster.serverLevel().sendParticles(
                                    net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL,
                                    target.getX(), target.getY() + 1.0, target.getZ(),
                                    15,
                                    0.3, 0.5, 0.3,
                                    0.1
                            );
                        } catch (Exception e) {}

                        target.getPersistentData().putBoolean("IsSpellDamage", true);
                        target.getPersistentData().putString("SpellPrimaryDamageType", "COLD");
                        target.getPersistentData().putString("SpellName", getName());
                        target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) coldDmg);
                    }
                }
            });
        }

        // Place ice barriers on top of solid blocks within radius for 12 seconds (240 ticks)
        int radius = 10; // 30 feet radius
        BlockPos center = BlockPos.containing(origin);
        net.minecraft.server.level.ServerLevel level = caster.serverLevel();
        List<BlockPos> placedIce = new ArrayList<>();
        
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    for (int y = center.getY() - 8; y <= center.getY() + 12; y++) {
                        BlockPos belowPos = new BlockPos(x, y - 1, z);
                        BlockPos pos = new BlockPos(x, y, z);
                        net.minecraft.world.level.block.state.BlockState belowState = level.getBlockState(belowPos);
                        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
                        
                        if (belowState.isFaceSturdy(level, belowPos, net.minecraft.core.Direction.UP) && 
                            (state.isAir() || state.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS) || 
                             state.is(net.minecraft.world.level.block.Blocks.TALL_GRASS) || 
                             state.is(net.minecraft.world.level.block.Blocks.FERN) || 
                             state.is(net.minecraft.world.level.block.Blocks.LARGE_FERN) || 
                             state.is(net.minecraft.world.level.block.Blocks.SNOW) || 
                             !state.getFluidState().isEmpty())) {
                             
                            level.setBlockAndUpdate(pos, com.dndmod.dndmod.block.ModBlocks.ICE_BARRIER.get().defaultBlockState());
                            placedIce.add(pos.immutable());
                        }
                    }
                }
            }
        }

        if (!placedIce.isEmpty()) {
            final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimKey = level.dimension();
            final net.minecraft.server.MinecraftServer server = level.getServer();
            com.dndmod.dndmod.util.ServerTickScheduler.schedule(240, () -> {
                net.minecraft.server.level.ServerLevel targetLevel = server.getLevel(dimKey);
                if (targetLevel == null) return;
                for (BlockPos pos : placedIce) {
                    if (!targetLevel.isLoaded(pos)) continue;
                    net.minecraft.world.level.block.state.BlockState currentState = targetLevel.getBlockState(pos);
                    if (currentState.is(com.dndmod.dndmod.block.ModBlocks.ICE_BARRIER.get())) {
                        targetLevel.setBlock(pos, currentState.setValue(com.dndmod.dndmod.block.IceBarrierBlock.SHRINKING, true), 3);
                        targetLevel.scheduleTick(pos, com.dndmod.dndmod.block.ModBlocks.ICE_BARRIER.get(), 2);
                    }
                }
            });
        }
    }
}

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class LightningBoltSpell extends Spell {

    public LightningBoltSpell() {
        super(
                "lightning_bolt",
                "Молния (Lightning Bolt)",
                MagicSchool.EVOCATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                true, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets make saving throw)
                AbilityType.DEXTERITY, // Saving throw
                150.0, // 150 feet = 50 blocks
                DamageType.LIGHTNING,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) return false;

        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.DRUID) {
            if (!com.dndmod.dndmod.character.SubclassIdentifiers.CIRCLE_OF_LAND.equals(data.getCharacterSubclass())) return false;
        } else if (!getAllowedClasses().contains(cls)) {
            return false;
        }

        // Check spellcasting focus
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return true;
        }

        // Count wool and rod materials
        boolean hasWool = hasWoolItem(player);
        boolean hasRod = hasRodItem(player);

        if (!hasWool) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.lightning_bolt_no_wool"), true);
            return false;
        }
        if (!hasRod) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.lightning_bolt_no_rod"), true);
            return false;
        }

        return true;
    }

    @Override
    public void consumeMaterials(Player player) {
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return;
        }

        // Consume 1 wool
        boolean removedWool = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (!invStack.isEmpty() && isWoolItem(invStack.getItem())) {
                invStack.shrink(1);
                removedWool = true;
                break;
            }
        }
        if (!removedWool) {
            net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
            for (int layout = 0; layout <= 2; layout++) {
                if (removedWool) break;
                if (layout == activeLayout) continue;
                String key = switch (layout) {
                    case 1 -> "DndHotbarAction";
                    case 2 -> "DndHotbarBonus";
                    default -> "DndHotbarNormal";
                };
                if (tag.contains(key, 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                    for (int i = 0; i < list.size(); i++) {
                        net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                        if (itemTag.contains("Item", 10)) {
                            net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                            ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                            if (!stackInLayout.isEmpty() && isWoolItem(stackInLayout.getItem())) {
                                stackInLayout.shrink(1);
                                // ФИКС БАГА: list.remove(i) сдвигал индексы слотов макета хотбара при расходе материала.
                                // ПРИЧИНА СБОЯ: Хотбар хранит слоты по полям "Slot", удаление элемента ломает привязку; нужно удалять только "Item".
                                if (stackInLayout.isEmpty()) {
                                    itemTag.remove("Item");
                                } else {
                                    itemTag.put("Item", stackInLayout.save(player.registryAccess()));
                                }
                                tag.put(key, list);
                                removedWool = true;
                                break;
                            }
                        }
                    }
                }
            }
        }

        // Consume 1 rod
        boolean removedRod = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (!invStack.isEmpty() && isRodItem(invStack.getItem())) {
                invStack.shrink(1);
                removedRod = true;
                break;
            }
        }
        if (!removedRod) {
            net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
            for (int layout = 0; layout <= 2; layout++) {
                if (removedRod) break;
                if (layout == activeLayout) continue;
                String key = switch (layout) {
                    case 1 -> "DndHotbarAction";
                    case 2 -> "DndHotbarBonus";
                    default -> "DndHotbarNormal";
                };
                if (tag.contains(key, 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                    for (int i = 0; i < list.size(); i++) {
                        net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                        if (itemTag.contains("Item", 10)) {
                            net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                            ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                            if (!stackInLayout.isEmpty() && isRodItem(stackInLayout.getItem())) {
                                stackInLayout.shrink(1);
                                // ФИКС БАГА: list.remove(i) сдвигал индексы слотов макета хотбара при расходе материала.
                                // ПРИЧИНА СБОЯ: Хотбар хранит слоты по полям "Slot", удаление элемента ломает привязку; нужно удалять только "Item".
                                if (stackInLayout.isEmpty()) {
                                    itemTag.remove("Item");
                                } else {
                                    itemTag.put("Item", stackInLayout.save(player.registryAccess()));
                                }
                                tag.put(key, list);
                                removedRod = true;
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isWoolItem(net.minecraft.world.item.Item item) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        return id.endsWith("_wool") || id.equals("wool");
    }

    private boolean isRodItem(net.minecraft.world.item.Item item) {
        return item == net.minecraft.world.item.Items.BREEZE_ROD || item == net.minecraft.world.item.Items.BLAZE_ROD;
    }

    private boolean hasWoolItem(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (!invStack.isEmpty() && isWoolItem(invStack.getItem())) {
                return true;
            }
        }
        net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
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
                    net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (!stackInLayout.isEmpty() && isWoolItem(stackInLayout.getItem())) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private boolean hasRodItem(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (!invStack.isEmpty() && isRodItem(invStack.getItem())) {
                return true;
            }
        }
        net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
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
                    net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (!stackInLayout.isEmpty() && isRodItem(stackInLayout.getItem())) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        // Play thunder sounds
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                1.5f, 0.9f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);

        Vec3 origin = caster.getEyePosition().subtract(0, 0.2, 0);
        Vec3 direction = caster.getLookAngle();

        // 50 blocks length, 2 blocks width, 2 blocks height directed line box
        Set<BlockPos> affectedBlocks = AoEGeometryHelper.calculateLine(caster.level(), origin, direction, 50.0, 2.0, 2.0);

        // Spawn visual spark particles along the line
        try {
            double length = 50.0;
            Vec3 endPos = origin.add(direction.scale(length));
            int steps = (int) (length * 3);
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                Vec3 point = origin.lerp(endPos, t);
                double rx = (caster.getRandom().nextDouble() - 0.5) * 0.4;
                double ry = (caster.getRandom().nextDouble() - 0.5) * 0.4;
                double rz = (caster.getRandom().nextDouble() - 0.5) * 0.4;

                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                        point.x + rx, point.y + ry, point.z + rz,
                        1,
                        0.0, 0.0, 0.0,
                        0.0
                );
            }
            // Spawn a flash at the start
            caster.serverLevel().sendParticles(
                    net.minecraft.core.particles.ParticleTypes.FLASH,
                    origin.x, origin.y, origin.z,
                    2,
                    0.1, 0.1, 0.1,
                    0.0
            );
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }


        // Find affected entities in the line
        List<LivingEntity> areaEntities = AoEGeometryHelper.findAffectedEntities(caster.level(), affectedBlocks, caster);

        // Target save DC: 8 + Spellcasting Mod + Prof
        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        int diceCount = 8 + (castLevel - 3);
        boolean hasDestructiveWrath = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DESTRUCTIVE_WRATH);
        boolean useDestructiveWrath = hasDestructiveWrath && data.getClassResourceCharges() > 0;
        if (useDestructiveWrath) {
            data.setClassResourceCharges(data.getClassResourceCharges() - 1);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster,
                    com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
            CombatLogManager.logAndSync("Разрушительный гнев: Автоматически потрачен заряд Божественного канала. Урон заклинания максимизирован (электричество).", caster);
        }

        CombatLogManager.logAndSync("Spell [Lightning Bolt]: Линия молнии в точке (" 
                + (int) origin.x + ", " + (int) origin.y + ", " + (int) origin.z + ")", caster);

        for (LivingEntity entity : areaEntities) {
            int saveRoll = 0;
            String rollFormatted = "";
            int targetDexMod = 0;
            int targetProfBonus = 0;
            int saveValue = 0;
            boolean saveSucceeded = false;

            boolean hasEldritchStrikeDisadv = false;
            if (caster instanceof ServerPlayer serverCaster) {
                hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(entity, serverCaster);
            }

            if (entity instanceof ServerPlayer targetPlayer) {
                if (hasEldritchStrikeDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                int auraBonus = WeaponManager.getAuraOfProtectionBonus(targetPlayer);
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.DEXTERITY, DamageType.LIGHTNING, true, dc);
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

            boolean isSculpted = Spell.shouldSculpt(entity, caster);
            if (isSculpted) {
                saveSucceeded = true;
            }

            // Roll damage: 8d6 base (+ 1d6 per level above 3rd)
            int dmg = 0;
            if (isSculpted) {
                dmg = 0;
            } else if (useDestructiveWrath) {
                dmg = diceCount * 6;
            } else {
                for (int k = 0; k < diceCount; k++) {
                    dmg += WeaponManager.roll(6);
                }
            }
            if (!isSculpted) {
                dmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, dmg);
            }

            if (!isSculpted && saveSucceeded) {
                dmg = (int) Math.ceil(dmg / 2.0); // take half damage (rounded up)
            }

            // Play hit sounds and particles
            entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.PLAYERS,
                    0.8f, 1.3f);
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                        entity.getX(), entity.getEyeY(), entity.getZ(),
                        8,
                        0.2, 0.2, 0.2,
                        0.1
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            entity.invulnerableTime = 0;
            entity.getPersistentData().putBoolean("IsSpellDamage", true);
            entity.getPersistentData().putString("SpellPrimaryDamageType", "LIGHTNING");
            entity.getPersistentData().putString("SpellName", getName());
            entity.getPersistentData().putBoolean("LastAttackWasCritical", false);
            if (dmg > 0) {
                entity.hurt(caster.damageSources().indirectMagic(caster, caster), (float) dmg);
            }

            String saveResultText;
            if (isSculpted) {
                saveResultText = "Авто-успех (0 урона из-за Построения заклинаний)";
            } else {
                saveResultText = saveSucceeded ? "Успех (половина урона: " + dmg + ")" : "Провал (полный урон: " + dmg + ")";
            }
            String saveLog = "Спасбросок [" + entity.getName().getString() + "]: " + rollFormatted + 
                    " + " + targetDexMod + " (Dex)" + (targetProfBonus > 0 ? " + " + targetProfBonus + " (Prof)" : "") + " = " + saveValue + " vs СЛ " + dc + " -> " + saveResultText;
            CombatLogManager.logAndSync(saveLog, caster);
            if (entity instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(saveLog, targetPlayer);
            }
        }
    }
}

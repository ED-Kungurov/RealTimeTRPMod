package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class MoonbeamSpell extends Spell {
    public MoonbeamSpell() {
        super(
                "moonbeam",
                "Лунный луч (Moonbeam)",
                MagicSchool.EVOCATION,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.MELON_SEEDS), 1, // watermelon seeds
                true, // Concentration
                false, // Ritual
                true, // Target-specific validation in cast (uses BlockPos)
                null,
                180.0, // Range = 180 feet (60 blocks)
                null,
                Set.of(CharacterClass.DRUID)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.CYLINDER; }
    @Override
    public double getAoESizeFeet() { return 10.0; } // Radius 2 blocks = 10 feet
    @Override
    public double getAoEHeightFeet() { return 100.0; } // Height 20 blocks = 100 feet

    public static void placeLightBlocks(net.minecraft.world.level.Level level, Vec3 center, CompoundTag casterNbt) {
        removeLightBlocks(level, casterNbt);
        
        double radiusBlocks = 2.0;
        double heightBlocks = 20.0;
        Set<BlockPos> affected = AoEGeometryHelper.calculateCylinder(level, center, radiusBlocks, heightBlocks);
        ListTag list = new ListTag();
        net.minecraft.world.level.block.state.BlockState lightState = net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 10);
        
        for (BlockPos pos : affected) {
            if (level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()) {
                level.setBlockAndUpdate(pos, lightState);
                
                CompoundTag posTag = new CompoundTag();
                posTag.putInt("x", pos.getX());
                posTag.putInt("y", pos.getY());
                posTag.putInt("z", pos.getZ());
                posTag.putString("dim", level.dimension().location().toString());
                list.add(posTag);
            }
        }
        casterNbt.put("MoonbeamLightPositions", list);
    }

    public static void removeLightBlocks(net.minecraft.world.level.Level level, CompoundTag casterNbt) {
        if (casterNbt.contains("MoonbeamLightPositions", 9)) {
            ListTag list = casterNbt.getList("MoonbeamLightPositions", 10);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag posTag = list.getCompound(i);
                int x = posTag.getInt("x");
                int y = posTag.getInt("y");
                int z = posTag.getInt("z");
                String dim = posTag.getString("dim");
                BlockPos pos = new BlockPos(x, y, z);
                if (level.dimension().location().toString().equals(dim)) {
                    if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
            }
            casterNbt.remove("MoonbeamLightPositions");
        }
    }

    public static void startFadingLightBlocks(net.minecraft.world.level.Level level, CompoundTag casterNbt) {
        if (casterNbt.contains("MoonbeamLightPositions", 9)) {
            ListTag list = casterNbt.getList("MoonbeamLightPositions", 10);
            ListTag fadingList = casterNbt.getList("FadingMoonbeamLights", 10);
            if (fadingList.isEmpty()) {
                fadingList = new ListTag();
            }
            for (int i = 0; i < list.size(); i++) {
                CompoundTag posTag = list.getCompound(i).copy();
                posTag.putInt("level", 10); // Start fade at level 10
                posTag.putInt("tick", 0);
                fadingList.add(posTag);
            }
            casterNbt.put("FadingMoonbeamLights", fadingList);
            casterNbt.remove("MoonbeamLightPositions");
        }
    }

    public static LivingEntity findNearestMoonbeamTarget(net.minecraft.world.level.Level level, Vec3 currentCenter, double maxDist) {
        LivingEntity nearest = null;
        double nearestDistSq = maxDist * maxDist;
        AABB searchBox = new AABB(currentCenter.x - maxDist, currentCenter.y - maxDist, currentCenter.z - maxDist,
                                  currentCenter.x + maxDist, currentCenter.y + maxDist, currentCenter.z + maxDist);
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (!le.isAlive() || le instanceof net.minecraft.world.entity.player.Player) continue;
            
            boolean eligible = false;
            if (le instanceof net.minecraft.world.entity.monster.Monster) {
                eligible = true;
            } else if (le instanceof net.minecraft.world.entity.Mob mob) {
                LivingEntity target = mob.getTarget();
                if (target != null) {
                    if (target instanceof net.minecraft.world.entity.player.Player) {
                        eligible = true;
                    } else if (target instanceof net.minecraft.world.entity.animal.Animal || target instanceof net.minecraft.world.entity.npc.Villager) {
                        eligible = true;
                    }
                }
            }
            
            if (eligible) {
                double distSq = le.distanceToSqr(currentCenter.x, currentCenter.y, currentCenter.z);
                if (distSq < nearestDistSq) {
                    nearestDistSq = distSq;
                    nearest = le;
                }
            }
        }
        return nearest;
    }

    public static void applyDamage(ServerPlayer caster, Vec3 center, int castLevel) {
        net.minecraft.world.level.Level level = caster.level();
        double radiusBlocks = 2.0;
        double heightBlocks = 20.0;
        Set<BlockPos> affected = AoEGeometryHelper.calculateCylinder(level, center, radiusBlocks, heightBlocks);
        List<LivingEntity> entities = AoEGeometryHelper.findAffectedEntities(level, affected, null);
        
        long gameTime = level.getGameTime();
        
        com.dndmod.dndmod.character.CharacterData casterData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        int dc = 8;
        if (casterData != null) {
            com.dndmod.dndmod.character.AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(casterData.getCharacterClass());
            int spellcastingMod = casterData.getAbilityModifier(spellcastingStat);
            int prof = casterData.getProficiencyBonus();
            dc = 8 + spellcastingMod + prof;
        }

        for (LivingEntity le : entities) {
            long lastCheck = le.getPersistentData().getLong("MoonbeamLastCheck");
            if (gameTime - lastCheck >= 120) {
                le.getPersistentData().putLong("MoonbeamLastCheck", gameTime);
                
                boolean saveSucceeded;
                int saveRoll;
                int saveValue;
                int targetConMod = 0;
                int targetProfBonus = 0;
                String rollFormatted;

                if (le instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                    com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager.rollSavingThrow(targetPlayer, com.dndmod.dndmod.character.AbilityType.CONSTITUTION, null, true, dc);
                    saveRoll = saveRollResult.getFinalRoll();
                    rollFormatted = saveRollResult.getFormattedRolls();
                    com.dndmod.dndmod.character.CharacterData targetData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData != null) {
                        targetConMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION);
                        if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE)) {
                            targetProfBonus = targetData.getProficiencyBonus();
                        }
                    }
                    saveValue = saveRoll + targetConMod + targetProfBonus;
                    saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                } else {
                    saveRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                    rollFormatted = String.valueOf(saveRoll);
                    if (saveRoll == 20) rollFormatted += " (Критический успех!)";
                    else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

                    com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(le);
                    if (mobScores != null) {
                        targetConMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION);
                    }
                    saveValue = saveRoll + targetConMod;
                    saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                }

                int diceCount = 2 + (castLevel - 2);
                int dmg = 0;
                for (int i = 0; i < diceCount; i++) {
                    dmg += WeaponManager.roll(10);
                }

                int finalDmg = saveSucceeded ? (dmg / 2) : dmg;

                if (finalDmg > 0) {
                    le.getPersistentData().putBoolean("IsSpellDamage", true);
                    le.getPersistentData().putString("SpellPrimaryDamageType", "RADIANT");
                    le.getPersistentData().putString("SpellName", "moonbeam");
                    le.getPersistentData().putBoolean("LastAttackWasCritical", false);
                    le.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
                }

                String msg;
                if (saveSucceeded) {
                    msg = String.format("Spell [Moonbeam]: %s преуспел в спасброске Телосложения (%s + %d + %d = %d vs СЛ %d) -> получил %d урона излучением (половина).",
                            le.getName().getString(), rollFormatted, targetConMod, targetProfBonus, saveValue, dc, finalDmg);
                } else {
                    msg = String.format("Spell [Moonbeam]: %s провалил спасбросок Телосложения (%s + %d + %d = %d vs СЛ %d) -> получил %d урона излучением.",
                            le.getName().getString(), rollFormatted, targetConMod, targetProfBonus, saveValue, dc, finalDmg);
                }
                CombatLogManager.logAndSync(msg, caster);
                if (le instanceof ServerPlayer targetPlayer) {
                    CombatLogManager.logAndSync(msg, targetPlayer);
                }

            }
        }
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        BlockPos pos = targetBlockPos;
        if (pos == null) {
            pos = caster.blockPosition();
        }

        CompoundTag nbt = caster.getPersistentData();
        boolean isConcentrating = "moonbeam".equals(nbt.getString("ActiveConcentrationSpell"));

        if (caster.isShiftKeyDown() || !isConcentrating) {
            SpellRegistry.terminateConcentration(caster);
            SpellRegistry.startConcentration(caster, this);
            
            nbt.putString("ActiveConcentrationSpell", "moonbeam");
            nbt.putInt("MoonbeamDuration", 1200); // 1 minute (1200 ticks)
            nbt.putInt("MoonbeamLevel", castLevel);

            nbt.putDouble("MoonbeamX", pos.getX() + 0.5);
            nbt.putDouble("MoonbeamY", pos.getY());
            nbt.putDouble("MoonbeamZ", pos.getZ() + 0.5);

            nbt.putDouble("MoonbeamTargetX", pos.getX() + 0.5);
            nbt.putDouble("MoonbeamTargetY", pos.getY());
            nbt.putDouble("MoonbeamTargetZ", pos.getZ() + 0.5);

            nbt.putInt("MoonbeamLastX", pos.getX());
            nbt.putInt("MoonbeamLastY", pos.getY());
            nbt.putInt("MoonbeamLastZ", pos.getZ());

            placeLightBlocks(caster.level(), new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), nbt);

            caster.level().playSound(null, pos, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.2f);

            applyDamage(caster, new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), castLevel);
            
            SpellRegistry.syncConcentration(caster);
        } else {
            double curX = nbt.getDouble("MoonbeamX");
            double curY = nbt.getDouble("MoonbeamY");
            double curZ = nbt.getDouble("MoonbeamZ");
            Vec3 currentCenter = new Vec3(curX, curY, curZ);

            LivingEntity nearestTarget = findNearestMoonbeamTarget(caster.level(), currentCenter, 200.0);
            if (nearestTarget != null) {
                Vec3 targetPos = nearestTarget.position();
                double distance = targetPos.distanceTo(currentCenter);
                
                Vec3 newTargetCenter;
                if (distance <= 30.0) {
                    newTargetCenter = targetPos;
                } else {
                    Vec3 direction = targetPos.subtract(currentCenter).normalize();
                    newTargetCenter = currentCenter.add(direction.scale(30.0));
                }

                nbt.putDouble("MoonbeamTargetX", newTargetCenter.x);
                nbt.putDouble("MoonbeamTargetY", newTargetCenter.y);
                nbt.putDouble("MoonbeamTargetZ", newTargetCenter.z);

                String logMsg = String.format("Moonbeam: Направление луча перемещено в сторону %s (%d, %d, %d).",
                        nearestTarget.getName().getString(), (int)newTargetCenter.x, (int)newTargetCenter.y, (int)newTargetCenter.z);
                CombatLogManager.logAndSync(logMsg, caster);

                caster.level().playSound(null, BlockPos.containing(currentCenter), net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.5f);
            } else {
                caster.displayClientMessage(Component.literal("§cВ пределах 200 блоков нет подходящих враждебных или нейтральных целей!"), true);
            }
        }
    }
}

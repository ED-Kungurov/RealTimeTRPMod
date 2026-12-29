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

import java.util.List;
import java.util.Set;

public class ConeOfColdSpell extends Spell {
    public ConeOfColdSpell() {
        super(
                "cone_of_cold",
                "Конус холода (Cone of Cold)",
                MagicSchool.EVOCATION,
                5, // Level 5
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.GLASS), 0,
                false, // Concentration
                false, // Ritual
                false, // Guaranteed hit
                AbilityType.CONSTITUTION, // Con save
                90.0, // 90 feet range (30 blocks cone length)
                DamageType.COLD,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    private boolean isGlassMaterial(ItemStack stack) {
        if (stack.isEmpty()) return false;
        net.minecraft.world.item.Item item = stack.getItem();
        if (item == Items.GLASS) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        return path.contains("stained_glass") || path.equals("glass");
    }

    private boolean hasMaterial(Player player) {
        // 1. Check active inventory
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isGlassMaterial(stack)) {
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
                        if (!stack.isEmpty() && isGlassMaterial(stack)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) return false;

        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.DRUID) {
            if (!com.dndmod.dndmod.character.SubclassIdentifiers.CIRCLE_OF_LAND.equals(data.getCharacterSubclass())) return false;
        } else if (!Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER).contains(cls)) {
            return false;
        }

        // Check spellcasting focus
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return true;
        }

        if (!hasMaterial(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("spell.dndmod.cone_of_cold.no_material"), true);
            return false;
        }

        return true;
    }

    @Override
    public void consumeMaterials(Player player) {
        // Material is not consumed
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.CONE; }
    @Override
    public double getAoESizeFeet() { return 90.0; } // 30 blocks cone length = 90 feet

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        Vec3 origin = caster.getEyePosition();
        Vec3 direction = caster.getLookAngle();

        // Spawn visual cold particles in a cone spread
        try {
            for (int i = 0; i < 90; i++) {
                double spread = 0.4;
                double dx = direction.x + (caster.getRandom().nextDouble() - 0.5) * spread;
                double dy = direction.y + (caster.getRandom().nextDouble() - 0.5) * spread;
                double dz = direction.z + (caster.getRandom().nextDouble() - 0.5) * spread;
                Vec3 particleDir = new Vec3(dx, dy, dz).normalize();

                double speed = 0.4 + caster.getRandom().nextDouble() * 0.5;
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                        origin.x, origin.y - 0.2, origin.z,
                        1,
                        particleDir.x * speed, particleDir.y * speed, particleDir.z * speed,
                        0.15
                );
            }
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.2f, 0.7f);
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    net.minecraft.sounds.SoundEvents.POWDER_SNOW_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.5f, 1.2f);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, direction);



        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        int dice = 8 + (castLevel - 5);
        int baseDmg = 0;
        for (int i = 0; i < dice; i++) {
            baseDmg += WeaponManager.roll(8);
        }
        baseDmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, baseDmg);

        CombatLogManager.logAndSync("Spell Cone of Cold: Конус холода (Спасбросок Телосложения СЛ " + dc + ", Урон " + dice + "d8 = " + baseDmg + ")", caster);

        com.dndmod.dndmod.spell.custom.SpellDefinition.AoEVisualEffectSpec waveSpec =
                new com.dndmod.dndmod.spell.custom.SpellDefinition.AoEVisualEffectSpec();
        waveSpec.enabled = true;
        waveSpec.blockId = "dndmod:frost_wave";
        waveSpec.spreadMode = "CENTER_OUT";
        waveSpec.dissolveMode = "CENTER_OUT";
        waveSpec.expandDurationSec = 0.95;
        waveSpec.dissolveDelaySec = 0.90;
        waveSpec.dissolveDurationSec = 1.10;
        waveSpec.damageLayerByLayer = true;
        waveSpec.onlyInAir = true;
        waveSpec.trailParticleId = "minecraft:snowflake";
        waveSpec.particlesPerLayer = 12;

        List<java.util.Set<BlockPos>> layers = AoEGeometryHelper.calculateAreaLayers(
                caster.level(), getAoEShape(), origin, direction,
                Spell.feetToBlocks(getAoESizeFeet()), 0.0, 0.0, 30.0
        );
        final int finalBaseDmg = baseDmg;
        if (!layers.isEmpty()) {
            // Передаём caster как excludeVisualEntity, чтобы первый слой волны от глаз не ослеплял камеру
            com.dndmod.dndmod.spell.custom.AoEWaveEffectManager.startWave(
                    caster.serverLevel(), layers, waveSpec,
                    layerTargets -> {
                        for (LivingEntity target : layerTargets) {
                            if (target.getUUID().equals(caster.getUUID())) continue;
                            applyConeOfColdToTarget(caster, target, dc, finalBaseDmg);
                        }
                    },
                    caster
            );
        } else {
            for (LivingEntity target : aoeTargets) {
                if (target.getUUID().equals(caster.getUUID())) continue;
                applyConeOfColdToTarget(caster, target, dc, finalBaseDmg);
            }
        }
    }

    private void applyConeOfColdToTarget(ServerPlayer caster, LivingEntity target, int dc, int baseDmg) {
            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetConMod = 0;
            int targetProfBonus = 0;
            String rollFormatted = "";

            boolean hasEldritchStrikeDisadv = false;
            if (caster instanceof ServerPlayer serverCaster) {
                hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, serverCaster);
            }

            if (target instanceof ServerPlayer targetPlayer) {
                if (hasEldritchStrikeDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.CONSTITUTION, DamageType.COLD, true, dc);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null) {
                    targetConMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                }
                saveValue = saveRoll + targetConMod + targetProfBonus;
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
                    targetConMod = mobScores.getModifier(AbilityType.CONSTITUTION);
                }
                saveValue = saveRoll + targetConMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                // Фикс бага: спасброски мобов в ConeOfColdSpell не вызывали checkMobSave, из-за чего
                // сопротивления магии и легендарные сопротивления боссов игнорировались.
                saveSucceeded = WeaponManager.checkMobSave(target, AbilityType.CONSTITUTION, saveSucceeded);
            }

            boolean isSculpted = Spell.shouldSculpt(target, caster);
            if (isSculpted) {
                saveSucceeded = true;
            }

            int finalDmg = isSculpted ? 0 : (saveSucceeded ? (int) Math.ceil(baseDmg / 2.0) : baseDmg);

            String saveResultText;
            if (isSculpted) {
                saveResultText = "Авто-успех (0 урона из-за Построения заклинаний)";
            } else {
                saveResultText = saveSucceeded ? "Успех (половина урона: " + finalDmg + ")" : "Провал (полный урон: " + finalDmg + ")";
            }
            String saveLog = "Спасбросок [" + target.getName().getString() + "]: " + rollFormatted + 
                    " + " + targetConMod + " (Con) + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " + saveResultText;
            
            CombatLogManager.logAndSync(saveLog, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(saveLog, targetPlayer);
            }

            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "COLD");
                target.getPersistentData().putString("SpellName", getName());
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
    }
}

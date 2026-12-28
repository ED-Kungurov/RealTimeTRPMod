package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.CharacterSubrace;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.event.PlayerTickEventHandler;
import com.dndmod.dndmod.item.ArmorRegistry;
import com.dndmod.dndmod.item.ArmorType;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Единый источник правды (Single Source of Truth) для расчёта скорости передвижения D&D 5e (в футах)
 * и временного штрафа скорости после вставания из состояния «Распластан».
 */
public final class SpeedManager {

    public static final String NBT_PRONE_STAND_UP_PENALTY_TICKS = "DndProneStandUpPenaltyTicks";
    /** 1 раунд = 6 секунд = 120 тиков. */
    public static final int STAND_UP_PENALTY_TICKS = 120;

    private SpeedManager() {
    }

    /**
     * Базовая скорость существа в футах (до модификаторов и состояний).
     */
    public static int getBaseSpeedFeet(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        if (entity instanceof Player player) {
            CharacterRace race = null;
            CharacterSubrace subrace = null;
            if (player.level().isClientSide()) {
                if (ClientBridge.isLocalPlayer(player) && com.dndmod.dndmod.client.ClientCharacterData.characterCreated) {
                    race = com.dndmod.dndmod.client.ClientCharacterData.characterRace;
                    subrace = com.dndmod.dndmod.client.ClientCharacterData.characterSubrace;
                }
            } else {
                CharacterData data = CharacterCapability.getCharacterData(player);
                if (data != null && data.isCharacterCreated()) {
                    race = data.getCharacterRace();
                    subrace = data.getCharacterSubrace();
                }
            }
            if (race == CharacterRace.DWARF
                    || race == CharacterRace.GNOME
                    || race == CharacterRace.HALFLING) {
                return 25;
            }
            if (subrace == CharacterSubrace.WOOD_ELF) {
                return 35;
            }
            return 30;
        }

        AttributeInstance attr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) {
            return 30;
        }
        double base = attr.getBaseValue();
        if (base <= 0.0001) {
            return 0;
        }
        return Math.max(5, Math.min(60, (int) Math.round((base / 0.10) * 30.0)));
    }

    /**
     * Текущая эффективная скорость существа в футах с учётом состояний, экипировки и бонусов.
     */
    public static int getEffectiveSpeedFeet(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        CompoundTag nbt = entity.getPersistentData();
        if (ModEffects.isImmobilized(entity)
                || nbt.getInt("RestrainedVinesTicks") > 0
                || nbt.getInt("ExhaustionLevel") >= 5) {
            return 0;
        }

        AttributeInstance speedAttr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null && speedAttr.getValue() <= 0.0001) {
            return 0;
        }

        int speed = getBaseSpeedFeet(entity);
        if (entity instanceof Player player) {
            if (player.level().isClientSide()) {
                if (ClientBridge.isLocalPlayer(player) && com.dndmod.dndmod.client.ClientCharacterData.characterCreated) {
                    if (ClientBridge.hasFeature(ClassFeatureType.FAST_MOVEMENT)
                            && !PlayerTickEventHandler.isWearingHeavyArmor(player)) {
                        speed += 10;
                    }
                    if (speedAttr != null && speedAttr.getModifier(ModEvents.HEAVY_ARMOR_SPEED_PENALTY_MOD_ID) != null) {
                        speed -= 10;
                    }
                }
            } else {
                CharacterData data = CharacterCapability.getCharacterData(player);
                if (data != null && data.isCharacterCreated()) {
                    if (data.hasFeature(ClassFeatureType.FAST_MOVEMENT)
                            && !PlayerTickEventHandler.isWearingHeavyArmor(player)) {
                        speed += 10;
                    }
                    boolean hasHeavyPenalty = PlayerTickEventHandler.isWearingDndHeavyArmor(player)
                            && data.getCharacterRace() != CharacterRace.DWARF
                            && !ArmorRegistry.isProficient(player, data.getCharacterClass(), ArmorType.HEAVY)
                            && data.getAbilityScore(com.dndmod.dndmod.character.AbilityType.STRENGTH) <= 15;
                    if (hasHeavyPenalty) {
                        speed -= 10;
                    }
                }
            }

            boolean hasLongstrider = (nbt.getLong("LongstriderExpiry") > entity.level().getGameTime())
                    || (speedAttr != null && speedAttr.getModifier(ModEvents.LONGSTRIDER_SPEED_MOD_ID) != null);
            if (hasLongstrider) {
                speed += 10;
            }
            if (com.dndmod.dndmod.character.WizardSchoolMechanicsManager.hasTransmutersStoneBenefit(player, "SPEED")
                    || (speedAttr != null && speedAttr.getModifier(com.dndmod.dndmod.character.WizardSchoolMechanicsManager.TRANSMUTER_STONE_SPEED_ID) != null)) {
                speed += 6;
            }
        }

        speed = Math.max(0, speed);

        int exhaustion = nbt.getInt("ExhaustionLevel");
        if (exhaustion >= 2 && exhaustion <= 4) {
            speed /= 2;
        }
        if (entity.hasEffect(ModEffects.PRONE)) {
            speed /= 2;
        }
        boolean hasStandUpPenalty = nbt.getInt(NBT_PRONE_STAND_UP_PENALTY_TICKS) > 0
                || (speedAttr != null && speedAttr.getModifier(ModEvents.PRONE_STAND_UP_PENALTY_MOD_ID) != null);
        if (hasStandUpPenalty) {
            speed /= 2;
        }
        if (speedAttr != null && (speedAttr.getModifier(ModEvents.SPIRIT_GUARDIANS_SPEED_MOD_ID) != null
                || speedAttr.getModifier(ModEvents.THUNDEROUS_SMITE_SLOW_MOD_ID) != null)) {
            speed /= 2;
        }
        boolean hasDash = nbt.getInt("DashTicks") > 0
                || (speedAttr != null && speedAttr.getModifier(ModEvents.DASH_SPEED_MOD_ID) != null);
        if (hasDash) {
            speed = (int) Math.round(speed * 1.5);
        }

        return Math.max(0, speed);
    }

    public static boolean hasMovementSpeed(LivingEntity entity) {
        return getEffectiveSpeedFeet(entity) > 0;
    }

    /**
     * Накладывает штраф половины скорости на 6 секунд (1 раунд) после подъёма из состояния «Распластан».
     */
    public static void applyStandUpPenalty(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        entity.getPersistentData().putInt(NBT_PRONE_STAND_UP_PENALTY_TICKS, STAND_UP_PENALTY_TICKS);
        AttributeInstance speedAttr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.addOrUpdateTransientModifier(new AttributeModifier(
                    ModEvents.PRONE_STAND_UP_PENALTY_MOD_ID,
                    -0.5D,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        }
    }

    /**
     * Серверный тик штрафа скорости после вставания из «Распластан».
     */
    public static void tickStandUpPenalty(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        CompoundTag nbt = entity.getPersistentData();
        if (!nbt.contains(NBT_PRONE_STAND_UP_PENALTY_TICKS)) {
            AttributeInstance speedAttr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speedAttr != null && speedAttr.getModifier(ModEvents.PRONE_STAND_UP_PENALTY_MOD_ID) != null) {
                speedAttr.removeModifier(ModEvents.PRONE_STAND_UP_PENALTY_MOD_ID);
            }
            return;
        }
        int remaining = nbt.getInt(NBT_PRONE_STAND_UP_PENALTY_TICKS) - 1;
        if (remaining > 0) {
            nbt.putInt(NBT_PRONE_STAND_UP_PENALTY_TICKS, remaining);
        } else {
            nbt.remove(NBT_PRONE_STAND_UP_PENALTY_TICKS);
            AttributeInstance speedAttr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speedAttr != null && speedAttr.getModifier(ModEvents.PRONE_STAND_UP_PENALTY_MOD_ID) != null) {
                speedAttr.removeModifier(ModEvents.PRONE_STAND_UP_PENALTY_MOD_ID);
            }
        }
    }
}

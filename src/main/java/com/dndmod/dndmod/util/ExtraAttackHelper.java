package com.dndmod.dndmod.util;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.ClassFeatureType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Единая точка проверки наличия особенности {@link ClassFeatureType#EXTRA_ATTACK} на клиенте и сервере.
 */
public final class ExtraAttackHelper {

    private ExtraAttackHelper() {
    }

    public static boolean hasExtraAttack(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        if (player.level().isClientSide() && ClientBridge.isLocalPlayer(player)) {
            return ClientBridge.hasFeature(ClassFeatureType.EXTRA_ATTACK);
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.hasFeature(ClassFeatureType.EXTRA_ATTACK);
    }

    public static int getWeaponChargeDurationTicks(LivingEntity entity) {
        return hasExtraAttack(entity) ? 60 : 120;
    }
}

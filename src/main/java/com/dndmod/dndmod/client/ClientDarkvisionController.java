package com.dndmod.dndmod.client;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.spell.WildShapeFormRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/**
 * Пассивный клиентский контроллер тёмного зрения (Darkvision / Devil's Sight).
 * Работает всегда без адаптации и без тумана: передаёт параметры в GPU-шейдеры
 * через ShaderInstanceMixin (равномерно поднимает минимальный уровень lightmap вблизи,
 * не трогая дневной свет, далёкие факелы и настройку яркости игрока).
 */
public final class ClientDarkvisionController {

    private static volatile float mode = 0.0f;
    private static volatile float clearDistance = 10.0f;
    private static volatile float maxDistance = 22.0f;
    private static volatile float floorBrightness = 0.58f;

    private ClientDarkvisionController() {
    }

    public static void reset() {
        mode = 0.0f;
        clearDistance = 10.0f;
        maxDistance = 22.0f;
        floorBrightness = 0.58f;
    }

    public static float getMode() {
        return mode;
    }

    public static float getClearDistance() {
        return clearDistance;
    }

    public static float getMaxDistance() {
        return maxDistance;
    }

    public static float getFloorBrightness() {
        return floorBrightness;
    }

    public static void tick(Minecraft mc) {
        // БАГФИКС: Убраны туман (RenderFog/ComputeFogColor), буст gamma и костыль адаптации зрения.
        // ПРИЧИНА: Туман темноты скрывал свет от далёких факелов и блоков (как слепота), а адаптация
        // была лишним переходом, поскольку попиксельное/повершинное max(lm.rgb, floor) в шейдере
        // автоматически не меняет освещённые локации и мягко проявляет только темноту в радиусе зрения.
        if (mc.level == null || mc.player == null || mc.player.isSpectator() || mc.level.dimension() == Level.END) {
            mode = 0.0f;
            return;
        }

        String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
        boolean hasWildShape = false;
        if (!activeShape.isEmpty()) {
            WildShapeFormRegistry.FormInfo form = WildShapeFormRegistry.getForm(activeShape);
            if (form != null && form.hasDarkvision()) {
                hasWildShape = true;
            }
        }

        boolean hasDevilSight = ClientCharacterData.characterCreated
                && ClientCharacterData.characterClass == CharacterClass.WARLOCK
                && ClientCharacterData.eldritchInvocations.contains("devil_sight");
        boolean hasSuperiorDarkvision = ClientCharacterData.characterCreated
                && ClientCharacterData.characterSubrace.hasSuperiorDarkvision();
        boolean hasRacialOrFeature = ClientCharacterData.characterCreated
                && (ClientCharacterData.characterSubrace.hasDarkvision()
                        || ClientCharacterData.thirdEyeState == 1
                        || com.dndmod.dndmod.character.WizardSchoolMechanicsManager.hasTransmutersStoneBenefit(mc.player, "DARKVISION"));

        if (ClientBeastSenseController.isActive()) {
            if (ClientBeastSenseController.hasTargetDarkvision()) {
                mode = 1.0f;
                clearDistance = 10.0f;
                maxDistance = 22.0f;
                floorBrightness = 0.58f;
            } else {
                mode = 0.0f;
            }
            return;
        }

        if (hasDevilSight) {
            mode = 2.0f;
            clearDistance = 20.0f;
            maxDistance = 42.0f;
            floorBrightness = 0.78f;
        } else if (hasSuperiorDarkvision) {
            // Превосходное тёмное зрение дроу: дальность в 2 раза больше обычного тёмного зрения (120 футов).
            mode = 1.0f;
            clearDistance = 20.0f;
            maxDistance = 44.0f;
            floorBrightness = 0.58f;
        } else if (hasRacialOrFeature || hasWildShape) {
            mode = 1.0f;
            clearDistance = 10.0f;
            maxDistance = 22.0f;
            floorBrightness = 0.58f;
        } else if (ClientCharacterData.characterCreated && ClientCharacterData.hasSubclassOption("aspect_eagle")) {
            // Аспект Орла: тусклое освещение не мешает восприятию и обзору на дальних дистанциях.
            mode = 1.0f;
            clearDistance = 24.0f;
            maxDistance = 48.0f;
            floorBrightness = 0.42f;
        } else {
            mode = 0.0f;
        }
    }
}

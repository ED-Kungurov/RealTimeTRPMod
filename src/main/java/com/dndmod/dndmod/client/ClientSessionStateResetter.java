package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.gui.RangerMapScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * ФИКС БАГА УТЕЧКИ СОСТОЯНИЯ: При выходе с сервера или смене одиночного мира
 * более 100 статических клиентских полей сохранялись в памяти, смешивая данные разных миров
 * (например, фальшивые +XP уведомления, логи боя, миниигры, entityCache и гамму).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientSessionStateResetter {

    private ClientSessionStateResetter() {
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        resetAll();
        com.dndmod.dndmod.spell.custom.CustomSpellManager.loadGlobalFromDisk();
        com.dndmod.dndmod.spell.custom.CustomSoundManager.loadGlobalFromDisk();
    }

    @SubscribeEvent
    public static void onClientLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        resetAll();
        // В одиночной игре клиент и интегрированный сервер делят JVM — нельзя сбрасывать уже загруженные сервером звуки.
        if (net.minecraft.client.Minecraft.getInstance().getSingleplayerServer() == null) {
            com.dndmod.dndmod.spell.custom.CustomSoundManager.clearInMemory();
        }
    }

    private static void resetAll() {
        ClientModEvents.resetSessionState();
        ClientCharacterData.reset();
        ClientPacketHandler.resetSessionState();
        ClientCombatLog.clear();
        HotbarAnimationManager.reset();
        DynamicLightManager.reset();
        XpNotificationManager.reset();
        DamageIndicatorRenderer.clear();
        ClientSpellTargetingManager.reset();
        ClientDeathSaveData.reset();
        ClientFortuneData.reset();
        ClientLockpickData.reset();
        ClientAttackRollData.reset();
        ClientSavingThrowData.reset();
        com.dndmod.dndmod.client.dice.HudDiceTrayManager.reset();
        com.dndmod.dndmod.client.fp.FpAnimationManager.get().reset();
        // ФИКС БАГА (утечка состояния FP-анимаций между мирами): FpLuteController ранее не сбрасывался
        // при выходе/перезаходе в мир, из-за чего фаза игры и пружины могли переноситься в новую сессию.
        com.dndmod.dndmod.client.fp.FpLuteController.get().reset();
        com.dndmod.dndmod.client.fp.FpSpellCastController.get().reset();
        com.dndmod.dndmod.client.fp.FpClassAbilityController.get().reset();
        com.dndmod.dndmod.client.map.ClientRangerMapData.clear();
        ClientMageHandController.reset();
        ClientMisleadController.reset();
        ClientDarknessRenderer.reset();
        com.dndmod.dndmod.character.MinorAlchemyManager.resetClient();
        RangerMapScreen.resetCamera();
        ClientEditorState.reset();
        CustomIconRegistry.reset();
        ClientCustomSoundPlayer.reset();
        com.dndmod.dndmod.client.gui.vector.StudioFont.reset();
    }
}

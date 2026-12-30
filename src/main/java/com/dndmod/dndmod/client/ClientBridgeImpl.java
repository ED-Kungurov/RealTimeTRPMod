package com.dndmod.dndmod.client;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.network.packet.*;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Клиентская реализация {@link ClientBridge.Provider}.
 * Инициализируется исключительно на клиентском дисте.
 */
public final class ClientBridgeImpl implements ClientBridge.Provider {

    public static void register() {
        ClientBridge.setProvider(new ClientBridgeImpl());
        ClientBridge.registerS2CHandler(CombatLogPacket.TYPE, ClientPacketHandler::handleCombatLog);
        ClientBridge.registerS2CHandler(DeathSavePacket.TYPE, ClientPacketHandler::handleDeathSave);
        ClientBridge.registerS2CHandler(SpawnDamageNumberPacket.TYPE, ClientPacketHandler::handleSpawnDamageNumber);
        ClientBridge.registerS2CHandler(SpawnQuestionMarkPacket.TYPE, ClientPacketHandler::handleSpawnQuestionMark);
        ClientBridge.registerS2CHandler(StartFortunePacket.TYPE, ClientPacketHandler::handleSyncFortuneStart);
        ClientBridge.registerS2CHandler(StartLockpickPacket.TYPE, ClientPacketHandler::handleSyncLockpickStart);
        ClientBridge.registerS2CHandler(SyncAttackRollPacket.TYPE, ClientPacketHandler::handleSyncAttackRoll);
        ClientBridge.registerS2CHandler(SyncCharacterPacket.TYPE, ClientPacketHandler::handleSyncCharacter);
        ClientBridge.registerS2CHandler(SyncCloneAnimationPacket.TYPE, ClientPacketHandler::handleSyncCloneAnimation);
        ClientBridge.registerS2CHandler(SyncCloneControlPacket.TYPE, ClientPacketHandler::handleSyncCloneControl);
        ClientBridge.registerS2CHandler(SyncCloneTransitionPacket.TYPE, ClientPacketHandler::handleSyncCloneTransition);
        ClientBridge.registerS2CHandler(SyncConcentrationPacket.TYPE, ClientPacketHandler::handleSyncConcentration);
        ClientBridge.registerS2CHandler(SyncCrystalHpPacket.TYPE, ClientPacketHandler::handleSyncCrystalHp);
        ClientBridge.registerS2CHandler(SyncExploredChunksPacket.TYPE, ClientPacketHandler::handleSyncExploredChunks);
        ClientBridge.registerS2CHandler(SyncHotbarsPacket.TYPE, ClientPacketHandler::handleSyncHotbars);
        ClientBridge.registerS2CHandler(SyncLayout0CachePacket.TYPE, ClientPacketHandler::handleSyncLayout0Cache);
        ClientBridge.registerS2CHandler(SyncLayoutCooldownsPacket.TYPE, ClientPacketHandler::handleSyncLayoutCooldowns);
        ClientBridge.registerS2CHandler(SyncNextFortuneRollPacket.TYPE, ClientPacketHandler::handleSyncFortuneNextRoll);
        ClientBridge.registerS2CHandler(SyncNotificationPacket.TYPE, ClientPacketHandler::handleSyncNotification);
        ClientBridge.registerS2CHandler(SyncOffhandCooldownPacket.TYPE, ClientPacketHandler::handleSyncOffhandCooldown);
        ClientBridge.registerS2CHandler(SyncResistanceEffectTypePacket.TYPE, ClientPacketHandler::handleSyncResistanceEffectType);
        ClientBridge.registerS2CHandler(SyncSavingThrowPacket.TYPE, ClientPacketHandler::handleSyncSavingThrow);
        ClientBridge.registerS2CHandler(SyncTutorialUnlockPacket.TYPE, ClientPacketHandler::handleSyncTutorialUnlock);
        ClientBridge.registerS2CHandler(SyncVulnerabilityTicksPacket.TYPE, ClientPacketHandler::handleSyncVulnerabilityTicks);
        ClientBridge.registerS2CHandler(SyncCustomSpellsPacket.TYPE, ClientPacketHandler::handleSyncCustomSpells);
        ClientBridge.registerS2CHandler(SyncEditorAccessPacket.TYPE, ClientPacketHandler::handleSyncEditorAccess);
        ClientBridge.registerS2CHandler(SyncCustomSoundPacket.TYPE, ClientPacketHandler::handleSyncCustomSound);
        ClientBridge.registerS2CHandler(PlayCustomSoundPacket.TYPE, ClientPacketHandler::handlePlayCustomSound);
        ClientBridge.registerS2CHandler(SyncCrownOfMadnessPacket.TYPE, ClientPacketHandler::handleSyncCrownOfMadness);
        ClientBridge.registerS2CHandler(SyncAnalyzedTargetHpPacket.TYPE, ClientPacketHandler::handleSyncAnalyzedTargetHp);
        ClientBridge.registerS2CHandler(SyncConditionVisualPacket.TYPE, ClientPacketHandler::handleSyncConditionVisual);
        ClientBridge.registerS2CHandler(SyncWorldRulesPacket.TYPE, ClientPacketHandler::handleSyncWorldRules);
        ClientBridge.registerS2CHandler(SyncItemIdCooldownPacket.TYPE, ClientPacketHandler::handleSyncItemIdCooldown);
        ClientBridge.registerS2CHandler(SyncIdentifyRollResultPacket.TYPE, ClientPacketHandler::handleSyncIdentifyRollResult);
        ClientBridge.registerS2CHandler(SyncDiceRollPacket.TYPE, ClientPacketHandler::handleSyncDiceRoll);
        ClientBridge.registerS2CHandler(SyncSneakAttackReadyPacket.TYPE, ClientPacketHandler::handleSyncSneakAttackReady);
        ClientBridge.registerS2CHandler(SyncFearSourcePacket.TYPE, ClientPacketHandler::handleSyncFearSource);
        ClientBridge.registerS2CHandler(SyncMerchantSalePreviewPacket.TYPE, ClientPacketHandler::handleSyncMerchantSalePreview);
        ClientBridge.registerS2CHandler(SyncMageHandControlPacket.TYPE, ClientPacketHandler::handleSyncMageHandControl);
        ClientBridge.registerS2CHandler(SyncMisleadBodyPacket.TYPE, ClientPacketHandler::handleSyncMisleadBody);
        ClientBridge.registerS2CHandler(com.dndmod.dndmod.network.packet.SyncSoftenedBlockPacket.TYPE,
                ClientPacketHandler::handleSyncSoftenedBlock);
    }

    @Override
    public boolean isLocalPlayer(Player player) {
        return player instanceof LocalPlayer;
    }

    @Override
    public boolean hasFeature(ClassFeatureType feature) {
        return ClientCharacterData.hasFeature(feature);
    }

    @Override
    public boolean hasEldritchInvocation(String invocationId) {
        return ClientCharacterData.characterClass == CharacterClass.WARLOCK
                && ClientCharacterData.eldritchInvocations.contains(invocationId);
    }

    @Override
    public int getAbilityModifier(AbilityType type) {
        return ClientCharacterData.getAbilityModifier(type);
    }

    @Override
    public String getCharacterSubclass() {
        return ClientCharacterData.characterSubclass != null ? ClientCharacterData.characterSubclass : "";
    }

    @Override
    public int getClassResourceCharges() {
        return ClientCharacterData.classResourceCharges;
    }

    @Override
    public int getThirdEyeState() {
        return ClientCharacterData.characterCreated ? ClientCharacterData.thirdEyeState : 0;
    }

    @Override
    public String getActiveMetamagic() {
        return ClientCharacterData.activeMetamagic != null ? ClientCharacterData.activeMetamagic : "";
    }

    @Override
    public String getDragonAncestry() {
        return ClientCharacterData.dragonAncestry != null ? ClientCharacterData.dragonAncestry : "";
    }

    @Override
    public void setActiveMetamagic(String metamagic, long expiryTick) {
        ClientCharacterData.activeMetamagic = metamagic;
        ClientCharacterData.activeMetamagicExpiryTick = expiryTick;
    }

    @Override
    public void setLayout1Cooldown(int cd1, int cd1Combat) {
        ClientPacketHandler.layout1Cooldown = cd1;
        if (cd1Combat >= 0) {
            ClientPacketHandler.layout1CombatCooldown = cd1Combat;
        }
        ClientPacketHandler.updateLayout1DynamicMaxes(cd1, cd1Combat);
    }

    @Override
    public void setLayout2Cooldown(int cd2) {
        ClientPacketHandler.layout2Cooldown = cd2;
    }

    @Override
    public void clearLocalPlayerInput() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.input != null) {
            player.input.leftImpulse = 0.0F;
            player.input.forwardImpulse = 0.0F;
            player.input.jumping = false;
        }
    }

    @Override
    public float getLocalXxa() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.xxa : 0.0f;
    }

    @Override
    public float getLocalZza() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.zza : 0.0f;
    }

    @Override
    public boolean isLocalJumping() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.input != null && player.input.jumping;
    }

    @Override
    public boolean isLocalSprinting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isSprinting();
    }

    @Override
    public boolean isLocalSneaking() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isShiftKeyDown();
    }

    @Override
    public boolean isLocalSwimming() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isSwimming();
    }

    @Override
    public int getActiveInteractiveLayout() {
        return HotbarAnimationManager.getActiveInteractiveLayout();
    }

    @Override
    public boolean isLayoutTransitioning() {
        return HotbarAnimationManager.isTransitioning();
    }

    @Override
    public int loadSelectedSlot(int layout) {
        return HotbarAnimationManager.loadSelectedSlot(layout);
    }

    @Override
    public ItemStack getLayout0CachedItem(int slotIndex) {
        return HotbarAnimationManager.getLayout0CachedItem(slotIndex);
    }

    @Override
    public int getLayout1Cooldown() {
        return ClientPacketHandler.layout1Cooldown;
    }

    @Override
    public int getLayout1DynamicMaxCooldown() {
        return ClientPacketHandler.layout1DynamicMaxCooldown;
    }

    @Override
    public int getLayout1CombatCooldown() {
        return ClientPacketHandler.layout1CombatCooldown;
    }

    @Override
    public int getLayout1CombatMaxCooldown() {
        return ClientPacketHandler.layout1CombatMaxCooldown;
    }

    @Override
    public int getLayout2Cooldown() {
        return ClientPacketHandler.layout2Cooldown;
    }

    @Override
    public boolean isRussianLocale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getLanguageManager() == null) {
            return false;
        }
        String selected = mc.getLanguageManager().getSelected();
        return selected != null && selected.startsWith("ru");
    }
}

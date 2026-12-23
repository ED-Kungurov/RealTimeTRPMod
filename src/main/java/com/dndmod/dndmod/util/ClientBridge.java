package com.dndmod.dndmod.util;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.ClassFeatureType;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Дист-безопасный мост от common-кода (миксины, заклинания, пакеты) к клиентскому состоянию.
 * Реализация регистрируется только на клиенте через {@link #setProvider(Provider)},
 * чтобы выделенный сервер никогда не пытался загрузить клиентские классы.
 */
public final class ClientBridge {

    public interface Provider {
        boolean isLocalPlayer(Player player);

        boolean hasFeature(ClassFeatureType feature);

        boolean hasEldritchInvocation(String invocationId);

        int getAbilityModifier(AbilityType type);

        String getCharacterSubclass();

        int getClassResourceCharges();

        int getThirdEyeState();

        String getActiveMetamagic();

        String getDragonAncestry();

        void setActiveMetamagic(String metamagic, long expiryTick);

        void setLayout1Cooldown(int cd1, int cd1Combat);

        void setLayout2Cooldown(int cd2);

        void clearLocalPlayerInput();

        float getLocalXxa();

        float getLocalZza();

        boolean isLocalJumping();

        boolean isLocalSprinting();

        boolean isLocalSneaking();

        boolean isLocalSwimming();

        int getActiveInteractiveLayout();

        boolean isLayoutTransitioning();

        int loadSelectedSlot(int layout);

        ItemStack getLayout0CachedItem(int slotIndex);

        int getLayout1Cooldown();

        int getLayout1DynamicMaxCooldown();

        int getLayout1CombatCooldown();

        int getLayout1CombatMaxCooldown();

        int getLayout2Cooldown();

        boolean isRussianLocale();
    }

    private static volatile Provider provider;
    private static final Map<CustomPacketPayload.Type<?>, Consumer<CustomPacketPayload>> S2C_HANDLERS = new ConcurrentHashMap<>();

    private ClientBridge() {
    }

    public static void setProvider(Provider clientProvider) {
        provider = clientProvider;
    }

    @SuppressWarnings("unchecked")
    public static <T extends CustomPacketPayload> void registerS2CHandler(
            CustomPacketPayload.Type<T> type,
            Consumer<T> handler) {
        S2C_HANDLERS.put(type, payload -> handler.accept((T) payload));
    }

    public static void dispatchS2C(CustomPacketPayload payload) {
        if (payload == null) {
            return;
        }
        Consumer<CustomPacketPayload> handler = S2C_HANDLERS.get(payload.type());
        if (handler != null) {
            handler.accept(payload);
        }
    }

    public static boolean isLocalPlayer(Player player) {
        Provider p = provider;
        return p != null && p.isLocalPlayer(player);
    }

    public static boolean hasFeature(ClassFeatureType feature) {
        Provider p = provider;
        return p != null && p.hasFeature(feature);
    }

    public static boolean hasEldritchInvocation(String invocationId) {
        Provider p = provider;
        return p != null && p.hasEldritchInvocation(invocationId);
    }

    public static int getAbilityModifier(AbilityType type) {
        Provider p = provider;
        return p != null ? p.getAbilityModifier(type) : 0;
    }

    public static String getCharacterSubclass() {
        Provider p = provider;
        return p != null ? p.getCharacterSubclass() : "";
    }

    public static int getClassResourceCharges() {
        Provider p = provider;
        return p != null ? p.getClassResourceCharges() : 0;
    }

    public static int getThirdEyeState() {
        Provider p = provider;
        return p != null ? p.getThirdEyeState() : 0;
    }

    public static String getActiveMetamagic() {
        Provider p = provider;
        return p != null ? p.getActiveMetamagic() : "";
    }

    public static String getDragonAncestry() {
        Provider p = provider;
        return p != null ? p.getDragonAncestry() : "";
    }

    public static void setActiveMetamagic(String metamagic, long expiryTick) {
        Provider p = provider;
        if (p != null) {
            p.setActiveMetamagic(metamagic, expiryTick);
        }
    }

    public static void setLayout1Cooldown(int cd1, int cd1Combat) {
        Provider p = provider;
        if (p != null) {
            p.setLayout1Cooldown(cd1, cd1Combat);
        }
    }

    public static void setLayout2Cooldown(int cd2) {
        Provider p = provider;
        if (p != null) {
            p.setLayout2Cooldown(cd2);
        }
    }

    public static void clearLocalPlayerInput() {
        Provider p = provider;
        if (p != null) {
            p.clearLocalPlayerInput();
        }
    }

    public static float getLocalXxa() {
        Provider p = provider;
        return p != null ? p.getLocalXxa() : 0.0f;
    }

    public static float getLocalZza() {
        Provider p = provider;
        return p != null ? p.getLocalZza() : 0.0f;
    }

    public static boolean isLocalJumping() {
        Provider p = provider;
        return p != null && p.isLocalJumping();
    }

    public static boolean isLocalSprinting() {
        Provider p = provider;
        return p != null && p.isLocalSprinting();
    }

    public static boolean isLocalSneaking() {
        Provider p = provider;
        return p != null && p.isLocalSneaking();
    }

    public static boolean isLocalSwimming() {
        Provider p = provider;
        return p != null && p.isLocalSwimming();
    }

    public static int getActiveInteractiveLayout() {
        Provider p = provider;
        return p != null ? p.getActiveInteractiveLayout() : 0;
    }

    public static boolean isLayoutTransitioning() {
        Provider p = provider;
        return p != null && p.isLayoutTransitioning();
    }

    public static int loadSelectedSlot(int layout) {
        Provider p = provider;
        return p != null ? p.loadSelectedSlot(layout) : 0;
    }

    public static ItemStack getLayout0CachedItem(int slotIndex) {
        Provider p = provider;
        return p != null ? p.getLayout0CachedItem(slotIndex) : ItemStack.EMPTY;
    }

    public static int getLayout1Cooldown() {
        Provider p = provider;
        return p != null ? p.getLayout1Cooldown() : 0;
    }

    public static int getLayout1DynamicMaxCooldown() {
        Provider p = provider;
        return p != null ? p.getLayout1DynamicMaxCooldown() : 0;
    }

    public static int getLayout1CombatCooldown() {
        Provider p = provider;
        return p != null ? p.getLayout1CombatCooldown() : 0;
    }

    public static int getLayout1CombatMaxCooldown() {
        Provider p = provider;
        return p != null ? p.getLayout1CombatMaxCooldown() : 0;
    }

    public static int getLayout2Cooldown() {
        Provider p = provider;
        return p != null ? p.getLayout2Cooldown() : 0;
    }

    public static boolean isRussianLocale() {
        Provider p = provider;
        return p != null && p.isRussianLocale();
    }
}

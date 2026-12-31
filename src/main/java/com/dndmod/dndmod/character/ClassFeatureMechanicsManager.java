package com.dndmod.dndmod.character;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.ai.MobStealthManager;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket;
import com.dndmod.dndmod.network.packet.SyncFearSourcePacket;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.gossip.GossipContainer;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Централизованный обработчик перенесённых классовых и подклассовых механик:
 * - Связь с оружием (Мистический рыцарь, 3 ур.);
 * - Бездумная ярость (Берсерк, 6 ур.);
 * - Аспект зверя: Медведь и Лось (Тотемный воин, 6 ур.).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class ClassFeatureMechanicsManager {

    private static final String KEY_BOND_ID = "DndWeaponBondId";
    private static final String KEY_BOND_NAME = "DndWeaponBondName";

    private static final String KEY_SUSP_FRIGHT_TICKS = "SuspendedFrightenedTicks";
    private static final String KEY_SUSP_FRIGHT_SRC = "SuspendedFrightenedSource";
    private static final String KEY_SUSP_CHARM_TICKS = "SuspendedCharmedTicks";
    private static final String KEY_SUSP_CHARM_SRC = "SuspendedCharmedSource";
    private static final String KEY_SUSP_CROWN_TICKS = "SuspendedCrownTicks";
    private static final String KEY_SUSP_CROWN_SRC = "SuspendedCrownCaster";

    public static final ResourceLocation ASPECT_BEAR_BREAK_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "aspect_bear_break_speed");
    public static final ResourceLocation ASPECT_BEAR_KB_RES_ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "aspect_bear_knockback_res");
    public static final ResourceLocation ASPECT_ELK_MOUNT_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "aspect_elk_mount_speed");

    private ClassFeatureMechanicsManager() {}

    // =========================================================================
    // 1. СВЯЗЬ С ОРУЖИЕМ (Мистический рыцарь, 3 ур.)
    // =========================================================================

    public static void executeWeaponBond(ServerPlayer player, String mode) {
        if (player == null) return;
        String safeMode = mode != null ? mode.trim().toUpperCase(java.util.Locale.ROOT) : "AUTO";
        // БАГФИКС: «Связь с оружием» (weapon_bond) не работала с раскладки бонусных действий (Layout 2 / Z):
        // при нажатии бралась текущая рука (сам предмет способности CLASS_ABILITY), а призыв перезаписывал его оружием.
        // ПРИЧИНА: Прямые вызовы getMainHandItem()/setItemInHand() игнорировали активную раскладку HotbarLayoutManager.
        int activeLayout = HotbarLayoutManager.getActiveLayout(player);
        int targetSlot = (activeLayout == 0)
                ? player.getInventory().selected
                : HotbarLayoutManager.loadLayoutSelectedSlot(player, 0);
        ItemStack targetHand = HotbarLayoutManager.getNormalHotbarItem(player, targetSlot);

        if (!targetHand.isEmpty() && !"SUMMON_ONLY".equals(safeMode)) {
            bindWeapon(player, targetSlot, targetHand);
        } else if (targetHand.isEmpty() && !"BIND_ONLY".equals(safeMode)) {
            summonBondedWeapon(player, targetSlot);
        } else if (targetHand.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.dndmod.weapon_bond_not_weapon"), true);
        } else {
            player.displayClientMessage(Component.translatable("message.dndmod.weapon_bond_hand_full"), true);
        }
    }

    private static boolean isBindableWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var item = stack.getItem();
        return WeaponStatsRegistry.isWeapon(item)
                || item instanceof SwordItem
                || item instanceof TridentItem
                || item instanceof AxeItem
                || item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof MaceItem
                || item instanceof DiggerItem;
    }

    private static void bindWeapon(ServerPlayer player, int targetSlot, ItemStack stack) {
        if (!isBindableWeapon(stack)) {
            player.displayClientMessage(Component.translatable("message.dndmod.weapon_bond_not_weapon"), true);
            return;
        }
        CompoundTag pTag = ModEvents.getPersistedData(player);
        String oldId = pTag.getString(KEY_BOND_ID);
        if (!oldId.isEmpty()) {
            stripBondFromInventory(player, oldId);
        }

        String newId = UUID.randomUUID().toString();
        setBondIdOnItem(stack, newId);
        HotbarLayoutManager.setNormalHotbarItem(player, targetSlot, stack);
        pTag.putString(KEY_BOND_ID, newId);
        pTag.putString(KEY_BOND_NAME, stack.getHoverName().getString());

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.85F, 1.15F);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.35F, 1.5F);
        CombatLogManager.logAndSync("[Умение] Связь с оружием: привязано " + stack.getHoverName().getString() + ".", player);
    }

    private static void summonBondedWeapon(ServerPlayer player, int targetSlot) {
        CompoundTag pTag = ModEvents.getPersistedData(player);
        String bondId = pTag.getString(KEY_BOND_ID);
        if (bondId.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.dndmod.weapon_bond_none"), true);
            return;
        }

        ItemStack found = extractFromPlayerInventory(player, bondId);
        if (found.isEmpty() && player.getServer() != null) {
            found = extractFromLoadedTridents(player.getServer(), bondId);
        }
        if (found.isEmpty() && player.getServer() != null) {
            found = extractFromLoadedItemEntities(player.getServer(), bondId);
        }

        if (found.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.dndmod.weapon_bond_missing"), true);
            CombatLogManager.logAndSync("[Умение] Связь с оружием: привязанное оружие не найдено.", player);
            return;
        }

        HotbarLayoutManager.setNormalHotbarItem(player, targetSlot, found);
        player.inventoryMenu.broadcastChanges();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.35F);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.1F);
        CombatLogManager.logAndSync("[Умение] Связь с оружием: призвано " + found.getHoverName().getString() + ".", player);
    }

    private static ItemStack extractFromPlayerInventory(ServerPlayer player, String bondId) {
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && bondId.equals(getBondIdFromItem(offhand))) {
            ItemStack copy = offhand.copy();
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            return copy;
        }
        if (HotbarLayoutManager.getActiveLayout(player) != 0) {
            for (int i = 0; i < 9; i++) {
                ItemStack normal = HotbarLayoutManager.getNormalHotbarItem(player, i);
                if (!normal.isEmpty() && bondId.equals(getBondIdFromItem(normal))) {
                    ItemStack copy = normal.copy();
                    HotbarLayoutManager.setNormalHotbarItem(player, i, ItemStack.EMPTY);
                    return copy;
                }
            }
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && bondId.equals(getBondIdFromItem(st))) {
                ItemStack copy = st.copy();
                inv.setItem(i, ItemStack.EMPTY);
                return copy;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack extractFromLoadedTridents(net.minecraft.server.MinecraftServer server, String bondId) {
        for (ServerLevel lvl : server.getAllLevels()) {
            for (Entity entity : lvl.getAllEntities()) {
                if (entity instanceof ThrownTrident trident && trident.isAlive()) {
                    ItemStack stack = trident.getPickupItemStackOrigin();
                    if (!stack.isEmpty() && bondId.equals(getBondIdFromItem(stack))) {
                        ItemStack copy = stack.copy();
                        trident.discard();
                        return copy;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack extractFromLoadedItemEntities(net.minecraft.server.MinecraftServer server, String bondId) {
        for (ServerLevel lvl : server.getAllLevels()) {
            for (Entity entity : lvl.getAllEntities()) {
                if (entity instanceof ItemEntity itemEntity && itemEntity.isAlive()) {
                    ItemStack stack = itemEntity.getItem();
                    if (!stack.isEmpty() && bondId.equals(getBondIdFromItem(stack))) {
                        ItemStack copy = stack.copy();
                        itemEntity.discard();
                        return copy;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static void stripBondFromInventory(Player player, String oldId) {
        if (HotbarLayoutManager.getActiveLayout(player) != 0) {
            for (int i = 0; i < 9; i++) {
                ItemStack normal = HotbarLayoutManager.getNormalHotbarItem(player, i);
                if (!normal.isEmpty() && oldId.equals(getBondIdFromItem(normal))) {
                    removeBondIdFromItem(normal);
                    HotbarLayoutManager.setNormalHotbarItem(player, i, normal);
                }
            }
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && oldId.equals(getBondIdFromItem(st))) {
                removeBondIdFromItem(st);
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty() && oldId.equals(getBondIdFromItem(offhand))) {
            removeBondIdFromItem(offhand);
        }
    }

    private static void setBondIdOnItem(ItemStack stack, String bondId) {
        CustomData cd = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = cd.copyTag();
        tag.putString(KEY_BOND_ID, bondId);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static String getBondIdFromItem(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.copyTag().getString(KEY_BOND_ID) : "";
    }

    private static void removeBondIdFromItem(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return;
        CompoundTag tag = cd.copyTag();
        if (!tag.contains(KEY_BOND_ID)) return;
        tag.remove(KEY_BOND_ID);
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    public static void clearWeaponBond(Player player) {
        if (player == null) return;
        CompoundTag pTag = ModEvents.getPersistedData(player);
        String oldId = pTag.getString(KEY_BOND_ID);
        if (!oldId.isEmpty()) {
            stripBondFromInventory(player, oldId);
        }
        pTag.remove(KEY_BOND_ID);
        pTag.remove(KEY_BOND_NAME);
    }

    // =========================================================================
    // 2. БЕЗДУМНАЯ ЯРОСТЬ (Берсерк, 6 ур.)
    // =========================================================================

    public static boolean isImmuneWhileRaging(LivingEntity entity, Holder<MobEffect> effect) {
        if (!(entity instanceof Player player) || effect == null) {
            return false;
        }
        if (player.getPersistentData().getInt("RageTicks") <= 0) {
            return false;
        }
        if (!effect.is(ModEffects.FRIGHTENED) && !effect.is(ModEffects.CHARMED)) {
            return false;
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        return data != null && data.isCharacterCreated() && data.hasFeature(ClassFeatureType.MINDLESS_RAGE);
    }

    public static void onRageStart(ServerPlayer player, CharacterData data) {
        if (player == null || data == null || !data.hasFeature(ClassFeatureType.MINDLESS_RAGE)) {
            return;
        }
        CompoundTag nbt = player.getPersistentData();
        boolean suspendedAny = false;

        MobEffectInstance fright = player.getEffect(ModEffects.FRIGHTENED);
        if (fright != null && fright.getDuration() > 0) {
            nbt.putInt(KEY_SUSP_FRIGHT_TICKS, fright.getDuration());
            if (nbt.hasUUID("FrightenedSource")) {
                nbt.putUUID(KEY_SUSP_FRIGHT_SRC, nbt.getUUID("FrightenedSource"));
            } else {
                nbt.remove(KEY_SUSP_FRIGHT_SRC);
            }
            player.removeEffect(ModEffects.FRIGHTENED);
            PacketDistributor.sendToPlayer(player, new SyncFearSourcePacket(-1, 0, 0, 0, false));
            suspendedAny = true;
        }

        MobEffectInstance charm = player.getEffect(ModEffects.CHARMED);
        if (charm != null && charm.getDuration() > 0) {
            nbt.putInt(KEY_SUSP_CHARM_TICKS, charm.getDuration());
            if (nbt.hasUUID("CharmedSource")) {
                nbt.putUUID(KEY_SUSP_CHARM_SRC, nbt.getUUID("CharmedSource"));
            } else {
                nbt.remove(KEY_SUSP_CHARM_SRC);
            }
            player.removeEffect(ModEffects.CHARMED);
            suspendedAny = true;
        }

        int crownTicks = nbt.getInt("CrownOfMadnessTicks");
        if (crownTicks > 0) {
            nbt.putInt(KEY_SUSP_CROWN_TICKS, crownTicks);
            if (nbt.hasUUID("CrownOfMadnessCaster")) {
                nbt.putUUID(KEY_SUSP_CROWN_SRC, nbt.getUUID("CrownOfMadnessCaster"));
            } else {
                nbt.remove(KEY_SUSP_CROWN_SRC);
            }
            nbt.remove("CrownOfMadnessTicks");
            nbt.remove("CrownOfMadnessCaster");
            PacketDistributor.sendToPlayer(player, new SyncCrownOfMadnessPacket(player.getId(), 0, ""));
            suspendedAny = true;
        }

        if (suspendedAny) {
            CombatLogManager.logAndSync("[Умение] Бездумная ярость приостанавливает эффекты испуга и очарования!", player);
        }
    }

    public static void onRageEnd(ServerPlayer player) {
        if (player == null) return;
        CompoundTag nbt = player.getPersistentData();
        boolean restoredAny = false;

        int frightTicks = nbt.getInt(KEY_SUSP_FRIGHT_TICKS);
        if (frightTicks > 0) {
            nbt.remove(KEY_SUSP_FRIGHT_TICKS);
            if (nbt.hasUUID(KEY_SUSP_FRIGHT_SRC)) {
                nbt.putUUID("FrightenedSource", nbt.getUUID(KEY_SUSP_FRIGHT_SRC));
                nbt.remove(KEY_SUSP_FRIGHT_SRC);
            }
            player.addEffect(new MobEffectInstance(ModEffects.FRIGHTENED, frightTicks, 0, false, true, true));
            restoredAny = true;
        }

        int charmTicks = nbt.getInt(KEY_SUSP_CHARM_TICKS);
        if (charmTicks > 0) {
            nbt.remove(KEY_SUSP_CHARM_TICKS);
            if (nbt.hasUUID(KEY_SUSP_CHARM_SRC)) {
                nbt.putUUID("CharmedSource", nbt.getUUID(KEY_SUSP_CHARM_SRC));
                nbt.remove(KEY_SUSP_CHARM_SRC);
            }
            player.addEffect(new MobEffectInstance(ModEffects.CHARMED, charmTicks, 0, false, true, true));
            restoredAny = true;
        }

        int crownTicks = nbt.getInt(KEY_SUSP_CROWN_TICKS);
        if (crownTicks > 0) {
            nbt.remove(KEY_SUSP_CROWN_TICKS);
            String casterStr = "";
            if (nbt.hasUUID(KEY_SUSP_CROWN_SRC)) {
                UUID casterUuid = nbt.getUUID(KEY_SUSP_CROWN_SRC);
                nbt.putUUID("CrownOfMadnessCaster", casterUuid);
                casterStr = casterUuid.toString();
                nbt.remove(KEY_SUSP_CROWN_SRC);
            }
            nbt.putInt("CrownOfMadnessTicks", crownTicks);
            PacketDistributor.sendToPlayer(player, new SyncCrownOfMadnessPacket(player.getId(), crownTicks, casterStr));
            restoredAny = true;
        }

        if (restoredAny) {
            CombatLogManager.logAndSync("[Умение] Ярость закончилась — приостановленные эффекты возвращаются!", player);
        }
    }

    public static void clearSuspendedMindlessRage(Player player) {
        if (player == null) return;
        CompoundTag nbt = player.getPersistentData();
        nbt.remove(KEY_SUSP_FRIGHT_TICKS);
        nbt.remove(KEY_SUSP_FRIGHT_SRC);
        nbt.remove(KEY_SUSP_CHARM_TICKS);
        nbt.remove(KEY_SUSP_CHARM_SRC);
        nbt.remove(KEY_SUSP_CROWN_TICKS);
        nbt.remove(KEY_SUSP_CROWN_SRC);
    }

    // =========================================================================
    // 3. АСПЕКТ ЗВЕРЯ: МЕДВЕДЬ И ЛОСЬ (Тотемный воин, 6 ур.)
    // =========================================================================

    public static void applyAspectBearModifiers(Player player, CharacterData data) {
        boolean hasBear = data != null && data.isCharacterCreated() && data.hasSubclassOption("aspect_bear");
        var breakSpeed = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (breakSpeed != null) {
            breakSpeed.removeModifier(ASPECT_BEAR_BREAK_SPEED_ID);
            if (hasBear) {
                breakSpeed.addOrUpdateTransientModifier(new AttributeModifier(
                        ASPECT_BEAR_BREAK_SPEED_ID, 0.30, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
        var kbRes = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kbRes != null) {
            kbRes.removeModifier(ASPECT_BEAR_KB_RES_ID);
            if (hasBear) {
                kbRes.addOrUpdateTransientModifier(new AttributeModifier(
                        ASPECT_BEAR_KB_RES_ID, 0.35, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }

    public static void updateElkMountSpeed(AbstractHorse horse, boolean hasElkRider) {
        if (horse == null) return;
        var speedAttr = horse.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) return;
        if (hasElkRider) {
            if (speedAttr.getModifier(ASPECT_ELK_MOUNT_SPEED_ID) == null) {
                speedAttr.addOrUpdateTransientModifier(new AttributeModifier(
                        ASPECT_ELK_MOUNT_SPEED_ID, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        } else {
            speedAttr.removeModifier(ASPECT_ELK_MOUNT_SPEED_ID);
        }
    }

    @SubscribeEvent
    public static void onEntityMount(EntityMountEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntityMounting() instanceof ServerPlayer sp)) {
            return;
        }
        if (!(event.getEntityBeingMounted() instanceof AbstractHorse horse)) {
            return;
        }
        if (event.isMounting()) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            boolean hasElk = data != null && data.isCharacterCreated() && data.hasSubclassOption("aspect_elk");
            updateElkMountSpeed(horse, hasElk);
        } else if (event.isDismounting()) {
            updateElkMountSpeed(horse, false);
        }
    }

    // =========================================================================
    // 4. МАГИЧЕСКАЯ ЗАСАДА (Мистический ловкач, 9 ур.)
    // =========================================================================

    private record AmbushSnapshot(long gameTime, boolean wasInvisible, boolean hadStealthRoll, int stealthRoll) {}

    private static final Map<UUID, AmbushSnapshot> MAGICAL_AMBUSH_SNAPSHOTS = new ConcurrentHashMap<>();

    /**
     * Фиксирует состояние скрытности/невидимости прямо перед снятием стелса при касте заклинания,
     * чтобы последующие спасброски заклинания корректно учитывали Магическую засаду.
     */
    public static void captureMagicalAmbushSnapshot(ServerPlayer caster, CharacterData data) {
        if (caster == null) return;
        if (data == null || !data.isCharacterCreated() || !data.hasFeature(ClassFeatureType.MAGICAL_AMBUSH)) {
            MAGICAL_AMBUSH_SNAPSHOTS.remove(caster.getUUID());
            return;
        }
        boolean wasInvisible = caster.hasEffect(MobEffects.INVISIBILITY) || caster.isInvisible();
        CompoundTag tag = caster.getPersistentData();
        boolean hadStealth = caster.isShiftKeyDown() && tag.contains("DndStealthActiveRoll");
        int stealthRoll = hadStealth ? tag.getInt("DndStealthActiveRoll") : 0;
        if (wasInvisible || hadStealth) {
            MAGICAL_AMBUSH_SNAPSHOTS.put(
                    caster.getUUID(),
                    new AmbushSnapshot(caster.level().getGameTime(), wasInvisible, hadStealth, stealthRoll)
            );
        } else {
            MAGICAL_AMBUSH_SNAPSHOTS.remove(caster.getUUID());
        }
    }

    public static void clearMagicalAmbushSnapshot(UUID casterUuid) {
        if (casterUuid != null) {
            MAGICAL_AMBUSH_SNAPSHOTS.remove(casterUuid);
        }
    }

    public static boolean isHiddenForMagicalAmbush(ServerPlayer caster, LivingEntity target) {
        if (caster == null || target == null || target == caster) return false;
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null || !data.isCharacterCreated() || !data.hasFeature(ClassFeatureType.MAGICAL_AMBUSH)) {
            return false;
        }
        long now = caster.level().getGameTime();
        AmbushSnapshot snap = MAGICAL_AMBUSH_SNAPSHOTS.get(caster.getUUID());
        boolean wasInvisible;
        boolean hadStealth;
        int stealthRoll;
        if (snap != null && (now - snap.gameTime()) <= 5L && (now - snap.gameTime()) >= 0L) {
            wasInvisible = snap.wasInvisible();
            hadStealth = snap.hadStealthRoll();
            stealthRoll = snap.stealthRoll();
        } else {
            if (snap != null) {
                MAGICAL_AMBUSH_SNAPSHOTS.remove(caster.getUUID());
            }
            wasInvisible = caster.hasEffect(MobEffects.INVISIBILITY) || caster.isInvisible();
            CompoundTag tag = caster.getPersistentData();
            hadStealth = caster.isShiftKeyDown() && tag.contains("DndStealthActiveRoll");
            stealthRoll = hadStealth ? tag.getInt("DndStealthActiveRoll") : 0;
        }

        if (wasInvisible) {
            return true;
        }
        if (target instanceof Mob mob) {
            if (MobStealthManager.isForceIgnoring(mob, caster)) {
                return true;
            }
            if (hadStealth) {
                int passivePerception = 10 + MobStealthManager.getMobWisdomModifier(mob);
                if (stealthRoll >= passivePerception
                        && (MobStealthManager.isPlayerObscuredFrom(caster, mob)
                            || (!MobStealthManager.isInFOV(mob, caster) && mob.getTarget() != caster))) {
                    return true;
                }
            }
        } else if (target instanceof ServerPlayer targetPlayer) {
            if (hadStealth) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                int passivePerception = 10 + (targetData != null ? targetData.getSkillModifier(Skill.PERCEPTION) : 0);
                if (stealthRoll >= passivePerception && !targetPlayer.hasLineOfSight(caster)) {
                    return true;
                }
            }
        }
        return false;
    }

    // =========================================================================
    // 5. МАСТЕР ПРОНИКНОВЕНИЯ (Убийца, 9 ур.)
    // =========================================================================

    public static void applyInfiltrationExpertiseOnLongRest(ServerPlayer player, CharacterData data) {
        if (player == null || data == null || !data.isCharacterCreated()
                || !data.hasFeature(ClassFeatureType.INFILTRATION_EXPERTISE)) {
            return;
        }
        List<Villager> villagers = player.serverLevel().getEntitiesOfClass(
                Villager.class, player.getBoundingBox().inflate(48.0), LivingEntity::isAlive);
        if (villagers.isEmpty()) {
            return;
        }

        UUID playerUuid = player.getUUID();
        for (Villager villager : villagers) {
            GossipContainer gossips = villager.getGossips();
            gossips.remove(playerUuid, GossipType.MAJOR_NEGATIVE);
            gossips.remove(playerUuid, GossipType.MINOR_NEGATIVE);
            int currentMinorPos = gossips.getReputation(playerUuid, t -> t == GossipType.MINOR_POSITIVE);
            if (currentMinorPos < 25) {
                int addVal = Math.min(10, 25 - currentMinorPos);
                gossips.add(playerUuid, GossipType.MINOR_POSITIVE, addVal);
            }
        }

        List<IronGolem> golems = player.serverLevel().getEntitiesOfClass(
                IronGolem.class, player.getBoundingBox().inflate(48.0), LivingEntity::isAlive);
        for (IronGolem golem : golems) {
            if (playerUuid.equals(golem.getPersistentAngerTarget()) || golem.getTarget() == player) {
                golem.stopBeingAngry();
                golem.setTarget(null);
            }
        }

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.VILLAGER_CELEBRATE, SoundSource.PLAYERS, 0.5F, 1.05F);
        CombatLogManager.logAndSync(
                "[Умение] Мастер проникновения: новая легенда подготовлена (жителей рядом: " + villagers.size() + ").",
                player);
    }
}

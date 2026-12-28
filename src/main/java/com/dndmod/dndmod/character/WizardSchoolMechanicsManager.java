package com.dndmod.dndmod.character;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Единый менеджер механик школ Волшебника:
 * - Школа Вызова: Малый вызов (5 призываемых предметов со спектральной маской, светом 6 и исчезновением),
 *   Безопасное перемещение (телепорт или обмен местами).
 * - Школа Очарования: Гипнотический взгляд (очарование + скорость 0 + недееспособность + иммунитет до отдыха),
 *   Инстинктивное очарование (реакция перенаправления атаки на ближайшую цель).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class WizardSchoolMechanicsManager {

    public static final String KEY_CONJURED_ITEM = "DndConjuredItem";
    public static final String KEY_CONJURED_OWNER = "DndConjuredOwner";
    public static final String KEY_CONJURED_EXPIRY = "DndConjuredExpiry";
    public static final String KEY_CONJURED_VANISH_DROP = "DndConjuredVanishOnDrop";
    public static final String KEY_CONJURED_SPECTRAL_TINT = "DndConjuredSpectralTint";

    public static final String KEY_HYPNOTIC_TICKS = "HypnoticGazeTicks";
    public static final String KEY_HYPNOTIC_CASTER = "HypnoticGazeCaster";
    public static final String KEY_HYPNOTIC_MAX_DIST = "HypnoticGazeMaxDist";
    private static final String KEY_HYPNOTIC_IMMUNE = "DndHypnoticGazeImmune";
    private static final String KEY_INSTINCTIVE_IMMUNE = "DndInstinctiveCharmImmune";

    public static final ResourceLocation HYPNOTIC_GAZE_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "hypnotic_gaze_speed");

    public static final String KEY_TRANSMUTER_STONE = "DndTransmuterStone";
    public static final String KEY_TRANSMUTER_STONE_OWNER = "DndTransmuterStoneOwner";
    public static final String KEY_TRANSMUTER_STONE_UID = "DndTransmuterStoneUid";
    public static final String KEY_TRANSMUTER_STONE_BENEFIT = "DndTransmuterStoneBenefit";
    public static final String KEY_TRANSMUTER_STONE_ELEMENT = "DndTransmuterStoneElement";
    public static final String KEY_ACTIVE_STONE_UID = "DndActiveTransmuterStoneUid";
    public static final ResourceLocation TRANSMUTER_STONE_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "transmuter_stone_speed");
    private static final List<String> TRANSMUTER_RESIST_ELEMENTS =
            List.of("THUNDER", "ACID", "FIRE", "COLD", "LIGHTNING");
    private static final java.util.Map<UUID, UUID> ACTIVE_STONE_UID_BY_OWNER = new java.util.concurrent.ConcurrentHashMap<>();

    private static final ThreadLocal<Boolean> REDIRECTING_ATTACK = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final ThreadLocal<LivingEntity> LAST_REDIRECTED_TARGET = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REACTION_ABORTED_NO_TARGET = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final ThreadLocal<Boolean> ILLUSORY_SELF_FORCED_MISS = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private WizardSchoolMechanicsManager() {}

    // =========================================================================
    // 1. МАЛЫЙ ВЫЗОВ (Школа Вызова, 2 ур.)
    // =========================================================================

    private static final java.util.Map<String, String> MINOR_CONJURATION_REQUIRED_ITEMS = java.util.Map.of(
            "minor_conjuration_flint_and_steel", "minecraft:flint_and_steel",
            "minor_conjuration_shears", "minecraft:shears",
            "minor_conjuration_compass", "minecraft:compass",
            "minor_conjuration_brush", "minecraft:brush",
            "minor_conjuration_spyglass", "minecraft:spyglass"
    );

    private static final java.util.Map<Item, String> TRACKABLE_CONJURATION_ITEMS = java.util.Map.of(
            net.minecraft.world.item.Items.FLINT_AND_STEEL, "minecraft:flint_and_steel",
            net.minecraft.world.item.Items.SHEARS, "minecraft:shears",
            net.minecraft.world.item.Items.COMPASS, "minecraft:compass",
            net.minecraft.world.item.Items.BRUSH, "minecraft:brush",
            net.minecraft.world.item.Items.SPYGLASS, "minecraft:spyglass"
    );

    public static String getRequiredVanillaItemForMinorConjuration(String abilityId) {
        if (abilityId == null || abilityId.isEmpty()) return null;
        return MINOR_CONJURATION_REQUIRED_ITEMS.get(abilityId);
    }

    public static boolean isConjuredItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(KEY_CONJURED_ITEM);
    }

    public static boolean hasSpectralTint(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(KEY_CONJURED_SPECTRAL_TINT);
    }

    public static boolean isVanishOnDrop(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(KEY_CONJURED_VANISH_DROP);
    }

    public static long getConjuredRemainingTicks(ItemStack stack, long gameTime) {
        if (stack == null || stack.isEmpty()) return 0L;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return 0L;
        CompoundTag tag = cd.copyTag();
        if (!tag.getBoolean(KEY_CONJURED_ITEM)) return 0L;
        return Math.max(0L, tag.getLong(KEY_CONJURED_EXPIRY) - gameTime);
    }

    public static void conjureItem(ServerPlayer caster, String itemIdRaw, int durationSeconds,
                                   int lightLevel, boolean vanishOnDrop, boolean spectralTint) {
        if (caster == null || itemIdRaw == null || itemIdRaw.isBlank()) return;
        ResourceLocation rl = ResourceLocation.tryParse(itemIdRaw.trim());
        if (rl == null) return;
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(rl);
        if (opt.isEmpty() || opt.get() == net.minecraft.world.item.Items.AIR) return;

        // В руке одновременно может существовать только один призванный предмет этого заклинателя
        removeConjuredItemsOfOwner(caster, caster.getUUID());

        ItemStack stack = new ItemStack(opt.get(), 1);
        CompoundTag tag = new CompoundTag();
        long now = caster.level().getGameTime();
        long durTicks = Math.max(20L, Math.max(1, durationSeconds) * 20L);
        tag.putBoolean(KEY_CONJURED_ITEM, true);
        tag.putUUID(KEY_CONJURED_OWNER, caster.getUUID());
        tag.putLong(KEY_CONJURED_EXPIRY, now + durTicks);
        tag.putBoolean(KEY_CONJURED_VANISH_DROP, vanishOnDrop);
        tag.putBoolean(KEY_CONJURED_SPECTRAL_TINT, spectralTint);
        if (lightLevel > 0) {
            tag.putBoolean("dndmod_emits_light", true);
            tag.putInt("dndmod_light_level", Math.min(15, lightLevel));
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        if (caster.getMainHandItem().isEmpty()) {
            caster.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else if (!caster.getInventory().add(stack)) {
            caster.displayClientMessage(Component.translatable("message.dndmod.inventory_full"), true);
            return;
        }
        caster.inventoryMenu.broadcastChanges();

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.25F);
        caster.serverLevel().sendParticles(ParticleTypes.WITCH,
                caster.getX(), caster.getY() + 1.0, caster.getZ(),
                14, 0.35, 0.35, 0.35, 0.05);
        CombatLogManager.logAndSync(
                "[Умение] Малый вызов: создан предмет " + stack.getHoverName().getString() + " (" + Math.max(1, durationSeconds) + " сек.).",
                caster);
    }

    private static void removeConjuredItemsOfOwner(ServerPlayer player, UUID ownerUuid) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (isOwnedConjuredItem(st, ownerUuid)) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (isOwnedConjuredItem(carried, ownerUuid)) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    private static boolean isOwnedConjuredItem(ItemStack stack, UUID ownerUuid) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        return tag.getBoolean(KEY_CONJURED_ITEM)
                && tag.hasUUID(KEY_CONJURED_OWNER)
                && ownerUuid.equals(tag.getUUID(KEY_CONJURED_OWNER));
    }

    @SubscribeEvent
    public static void onPlayerTickConjured(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp.tickCount % 10 != 0) return;

        long now = sp.level().getGameTime();
        boolean removedAny = false;
        boolean discoveredAny = false;
        boolean removedStaleStone = false;
        CharacterData data = CharacterCapability.getCharacterData(sp);
        boolean trackDiscovery = data != null && data.isCharacterCreated()
                && data.getDiscoveredConjurationItems().size() < TRACKABLE_CONJURATION_ITEMS.size();
        var inv = sp.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (isExpiredConjuredItem(st, now)) {
                inv.setItem(i, ItemStack.EMPTY);
                removedAny = true;
            } else if (isStaleTransmutersStone(st, sp.getServer())) {
                inv.setItem(i, ItemStack.EMPTY);
                removedStaleStone = true;
            } else if (trackDiscovery && !st.isEmpty() && !isConjuredItem(st)) {
                String trackedId = TRACKABLE_CONJURATION_ITEMS.get(st.getItem());
                if (trackedId != null && data.markConjurationItemDiscovered(trackedId)) {
                    discoveredAny = true;
                    if (data.hasFeature(ClassFeatureType.MINOR_CONJURATION)) {
                        CombatLogManager.logAndSync(
                                "[Умение] Малый вызов: открыт призыв предмета " + st.getHoverName().getString() + ".",
                                sp);
                    }
                }
            }
        }
        ItemStack carried = sp.containerMenu.getCarried();
        if (isExpiredConjuredItem(carried, now)) {
            sp.containerMenu.setCarried(ItemStack.EMPTY);
            removedAny = true;
        } else if (isStaleTransmutersStone(carried, sp.getServer())) {
            sp.containerMenu.setCarried(ItemStack.EMPTY);
            removedStaleStone = true;
        } else if (trackDiscovery && !carried.isEmpty() && !isConjuredItem(carried)) {
            String trackedId = TRACKABLE_CONJURATION_ITEMS.get(carried.getItem());
            if (trackedId != null && data.markConjurationItemDiscovered(trackedId)) {
                discoveredAny = true;
                if (data.hasFeature(ClassFeatureType.MINOR_CONJURATION)) {
                    CombatLogManager.logAndSync(
                            "[Умение] Малый вызов: открыт призыв предмета " + carried.getHoverName().getString() + ".",
                            sp);
                }
            }
        }
        if (removedStaleStone) {
            sp.inventoryMenu.broadcastChanges();
        }
        // Камень преобразования: +20% от базовой скорости человека (0.10 * 0.20 = +0.02, т.е. +6 футов)
        AttributeInstance moveSpeedAttr = sp.getAttribute(Attributes.MOVEMENT_SPEED);
        if (moveSpeedAttr != null) {
            if (hasTransmutersStoneBenefit(sp, "SPEED")) {
                moveSpeedAttr.addOrUpdateTransientModifier(new AttributeModifier(
                        TRANSMUTER_STONE_SPEED_ID, 0.02, AttributeModifier.Operation.ADD_VALUE));
            } else if (moveSpeedAttr.getModifier(TRANSMUTER_STONE_SPEED_ID) != null) {
                moveSpeedAttr.removeModifier(TRANSMUTER_STONE_SPEED_ID);
            }
        }
        if (discoveredAny) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                    sp, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
        }
        if (removedAny) {
            sp.inventoryMenu.broadcastChanges();
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.6F, 1.4F);
            sp.serverLevel().sendParticles(ParticleTypes.WITCH,
                    sp.getX(), sp.getY() + 1.0, sp.getZ(),
                    8, 0.25, 0.25, 0.25, 0.03);
            CombatLogManager.logAndSync("[Умение] Малый вызов: призванный предмет рассеялся.", sp);
        }
    }

    private static boolean isExpiredConjuredItem(ItemStack stack, long now) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        return tag.getBoolean(KEY_CONJURED_ITEM) && now >= tag.getLong(KEY_CONJURED_EXPIRY);
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (event.getPlayer().level().isClientSide()) return;
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        if (isConjuredItem(stack) && isVanishOnDrop(stack)) {
            ServerLevel sl = (ServerLevel) event.getPlayer().level();
            sl.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.6F, 1.5F);
            sl.sendParticles(ParticleTypes.WITCH,
                    entity.getX(), entity.getY() + 0.25, entity.getZ(),
                    10, 0.2, 0.2, 0.2, 0.04);
            entity.discard();
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer sp) {
                CombatLogManager.logAndSync("[Умение] Малый вызов: призванный предмет рассеялся.", sp);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ItemEntity itemEntity)) return;
        ItemStack stack = itemEntity.getItem();
        if (isConjuredItem(stack) && isVanishOnDrop(stack)) {
            itemEntity.discard();
            event.setCanceled(true);
            return;
        }
        // Камень преобразования можно передавать и выбрасывать, удаляются только устаревшие копии.
        if (isStaleTransmutersStone(stack, event.getLevel().getServer())) {
            itemEntity.discard();
            event.setCanceled(true);
        }
    }

    // =========================================================================
    // 2. БЕЗОПАСНОЕ ПЕРЕМЕЩЕНИЕ (Школа Вызова, 6 ур.)
    // =========================================================================

    public static boolean isWillingSmallOrMedium(LivingEntity target, Player caster) {
        if (target == null || !target.isAlive() || target == caster) return false;
        if (CreatureSize.get(target).ordinal() > CreatureSize.MEDIUM.ordinal()) return false;
        if (target instanceof Player other) {
            if (caster.getTeam() != null && other.getTeam() != null && !caster.isAlliedTo(other)) {
                return false;
            }
            return true;
        }
        if (target instanceof TamableAnimal ta && ta.isTame()) {
            return true;
        }
        if (target instanceof Animal || target instanceof AbstractVillager || target instanceof AmbientCreature) {
            return true;
        }
        return target instanceof Mob mob && !(mob instanceof Enemy) && mob.getTarget() != caster;
    }

    public static void executeBenignTransposition(ServerPlayer caster, DataDrivenSpell spell,
                                                  List<LivingEntity> targets, Vec3 castPoint, double rangeBlocks) {
        if (caster == null) return;
        ServerLevel level = caster.serverLevel();
        LivingEntity candidate = null;
        if (targets != null) {
            for (LivingEntity le : targets) {
                if (le != null && le != caster && le.isAlive()) {
                    candidate = le;
                    break;
                }
            }
        }

        if (candidate != null) {
            if (caster.distanceTo(candidate) > rangeBlocks + 0.5
                    || !caster.hasLineOfSight(candidate)
                    || !isWillingSmallOrMedium(candidate, caster)) {
                caster.displayClientMessage(Component.translatable("message.dndmod.benign_transposition_invalid_target"), true);
                return;
            }
            Vec3 casterPos = caster.position();
            Vec3 targetPos = candidate.position();
            float cYaw = caster.getYRot();
            float cPitch = caster.getXRot();
            float tYaw = candidate.getYRot();
            float tPitch = candidate.getXRot();

            spawnTeleportVfx(level, casterPos);
            spawnTeleportVfx(level, targetPos);

            caster.teleportTo(level, targetPos.x, targetPos.y, targetPos.z, cYaw, cPitch);
            candidate.teleportTo(level, casterPos.x, casterPos.y, casterPos.z, java.util.Set.of(), tYaw, tPitch);
            level.playSound(null, casterPos.x, casterPos.y, casterPos.z,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.15F);
            level.playSound(null, targetPos.x, targetPos.y, targetPos.z,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.15F);
            CombatLogManager.logAndSync(
                    "[Умение] Безопасное перемещение: обмен местами с " + candidate.getName().getString() + ".",
                    caster);
            if (candidate instanceof ServerPlayer other) {
                CombatLogManager.logAndSync(
                        "[Умение] Безопасное перемещение: обмен местами с " + caster.getName().getString() + ".",
                        other);
            }
        } else if (castPoint != null && spell != null) {
            Vec3 targetPoint = castPoint;
            Vec3 origin = caster.position();
            double dist = origin.distanceTo(targetPoint);
            if (dist > rangeBlocks && dist > 1e-4) {
                targetPoint = origin.add(targetPoint.subtract(origin).normalize().scale(rangeBlocks));
            }
            spawnTeleportVfx(level, origin);
            spell.teleportCasterPublic(caster, targetPoint);
            spawnTeleportVfx(level, caster.position());
            CombatLogManager.logAndSync("[Умение] Безопасное перемещение: телепортация в свободную точку.", caster);
        }
    }

    private static void spawnTeleportVfx(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y + 0.9, pos.z, 22, 0.35, 0.55, 0.35, 0.25);
    }

    // =========================================================================
    // 3. ГИПНОТИЧЕСКИЙ ВЗГЛЯД (Школа Очарования, 2 ур.)
    // =========================================================================

    public static void executeHypnoticGaze(ServerPlayer caster, LivingEntity target,
                                           int durationTicks, double maxDistBlocks, int dc, String label) {
        if (caster == null || target == null || !target.isAlive() || target == caster) return;
        if (caster.distanceTo(target) > maxDistBlocks + 0.5) {
            return;
        }
        if (isInLongRestList(caster, KEY_HYPNOTIC_IMMUNE, target.getUUID())) {
            caster.displayClientMessage(Component.translatable("message.dndmod.hypnotic_gaze_immune"), true);
            return;
        }
        boolean canSee = target.hasLineOfSight(caster) && ModEffects.canSee(target);
        boolean canHear = ModEffects.canHear(target);
        if (!canSee && !canHear) {
            caster.displayClientMessage(Component.translatable("message.dndmod.target_cannot_perceive"), true);
            return;
        }
        if (WeaponManager.isImmuneToCharmed(target)) {
            addToLongRestList(caster, KEY_HYPNOTIC_IMMUNE, target.getUUID());
            CombatLogManager.logAndSync("Аура преданности защищает " + target.getName().getString() + " от очарования.", caster);
            return;
        }

        SpellCombatHelper.SavingThrowOutcome outcome;
        target.getPersistentData().putBoolean("DndSaveVsCharmed", true);
        try {
            outcome = SpellCombatHelper.performSavingThrow(
                    caster, target, AbilityType.WISDOM, null, dc, false, label != null ? label : "Гипнотический взгляд");
        } finally {
            target.getPersistentData().remove("DndSaveVsCharmed");
        }

        if (outcome.succeeded()) {
            addToLongRestList(caster, KEY_HYPNOTIC_IMMUNE, target.getUUID());
            CombatLogManager.logAndSync(
                    "[Умение] Гипнотический взгляд: " + target.getName().getString() + " устоял и защищён до долгого отдыха.",
                    caster);
            return;
        }

        int ticks = Math.max(20, durationTicks);
        CompoundTag tTag = target.getPersistentData();
        tTag.putInt(KEY_HYPNOTIC_TICKS, ticks);
        tTag.putUUID(KEY_HYPNOTIC_CASTER, caster.getUUID());
        tTag.putDouble(KEY_HYPNOTIC_MAX_DIST, maxDistBlocks);
        tTag.putUUID("CharmedSource", caster.getUUID());
        target.addEffect(new MobEffectInstance(ModEffects.CHARMED, ticks, 0, false, true, true));

        AttributeInstance speedAttr = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.addOrUpdateTransientModifier(new AttributeModifier(
                    HYPNOTIC_GAZE_SPEED_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setTarget(null);
        }

        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 1.4F);
        caster.serverLevel().sendParticles(ParticleTypes.ENCHANT,
                target.getX(), target.getEyeY(), target.getZ(),
                18, 0.35, 0.35, 0.35, 0.25);
        CombatLogManager.logAndSync(
                "[Умение] Гипнотический взгляд: " + target.getName().getString() + " очарован и обездвижен.",
                caster);
    }

    private static void endHypnoticGaze(LivingEntity target, ServerPlayer casterHint) {
        CompoundTag tTag = target.getPersistentData();
        UUID casterUuid = tTag.hasUUID(KEY_HYPNOTIC_CASTER) ? tTag.getUUID(KEY_HYPNOTIC_CASTER) : null;
        tTag.remove(KEY_HYPNOTIC_TICKS);
        tTag.remove(KEY_HYPNOTIC_CASTER);
        tTag.remove(KEY_HYPNOTIC_MAX_DIST);

        AttributeInstance speedAttr = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.removeModifier(HYPNOTIC_GAZE_SPEED_ID);
        }
        if (target.hasEffect(ModEffects.CHARMED)
                && casterUuid != null
                && tTag.hasUUID("CharmedSource")
                && casterUuid.equals(tTag.getUUID("CharmedSource"))) {
            target.removeEffect(ModEffects.CHARMED);
            tTag.remove("CharmedSource");
        }

        ServerPlayer caster = casterHint;
        if (caster == null && casterUuid != null && target.level() instanceof ServerLevel sl) {
            var ent = sl.getEntity(casterUuid);
            if (ent instanceof ServerPlayer sp) caster = sp;
        }
        if (caster != null) {
            addToLongRestList(caster, KEY_HYPNOTIC_IMMUNE, target.getUUID());
            CombatLogManager.logAndSync(
                    "[Умение] Гипнотический взгляд: эффект на " + target.getName().getString() + " прекратился.",
                    caster);
        }
    }

    @SubscribeEvent
    public static void onEntityTickHypnoticGaze(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living)) return;
        if (living.level().isClientSide()) return;
        CompoundTag tTag = living.getPersistentData();
        int ticks = tTag.getInt(KEY_HYPNOTIC_TICKS);
        if (ticks <= 0) return;

        ServerPlayer caster = null;
        if (tTag.hasUUID(KEY_HYPNOTIC_CASTER) && living.level() instanceof ServerLevel sl) {
            var ent = sl.getEntity(tTag.getUUID(KEY_HYPNOTIC_CASTER));
            if (ent instanceof ServerPlayer sp) caster = sp;
        }
        double maxDist = tTag.contains(KEY_HYPNOTIC_MAX_DIST) ? tTag.getDouble(KEY_HYPNOTIC_MAX_DIST) : 5.0;

        boolean stillValid = living.isAlive()
                && caster != null
                && caster.isAlive()
                && caster.level() == living.level()
                && caster.distanceTo(living) <= maxDist + 0.5
                && living.hasEffect(ModEffects.CHARMED)
                && ((living.hasLineOfSight(caster) && ModEffects.canSee(living)) || ModEffects.canHear(living));

        if (!stillValid || ticks <= 1) {
            endHypnoticGaze(living, caster);
            return;
        }

        tTag.putInt(KEY_HYPNOTIC_TICKS, ticks - 1);
        living.setDeltaMovement(0.0, living.getDeltaMovement().y, 0.0);
        if (living instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setTarget(null);
        }
    }

    @SubscribeEvent
    public static void onLivingDamageHypnoticGaze(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0F || event.getEntity().level().isClientSide()) return;
        LivingEntity living = event.getEntity();
        if (living.getPersistentData().getInt(KEY_HYPNOTIC_TICKS) > 0) {
            endHypnoticGaze(living, null);
        }
    }

    // =========================================================================
    // 4. ИНСТИНКТИВНОЕ ОЧАРОВАНИЕ (Школа Очарования, 6 ур. — реакция)
    // =========================================================================

    public static LivingEntity consumeLastRedirectedTarget() {
        LivingEntity t = LAST_REDIRECTED_TARGET.get();
        LAST_REDIRECTED_TARGET.remove();
        return t;
    }

    public static boolean consumeReactionAbortedNoTarget() {
        boolean aborted = Boolean.TRUE.equals(REACTION_ABORTED_NO_TARGET.get());
        REACTION_ABORTED_NO_TARGET.set(Boolean.FALSE);
        return aborted;
    }

    public static boolean isRedirectingAttack() {
        return Boolean.TRUE.equals(REDIRECTING_ATTACK.get());
    }

    /**
     * Перенаправляет атаку на ближайшее другое существо в пределах досягаемости атакующего.
     * Возвращает true, если реакция израсходована (спасбросок совершён).
     */
    public static boolean executeRedirectAttack(ServerPlayer defender, LivingEntity attacker,
                                                double maxRangeBlocks, int dc, boolean isMelee, String label) {
        LAST_REDIRECTED_TARGET.remove();
        REACTION_ABORTED_NO_TARGET.set(Boolean.FALSE);

        if (Boolean.TRUE.equals(REDIRECTING_ATTACK.get())) {
            REACTION_ABORTED_NO_TARGET.set(Boolean.TRUE);
            return false;
        }
        if (defender == null || attacker == null || attacker == defender || !attacker.isAlive()) {
            REACTION_ABORTED_NO_TARGET.set(Boolean.TRUE);
            return false;
        }
        if (!ModEffects.canSee(defender) || !defender.hasLineOfSight(attacker)) {
            REACTION_ABORTED_NO_TARGET.set(Boolean.TRUE);
            return false;
        }
        if (defender.distanceTo(attacker) > maxRangeBlocks + 0.5) {
            REACTION_ABORTED_NO_TARGET.set(Boolean.TRUE);
            return false;
        }
        if (isInLongRestList(defender, KEY_INSTINCTIVE_IMMUNE, attacker.getUUID())
                || WeaponManager.isImmuneToCharmed(attacker)) {
            REACTION_ABORTED_NO_TARGET.set(Boolean.TRUE);
            return false;
        }

        double reach = isMelee ? Math.max(4.5, attacker.distanceTo(defender) + 1.5) : 15.0;
        LivingEntity nearest = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (LivingEntity other : defender.level().getEntitiesOfClass(
                LivingEntity.class, attacker.getBoundingBox().inflate(reach))) {
            if (other == defender || other == attacker || !other.isAlive() || other.isSpectator()) {
                continue;
            }
            if (!attacker.hasLineOfSight(other)) {
                continue;
            }
            double dSq = attacker.distanceToSqr(other);
            if (dSq <= reach * reach && dSq < bestDistSqr) {
                bestDistSqr = dSq;
                nearest = other;
            }
        }
        if (nearest == null) {
            REACTION_ABORTED_NO_TARGET.set(Boolean.TRUE);
            return false;
        }

        SpellCombatHelper.SavingThrowOutcome outcome;
        attacker.getPersistentData().putBoolean("DndSaveVsCharmed", true);
        try {
            outcome = SpellCombatHelper.performSavingThrow(
                    defender, attacker, AbilityType.WISDOM, null, dc, false, label != null ? label : "Инстинктивное очарование");
        } finally {
            attacker.getPersistentData().remove("DndSaveVsCharmed");
        }

        if (outcome.succeeded()) {
            addToLongRestList(defender, KEY_INSTINCTIVE_IMMUNE, attacker.getUUID());
            CombatLogManager.logAndSync(
                    "[Умение] Инстинктивное очарование: " + attacker.getName().getString() + " устоял и защищён до долгого отдыха.",
                    defender);
            return true;
        }

        attacker.addEffect(new MobEffectInstance(ModEffects.CHARMED, 120, 0, false, true, true));
        attacker.getPersistentData().putUUID("CharmedSource", defender.getUUID());
        if (attacker instanceof Mob mob) {
            mob.setTarget(nearest);
        }

        LAST_REDIRECTED_TARGET.set(nearest);
        defender.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 1.3F);
        defender.serverLevel().sendParticles(ParticleTypes.HEART,
                attacker.getX(), attacker.getEyeY(), attacker.getZ(),
                6, 0.3, 0.3, 0.3, 0.05);
        CombatLogManager.logAndSync(
                "[Умение] Инстинктивное очарование: атака " + attacker.getName().getString()
                        + " перенаправлена на " + nearest.getName().getString() + ".",
                defender);

        REDIRECTING_ATTACK.set(Boolean.TRUE);
        try {
            attacker.doHurtTarget(nearest);
        } finally {
            REDIRECTING_ATTACK.set(Boolean.FALSE);
        }
        return true;
    }

    // =========================================================================
    // 5. СОБСТВЕННАЯ ИЛЛЮЗОРНОСТЬ (Школа Иллюзии, 10 ур. — реакция)
    // =========================================================================

    public static boolean consumeIllusorySelfForcedMiss() {
        boolean forced = Boolean.TRUE.equals(ILLUSORY_SELF_FORCED_MISS.get());
        ILLUSORY_SELF_FORCED_MISS.set(Boolean.FALSE);
        return forced;
    }

    /**
     * Создаёт иллюзорного двойника между атакующим и волшебником: атака автоматически промахивается
     * (включая критическое попадание) и уничтожает иллюзию.
     */
    public static boolean executeIllusorySelf(ServerPlayer defender, LivingEntity attacker) {
        ILLUSORY_SELF_FORCED_MISS.set(Boolean.FALSE);
        if (defender == null || !defender.isAlive() || attacker == null || attacker == defender) {
            return false;
        }
        ILLUSORY_SELF_FORCED_MISS.set(Boolean.TRUE);
        ServerLevel level = defender.serverLevel();
        Vec3 mid = defender.position().add(attacker.position()).scale(0.5);
        level.sendParticles(ParticleTypes.WITCH, mid.x, defender.getY() + 1.0, mid.z, 18, 0.35, 0.55, 0.35, 0.06);
        level.sendParticles(ParticleTypes.POOF, mid.x, defender.getY() + 1.0, mid.z, 10, 0.25, 0.45, 0.25, 0.02);
        level.playSound(null, mid.x, defender.getY() + 1.0, mid.z,
                SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.9F, 1.25F);
        CombatLogManager.logAndSync(
                "[Умение] Собственная иллюзорность: иллюзорная копия приняла удар от " + attacker.getName().getString() + " — атака автоматически промахивается!",
                defender);
        if (attacker instanceof ServerPlayer spAtk) {
            CombatLogManager.logAndSync(
                    "[Умение] Собственная иллюзорность: ваша атака рассеяла иллюзорную копию " + defender.getName().getString() + " (промах)!",
                    spAtk);
        }
        return true;
    }

    // =========================================================================
    // 6. КАМЕНЬ ПРЕОБРАЗОВАНИЯ (Школа Преобразования, 6 ур.)
    // =========================================================================

    public static boolean isTransmutersStone(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(KEY_TRANSMUTER_STONE);
    }

    public static String getTransmutersStoneBenefit(ItemStack stack) {
        if (!isTransmutersStone(stack)) return "";
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.copyTag().getString(KEY_TRANSMUTER_STONE_BENEFIT) : "";
    }

    public static String getTransmutersStoneElement(ItemStack stack) {
        if (!isTransmutersStone(stack)) return "";
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null ? cd.copyTag().getString(KEY_TRANSMUTER_STONE_ELEMENT) : "";
    }

    public static boolean hasTransmutersStoneBenefit(Player player, String benefit) {
        if (player == null || benefit == null || benefit.isEmpty()) return false;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (benefit.equalsIgnoreCase(getTransmutersStoneBenefit(st))) {
                return true;
            }
        }
        if (player.containerMenu != null && benefit.equalsIgnoreCase(getTransmutersStoneBenefit(player.containerMenu.getCarried()))) {
            return true;
        }
        return false;
    }

    public static boolean hasTransmutersStoneResistance(Player player, com.dndmod.dndmod.weapon.DamageType type) {
        if (player == null || type == null) return false;
        String targetElem = type.name();
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if ("RESISTANCE".equalsIgnoreCase(getTransmutersStoneBenefit(st))
                    && targetElem.equalsIgnoreCase(getTransmutersStoneElement(st))) {
                return true;
            }
        }
        if (player.containerMenu != null) {
            ItemStack carried = player.containerMenu.getCarried();
            if ("RESISTANCE".equalsIgnoreCase(getTransmutersStoneBenefit(carried))
                    && targetElem.equalsIgnoreCase(getTransmutersStoneElement(carried))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStaleTransmutersStone(ItemStack stack, net.minecraft.server.MinecraftServer server) {
        if (!isTransmutersStone(stack)) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        if (!tag.hasUUID(KEY_TRANSMUTER_STONE_OWNER) || !tag.hasUUID(KEY_TRANSMUTER_STONE_UID)) {
            return false;
        }
        UUID ownerUuid = tag.getUUID(KEY_TRANSMUTER_STONE_OWNER);
        UUID stoneUid = tag.getUUID(KEY_TRANSMUTER_STONE_UID);
        UUID activeUid = ACTIVE_STONE_UID_BY_OWNER.get(ownerUuid);
        if (activeUid == null && server != null) {
            ServerPlayer owner = server.getPlayerList().getPlayer(ownerUuid);
            if (owner != null) {
                CompoundTag pTag = HotbarLayoutManager.getPersistedData(owner);
                if (pTag.hasUUID(KEY_ACTIVE_STONE_UID)) {
                    activeUid = pTag.getUUID(KEY_ACTIVE_STONE_UID);
                    ACTIVE_STONE_UID_BY_OWNER.put(ownerUuid, activeUid);
                }
            }
        }
        return activeUid != null && !activeUid.equals(stoneUid);
    }

    public static void createTransmutersStone(ServerPlayer caster, String benefitRaw) {
        if (caster == null) return;
        String normalized = benefitRaw == null ? "DARKVISION" : benefitRaw.trim().toUpperCase(java.util.Locale.ROOT);
        if ("RANDOM_RESISTANCE".equals(normalized)) {
            normalized = "RESISTANCE";
        }
        String element = "";
        if ("RESISTANCE".equals(normalized)) {
            element = TRANSMUTER_RESIST_ELEMENTS.get(caster.getRandom().nextInt(TRANSMUTER_RESIST_ELEMENTS.size()));
        } else if (!"DARKVISION".equals(normalized) && !"SPEED".equals(normalized) && !"CON_SAVE".equals(normalized)) {
            normalized = "DARKVISION";
        }

        UUID ownerUuid = caster.getUUID();
        UUID newUid = UUID.randomUUID();
        ACTIVE_STONE_UID_BY_OWNER.put(ownerUuid, newUid);
        HotbarLayoutManager.getPersistedData(caster).putUUID(KEY_ACTIVE_STONE_UID, newUid);

        // Испаряем все предыдущие Камни преобразования этого владельца у онлайн-игроков и в загруженных чанках
        removePreviousTransmuterStones(caster.getServer(), ownerUuid, newUid);

        // TODO: Заменить временную текстуру/модель ванильного алмаза (Items.DIAMOND) на кастомный ассет Камня преобразования.
        ItemStack stack = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 1);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(KEY_TRANSMUTER_STONE, true);
        tag.putUUID(KEY_TRANSMUTER_STONE_OWNER, ownerUuid);
        tag.putUUID(KEY_TRANSMUTER_STONE_UID, newUid);
        tag.putString(KEY_TRANSMUTER_STONE_BENEFIT, normalized);
        if (!element.isEmpty()) {
            tag.putString(KEY_TRANSMUTER_STONE_ELEMENT, element);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.dndmod.transmuters_stone"));

        if (caster.getMainHandItem().isEmpty()) {
            caster.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else if (!caster.getInventory().add(stack)) {
            caster.drop(stack, false);
        }
        caster.inventoryMenu.broadcastChanges();

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 0.95F);
        caster.serverLevel().sendParticles(ParticleTypes.ENCHANT,
                caster.getX(), caster.getY() + 1.0, caster.getZ(),
                18, 0.35, 0.35, 0.35, 0.12);

        String benefitDetail = element.isEmpty() ? normalized : (normalized + ":" + element);
        CombatLogManager.logAndSync(
                "[Умение] Камень преобразования создан (" + benefitDetail + ").", caster);
    }

    private static void removePreviousTransmuterStones(net.minecraft.server.MinecraftServer server,
                                                       UUID ownerUuid, UUID keepUid) {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean changed = false;
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (isOwnedTransmuterStoneOtherThan(st, ownerUuid, keepUid)) {
                    inv.setItem(i, ItemStack.EMPTY);
                    changed = true;
                }
            }
            ItemStack carried = player.containerMenu.getCarried();
            if (isOwnedTransmuterStoneOtherThan(carried, ownerUuid, keepUid)) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
                changed = true;
            }
            if (changed) {
                player.inventoryMenu.broadcastChanges();
            }
        }
        for (ServerLevel sl : server.getAllLevels()) {
            for (var entity : sl.getAllEntities()) {
                if (entity instanceof ItemEntity itemEntity
                        && isOwnedTransmuterStoneOtherThan(itemEntity.getItem(), ownerUuid, keepUid)) {
                    sl.sendParticles(ParticleTypes.POOF,
                            itemEntity.getX(), itemEntity.getY() + 0.25, itemEntity.getZ(),
                            6, 0.15, 0.15, 0.15, 0.02);
                    itemEntity.discard();
                }
            }
        }
    }

    private static boolean isOwnedTransmuterStoneOtherThan(ItemStack stack, UUID ownerUuid, UUID keepUid) {
        if (!isTransmutersStone(stack)) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        if (!tag.hasUUID(KEY_TRANSMUTER_STONE_OWNER) || !ownerUuid.equals(tag.getUUID(KEY_TRANSMUTER_STONE_OWNER))) {
            return false;
        }
        if (!tag.hasUUID(KEY_TRANSMUTER_STONE_UID)) {
            return true;
        }
        return !keepUid.equals(tag.getUUID(KEY_TRANSMUTER_STONE_UID));
    }

    // =========================================================================
    // 7. УЛУЧШЕННОЕ ОГРАЖДЕНИЕ (Школа Ограждения, 10 ур.)
    // =========================================================================

    /**
     * Возвращает бонус мастерства для проверок характеристик, выполняемых как часть наложения
     * заклинания школы Ограждения (например, Рассеивание магии). Не применяется к спасброскам и броскам атаки.
     */
    public static int getImprovedAbjurationBonus(CharacterData casterData,
                                                 com.dndmod.dndmod.spell.Spell spell,
                                                 boolean alreadyHasProficiency) {
        if (casterData == null || spell == null || alreadyHasProficiency) {
            return 0;
        }
        if (spell.getSchool() != com.dndmod.dndmod.spell.MagicSchool.ABJURATION) {
            return 0;
        }
        if (!casterData.hasFeature(ClassFeatureType.IMPROVED_ABJURATION)) {
            return 0;
        }
        return casterData.getProficiencyBonus();
    }

    // =========================================================================
    // Списки иммунитетов до долгого отдыха
    // =========================================================================

    private static boolean isInLongRestList(ServerPlayer caster, String key, UUID targetUuid) {
        if (caster == null || targetUuid == null) return false;
        CompoundTag pTag = HotbarLayoutManager.getPersistedData(caster);
        if (!pTag.contains(key, Tag.TAG_LIST)) return false;
        String idStr = targetUuid.toString();
        ListTag list = pTag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (idStr.equals(list.getString(i))) return true;
        }
        return false;
    }

    private static void addToLongRestList(ServerPlayer caster, String key, UUID targetUuid) {
        if (caster == null || targetUuid == null) return;
        CompoundTag pTag = HotbarLayoutManager.getPersistedData(caster);
        ListTag list = pTag.contains(key, Tag.TAG_LIST) ? pTag.getList(key, Tag.TAG_STRING) : new ListTag();
        String idStr = targetUuid.toString();
        for (int i = 0; i < list.size(); i++) {
            if (idStr.equals(list.getString(i))) return;
        }
        list.add(StringTag.valueOf(idStr));
        pTag.put(key, list);
    }

    public static void clearLongRestImmunities(ServerPlayer player) {
        if (player == null) return;
        CompoundTag pTag = HotbarLayoutManager.getPersistedData(player);
        pTag.remove(KEY_HYPNOTIC_IMMUNE);
        pTag.remove(KEY_INSTINCTIVE_IMMUNE);
    }
}

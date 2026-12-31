package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.DragonAncestry;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.event.WildShapeManager;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Обрабатывает активацию классовых и метамагических особенностей (FeatureSpell),
 * вынесенную из {@link com.dndmod.dndmod.network.packet.CastSpellPacket}.
 */
public final class FeatureAbilityHandler {

    private FeatureAbilityHandler() {
    }

    /**
     * Пытается обработать применение особенности (второе дыхание, всплеск действий, дикий облик, ярость, рывок, метамагия и т.д.).
     * @return {@code true}, если способность полностью обработана (успешно или с отказом) и дальнейшая логика заклинаний не требуется.
     */
    public static boolean tryHandle(ServerPlayer player, CharacterData data, Spell spell, int activeLayout, boolean isCreative) {
        String id = spell.getId();

        if ("second_wind".equals(id)) {
            handleSecondWind(player, data, activeLayout, isCreative);
            return true;
        }
        if ("action_surge".equals(id)) {
            handleActionSurge(player, isCreative);
            return true;
        }
        if ("reckless_attack".equals(id) || "frenzy_attack".equals(id) || "war_magic_attack".equals(id)) {
            return true;
        }

        if (player.getPersistentData().contains("GaseousFormExpiry")) {
            return true;
        }

        // БАГФИКС: Ранее «Пугающее присутствие» (intimidating_presence) Берсерка блокировалось во время Ярости.
        // ПРИЧИНА: Это немагическое классовое умение, которое не было добавлено в список разрешённых при RageTicks > 0.
        if (player.getPersistentData().getInt("RageTicks") > 0
                && !"rage".equals(id) && !"frenzy".equals(id) && !"frenzy_attack".equals(id)
                && !"dash".equals(id) && !"phantom_eyes".equals(id)
                && !"intimidating_presence".equals(id) && !id.startsWith("dragon_breath")) {
            return true;
        }

        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        boolean isRevert = "revert_form".equals(id);
        boolean isWildShapeAbility = WildShapeFormRegistry.isWildShape(id);

        if ("druid_recovery".equals(id) && activeShape.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.dndmod.must_be_wild_shape"), true);
            return true;
        }

        if (!activeShape.isEmpty() && !isRevert && !isWildShapeAbility && !"dash".equals(id) && !"druid_recovery".equals(id)) {
            WildShapeManager.revertWildShape(player, data);
            return true;
        }

        if (isRevert) {
            if (!activeShape.isEmpty()) {
                WildShapeManager.revertWildShape(player, data);
            }
            return true;
        }

        if (isWildShapeAbility) {
            handleWildShape(player, data, id, isCreative);
            return true;
        }
        if ("rage".equals(id)) {
            handleRage(player, data, activeLayout, isCreative);
            return true;
        }
        if ("frenzy".equals(id)) {
            handleFrenzy(player, activeLayout, isCreative);
            return true;
        }
        if ("dash".equals(id)) {
            handleDash(player, data, activeLayout, isCreative);
            return true;
        }
        if ("elemental_affinity".equals(id)) {
            handleElementalAffinity(player, data, activeLayout, isCreative);
            return true;
        }
        if ("tides_of_chaos".equals(id)) {
            handleTidesOfChaos(player, activeLayout, isCreative);
            return true;
        }
        if (MetamagicRegistry.isMetamagic(id)) {
            handleMetamagic(player, data, id, isCreative);
            return true;
        }

        return false;
    }

    private static void handleSecondWind(ServerPlayer player, CharacterData data, int activeLayout, boolean isCreative) {
        if (!isCreative && ModEvents.getPersistedData(player).getBoolean("SecondWindUsed")) {
            player.displayClientMessage(Component.translatable("message.dndmod.second_wind_used"), true);
            return;
        }
        if (!isCreative) {
            ModEvents.getPersistedData(player).putBoolean("SecondWindUsed", true);
        }

        int warriorLevel = data.getLevel();
        int healRoll = WeaponManager.roll(10);
        int totalHeal = healRoll + warriorLevel;
        player.heal((float) totalHeal);

        CombatLogManager.logAndSync("Второе дыхание: восстановлено " + totalHeal + " ОЗ (" + healRoll + " + " + warriorLevel + ").", player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.2f);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(),
                    15, 0.5, 0.5, 0.5, 0.15);
        }

        applyCooldown(player, activeLayout, isCreative);
    }

    private static void handleActionSurge(ServerPlayer player, boolean isCreative) {
        if (!isCreative && ModEvents.getPersistedData(player).getBoolean("ActionSurgeUsed")) {
            player.displayClientMessage(Component.translatable("message.dndmod.action_surge_used"), true);
            return;
        }
        if (!isCreative) {
            ModEvents.getPersistedData(player).putBoolean("ActionSurgeUsed", true);
        }

        player.getPersistentData().remove("MeleeSlowdownExpiry");
        player.getPersistentData().remove("MeleeSlowdownItem");
        var attackSpeedAttr = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attackSpeedAttr != null) {
            attackSpeedAttr.removeModifier(ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID);
        }
        player.resetAttackStrengthTicker();

        // БАГФИКС: «Всплеск действий» сбрасывал только DndLayout1Cooldown, оставляя боевой кулдаун DndLayout1CombatCooldown.
        // ПРИЧИНА: При отправке 2-аргументного SyncLayoutCooldownsPacket(0, cd2) значение cd1Combat приравнивалось к 0 на клиенте,
        // но на сервере DndLayout1CombatCooldown оставался ненулевым и продолжал блокировать атаки/приёмы.
        player.getPersistentData().putInt("DndLayout1Cooldown", 0);
        player.getPersistentData().putInt("DndLayout1CombatCooldown", 0);
        int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
        PacketDistributor.sendToPlayer(player, new SyncLayoutCooldownsPacket(0, cd2, 0));

        player.getPersistentData().putBoolean("SavageAttackerUsedInCycle", false);
        player.getPersistentData().putBoolean("ColossusSlayerUsedInCycle", false);
        player.getPersistentData().putBoolean("HordeBreakerUsedInCycle", false);

        CombatLogManager.logAndSync("Всплеск действий! Все перезарядки действий сброшены.", player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 1.0f, 1.4f);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(),
                    20, 0.5, 0.5, 0.5, 0.2);
        }
    }

    private static void handleWildShape(ServerPlayer player, CharacterData data, String spellId, boolean isCreative) {
        String formId = spellId.replace("wild_shape_", "");
        WildShapeFormRegistry.FormInfo formInfo = WildShapeFormRegistry.getForm(formId);
        if (formInfo == null) {
            return;
        }
        if (!isCreative) {
            int charges = data.getClassResourceCharges();
            int cost = ("blaze".equals(formId) || "breeze".equals(formId)) ? 2 : 1;
            if (charges < cost) {
                player.displayClientMessage(Component.translatable("message.dndmod.insufficient_wild_shape_charges", cost), true);
                return;
            }
            data.setClassResourceCharges(charges - cost);
            PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
        }
        WildShapeManager.applyWildShape(player, data, formInfo);
    }

    private static void handleRage(ServerPlayer player, CharacterData data, int activeLayout, boolean isCreative) {
        if (ModEvents.isWearingDndHeavyArmor(player)) {
            player.displayClientMessage(Component.translatable("message.dndmod.rage_heavy_armor"), true);
            return;
        }
        if (player.getPersistentData().getInt("RageTicks") > 0) {
            return;
        }
        if (!isCreative) {
            int charges = data.getClassResourceCharges();
            if (charges <= 0) {
                player.displayClientMessage(Component.translatable("message.dndmod.no_rage_charges"), true);
                return;
            }
            data.setClassResourceCharges(charges - 1);
            PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
            applyCooldown(player, activeLayout, false);
        }

        DamageRelations.setStatusTick(player, "RageTicks", 1200);
        player.getPersistentData().putInt("RageIdleTicks", 0);
        ConcentrationManager.terminateConcentration(player);
        com.dndmod.dndmod.character.ClassFeatureMechanicsManager.onRageStart(player, data);

        CombatLogManager.logAndSync("Варвар входит в ярость!", player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.0f, 0.8f);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(),
                    10, 0.5, 0.5, 0.5, 0.1);
        }
    }

    private static void handleFrenzy(ServerPlayer player, int activeLayout, boolean isCreative) {
        if (player.getPersistentData().getInt("RageTicks") <= 0) {
            player.displayClientMessage(Component.translatable("message.dndmod.must_be_raging"), true);
            return;
        }
        if (player.getPersistentData().getBoolean("FrenzyActive")) {
            return;
        }
        applyCooldown(player, activeLayout, isCreative);
        player.getPersistentData().putBoolean("FrenzyActive", true);
        // ФИКС БАГА: Клиент не получал состояние Бешенства варвара, поэтому HUD не мог отличить Бешенство от обычной Ярости.
        // ПРИЧИНА СБОЯ: FrenzyActive записывался только в серверный NBT без синхронизации через DamageRelations.setStatusTick.
        DamageRelations.setStatusTick(player, "FrenzyTicks", 1);
        CombatLogManager.logAndSync("Варвар впадает в бешенство!", player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.0f, 1.2f);
    }

    private static void handleDash(ServerPlayer player, CharacterData data, int activeLayout, boolean isCreative) {
        // БАГФИКС: Плут с умением «Хитрое действие» (Cunning Action, 2 ур.) не мог использовать «Рывок» бонусным действием на раскладке Z.
        // ПРИЧИНА СБОЯ: В handleDash проверялась только комбинация варвара (totem_phantom в ярости с ожерельем из мембраны фантома).
        boolean isPhantomTotemDash = data.hasSubclassOption("totem_phantom")
                && player.getPersistentData().getInt("RageTicks") > 0
                && ModEvents.isWearingAccessory(player, ModItems.MEMBRANE_NECKLESS.get())
                && !ModEvents.isWearingDndHeavyArmor(player);
        boolean canBonusDash = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.CUNNING_ACTION)
                || isPhantomTotemDash;

        if (activeLayout == 2 && !canBonusDash) {
            player.displayClientMessage(Component.translatable("message.dndmod.dash_bonus_conditions"), true);
            return;
        }
        if (!isCreative) {
            int currentFood = player.getFoodData().getFoodLevel();
            if (currentFood < 1) {
                player.displayClientMessage(Component.translatable("message.dndmod.not_enough_hunger", 1), true);
                return;
            }
            player.getFoodData().setFoodLevel(currentFood - 1);
        }
        applyCooldown(player, activeLayout, isCreative);
        DamageRelations.setStatusTick(player, "DashTicks", 120);
        if (canBonusDash && activeLayout == 2) {
            CombatLogManager.logAndSync(data.getCharacterName() + " совершает рывок бонусным действием!", player);
        } else {
            CombatLogManager.logAndSync(data.getCharacterName() + " совершает рывок!", player);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static void handleElementalAffinity(ServerPlayer player, CharacterData data, int activeLayout, boolean isCreative) {
        if (!isCreative) {
            int charges = data.getClassResourceCharges();
            if (charges < 1) {
                player.displayClientMessage(Component.translatable("message.dndmod.no_sorcery_points"), true);
                return;
            }
            data.setClassResourceCharges(charges - 1);
            PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
            applyCooldown(player, activeLayout, false);
        }

        DragonAncestry ancestry = DragonAncestry.fromId(data.getDragonAncestry());
        if (ancestry == DragonAncestry.NONE) {
            ancestry = DragonAncestry.RED;
            data.setDragonAncestry("red");
            PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
        }

        DamageRelations.setStatusTick(player, "ElementalAffinityTicks", 72000);
        String resName = (ancestry.getDamageType() != null)
                ? ancestry.getDamageType().getDisplayNameRu() : "стихийному урону";

        CombatLogManager.logAndSync(data.getCharacterName() + " активирует Родство со стихией: получено сопротивление к " + resName + " на 1 час.", player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 1.2f);
        if (player.level() instanceof ServerLevel serverLevel) {
            Vector3f pColor = ancestry.getParticleColor();
            DustParticleOptions dust = new DustParticleOptions(pColor, 1.5f);
            serverLevel.sendParticles(dust, player.getX(), player.getY() + 1.0, player.getZ(),
                    40, 0.5, 0.5, 0.5, 0.1);
        }
    }

    private static void handleTidesOfChaos(ServerPlayer player, int activeLayout, boolean isCreative) {
        if (!isCreative && player.getPersistentData().getBoolean("TidesOfChaosUsed")) {
            player.displayClientMessage(Component.translatable("message.dndmod.tides_of_chaos_used"), true);
            return;
        }
        player.getPersistentData().putBoolean("TidesOfChaosActive", true);
        applyCooldown(player, activeLayout, isCreative);

        CombatLogManager.logAndSync(player.getName().getString() + " активирует Поток хаоса: преимущество на следующий бросок или спасбросок d20!", player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.2f);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(),
                    30, 0.5, 0.5, 0.5, 0.5);
        }
    }

    private static void handleMetamagic(ServerPlayer player, CharacterData data, String id, boolean isCreative) {
        MetamagicRegistry.MetamagicInfo metaInfo = MetamagicRegistry.getInfo(id);
        int requiredSp = metaInfo != null ? metaInfo.baseCost() : 1;
        if (!isCreative && data.getClassResourceCharges() < requiredSp) {
            player.displayClientMessage(Component.translatable("message.dndmod.not_enough_sp", requiredSp), true);
            return;
        }

        String currentActive = player.getPersistentData().getString("ActiveMetamagic");
        long expiry = player.getPersistentData().getLong("ActiveMetamagicExpiryTick");

        if (id.equals(currentActive) && player.level().getGameTime() <= expiry) {
            player.getPersistentData().remove("ActiveMetamagic");
            player.getPersistentData().remove("ActiveMetamagicExpiryTick");
            PacketDistributor.sendToPlayer(player, new SyncActiveMetamagicPacket("", 0));
            CombatLogManager.logAndSync(player.getName().getString() + " деактивирует метамагию " + (metaInfo != null ? metaInfo.nameRu() : id) + ".", player);
        } else {
            long newExpiry = player.level().getGameTime() + 600;
            player.getPersistentData().putString("ActiveMetamagic", id);
            player.getPersistentData().putLong("ActiveMetamagicExpiryTick", newExpiry);
            PacketDistributor.sendToPlayer(player, new SyncActiveMetamagicPacket(id, newExpiry));
            CombatLogManager.logAndSync(player.getName().getString() + " активирует метамагию: " + (metaInfo != null ? metaInfo.nameRu() : id) + " (на 30 секунд).", player);

            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.4f);
            if (player.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(),
                        25, 0.4, 0.4, 0.4, 0.1);
            }
        }
    }

    private static void applyCooldown(ServerPlayer player, int activeLayout, boolean isCreative) {
        if (isCreative) {
            return;
        }
        if (activeLayout == 1) {
            ModEvents.triggerLayout1Cooldown(player, false);
        } else if (activeLayout == 2) {
            ModEvents.triggerLayout2Cooldown(player);
        }
    }
}

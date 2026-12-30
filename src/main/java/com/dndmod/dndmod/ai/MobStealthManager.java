package com.dndmod.dndmod.ai;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Центральный менеджер системы стелса D&D мода.
 *
 * Хранит состояние обнаружения через NBT на самом мобе (getPersistentData()),
 * что обеспечивает сохранность через перезагрузку чанков без дополнительных Capability.
 *
 * Публичное API для заклинаний и событий:
 *   forceKnowPlayer()  — моб игнорирует FOV и всегда "видит" этого игрока
 *   forceIgnorePlayer() — моб не может взять этого игрока в цель
 *   clearOverride()    — снять форс-оверрайды
 *   isInFOV()          — проверить угол взгляда + LoS
 *   updateLastKnownPosition() — обновить LKP пока цель видна
 *   activateLKPPursuit() / clearLKP() — управление LKP-погоней
 */
public class MobStealthManager {

    private MobStealthManager() {}

    // ── Константы ──────────────────────────────────────────────────────────────
    /** Угол обзора моба: ±45° от направления взгляда = конус 90°. */
    public static final float DEFAULT_FOV_DEGREES = 90f;
    /** Тиков до забывания LKP (400 тиков = 20 секунд). */
    public static final int LKP_EXPIRE_TICKS = 400;

    // ── NBT-ключи ──────────────────────────────────────────────────────────────
    private static final String FORCE_KNOW_UUID   = "DndForceKnowUUID";
    private static final String FORCE_IGNORE_UUID  = "DndForceIgnoreUUID";
    private static final String LKP_X             = "DndLkpX";
    private static final String LKP_Y             = "DndLkpY";
    private static final String LKP_Z             = "DndLkpZ";
    private static final String LKP_TIME          = "DndLkpTime";
    private static final String LKP_ACTIVE        = "DndLkpActive";
    private static final String LKP_GOAL_ADDED    = "DndLkpGoalAdded";
    private static final String ATTACK_REVEAL     = "DndAttackReveal";

    // ══════════════════════════════════════════════════════════════════════════
    // Форс-оверрайды
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Заставляет моба "знать" местоположение игрока принудительно —
     * FOV и LoS проверки пропускаются.
     * Применение: заклинание-маяк, Hunter's Mark, магическая метка и т.д.
     */
    public static void forceKnowPlayer(Mob mob, UUID playerUUID) {
        mob.getPersistentData().putUUID(FORCE_KNOW_UUID, playerUUID);
    }

    /**
     * Запрещает мобу воспринимать конкретного игрока как цель.
     * Применение: Mislead — пока клон активен, игрок скрыт от мобов.
     */
    public static void forceIgnorePlayer(Mob mob, UUID playerUUID) {
        mob.getPersistentData().putUUID(FORCE_IGNORE_UUID, playerUUID);
    }

    /** Снимает все форс-оверрайды с моба. */
    public static void clearOverride(Mob mob) {
        CompoundTag tag = mob.getPersistentData();
        tag.remove(FORCE_KNOW_UUID);
        tag.remove(FORCE_IGNORE_UUID);
    }

    /** True если этот игрок принудительно "виден" мобу. */
    public static boolean isForceKnowing(Mob mob, Player player) {
        CompoundTag tag = mob.getPersistentData();
        return tag.hasUUID(FORCE_KNOW_UUID)
                && tag.getUUID(FORCE_KNOW_UUID).equals(player.getUUID());
    }

    /** True если этот игрок принудительно скрыт от моба. */
    public static boolean isForceIgnoring(Mob mob, Player player) {
        CompoundTag tag = mob.getPersistentData();
        return tag.hasUUID(FORCE_IGNORE_UUID)
                && tag.getUUID(FORCE_IGNORE_UUID).equals(player.getUUID());
    }

    // ══════════════════════════════════════════════════════════════════════════
    // FOV — Поле Зрения
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Возвращает true если игрок находится в конусе зрения моба И на прямой видимости.
     *
     * Алгоритм:
     *   1. Вычисляем единичный вектор взгляда моба (getLookAngle)
     *   2. Вычисляем вектор от глаз моба к глазам игрока
     *   3. Dot-product: если >= cos(45°) — игрок в конусе ±45°
     *   4. Дополнительно: hasLineOfSight — стены блокируют зрение
     */
    public static boolean isInFOV(Mob mob, Player player) {
        Vec3 mobLook  = mob.getLookAngle();
        Vec3 toPlayer = player.getEyePosition()
                .subtract(mob.getEyePosition())
                .normalize();
        double dot     = mobLook.dot(toPlayer);
        double cosHalf = Math.cos(Math.toRadians(DEFAULT_FOV_DEGREES / 2.0));
        return dot >= cosHalf && mob.hasLineOfSight(player);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Последняя Известная Позиция (LKP)
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Обновляет LKP — вызывается каждые 10 тиков пока моб видит игрока-цель.
     */
    public static void updateLastKnownPosition(Mob mob, Player player) {
        updateLastKnownPosition(mob, player.position());
    }

    /** Обновляет LKP произвольной точкой (например, для группового оповещения союзников). */
    public static void updateLastKnownPosition(Mob mob, Vec3 pos) {
        CompoundTag tag = mob.getPersistentData();
        tag.putDouble(LKP_X, pos.x);
        tag.putDouble(LKP_Y, pos.y);
        tag.putDouble(LKP_Z, pos.z);
        tag.putLong(LKP_TIME, mob.level().getGameTime());
    }

    /** True если LKP записан и не устарел (меньше LKP_EXPIRE_TICKS тиков назад). */
    public static boolean hasRecentLKP(Mob mob) {
        CompoundTag tag = mob.getPersistentData();
        if (!tag.contains(LKP_X)) return false;
        long delta = mob.level().getGameTime() - tag.getLong(LKP_TIME);
        return delta < LKP_EXPIRE_TICKS;
    }

    /** Возвращает последнюю записанную позицию, или null если нет данных. */
    public static Vec3 getLKP(Mob mob) {
        CompoundTag tag = mob.getPersistentData();
        if (!tag.contains(LKP_X)) return null;
        return new Vec3(
                tag.getDouble(LKP_X),
                tag.getDouble(LKP_Y),
                tag.getDouble(LKP_Z)
        );
    }

    /** True если MobGoToLKPGoal сейчас активна (LKP-погоня). */
    public static boolean getLKPActive(Mob mob) {
        return mob.getPersistentData().getBoolean(LKP_ACTIVE);
    }

    /** Активирует LKP-погоню — вызывается при потере цели. */
    public static void activateLKPPursuit(Mob mob) {
        mob.getPersistentData().putBoolean(LKP_ACTIVE, true);
    }

    /** Деактивирует LKP-погоню и очищает записанные координаты. */
    public static void clearLKP(Mob mob) {
        CompoundTag tag = mob.getPersistentData();
        tag.putBoolean(LKP_ACTIVE, false);
        tag.remove(LKP_X);
        tag.remove(LKP_Y);
        tag.remove(LKP_Z);
        tag.remove(LKP_TIME);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Регистрация Goal
    // ══════════════════════════════════════════════════════════════════════════

    /** True если MobGoToLKPGoal уже добавлен в goalSelector этого моба. */
    public static boolean isLKPGoalRegistered(Mob mob) {
        return mob.getPersistentData().getBoolean(LKP_GOAL_ADDED);
    }

    /** Помечает что MobGoToLKPGoal успешно зарегистрирован. */
    public static void markLKPGoalRegistered(Mob mob) {
        mob.getPersistentData().putBoolean(LKP_GOAL_ADDED, true);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Раскрытие позиции атакой
    // ══════════════════════════════════════════════════════════════════════════

    /** Ставит одноразовый флаг обхода FOV-фильтра при следующей смене цели моба. */
    private static void markAttackReveal(Mob mob) {
        mob.getPersistentData().putBoolean(ATTACK_REVEAL, true);
    }

    /** Считывает и сбрасывает флаг раскрытия атакой (одноразовое использование). */
    public static boolean consumeAttackReveal(Mob mob) {
        CompoundTag tag = mob.getPersistentData();
        boolean revealed = tag.getBoolean(ATTACK_REVEAL);
        if (revealed) tag.remove(ATTACK_REVEAL);
        return revealed;
    }

    /**
     * Раскрывает позицию игрока мобу при попытке/успехе атаки, даже если моб вне FOV/LoS:
     * ставит одноразовый флаг обхода и принудительно назначает игрока целью.
     * Для NeutralMob также запускает ванильный перманентный гнев (агрессия сохраняется).
     */
    public static void revealToAttacker(Mob mob, Player player) {
        // ОТ КАКОГО БАГА ФИКС: Мобы пытаются атаковать игрока в креативе/наблюдателе при различных проверках обнаружения.
        // ПОЧЕМУ БАГ ПРОИСХОДИЛ: revealToAttacker принудительно вызывал mob.setTarget(player) без проверки режима игры игрока.
        if (player.isCreative() || player.isSpectator()) return;

        markAttackReveal(mob);
        if (mob instanceof NeutralMob neutralMob) {
            neutralMob.setPersistentAngerTarget(player.getUUID());
            neutralMob.startPersistentAngerTimer();
        }
        mob.setTarget(player);
        mob.getPersistentData().remove(ATTACK_REVEAL);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // СИСТЕМА СКРЫТНОСТИ И УКРЫТИЙ (Heavily Obscured Area)
    // ══════════════════════════════════════════════════════════════════════════

    /** Высокая растительность, скрывающая обычных персонажей (2 блока в высоту). */
    public static boolean isHeavyVegetationCover(BlockState state) {
        Block block = state.getBlock();
        if (state.is(net.minecraft.tags.BlockTags.TALL_FLOWERS)) return true;
        return block == Blocks.TALL_GRASS || block == Blocks.LARGE_FERN;
    }

    /** Низкая растительность в 1 блок — укрытие для Легконогого полурослика (Естественная скрытность). */
    public static boolean isOneBlockGrassCover(BlockState state) {
        Block block = state.getBlock();
        if (state.is(net.minecraft.tags.BlockTags.FLOWERS)) return true;
        return block == Blocks.SHORT_GRASS
                || block == Blocks.FERN
                || block == Blocks.DEAD_BUSH
                || block == Blocks.PINK_PETALS
                || block == Blocks.MOSS_CARPET;
    }

    /** Расширенные природные укрытия (листва, лианы, тростник, бамбук и т.п.) для Лесного эльфа (Маскировка в дикой природе). */
    public static boolean isExtendedNaturalCover(BlockState state) {
        Block block = state.getBlock();
        if (state.is(net.minecraft.tags.BlockTags.LEAVES)) return true;
        if (state.is(net.minecraft.tags.BlockTags.CLIMBABLE)) return true; // Лианы
        if (block == Blocks.SUGAR_CANE
                || block == Blocks.BAMBOO
                || block == Blocks.SWEET_BERRY_BUSH
                || block == Blocks.BIG_DRIPLEAF
                || block == Blocks.KELP
                || block == Blocks.KELP_PLANT) return true;
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
        if (id != null) {
            String path = id.getPath();
            if (path.contains("vines") || path.contains("roots") || path.contains("fungus") || path.contains("sprouts")) return true;
        }
        return false;
    }

    /** Определяет, относится ли блок к растительности, которая может служить укрытием. */
    public static boolean isVegetationCover(BlockState state) {
        return isHeavyVegetationCover(state) || isOneBlockGrassCover(state) || isExtendedNaturalCover(state);
    }

    private static boolean matchesCoverForPlayer(BlockState state, boolean naturalStealth, boolean maskOfTheWild) {
        if (isHeavyVegetationCover(state)) return true;
        if (naturalStealth && isOneBlockGrassCover(state)) return true;
        if (maskOfTheWild && isExtendedNaturalCover(state)) return true;
        return false;
    }

    /** Проверяет наличие подходящих блоков растительности (укрытия) на прямой линии между двумя точками. */
    public static boolean hasVegetationCoverBetween(Level level, Vec3 from, Vec3 to) {
        return hasVegetationCoverBetween(level, from, to, true, true);
    }

    public static boolean hasVegetationCoverBetween(Level level, Vec3 from, Vec3 to,
                                                    boolean naturalStealth, boolean maskOfTheWild) {
        double distance = from.distanceTo(to);
        if (distance < 0.5) return false;
        int samples = (int) Math.ceil(distance / 0.5);
        for (int i = 1; i < samples; i++) {
            Vec3 point = from.lerp(to, (double) i / samples);
            BlockPos pos = BlockPos.containing(point);
            if (matchesCoverForPlayer(level.getBlockState(pos), naturalStealth, maskOfTheWild)) {
                return true;
            }
        }
        return false;
    }

    /** Проверяет, заслонен ли игрок от взора моба с учётом расовых особенностей скрытности. */
    public static boolean isPlayerObscuredFrom(ServerPlayer player, Mob mob) {
        // 1. Вода полностью покрывает тело игрока (глаза под водой)
        if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) {
            return true;
        }
        Level level = player.level();
        boolean naturalStealth = com.dndmod.dndmod.character.RacialTraitsHelper.hasNaturalStealth(player);
        boolean maskOfTheWild = com.dndmod.dndmod.character.RacialTraitsHelper.hasMaskOfTheWild(player);

        // 2. Лесной эльф (Маскировка в дикой природе): может прятаться во время грозы независимо от биома.
        if (maskOfTheWild && level.isThundering()) {
            return true;
        }

        // 3. Легконогий полурослик (Естественная скрытность): может прятаться за существами среднего размера и больше.
        if (naturalStealth) {
            net.minecraft.world.phys.AABB searchBox = player.getBoundingBox().inflate(2.5);
            for (net.minecraft.world.entity.LivingEntity other : level.getEntitiesOfClass(
                    net.minecraft.world.entity.LivingEntity.class, searchBox,
                    e -> e != player && e != mob && e.isAlive())) {
                if (com.dndmod.dndmod.character.CreatureSize.get(other).ordinal()
                        >= com.dndmod.dndmod.character.CreatureSize.MEDIUM.ordinal()) {
                    return true;
                }
            }
        }

        // 4. Игрок стоит непосредственно внутри подходящей растительности (ноги или голова)
        BlockPos feetPos = player.blockPosition();
        BlockPos headPos = feetPos.above();
        if (matchesCoverForPlayer(level.getBlockState(feetPos), naturalStealth, maskOfTheWild)
                || matchesCoverForPlayer(level.getBlockState(headPos), naturalStealth, maskOfTheWild)) {
            return true;
        }

        // 5. Линия зрения между глазами моба и телом игрока пересекается подходящей растительностью
        Vec3 mobEye = mob.getEyePosition();
        Vec3 playerEye = player.getEyePosition();
        Vec3 playerCenter = player.position().add(0, player.getBbHeight() / 2.0, 0);
        return hasVegetationCoverBetween(level, mobEye, playerEye, naturalStealth, maskOfTheWild)
                || hasVegetationCoverBetween(level, mobEye, playerCenter, naturalStealth, maskOfTheWild);
    }

    /** Возвращает модификатор Мудрости моба. */
    public static int getMobWisdomModifier(Mob mob) {
        var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(mob);
        if (mobScores != null) {
            return mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
        }
        return 0;
    }

    /** Выполняет бросок d20 на Скрытность игрока со всеми применимыми модификаторами D&D. */
    public static int getStealthRollValue(ServerPlayer player, com.dndmod.dndmod.character.CharacterData data) {
        // БАГФИКС: Учтены помеха на Скрытность от тяжелой брони и помеха от эффекта Отравлен с корректной отменой преимуществ.
        // ПРИЧИНА: Ранее проверялось только невладение броней, без тяжелой брони и яда.
        boolean hasAdv = false;
        boolean hasDisadv = false;
        if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, data.getCharacterClass())) {
            hasDisadv = true;
        }
        if (com.dndmod.dndmod.item.ArmorRegistry.isWearingHeavyArmor(player)) {
            hasDisadv = true;
        }
        if (player.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
            hasDisadv = true;
        }
        if (player.getPersistentData().getBoolean("HasBlessingOfTheTrickster")) {
            long expiry = player.getPersistentData().getLong("BlessingOfTheTricksterExpiry");
            if (player.level().getGameTime() <= expiry) {
                hasAdv = true;
            }
        }
        // Высокая скрытность (Вор, 9 ур.): преимущество на проверки Ловкости (Скрытность).
        if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SUPREME_SNEAK)) {
            hasAdv = true;
        }
        if (player.getPersistentData().getInt("ExhaustionLevel") >= 1) {
            hasDisadv = true;
        }

        com.dndmod.dndmod.weapon.RollType rollType = (hasAdv && hasDisadv)
                ? com.dndmod.dndmod.weapon.RollType.NORMAL
                : (hasAdv ? com.dndmod.dndmod.weapon.RollType.ADVANTAGE
                : (hasDisadv ? com.dndmod.dndmod.weapon.RollType.DISADVANTAGE
                : com.dndmod.dndmod.weapon.RollType.NORMAL));
        rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomSkillModifiers(
                player, com.dndmod.dndmod.character.Skill.STEALTH, rollType);

        com.dndmod.dndmod.weapon.D20RollResult rollResult = com.dndmod.dndmod.weapon.WeaponManager.rollD20(
                player,
                rollType,
                data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING,
                com.dndmod.dndmod.weapon.WeaponManager.RollContext.STEALTH
        );

        int roll = rollResult.getFinalRoll();
        int abilityMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY);
        boolean isProficient = data.hasProficiency(com.dndmod.dndmod.character.Skill.STEALTH);
        int profBonus = isProficient ? data.getProficiencyBonus() : 0;
        if (data.hasExpertise(com.dndmod.dndmod.character.Skill.STEALTH)) {
            profBonus *= 2;
        }
        if (!isProficient) {
            if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.REMARKABLE_ATHLETE)) {
                profBonus = (data.getProficiencyBonus() + 1) / 2;
            } else if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.JACK_OF_ALL_TRADES)) {
                profBonus = data.getProficiencyBonus() / 2;
            }
        }
        int total = roll + abilityMod + profBonus;

        // ФИКС БАГА: Проверка скрытности в комбат-логе не переводилась на английский, не соответствовала общему
        // многострочному стилю и не отображала 3D-кубы (в т.ч. парные при преимуществе/помехе).
        // ПРИЧИНА: Запись формировалась одной захардкоженной русской строкой с "d20 (X)" вместо формата "d20: X".
        StringBuilder sb = new StringBuilder();
        sb.append("Stealth Check\n");
        sb.append("d20: ").append(rollResult.getFormattedRolls()).append("\n");
        sb.append("Dexterity Modifier: ").append(abilityMod >= 0 ? "+" + abilityMod : String.valueOf(abilityMod)).append("\n");
        if (isProficient) {
            sb.append("Proficiency Bonus: +").append(profBonus).append("\n");
        } else if (profBonus > 0 && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.REMARKABLE_ATHLETE)) {
            sb.append("Remarkable Athlete Bonus: +").append(profBonus).append("\n");
        } else if (profBonus > 0 && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.JACK_OF_ALL_TRADES)) {
            sb.append("Jack of All Trades Bonus: +").append(profBonus).append("\n");
        }
        sb.append("Result: ").append(total);
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sb.toString(), player);

        return total;
    }

    /** Проверяет, скрыт ли в данный момент игрок от конкретного моба. */
    public static boolean isPlayerHiddenFromMob(ServerPlayer player, Mob mob) {
        if (!player.isShiftKeyDown()) return false;
        CompoundTag tag = player.getPersistentData();
        if (!tag.contains("DndStealthActiveRoll")) return false;
        if (!isPlayerObscuredFrom(player, mob)) return false;
        
        int roll = tag.getInt("DndStealthActiveRoll");
        int wisdomMod = getMobWisdomModifier(mob);
        int passivePerception = 10 + wisdomMod;
        return roll >= passivePerception;
    }

    /** Проверяет, активен ли кулдаун скрытности для конкретного моба. */
    public static boolean isStealthCooldownActive(ServerPlayer player, Mob mob) {
        CompoundTag tag = player.getPersistentData();
        if (!tag.contains("DndStealthCooldowns")) return false;
        CompoundTag cooldowns = tag.getCompound("DndStealthCooldowns");
        String uuidStr = mob.getUUID().toString();
        if (!cooldowns.contains(uuidStr)) return false;
        long now = player.level().getGameTime();
        long expiry = cooldowns.getLong(uuidStr);
        if (now >= expiry) {
            cooldowns.remove(uuidStr);
            if (cooldowns.isEmpty()) {
                tag.remove("DndStealthCooldowns");
            }
            return false;
        }
        return true;
    }

    /** Устанавливает кулдаун скрытности против конкретного моба. */
    public static void setStealthCooldown(ServerPlayer player, Mob mob, long durationTicks) {
        CompoundTag tag = player.getPersistentData();
        CompoundTag cooldowns = tag.contains("DndStealthCooldowns")
                ? tag.getCompound("DndStealthCooldowns")
                : new CompoundTag();
        long now = player.level().getGameTime();
        // ФИКС УТЕЧКИ NBT: Удаляем просроченные кулдауны скрытности, чтобы DndStealthCooldowns не разрастался бесконечно.
        java.util.List<String> expiredKeys = new java.util.ArrayList<>();
        for (String key : cooldowns.getAllKeys()) {
            if (now >= cooldowns.getLong(key)) {
                expiredKeys.add(key);
            }
        }
        for (String key : expiredKeys) {
            cooldowns.remove(key);
        }
        cooldowns.putLong(mob.getUUID().toString(), now + durationTicks);
        tag.put("DndStealthCooldowns", cooldowns);
    }
}

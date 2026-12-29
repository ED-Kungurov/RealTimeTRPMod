package com.dndmod.dndmod.item;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket;
import com.dndmod.dndmod.network.packet.SyncItemIdCooldownPacket;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.RollType;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Единая подсистема опознавания предметов (Single Source of Truth):
 * - зачарованные предметы и книги (Магия, СЛ = 10 + 3 за каждое чары после первого; повтор для предметов после использования с преимуществом и +1к6);
 * - найденные свитки заклинаний (Магия, СЛ = 10 + уровень заклинания; купленные сразу известны);
 * - загадочное рагу (Медицина, СЛ 12, включая скрафченные и купленные);
 * - глиняные черепки (История, СЛ 12; после опознания вид запоминается персонажем);
 * - узоры флагов и пластинки (Выступление, СЛ 12; после опознания вид запоминается персонажем).
 * Для всех проверок используется единый скрытый кулдаун 120 сек. (2400 тиков).
 */
public final class ItemIdentificationManager {
    public enum IdentificationType {
        NONE,
        ENCHANTED_ITEM,
        ENCHANTED_BOOK,
        SPELL_SCROLL,
        SUSPICIOUS_STEW,
        POTTERY_SHERD,
        BANNER_PATTERN,
        MUSIC_DISC
    }

    public enum AttemptState {
        NOT_APPLICABLE,
        ALREADY_IDENTIFIED,
        READY,
        READY_FAMILIAR,
        NEED_FAMILIARITY,
        ON_COOLDOWN
    }

    public static final int ENCHANT_BASE_DC = 10;
    public static final int ENCHANT_STEP_DC = 3;
    public static final int SINGLE_ITEM_DC = 12;

    public static final int FAMILIARITY_USES_REQUIRED = 8;
    public static final long RETRY_COOLDOWN_TICKS = 2400L; // Единый скрытый кулдаун: 120 сек. (2 мин.)
    public static final long FAMILIARITY_TIME_TICKS = RETRY_COOLDOWN_TICKS;
    public static final long BOOK_RETRY_COOLDOWN_TICKS = RETRY_COOLDOWN_TICKS;
    public static final long SCROLL_RETRY_COOLDOWN_TICKS = RETRY_COOLDOWN_TICKS;
    public static final long SINGLE_RETRY_COOLDOWN_TICKS = RETRY_COOLDOWN_TICKS;
    private static final long USE_THROTTLE_TICKS = 20L; // 1 сек.

    private static final String KEY_ROOT = "DndId";
    private static final String KEY_REVEALED = "Revealed";
    private static final String KEY_IDENTIFIED = "Identified";
    private static final String KEY_USES = "Uses";
    private static final String KEY_LAST_USE_TICK = "LastUseTick";
    private static final String KEY_TRIED_BY = "TriedBy";
    private static final String KEY_LAST_TICK = "LastTick";
    private static final String KEY_USES_AT_TRY = "UsesAtTry";
    private static final String KEY_COUNT = "Count";
    public static final String KEY_PLAYER_COOLDOWNS = "DndIdCooldowns";

    private ItemIdentificationManager() {}

    public static IdentificationType getType(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return IdentificationType.NONE;
        }
        if (stack.is(Items.ENCHANTED_BOOK)) {
            ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            return stored.isEmpty() ? IdentificationType.NONE : IdentificationType.ENCHANTED_BOOK;
        }
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (!enchants.isEmpty()) {
            return IdentificationType.ENCHANTED_ITEM;
        }
        if (WrittenSpellScrollItem.isCollectibleScroll(stack) && WrittenSpellScrollItem.getStoredSpell(stack) != null) {
            return IdentificationType.SPELL_SCROLL;
        }
        if (stack.is(Items.SUSPICIOUS_STEW)) {
            return IdentificationType.SUSPICIOUS_STEW;
        }
        if (stack.is(ItemTags.DECORATED_POT_SHERDS)) {
            return IdentificationType.POTTERY_SHERD;
        }
        if (stack.getItem() instanceof BannerPatternItem) {
            return IdentificationType.BANNER_PATTERN;
        }
        if (stack.has(DataComponents.JUKEBOX_PLAYABLE)) {
            return IdentificationType.MUSIC_DISC;
        }
        return IdentificationType.NONE;
    }

    public static boolean isEnchantedType(IdentificationType type) {
        return type == IdentificationType.ENCHANTED_ITEM || type == IdentificationType.ENCHANTED_BOOK;
    }

    public static boolean isLoreKnowledgeType(IdentificationType type) {
        return type == IdentificationType.POTTERY_SHERD
                || type == IdentificationType.BANNER_PATTERN
                || type == IdentificationType.MUSIC_DISC;
    }

    public static String getItemRegistryId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static Skill getSkill(IdentificationType type) {
        return switch (type) {
            case ENCHANTED_ITEM, ENCHANTED_BOOK, SPELL_SCROLL -> Skill.ARCANA;
            case SUSPICIOUS_STEW -> Skill.MEDICINE;
            case POTTERY_SHERD -> Skill.HISTORY;
            case BANNER_PATTERN, MUSIC_DISC -> Skill.PERFORMANCE;
            case NONE -> Skill.ARCANA;
        };
    }

    public static ItemEnchantments getItemEnchantments(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemEnchantments.EMPTY;
        }
        if (stack.is(Items.ENCHANTED_BOOK)) {
            return stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        }
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
    }

    public static String getEnchantmentId(Holder<Enchantment> holder) {
        return holder.unwrapKey().map(k -> k.location().toString()).orElse("");
    }

    public static Set<String> getRevealedEnchantmentIds(ItemStack stack) {
        Set<String> result = new LinkedHashSet<>();
        CompoundTag dndId = readDndId(stack);
        if (!dndId.contains(KEY_REVEALED, Tag.TAG_LIST)) {
            return result;
        }
        ListTag list = dndId.getList(KEY_REVEALED, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String id = list.getString(i);
            if (!id.isEmpty()) {
                result.add(id);
            }
        }
        return result;
    }

    public static boolean isEnchantmentRevealed(ItemStack stack, Holder<Enchantment> holder) {
        IdentificationType type = getType(stack);
        if (!isEnchantedType(type)) {
            return true;
        }
        String id = getEnchantmentId(holder);
        if (id.isEmpty()) {
            return true;
        }
        return getRevealedEnchantmentIds(stack).contains(id);
    }

    public static List<Holder<Enchantment>> getUnrevealedEnchantmentHolders(ItemStack stack) {
        List<Holder<Enchantment>> unrevealed = new ArrayList<>();
        ItemEnchantments enchants = getItemEnchantments(stack);
        if (enchants.isEmpty()) {
            return unrevealed;
        }
        Set<String> revealed = getRevealedEnchantmentIds(stack);
        for (Holder<Enchantment> holder : enchants.keySet()) {
            String id = getEnchantmentId(holder);
            if (!id.isEmpty() && !revealed.contains(id)) {
                unrevealed.add(holder);
            }
        }
        return unrevealed;
    }

    public static boolean isIdentified(ItemStack stack) {
        IdentificationType type = getType(stack);
        if (type == IdentificationType.NONE) {
            return true;
        }
        if (isEnchantedType(type)) {
            return getUnrevealedEnchantmentHolders(stack).isEmpty();
        }
        return readDndId(stack).getBoolean(KEY_IDENTIFIED);
    }

    public static boolean isFullyIdentified(ItemStack stack) {
        return isIdentified(stack);
    }

    /**
     * Проверяет, известен ли предмет конкретному персонажу (с учётом запомненных видов
     * глиняных черепков, узоров флагов и пластинок).
     */
    public static boolean isKnownTo(ItemStack stack, @Nullable Set<String> knownLoreItems) {
        IdentificationType type = getType(stack);
        if (type == IdentificationType.NONE) {
            return true;
        }
        if (isLoreKnowledgeType(type) && knownLoreItems != null && knownLoreItems.contains(getItemRegistryId(stack))) {
            return true;
        }
        return isFullyIdentified(stack);
    }

    public static boolean isHiddenPotterySherd(ItemStack stack, @Nullable Set<String> knownLoreItems) {
        return getType(stack) == IdentificationType.POTTERY_SHERD && !isKnownTo(stack, knownLoreItems);
    }

    /**
     * Помечает все текущие чары предмета/книги как раскрытые.
     * Намеренно не затрагивает загадочное рагу, черепки, узоры флагов и пластинки.
     */
    public static void markAllEnchantmentsKnown(ItemStack stack) {
        IdentificationType type = getType(stack);
        if (!isEnchantedType(type)) {
            return;
        }
        ItemEnchantments enchants = getItemEnchantments(stack);
        if (enchants.isEmpty()) {
            return;
        }
        CompoundTag dndId = readDndId(stack);
        ListTag list = new ListTag();
        for (Holder<Enchantment> holder : enchants.keySet()) {
            String id = getEnchantmentId(holder);
            if (!id.isEmpty()) {
                list.add(StringTag.valueOf(id));
            }
        }
        dndId.put(KEY_REVEALED, list);
        writeDndId(stack, dndId);
    }

    /**
     * Помечает купленный у торговца предмет как известный (зачарованные предметы/книги и свитки заклинаний).
     * Загадочное рагу, черепки, узоры флагов и пластинки намеренно не затрагиваются.
     */
    public static void markBoughtItemKnown(ItemStack stack) {
        IdentificationType type = getType(stack);
        if (isEnchantedType(type)) {
            markAllEnchantmentsKnown(stack);
        } else if (type == IdentificationType.SPELL_SCROLL) {
            CompoundTag dndId = readDndId(stack);
            dndId.putBoolean(KEY_IDENTIFIED, true);
            dndId.remove(KEY_TRIED_BY);
            writeDndId(stack, dndId);
        }
    }

    /**
     * Объединяет список раскрытых чар при совмещении в наковальне.
     * Если на результате появились новые нераскрытые чары, сбрасывает TriedBy,
     * чтобы игрок мог сделать свежую проверку Магии на изменённый предмет.
     */
    public static void mergeAnvilIdentification(ItemStack left, ItemStack right, ItemStack result) {
        if (result == null || result.isEmpty()) {
            return;
        }
        IdentificationType resultType = getType(result);
        if (!isEnchantedType(resultType)) {
            return;
        }

        ItemEnchantments resultEnchants = getItemEnchantments(result);
        Set<String> leftRevealed = getRevealedEnchantmentIds(left);
        Set<String> rightRevealed = getRevealedEnchantmentIds(right);

        Set<String> merged = new LinkedHashSet<>();
        Set<String> leftUnrevealed = new LinkedHashSet<>();
        for (Holder<Enchantment> holder : getItemEnchantments(left).keySet()) {
            String id = getEnchantmentId(holder);
            if (!id.isEmpty() && !leftRevealed.contains(id)) {
                leftUnrevealed.add(id);
            }
        }

        boolean hasNewUnrevealed = false;
        for (Holder<Enchantment> holder : resultEnchants.keySet()) {
            String id = getEnchantmentId(holder);
            if (id.isEmpty()) {
                continue;
            }
            if (leftRevealed.contains(id) || rightRevealed.contains(id)) {
                merged.add(id);
            } else if (!leftUnrevealed.contains(id)) {
                hasNewUnrevealed = true;
            }
        }

        CompoundTag dndId = readDndId(result);
        ListTag list = new ListTag();
        for (String id : merged) {
            list.add(StringTag.valueOf(id));
        }
        dndId.put(KEY_REVEALED, list);
        if (hasNewUnrevealed) {
            dndId.remove(KEY_TRIED_BY);
        }
        writeDndId(result, dndId);
    }

    public static String getSingleCooldownKey(ItemStack stack) {
        IdentificationType type = getType(stack);
        if (type == IdentificationType.NONE || isEnchantedType(type) || type == IdentificationType.SPELL_SCROLL) {
            return "";
        }
        String base = type.name() + ":" + BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (type == IdentificationType.SUSPICIOUS_STEW) {
            SuspiciousStewEffects effects = stack.getOrDefault(DataComponents.SUSPICIOUS_STEW_EFFECTS, SuspiciousStewEffects.EMPTY);
            StringBuilder sb = new StringBuilder(base);
            for (SuspiciousStewEffects.Entry entry : effects.effects()) {
                String effId = entry.effect().unwrapKey().map(k -> k.location().toString()).orElse("unknown");
                sb.append('|').append(effId).append(':').append(entry.duration());
            }
            return sb.toString();
        }
        return base;
    }

    /**
     * Записывает факт практического использования зачарованного предмета (троттлинг 1 раз в секунду).
     */
    public static void recordItemUse(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return;
        }
        if (getType(stack) != IdentificationType.ENCHANTED_ITEM || isFullyIdentified(stack)) {
            return;
        }
        long gameTime = player.serverLevel().getGameTime();
        CompoundTag dndId = readDndId(stack);
        long lastUseTick = dndId.getLong(KEY_LAST_USE_TICK);
        if (lastUseTick > 0L && gameTime - lastUseTick < USE_THROTTLE_TICKS) {
            return;
        }
        dndId.putInt(KEY_USES, dndId.getInt(KEY_USES) + 1);
        dndId.putLong(KEY_LAST_USE_TICK, gameTime);
        writeDndId(stack, dndId);
    }

    public static AttemptState getAttemptState(
            Player player,
            ItemStack stack,
            long gameTime,
            long cooldownExpiry,
            @Nullable Set<String> knownLoreItems) {
        IdentificationType type = getType(stack);
        if (type == IdentificationType.NONE) {
            return AttemptState.NOT_APPLICABLE;
        }
        if (isKnownTo(stack, knownLoreItems)) {
            return AttemptState.ALREADY_IDENTIFIED;
        }
        if (player == null) {
            return AttemptState.NOT_APPLICABLE;
        }

        if (type == IdentificationType.ENCHANTED_ITEM) {
            CompoundTag dndId = readDndId(stack);
            CompoundTag triedBy = dndId.getCompound(KEY_TRIED_BY);
            String uuid = player.getStringUUID();
            if (!triedBy.contains(uuid, Tag.TAG_COMPOUND)) {
                return AttemptState.READY;
            }
            CompoundTag entry = triedBy.getCompound(uuid);
            int usesSince = Math.max(0, dndId.getInt(KEY_USES) - entry.getInt(KEY_USES_AT_TRY));
            long ticksSince = Math.max(0L, gameTime - entry.getLong(KEY_LAST_TICK));
            if (usesSince >= FAMILIARITY_USES_REQUIRED && ticksSince >= FAMILIARITY_TIME_TICKS) {
                return AttemptState.READY_FAMILIAR;
            }
            return AttemptState.NEED_FAMILIARITY;
        }

        if (type == IdentificationType.ENCHANTED_BOOK || type == IdentificationType.SPELL_SCROLL) {
            CompoundTag dndId = readDndId(stack);
            CompoundTag triedBy = dndId.getCompound(KEY_TRIED_BY);
            String uuid = player.getStringUUID();
            if (!triedBy.contains(uuid, Tag.TAG_COMPOUND)) {
                return AttemptState.READY;
            }
            long lastTick = triedBy.getCompound(uuid).getLong(KEY_LAST_TICK);
            if (gameTime - lastTick >= RETRY_COOLDOWN_TICKS) {
                return AttemptState.READY;
            }
            return AttemptState.ON_COOLDOWN;
        }

        return (gameTime < cooldownExpiry) ? AttemptState.ON_COOLDOWN : AttemptState.READY;
    }

    public static long getServerCooldownExpiry(ServerPlayer player, ItemStack stack) {
        String key = getSingleCooldownKey(stack);
        if (key.isEmpty()) {
            return 0L;
        }
        return player.getPersistentData().getCompound(KEY_PLAYER_COOLDOWNS).getLong(key);
    }

    public static boolean attemptIdentify(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) {
            return false;
        }

        IdentificationType type = getType(stack);
        if (type == IdentificationType.NONE || isKnownTo(stack, data.getKnownLoreItems())) {
            return false;
        }

        long gameTime = player.serverLevel().getGameTime();
        long serverExpiry = getServerCooldownExpiry(player, stack);
        AttemptState state = getAttemptState(player, stack, gameTime, serverExpiry, data.getKnownLoreItems());
        if (state != AttemptState.READY && state != AttemptState.READY_FAMILIAR) {
            return false;
        }

        if (isEnchantedType(type)) {
            return attemptIdentifyEnchanted(player, data, stack, gameTime, state == AttemptState.READY_FAMILIAR);
        }
        return attemptIdentifySingle(player, data, stack, type, gameTime);
    }

    private static boolean attemptIdentifyEnchanted(
            ServerPlayer player,
            CharacterData data,
            ItemStack stack,
            long gameTime,
            boolean isFamiliarRetry) {
        ItemEnchantments allEnchants = getItemEnchantments(stack);
        List<Holder<Enchantment>> unrevealed = getUnrevealedEnchantmentHolders(stack);
        int totalEnchants = allEnchants.size();
        int alreadyRevealed = totalEnchants - unrevealed.size();
        int fullDc = ENCHANT_BASE_DC + ENCHANT_STEP_DC * Math.max(0, totalEnchants - 1);

        RollType rollType = isFamiliarRetry ? RollType.ADVANTAGE : RollType.NORMAL;
        int bonusDie = isFamiliarRetry ? 6 : 0;
        CharacterData.SkillCheckResult res = data.rollSkillCheckDetailed(
                Skill.ARCANA, fullDc, player, rollType, bonusDie, "Familiarity Bonus", false);

        int targetRevealed;
        if (res.critFailure()) {
            targetRevealed = 0;
        } else if (res.critSuccess()) {
            targetRevealed = totalEnchants;
        } else if (res.total() < ENCHANT_BASE_DC) {
            targetRevealed = 0;
        } else {
            targetRevealed = Math.min(totalEnchants, 1 + (res.total() - ENCHANT_BASE_DC) / ENCHANT_STEP_DC);
        }

        int newlyRevealedCount = Math.max(0, targetRevealed - alreadyRevealed);
        CompoundTag dndId = readDndId(stack);
        Set<String> revealedSet = getRevealedEnchantmentIds(stack);

        if (newlyRevealedCount > 0) {
            shuffle(unrevealed, player.getRandom());
            for (int i = 0; i < newlyRevealedCount && i < unrevealed.size(); i++) {
                String id = getEnchantmentId(unrevealed.get(i));
                if (!id.isEmpty()) {
                    revealedSet.add(id);
                }
            }
            ListTag list = new ListTag();
            for (String id : revealedSet) {
                list.add(StringTag.valueOf(id));
            }
            dndId.put(KEY_REVEALED, list);
        }

        CompoundTag triedBy = dndId.contains(KEY_TRIED_BY, Tag.TAG_COMPOUND)
                ? dndId.getCompound(KEY_TRIED_BY)
                : new CompoundTag();
        String uuid = player.getStringUUID();
        CompoundTag entry = triedBy.contains(uuid, Tag.TAG_COMPOUND)
                ? triedBy.getCompound(uuid)
                : new CompoundTag();
        entry.putLong(KEY_LAST_TICK, gameTime);
        entry.putInt(KEY_USES_AT_TRY, dndId.getInt(KEY_USES));
        entry.putInt(KEY_COUNT, entry.getInt(KEY_COUNT) + 1);
        triedBy.put(uuid, entry);
        dndId.put(KEY_TRIED_BY, triedBy);
        writeDndId(stack, dndId);

        int knownNow = revealedSet.size();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                newlyRevealedCount > 0 ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.VILLAGER_NO,
                SoundSource.PLAYERS, 0.8F, newlyRevealedCount > 0 ? 1.15F : 0.9F);

        sendRollResultPacket(player, Skill.ARCANA, res, fullDc, newlyRevealedCount > 0,
                newlyRevealedCount, knownNow, totalEnchants);

        StringBuilder log = new StringBuilder();
        log.append("[Проверка] Изучение предмета: ").append(stack.getHoverName().getString()).append('\n');
        log.append("Навык: Магия\n");
        log.append("d20: ").append(res.rollResult().getFormattedRolls()).append('\n');
        log.append("Модификатор: ").append(formatSigned(res.abilityMod())).append('\n');
        if (res.profBonus() != 0) {
            log.append("Бонус мастерства: ").append(formatSigned(res.profBonus())).append('\n');
        }
        if (res.extraBonus() > 0) {
            log.append("Бонус освоенности: +").append(res.extraBonus()).append(" (1к6)\n");
        }
        log.append("Итого: ").append(res.total()).append(" (СЛ полного раскрытия: ").append(fullDc).append(")\n");
        if (newlyRevealedCount > 0) {
            log.append("Раскрыто новых зачарований: ").append(newlyRevealedCount)
                    .append(" (всего известно: ").append(knownNow).append('/').append(totalEnchants).append(')');
        } else {
            log.append("Новых зачарований не раскрыто. (Всего известно: ")
                    .append(knownNow).append('/').append(totalEnchants).append(')');
        }
        CombatLogManager.logAndSync(log.toString(), player);
        return true;
    }

    private static boolean attemptIdentifySingle(
            ServerPlayer player,
            CharacterData data,
            ItemStack stack,
            IdentificationType type,
            long gameTime) {
        Skill skill = getSkill(type);
        int dc = SINGLE_ITEM_DC;
        if (type == IdentificationType.SPELL_SCROLL) {
            Spell spell = WrittenSpellScrollItem.getStoredSpell(stack);
            dc = 10 + (spell != null ? Math.max(0, spell.getLevel()) : 0);
        }

        CharacterData.SkillCheckResult res = data.rollSkillCheckDetailed(
                skill, dc, player, RollType.NORMAL, 0, null, false);

        String cooldownKey = getSingleCooldownKey(stack);
        CompoundTag cooldowns = player.getPersistentData().getCompound(KEY_PLAYER_COOLDOWNS);

        if (res.success()) {
            CompoundTag dndId = readDndId(stack);
            dndId.putBoolean(KEY_IDENTIFIED, true);
            dndId.remove(KEY_TRIED_BY);
            writeDndId(stack, dndId);

            if (isLoreKnowledgeType(type)) {
                data.addKnownLoreItem(getItemRegistryId(stack));
                PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
            }
            if (!cooldownKey.isEmpty() && cooldowns.contains(cooldownKey)) {
                cooldowns.remove(cooldownKey);
                player.getPersistentData().put(KEY_PLAYER_COOLDOWNS, cooldowns);
                PacketDistributor.sendToPlayer(player, new SyncItemIdCooldownPacket(cooldownKey, 0L));
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.15F);
        } else {
            if (type == IdentificationType.SPELL_SCROLL) {
                CompoundTag dndId = readDndId(stack);
                CompoundTag triedBy = dndId.contains(KEY_TRIED_BY, Tag.TAG_COMPOUND)
                        ? dndId.getCompound(KEY_TRIED_BY)
                        : new CompoundTag();
                String uuid = player.getStringUUID();
                CompoundTag entry = triedBy.contains(uuid, Tag.TAG_COMPOUND)
                        ? triedBy.getCompound(uuid)
                        : new CompoundTag();
                entry.putLong(KEY_LAST_TICK, gameTime);
                entry.putInt(KEY_COUNT, entry.getInt(KEY_COUNT) + 1);
                triedBy.put(uuid, entry);
                dndId.put(KEY_TRIED_BY, triedBy);
                writeDndId(stack, dndId);
            } else if (!cooldownKey.isEmpty()) {
                long expiry = gameTime + RETRY_COOLDOWN_TICKS;
                cooldowns.putLong(cooldownKey, expiry);
                player.getPersistentData().put(KEY_PLAYER_COOLDOWNS, cooldowns);
                PacketDistributor.sendToPlayer(player, new SyncItemIdCooldownPacket(cooldownKey, expiry));
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 0.9F);
        }

        sendRollResultPacket(player, skill, res, dc, res.success(), -1, 0, 0);

        // Не раскрываем настоящее имя глиняного черепка при провале проверки Истории.
        String itemLabel = (!res.success() && type == IdentificationType.POTTERY_SHERD)
                ? "Неопознанный глиняный черепок"
                : stack.getHoverName().getString();
        String skillNameRu = switch (skill) {
            case ARCANA -> "Магия";
            case MEDICINE -> "Медицина";
            case HISTORY -> "История";
            case PERFORMANCE -> "Выступление";
            default -> skill.getEnglishName();
        };

        StringBuilder log = new StringBuilder();
        log.append("[Проверка] Изучение предмета: ").append(itemLabel).append('\n');
        log.append("Навык: ").append(skillNameRu).append('\n');
        log.append("d20: ").append(res.rollResult().getFormattedRolls()).append('\n');
        log.append("Модификатор: ").append(formatSigned(res.abilityMod())).append('\n');
        if (res.profBonus() != 0) {
            log.append("Бонус мастерства: ").append(formatSigned(res.profBonus())).append('\n');
        }
        log.append("Итого: ").append(res.total()).append(" против СЛ ").append(dc).append('\n');
        log.append(res.success() ? "Предмет опознан!" : "Не удалось опознать предмет.");
        CombatLogManager.logAndSync(log.toString(), player);
        return true;
    }

    private static void sendRollResultPacket(
            ServerPlayer player,
            Skill skill,
            CharacterData.SkillCheckResult res,
            int dc,
            boolean success,
            int newlyRevealed,
            int knownCount,
            int totalCount) {
        D20RollResult rr = res.rollResult();
        java.util.List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> dice =
                new java.util.ArrayList<>(rr.toVisualDice());
        if (res.extraBonus() > 0) {
            dice.add(new com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry(
                    6, Math.max(1, Math.min(6, res.extraBonus())), com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_BONUS));
        }
        boolean isOk = (newlyRevealed >= 0) ? (newlyRevealed > 0) : success;
        int visualOutcome = rr.isCritSuccess()
                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_SUCCESS
                : (rr.isCritFailure()
                        ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_FAIL
                        : (isOk
                                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                                : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL));
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncDiceRollPacket(
                com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_INTERFACE_OVERLAY,
                visualOutcome,
                true,
                dice));
    }

    private static String formatSigned(int value) {
        return value >= 0 ? "+" + value : String.valueOf(value);
    }

    private static void shuffle(List<Holder<Enchantment>> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Holder<Enchantment> tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    private static CompoundTag readDndId(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) {
            return new CompoundTag();
        }
        CompoundTag root = custom.copyTag();
        return root.contains(KEY_ROOT, Tag.TAG_COMPOUND) ? root.getCompound(KEY_ROOT).copy() : new CompoundTag();
    }

    private static void writeDndId(ItemStack stack, CompoundTag dndId) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (dndId.isEmpty()) {
                tag.remove(KEY_ROOT);
            } else {
                tag.put(KEY_ROOT, dndId.copy());
            }
        });
    }
}

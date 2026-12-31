package com.dndmod.dndmod.item;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.SpellSelectionRules;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Коллекционный свиток заклинания (уровни 0..5).
 * Основной источник — раскопки подозрительного песка и гравия; также редко встречается в сундуках структур,
 * а свитки 0–2 уровней продаются у библиотекаря, священника и странствующего торговца.
 * Волшебник может переписать записанное заклинание в свою книгу (ПКМ), если оно относится к списку Волшебника
 * и у персонажа уже открыта ячейка соответствующего уровня.
 */
public class WrittenSpellScrollItem extends Item {

    public static final int NUGGETS_PER_EMERALD = 10;
    public static final int BASE_COPY_COST_PER_LEVEL = 50;
    public static final int SAVANT_COPY_COST_PER_LEVEL = 25;

    private final int scrollLevel;

    public static MagicSchool getSavantSchool(String subclass) {
        if (subclass == null || subclass.isEmpty()) return null;
        return switch (subclass) {
            case SubclassIdentifiers.SCHOOL_OF_ABJURATION -> MagicSchool.ABJURATION;
            case SubclassIdentifiers.SCHOOL_OF_CONJURATION -> MagicSchool.CONJURATION;
            case SubclassIdentifiers.SCHOOL_OF_DIVINATION -> MagicSchool.DIVINATION;
            case SubclassIdentifiers.SCHOOL_OF_ENCHANTMENT -> MagicSchool.ENCHANTMENT;
            case SubclassIdentifiers.SCHOOL_OF_EVOCATION -> MagicSchool.EVOCATION;
            case SubclassIdentifiers.SCHOOL_OF_ILLUSION -> MagicSchool.ILLUSION;
            case SubclassIdentifiers.SCHOOL_OF_NECROMANCY -> MagicSchool.NECROMANCY;
            case SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION -> MagicSchool.TRANSMUTATION;
            default -> null;
        };
    }

    public static boolean hasSavantDiscount(CharacterClass cls, String subclass, int level, Spell spell) {
        if (cls != CharacterClass.WIZARD || level < 2 || spell == null || spell.getSchool() == null) {
            return false;
        }
        return spell.getSchool() == getSavantSchool(subclass);
    }

    public static int getCopyCostNuggets(CharacterClass cls, String subclass, int level, Spell spell) {
        if (spell == null || spell.getLevel() <= 0) {
            return 0;
        }
        int perLevel = hasSavantDiscount(cls, subclass, level, spell)
                ? SAVANT_COPY_COST_PER_LEVEL
                : BASE_COPY_COST_PER_LEVEL;
        return perLevel * spell.getLevel();
    }

    public static int countCurrencyInNuggets(Player player) {
        if (player == null) return 0;
        int total = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(ModItems.EMERALD_NUGGET.get())) {
                total += st.getCount();
            } else if (st.is(Items.EMERALD)) {
                total += st.getCount() * NUGGETS_PER_EMERALD;
            } else if (CoinPurseItem.isPurse(st)) {
                long purseTotal = (long) CoinPurseItem.getNuggets(st)
                        + (long) CoinPurseItem.getEmeralds(st) * NUGGETS_PER_EMERALD;
                total = (int) Math.min(Integer.MAX_VALUE, (long) total + purseTotal);
            }
        }
        return total;
    }

    /**
     * Списывает указанную сумму в кусочках изумруда (сначала свободные в инвентаре, затем из Кошеля),
     * при необходимости разменивая целые изумруды (1:10) и возвращая сдачу (приоритетно в Кошель).
     */
    public static boolean consumeCurrencyInNuggets(ServerPlayer player, int costNuggets) {
        if (player == null || costNuggets <= 0) return true;
        if (countCurrencyInNuggets(player) < costNuggets) {
            return false;
        }
        int remaining = costNuggets;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(ModItems.EMERALD_NUGGET.get())) {
                int take = Math.min(st.getCount(), remaining);
                st.shrink(take);
                remaining -= take;
            }
        }
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (CoinPurseItem.isPurse(st)) {
                remaining -= CoinPurseItem.extractCurrencyRaw(st, false, remaining);
            }
        }
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(Items.EMERALD)) {
                int emeraldsNeeded = (remaining + NUGGETS_PER_EMERALD - 1) / NUGGETS_PER_EMERALD;
                int take = Math.min(st.getCount(), emeraldsNeeded);
                st.shrink(take);
                remaining -= take * NUGGETS_PER_EMERALD;
            }
        }
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (CoinPurseItem.isPurse(st)) {
                int emeraldsNeeded = (remaining + NUGGETS_PER_EMERALD - 1) / NUGGETS_PER_EMERALD;
                int taken = CoinPurseItem.extractCurrencyRaw(st, true, emeraldsNeeded);
                remaining -= taken * NUGGETS_PER_EMERALD;
            }
        }
        int change = -remaining;
        while (change > 0) {
            int batch = Math.min(change, 99);
            ItemStack changeStack = new ItemStack(ModItems.EMERALD_NUGGET.get(), batch);
            CoinPurseHandler.tryInsertIntoPlayerPurse(player, changeStack);
            if (!changeStack.isEmpty() && !player.getInventory().add(changeStack)) {
                Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), changeStack);
            }
            change -= batch;
        }
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public WrittenSpellScrollItem(int scrollLevel, Properties properties) {
        super(properties);
        this.scrollLevel = Math.max(0, Math.min(5, scrollLevel));
    }

    public int getScrollLevel() {
        return scrollLevel;
    }

    public static Item getItemForLevel(int spellLevel) {
        return switch (Math.max(0, Math.min(5, spellLevel))) {
            case 0 -> ModItems.WRITTEN_SPELL_SCROLL_0.get();
            case 1 -> ModItems.WRITTEN_SPELL_SCROLL_1.get();
            case 2 -> ModItems.WRITTEN_SPELL_SCROLL_2.get();
            case 3 -> ModItems.WRITTEN_SPELL_SCROLL_3.get();
            case 4 -> ModItems.WRITTEN_SPELL_SCROLL_4.get();
            default -> ModItems.WRITTEN_SPELL_SCROLL_5.get();
        };
    }

    public static ItemStack createForSpell(Spell spell) {
        if (spell == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(getItemForLevel(spell.getLevel()));
        CompoundTag tag = new CompoundTag();
        tag.putString("SpellId", spell.getId());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static String getStoredSpellId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null ? data.copyTag().getString("SpellId") : "";
    }

    public static Spell getStoredSpell(ItemStack stack) {
        String id = getStoredSpellId(stack);
        return id.isEmpty() ? null : SpellRegistry.getSpell(id);
    }

    public static boolean isCollectibleScroll(ItemStack stack) {
        return stack != null && stack.getItem() instanceof WrittenSpellScrollItem;
    }

    public static boolean isFeatureSpell(Spell spell) {
        // БАГФИКС: Ранее проверялись только FeatureSpell и DataDrivenSpell.isFeatureLike(),
        // игнорируя единый список SpellSelectionRules.FEATURE_SPELL_IDS.
        // ПРИЧИНА: Из-за этого около 28 Java-умений классов и Божественных каналов
        // (LayOnHandsSpell, TurnUndeadSpell, ArcaneRecoverySpell, ProjectedWardSpell, ConvertSlotToPointsSpell и др.)
        // спавнились как коллекционные свитки заклинаний в сундуках и креативной вкладке.
        return spell == null || SpellSelectionRules.isClassFeatureOrAbility(spell);
    }

    private static Component resolveSpellDisplayName(Spell spell) {
        // БАГФИКС: Ранее в use() и getName() на выделенном сервере для DataDrivenSpell вызывался spell.getName(),
        // опирающийся на ClientBridge.isRussianLocale() (на сервере всегда true), из-за чего
        // англоязычный клиент получал русское название заклинания.
        // ПРИЧИНА: Component.literal фиксировал строку до отправки клиенту;
        // translatableWithFallback локализуется на клиенте по ключу spell.dndmod.<id>, а для
        // пользовательских JSON-заклинаний без ключа откатывается к spell.getName().
        if (spell instanceof DataDrivenSpell) {
            return Component.translatableWithFallback("spell.dndmod." + spell.getId(), spell.getName());
        }
        return Component.translatable("spell.dndmod." + spell.getId());
    }

    @Override
    public Component getName(ItemStack stack) {
        Spell spell = getStoredSpell(stack);
        if (spell != null && ItemIdentificationManager.isIdentified(stack)) {
            Component spellName = resolveSpellDisplayName(spell);
            String key = spell.getLevel() == 0
                    ? "item.dndmod.written_cantrip_scroll.named"
                    : "item.dndmod.written_spell_scroll.named";
            return Component.translatable(key, spellName);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }

        Spell spell = getStoredSpell(stack);
        if (spell == null) {
            sp.displayClientMessage(Component.translatable("message.dndmod.scroll_empty"), true);
            return InteractionResultHolder.fail(stack);
        }

        CharacterData data = CharacterCapability.getCharacterData(sp);
        if (data == null) {
            sp.displayClientMessage(Component.translatable("message.dndmod.scroll_wizard_only"), true);
            return InteractionResultHolder.fail(stack);
        }

        boolean creative = sp.isCreative();
        if (!creative && !ItemIdentificationManager.isIdentified(stack)) {
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 0.9f);
            return InteractionResultHolder.fail(stack);
        }
        int spellLvl = spell.getLevel();
        // В креативе разрешаем добавлять в книгу любое заклинание и заговор для отладки и песочницы.
        if (!creative) {
            if (!data.isCharacterCreated() || data.getCharacterClass() != CharacterClass.WIZARD) {
                sp.displayClientMessage(Component.translatable("message.dndmod.scroll_wizard_only"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (isFeatureSpell(spell) || !spell.getAllowedClasses().contains(CharacterClass.WIZARD)) {
                sp.displayClientMessage(Component.translatable("message.dndmod.scroll_not_wizard_spell"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (spellLvl > 0 && data.getMaxSpellSlots(spellLvl) <= 0) {
                sp.displayClientMessage(Component.translatable("message.dndmod.scroll_level_too_high", spellLvl), true);
                return InteractionResultHolder.fail(stack);
            }
        }

        boolean alreadyKnown = (spellLvl == 0)
                ? data.getKnownCantrips().contains(spell.getId())
                : data.getKnownSpells().contains(spell.getId());
        if (alreadyKnown) {
            sp.displayClientMessage(Component.translatable("message.dndmod.scroll_already_known"), true);
            return InteractionResultHolder.fail(stack);
        }

        int copyCost = 0;
        if (!creative) {
            copyCost = getCopyCostNuggets(data.getCharacterClass(), data.getCharacterSubclass(), data.getLevel(), spell);
            if (copyCost > 0 && !consumeCurrencyInNuggets(sp, copyCost)) {
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 0.9f);
                sp.displayClientMessage(Component.translatable("message.dndmod.scroll_not_enough_currency", copyCost), true);
                return InteractionResultHolder.fail(stack);
            }
        }

        if (spellLvl == 0) {
            data.getKnownCantrips().add(spell.getId());
        } else {
            data.getKnownSpells().add(spell.getId());
        }
        PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));

        if (!creative) {
            stack.shrink(1);
        }

        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.05f);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6f, 1.2f);
        sp.serverLevel().sendParticles(ParticleTypes.ENCHANT,
                sp.getX(), sp.getY() + 1.1, sp.getZ(),
                20, 0.4, 0.5, 0.4, 0.2);

        Component spellName = resolveSpellDisplayName(spell);
        sp.displayClientMessage(Component.translatable("message.dndmod.scroll_scribed", spellName), true);
        if (copyCost > 0) {
            CombatLogManager.logAndSync("Книга заклинаний: записано заклинание «" + spell.getName() + "» (ур. " + spellLvl + ", потрачено кусочков изумруда: " + copyCost + ").", sp);
        } else {
            CombatLogManager.logAndSync("Книга заклинаний: записано заклинание «" + spell.getName() + "» (ур. " + spellLvl + ").", sp);
        }

        return InteractionResultHolder.consume(stack);
    }
}

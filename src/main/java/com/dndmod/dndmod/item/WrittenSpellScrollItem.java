package com.dndmod.dndmod.item;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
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
 * Коллекционный свиток заклинания (уровни 0..5), встречающийся в сундуках структур как книга зачарований.
 * Волшебник может переписать записанное заклинание в свою книгу (ПКМ), если оно относится к списку Волшебника
 * и у персонажа уже открыта ячейка соответствующего уровня.
 */
public class WrittenSpellScrollItem extends Item {

    private final int scrollLevel;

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
        return spell == null
                || spell instanceof FeatureSpell
                || (spell instanceof DataDrivenSpell dd && dd.isFeatureLike());
    }

    @Override
    public Component getName(ItemStack stack) {
        Spell spell = getStoredSpell(stack);
        if (spell != null && ItemIdentificationManager.isIdentified(stack)) {
            Component spellName = (spell instanceof DataDrivenSpell)
                    ? Component.literal(spell.getName())
                    : Component.translatable("spell.dndmod." + spell.getId());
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

        Component spellName = (spell instanceof DataDrivenSpell)
                ? Component.literal(spell.getName())
                : Component.translatable("spell.dndmod." + spell.getId());
        sp.displayClientMessage(Component.translatable("message.dndmod.scroll_scribed", spellName), true);
        CombatLogManager.logAndSync("Книга заклинаний: записано заклинание «" + spell.getName() + "» (ур. " + spellLvl + ").", sp);

        return InteractionResultHolder.consume(stack);
    }
}

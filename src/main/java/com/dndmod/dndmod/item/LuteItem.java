package com.dndmod.dndmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * Музыкальные 3D-инструменты барда (лютня, лира, флейта):
 * при зажатии ПКМ проигрывают мелодию, служат заклинательной фокусировкой для барда
 * и запускают плавные анимации игры от 1-го и 3-го лица.
 */
public class LuteItem extends Item {

    public enum InstrumentKind {
        LUTE,
        LYRE,
        FLUTE
    }

    // Дорийский / средневековый перебор для лютни
    private static final float[] MELODY_PITCHES = {
            0.7937F, 0.8909F, 1.0F, 1.1892F,
            1.3348F, 1.1892F, 1.0F, 0.8909F
    };

    private final InstrumentKind kind;
    private final SoundEvent sound;
    private final float[] melodyPitches;
    private final String descKey;
    private final String focusKey;

    public LuteItem(Properties properties) {
        this(
                properties,
                InstrumentKind.LUTE,
                SoundEvents.NOTE_BLOCK_GUITAR.value(),
                MELODY_PITCHES,
                "tooltip.dndmod.lute.desc",
                "tooltip.dndmod.lute.focus"
        );
    }

    protected LuteItem(
            Properties properties,
            InstrumentKind kind,
            SoundEvent sound,
            float[] melodyPitches,
            String descKey,
            String focusKey) {
        super(properties);
        this.kind = kind;
        this.sound = sound;
        this.melodyPitches = melodyPitches;
        this.descKey = descKey;
        this.focusKey = focusKey;
    }

    public InstrumentKind getInstrumentKind() {
        return this.kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.CUSTOM;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        int usedTicks = this.getUseDuration(stack, entity) - remainingUseDuration;
        if (usedTicks < 2 || (usedTicks - 2) % 6 != 0) {
            return;
        }
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            int step = (usedTicks - 2) / 6;
            float pitch = melodyPitches[step % melodyPitches.length];
            serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    sound, SoundSource.PLAYERS, 0.85F, pitch);
            entity.gameEvent(GameEvent.INSTRUMENT_PLAY);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable(descKey).withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable(focusKey).withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}

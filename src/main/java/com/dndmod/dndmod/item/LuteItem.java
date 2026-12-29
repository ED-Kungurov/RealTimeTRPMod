package com.dndmod.dndmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 3D-лютня барда: при зажатии ПКМ проигрывает перебор (Note Block Guitar),
 * выпускает цветные ноты и запускает плавные анимации игры от 1-го и 3-го лица.
 */
public class LuteItem extends Item {

    // Дорийский / средневековый перебор для лютни
    private static final float[] MELODY_PITCHES = {
            0.7937F, 0.8909F, 1.0F, 1.1892F,
            1.3348F, 1.1892F, 1.0F, 0.8909F
    };

    public LuteItem(Properties properties) {
        super(properties);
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
            float pitch = MELODY_PITCHES[step % MELODY_PITCHES.length];
            serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.PLAYERS, 0.85F, pitch);
            // Багфикс (отсутствовали цветные ноты):
            // В описании LuteItem заявлен выпуск цветных нот, но onUseTick проигрывал только звук без ParticleTypes.NOTE.
            Vec3 look = entity.getLookAngle();
            double px = entity.getX() + look.x * 0.55D;
            double py = entity.getEyeY() - 0.15D;
            double pz = entity.getZ() + look.z * 0.55D;
            double noteColor = ((step * 3) % 24) / 24.0D;
            serverLevel.sendParticles(ParticleTypes.NOTE, px, py, pz, 0, noteColor, 0.0D, 0.0D, 1.0D);
            entity.gameEvent(GameEvent.INSTRUMENT_PLAY);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.dndmod.lute.desc").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.dndmod.lute.focus").withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}

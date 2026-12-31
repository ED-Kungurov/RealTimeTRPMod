package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Set;

public class OneWithShadowsSpell extends Spell {
    public OneWithShadowsSpell() {
        super(
                "one_with_shadows",
                "Один среди теней (One with Shadows)",
                MagicSchool.ILLUSION,
                0, // level 0, behaves like feature
                false, // verbal
                false, // somatic
                false, // material
                ItemStack.EMPTY, 0,
                false, // concentration
                false, // ritual
                true, // guaranteedHit
                null, // savingThrowStat
                0.0, // range (self)
                DamageType.FORCE,
                Set.of(CharacterClass.WARLOCK)
        );
    }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }

        BlockPos pos = BlockPos.containing(player.getEyePosition(1.0F));
        int blockLight = player.level().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
        int skyLight = player.level().getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) - player.level().getSkyDarken();
        int actualLight = Math.max(blockLight, skyLight);

        if (actualLight > 7) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.need_darkness"), true);
            return false;
        }

        return true;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        net.minecraft.nbt.CompoundTag tag = caster.getPersistentData();
        tag.putBoolean("InvisibleBySpell", true);
        tag.putBoolean("OneWithShadowsActive", true);
        tag.putDouble("OneWithShadowsX", caster.getX());
        tag.putDouble("OneWithShadowsY", caster.getY());
        tag.putDouble("OneWithShadowsZ", caster.getZ());
        tag.putInt("OneWithShadowsCastTick", caster.tickCount);

        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.INVISIBILITY,
                net.minecraft.world.effect.MobEffectInstance.INFINITE_DURATION,
                0,
                false,
                false,
                true
        ));

        // БАГФИКС: Активация «Один среди теней» проходила полностью без звука и визуального отклика.
        // ПРИЧИНА СБОЯ: В cast() добавлялся только эффект невидимости без звука и частиц теней.
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.65F, 0.55F);
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    16, 0.35, 0.5, 0.35, 0.02);
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    12, 0.35, 0.5, 0.35, 0.25);
        }

        CombatLogManager.logAndSync("Один среди теней: Вы стали невидимым.", caster);
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }
}

package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Set;

public class DruidcraftSpell extends Spell {
    public DruidcraftSpell() {
        super(
                "druidcraft",
                "Искусство друидов (Druidcraft)",
                MagicSchool.TRANSMUTATION,
                0, // Cantrip
                true, // Verbal
                true, // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                45.0, // 45 feet = 15 blocks
                DamageType.FORCE,
                Set.of(CharacterClass.DRUID)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        Level level = caster.level();
        double rangeBlocks = getSpellRange(caster, this);

        // Perform raycast from server player
        HitResult hit = findTargetBlock(caster, rangeBlocks);

        // Sound of nature / rustling
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.CHERRY_SAPLING_PLACE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        boolean lookingAtSky = (hit.getType() == HitResult.Type.MISS) || (caster.getXRot() < -30.0f);

        if (lookingAtSky) {
            // Predict the next weather change
            boolean isRaining = level.isRaining();
            boolean isThundering = level.isThundering();
            int ticks = 0;
            String currentStateKey;

            net.minecraft.world.level.storage.ServerLevelData levelData = (net.minecraft.world.level.storage.ServerLevelData) caster.serverLevel().getLevelData();
            if (isThundering) {
                ticks = levelData.getThunderTime();
                currentStateKey = "message.dndmod.druidcraft.weather.thunder";
            } else if (isRaining) {
                ticks = levelData.getRainTime();
                currentStateKey = "message.dndmod.druidcraft.weather.rain";
            } else {
                ticks = levelData.getClearWeatherTime();
                if (ticks <= 0) {
                    ticks = levelData.getRainTime();
                }
                currentStateKey = "message.dndmod.druidcraft.weather.clear";
            }

            int totalSeconds = ticks / 20;
            int minutes = totalSeconds / 60;
            int seconds = totalSeconds % 60;

            String state = Component.translatable(currentStateKey).getString();
            caster.displayClientMessage(Component.translatable("message.dndmod.druidcraft.weather", minutes, seconds, state), true);
            CombatLogManager.logAndSync("Искусство друидов: Узнана погода. Изменение через " + minutes + " мин. " + seconds + " сек. Текущее состояние: " + state + ".", caster);

            // Spawn sky/cloud/wind particles
            try {
                Vec3 look = caster.getLookAngle();
                Vec3 pos = caster.getEyePosition().add(look.scale(3.0));
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.CLOUD,
                        pos.x, pos.y, pos.z,
                        10,
                        0.5, 0.5, 0.5,
                        0.05
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }
        } else if (hit.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) hit;
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = level.getBlockState(pos);

            if (state.getBlock() instanceof CampfireBlock) {
                if (!state.getValue(BlockStateProperties.LIT)) {
                    level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), 3);
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FLINTANDSTEEL_USE, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
                    CombatLogManager.logAndSync("Искусство друидов: Разжжен костер на " + pos.toShortString() + ".", caster);

                    // Spawn fire particles
                    try {
                        caster.serverLevel().sendParticles(
                                net.minecraft.core.particles.ParticleTypes.FLAME,
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                10,
                                0.2, 0.2, 0.2,
                                0.05
                        );
                    } catch (Exception e) {
                        com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                    }
                } else {
                    caster.displayClientMessage(Component.translatable("message.dndmod.druidcraft.already_lit"), true);
                }
            } else {
                // Try applying bonemeal
                boolean grown = net.minecraft.world.item.BoneMealItem.applyBonemeal(
                        new ItemStack(Items.BONE_MEAL),
                        level,
                        pos,
                        caster
                );

                if (grown) {
                    CombatLogManager.logAndSync("Искусство друидов: Применен эффект костной муки на " + pos.toShortString() + ".", caster);
                    // Spawn happy villager/growth particles
                    try {
                        caster.serverLevel().sendParticles(
                                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                15,
                                0.5, 0.5, 0.5,
                                0.05
                        );
                    } catch (Exception e) {
                        com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                    }
                } else {
                    caster.displayClientMessage(Component.translatable("message.dndmod.druidcraft.no_effect"), true);
                }
            }
        }
    }

    private HitResult findTargetBlock(ServerPlayer player, double range) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 endPos = eyePos.add(lookVec.scale(range));

        ClipContext clipContext = new ClipContext(
                eyePos,
                endPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player
        );
        return player.level().clip(clipContext);
    }
}

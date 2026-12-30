package com.dndmod.dndmod.character;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncSoftenedBlockPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Менеджер особенности Волшебника Школы Преобразования 2-го уровня «Малая алхимия».
 * Временно снижает прочность и требуемый тир инструмента выбранного блока до уровня камня
 * (destroySpeed = 1.5F, добывается любой киркой, включая деревянную — например, обсидиан).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class MinorAlchemyManager {

    private static final float STONE_HARDNESS = 1.5F;
    private static final int DEFAULT_DURATION_TICKS = 1200; // 60 сек

    private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> SERVER_SOFTENED = new ConcurrentHashMap<>();
    private static final Set<BlockPos> CLIENT_SOFTENED = ConcurrentHashMap.newKeySet();
    private static int serverTickCounter = 0;

    private MinorAlchemyManager() {
    }

    public static void resetClient() {
        CLIENT_SOFTENED.clear();
    }

    public static void clearServer() {
        SERVER_SOFTENED.clear();
        serverTickCounter = 0;
    }

    public static void applyClientSync(BlockPos pos, boolean active) {
        if (pos == null) return;
        if (active) {
            CLIENT_SOFTENED.add(pos.immutable());
        } else {
            CLIENT_SOFTENED.remove(pos);
        }
    }

    public static boolean isSoftened(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        if (level.isClientSide) {
            return CLIENT_SOFTENED.contains(pos);
        }
        Map<BlockPos, Long> map = SERVER_SOFTENED.get(level.dimension());
        if (map == null || map.isEmpty()) return false;
        Long expiry = map.get(pos);
        if (expiry == null) return false;
        if (level.getGameTime() >= expiry) {
            map.remove(pos);
            return false;
        }
        return true;
    }

    public static boolean softenBlock(ServerPlayer caster, BlockPos pos, int durationTicks) {
        if (caster == null || pos == null) return false;
        ServerLevel level = caster.serverLevel();
        if (!level.isLoaded(pos) || !level.isInWorldBounds(pos)) return false;

        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F) {
            // Неразрушимые блоки (бедрок, барьер, рамка портала Края и т.п.) не поддаются алхимии.
            return false;
        }

        int ticks = durationTicks > 0 ? durationTicks : DEFAULT_DURATION_TICKS;
        long expiry = level.getGameTime() + ticks;
        BlockPos imm = pos.immutable();
        SERVER_SOFTENED.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).put(imm, expiry);

        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(imm), new SyncSoftenedBlockPacket(imm, true));
        level.playSound(null, imm, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.15F);
        level.sendParticles(ParticleTypes.ENCHANT,
                imm.getX() + 0.5, imm.getY() + 0.5, imm.getZ() + 0.5,
                16, 0.45, 0.45, 0.45, 0.08);
        level.sendParticles(ParticleTypes.WAX_OFF,
                imm.getX() + 0.5, imm.getY() + 0.5, imm.getZ() + 0.5,
                8, 0.35, 0.35, 0.35, 0.04);

        CombatLogManager.logAndSync(
                "[Умение] Малая алхимия: " + state.getBlock().getName().getString()
                        + " временно размягчён до прочности камня (" + (ticks / 20) + " сек).",
                caster);
        return true;
    }

    public static void tickServer(MinecraftServer server) {
        if (server == null || SERVER_SOFTENED.isEmpty()) return;
        serverTickCounter++;
        if (serverTickCounter % 10 != 0) return;

        boolean emitParticles = (serverTickCounter % 20 == 0);
        for (Map.Entry<ResourceKey<Level>, Map<BlockPos, Long>> entry : new ArrayList<>(SERVER_SOFTENED.entrySet())) {
            ServerLevel level = server.getLevel(entry.getKey());
            Map<BlockPos, Long> map = entry.getValue();
            if (level == null || map.isEmpty()) {
                SERVER_SOFTENED.remove(entry.getKey());
                continue;
            }
            long now = level.getGameTime();
            for (Map.Entry<BlockPos, Long> be : new ArrayList<>(map.entrySet())) {
                BlockPos pos = be.getKey();
                if (now >= be.getValue() || !level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
                    map.remove(pos);
                    if (level.isLoaded(pos)) {
                        PacketDistributor.sendToPlayersTrackingChunk(
                                level, new ChunkPos(pos), new SyncSoftenedBlockPacket(pos, false));
                    }
                    continue;
                }
                if (emitParticles) {
                    level.sendParticles(ParticleTypes.ENCHANT,
                            pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                            3, 0.42, 0.38, 0.42, 0.02);
                }
            }
            if (map.isEmpty()) {
                SERVER_SOFTENED.remove(entry.getKey());
            }
        }
    }

    private static boolean consumeSoftened(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Long> map = SERVER_SOFTENED.get(level.dimension());
        if (map == null) return false;
        Long expiry = map.remove(pos);
        if (map.isEmpty()) {
            SERVER_SOFTENED.remove(level.dimension());
        }
        return expiry != null && level.getGameTime() < expiry;
    }

    private static boolean vanillaCanHarvest(BlockState state, ItemStack held) {
        return !state.requiresCorrectToolForDrops() || held.isCorrectToolForDrops(state);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getPosition().isEmpty()) return;
        Player player = event.getEntity();
        Level level = player.level();
        BlockPos pos = event.getPosition().get();
        if (!isSoftened(level, pos)) return;

        BlockState state = event.getState();
        float origHardness = state.getDestroySpeed(level, pos);
        if (origHardness <= 0.0F) return;

        ItemStack held = player.getMainHandItem();
        boolean hasPickaxe = held.is(ItemTags.PICKAXES);
        if (hasPickaxe) {
            boolean canHarvestOrig = vanillaCanHarvest(state, held);
            float toolOnOrig = Math.max(1.0F, held.getDestroySpeed(state));
            float toolOnStone = Math.max(1.0F, held.getDestroySpeed(Blocks.STONE.defaultBlockState()));
            // Масштабируем итоговую скорость с учётом чар/эффектов так, чтобы время добычи
            // совпадало с добычей обычного камня (1.5F, делитель 30 вместо 100 при неверном тире кирки).
            float factor = (toolOnStone / toolOnOrig)
                    * (origHardness / STONE_HARDNESS)
                    * (canHarvestOrig ? 1.0F : (100.0F / 30.0F));
            event.setNewSpeed(event.getOriginalSpeed() * factor);
        } else if (origHardness > STONE_HARDNESS) {
            // Без кирки блок ломается как камень рукой (делитель 100 сохраняется, меняется только прочность).
            event.setNewSpeed(event.getOriginalSpeed() * (origHardness / STONE_HARDNESS));
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        BlockPos pos = event.getPos();
        if (!consumeSoftened(serverLevel, pos)) return;

        PacketDistributor.sendToPlayersTrackingChunk(
                serverLevel, new ChunkPos(pos), new SyncSoftenedBlockPacket(pos, false));

        Player player = event.getPlayer();
        if (player == null || player.isCreative()) return;

        BlockState state = event.getState();
        ItemStack held = player.getMainHandItem();
        if (held.is(ItemTags.PICKAXES) && !vanillaCanHarvest(state, held)) {
            // Гарантируем выпадение дропа (например, обсидиан деревянной киркой) для размягчённого блока.
            Block.dropResources(state, serverLevel, pos, serverLevel.getBlockEntity(pos), player, held);
        }
    }
}

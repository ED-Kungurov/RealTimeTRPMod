package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.character.MobAbilityScores;
import com.dndmod.dndmod.character.MobStats;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.SpeedManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.network.packet.SyncConditionVisualPacket;
import com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Централизованный обработчик состояний «Опутан» (Restrained) и «Распластан» (Prone):
 * - подъём из «Распластан» по пробелу (требуется скорость > 0, накладывает штраф скорости на 6 сек.);
 * - освобождение от «Опутан» по пробелу (трата Действия + спасбросок СИЛ или ЛОВ — что выше);
 * - опутывание паутиной (1 проверка на 1..4 блока паутины, уничтожение всех удерживающих блоков при успехе,
 *   иммунитет пауков, синхронизация варианта текстуры паутины на ногах);
 * - подскальзывание на льду раз в 6 секунд при ходьбе (спасбросок ЛОВ -> «Распластан»).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class ConditionHandler {

    public static final int COBWEB_ESCAPE_DC = 12;
    public static final int ICE_SLIP_DC = 10;
    public static final int ICE_SLIP_COOLDOWN_TICKS = 120; // 6 секунд
    public static final long COBWEB_IMMUNITY_TICKS = 20L;  // 1 секунда защиты после прохождения/разрыва паутины

    public static final String NBT_RESTRAINED_DC = "DndRestrainedDC";
    public static final String NBT_RESTRAINED_SOURCE = "DndRestrainedSource";
    public static final String NBT_COBWEB_BLOCKS = "DndCobwebBlocks";
    public static final String NBT_COBWEB_IMMUNITY_UNTIL = "DndCobwebImmunityUntil";
    public static final String NBT_COBWEB_VISUAL = "DndCobwebVisual";
    public static final String NBT_COBWEB_VARIANT = "DndCobwebVariant";
    public static final String NBT_FANGS_VISUAL = "DndFangsRestrainedVisual";
    public static final String NBT_PRONE_POSE_ACTIVE = "DndPronePoseActive";
    public static final String NBT_ICE_SLIP_COOLDOWN_UNTIL = "DndIceSlipCooldownUntil";
    private static final String NBT_LAST_ICE_X = "DndLastIceX";
    private static final String NBT_LAST_ICE_Z = "DndLastIceZ";
    private static final String NBT_HAS_LAST_ICE = "DndHasLastIce";

    public static final String SOURCE_COBWEB = "cobweb";
    public static final String SOURCE_VINES = "vines";
    public static final String SOURCE_EVOKER_FANGS = "evoker_fangs";

    private ConditionHandler() {
    }

    public static void handleStandUpFromProne(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!player.hasEffect(ModEffects.PRONE) || ModEffects.isIncapacitated(player)) {
            return;
        }
        if (!SpeedManager.hasMovementSpeed(player)) {
            return;
        }

        player.removeEffect(ModEffects.PRONE);
        clearPronePose(player);
        SpeedManager.applyStandUpPenalty(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.8f, 1.0f);
        CombatLogManager.logAndSync("[Распластан] " + player.getName().getString()
                + " встал из состояния Распластан (скорость снижена вдвое на 6 сек.).", player);
    }

    public static void handleEscapeRestrained(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!player.hasEffect(ModEffects.RESTRAINED) || ModEffects.isIncapacitated(player)) {
            return;
        }
        if (!player.isCreative() && player.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
            return;
        }

        // Трата Действия (перезарядка хотбара действий на 6 сек.)
        ModEvents.triggerLayout1Cooldown(player, false);

        int dc = player.getPersistentData().getInt(NBT_RESTRAINED_DC);
        if (dc <= 0) {
            dc = player.getPersistentData().getInt("RestrainedVinesDC");
        }
        if (dc <= 0) {
            dc = COBWEB_ESCAPE_DC;
        }

        // ФИКС БАГА: Освобождение из состояния «Опутан» использовало спасбросок СИЛ/ЛОВ (с бонусом мастерства
        // спасброска и Аурой защиты паладина). По PHB это простая проверка Силы (без бонуса спасбросков).
        SaveCheckResult result = rollPlainStrengthCheck(player, dc);

        String logMsg = "[Опутан] Проверка Силы чтобы вырваться [" + player.getName().getString() + "]: "
                + result.formattedRoll + " + " + result.totalBonus + " (STR) = " + result.total
                + " vs DC " + dc + " → " + (result.succeeded ? "Success" : "Failed");
        CombatLogManager.logAndSync(logMsg, player);

        if (result.succeeded) {
            player.removeEffect(ModEffects.RESTRAINED);
            clearVinesData(player);
            clearFangsRestraint(player);
            releaseCobwebRestraint(player, true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0f, 1.25f);
            if (player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        player.getX(), player.getY() + 0.8, player.getZ(),
                        12, 0.35, 0.35, 0.35, 0.08);
            }
            CombatLogManager.logAndSync("[Опутан] " + player.getName().getString() + " вырвался из пут.", player);
        } else {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.9f, 0.85f);
            if (player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.CRIT,
                        player.getX(), player.getY() + 0.6, player.getZ(),
                        8, 0.3, 0.3, 0.3, 0.04);
            }
            CombatLogManager.logAndSync("[Опутан] " + player.getName().getString() + " не смог вырваться из пут.", player);
        }
    }

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living)) {
            return;
        }
        if (living.level().isClientSide()) {
            return;
        }

        SpeedManager.tickStandUpPenalty(living);
        updatePronePose(living);
        tickCobwebRestraint(living);
        if (living.tickCount % 10 == 0
                && (living.hasEffect(ModEffects.CHARMED) || living.getPersistentData().getInt("CrownOfMadnessTicks") > 0)
                && WeaponManager.hasAuraOfDevotion(living)) {
            living.removeEffect(ModEffects.CHARMED);
            living.getPersistentData().remove("CharmedSource");
            if (living.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
                living.getPersistentData().remove("CrownOfMadnessTicks");
                living.getPersistentData().remove("CrownOfMadnessCaster");
                if (living instanceof ServerPlayer charmedSp) {
                    PacketDistributor.sendToPlayer(charmedSp,
                            new com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket(charmedSp.getId(), 0, ""));
                }
            }
        }
        if (living instanceof ServerPlayer sp) {
            tickIceSlip(sp);
        }
    }

    /**
     * Проверяет, активен ли источник страха для существа (в радиусе 36 блоков или в прямой видимости).
     * Если источник не указан, эффект считается активным на всё время действия.
     */
    public static boolean isFearSourceActiveFor(LivingEntity entity) {
        if (entity == null || !entity.hasEffect(ModEffects.FRIGHTENED)) {
            return false;
        }
        CompoundTag nbt = entity.getPersistentData();
        if (!nbt.hasUUID("FrightenedSource")) {
            return true;
        }
        if (!(entity.level() instanceof ServerLevel sl)) {
            return true;
        }
        net.minecraft.world.entity.Entity source = sl.getEntity(nbt.getUUID("FrightenedSource"));
        if (source == null || !source.isAlive() || source.level() != entity.level()) {
            return false;
        }
        return entity.distanceToSqr(source) <= (36.0 * 36.0) || entity.hasLineOfSight(source);
    }

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance() == null) {
            return;
        }
        var effect = event.getEffectInstance().getEffect();
        // Бездумная ярость (Берсерк, 6 ур.): иммунитет к испугу и очарованию во время ярости.
        if (com.dndmod.dndmod.character.ClassFeatureMechanicsManager.isImmuneWhileRaging(event.getEntity(), effect)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            return;
        }
        // Аура преданности (Паладин клятвы преданности, 7 ур.): иммунитет к очарованию в радиусе 10 (30 с 18 ур.) блоков.
        if (effect.is(ModEffects.CHARMED) && WeaponManager.hasAuraOfDevotion(event.getEntity())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            return;
        }
        // Наследие фей (эльф / полуэльф): иммунитет к магическому усыплению (кровать работает как обычно).
        if (effect.is(ModEffects.SLEEP)
                && event.getEntity() instanceof net.minecraft.world.entity.player.Player player
                && com.dndmod.dndmod.character.RacialTraitsHelper.hasFeyAncestry(player)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            return;
        }
        // Огонь фей блокирует наложение невидимости.
        if (effect.is(net.minecraft.world.effect.MobEffects.INVISIBILITY)
                && event.getEntity().hasEffect(ModEffects.FAERIE_FIRE)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onLivingDamageWakeSleep(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0.0F && !event.getEntity().level().isClientSide()
                && event.getEntity().hasEffect(ModEffects.SLEEP)) {
            event.getEntity().removeEffect(ModEffects.SLEEP);
        }
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        if (event.getEntity().level().isClientSide() || event.getEffectInstance() == null) {
            return;
        }
        LivingEntity living = event.getEntity();
        if (event.getEffectInstance().getEffect().is(ModEffects.FAERIE_FIRE)) {
            living.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
            com.dndmod.dndmod.spell.SpellRegistry.breakInvisibilityForTarget(living);
            int dur = event.getEffectInstance().getDuration();
            living.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, dur, 0, false, false, false));
        }
        if (living instanceof ServerPlayer sp) {
            if (event.getEffectInstance().getEffect().is(ModEffects.PRONE)) {
                ModEvents.unlockTutorial(sp, "prone", true);
            } else if (event.getEffectInstance().getEffect().is(ModEffects.RESTRAINED)) {
                ModEvents.unlockTutorial(sp, "restrained", true);
            } else if (event.getEffectInstance().getEffect().is(ModEffects.FRIGHTENED)
                    && sp.getPersistentData().hasUUID("FrightenedSource")) {
                net.minecraft.world.entity.Entity source = sp.serverLevel().getEntity(sp.getPersistentData().getUUID("FrightenedSource"));
                if (source != null && source.isAlive()) {
                    PacketDistributor.sendToPlayer(sp, new com.dndmod.dndmod.network.packet.SyncFearSourcePacket(
                            source.getId(), source.getX(), source.getEyeY(), source.getZ(), true));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        LivingEntity living = event.getEntity();
        if (living == null || living.level().isClientSide() || event.getEffect() == null) {
            return;
        }
        if (event.getEffect().is(ModEffects.RESTRAINED)) {
            clearVinesData(living);
            clearFangsRestraint(living);
            if (SOURCE_COBWEB.equals(living.getPersistentData().getString(NBT_RESTRAINED_SOURCE))
                    || living.getPersistentData().getBoolean(NBT_COBWEB_VISUAL)) {
                releaseCobwebRestraint(living, false);
            }
        } else if (event.getEffect().is(ModEffects.PRONE)) {
            clearPronePose(living);
        } else if (event.getEffect().is(ModEffects.FAERIE_FIRE)) {
            living.removeEffect(net.minecraft.world.effect.MobEffects.GLOWING);
        } else if (event.getEffect().is(ModEffects.FRIGHTENED) && living instanceof ServerPlayer sp) {
            sp.getPersistentData().remove("FrightenedSource");
            sp.getPersistentData().remove("FrightenedOutOfSightTicks");
            PacketDistributor.sendToPlayer(sp, new com.dndmod.dndmod.network.packet.SyncFearSourcePacket(-1, 0, 0, 0, false));
        }
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        LivingEntity living = event.getEntity();
        if (living == null || living.level().isClientSide() || event.getEffectInstance() == null) {
            return;
        }
        if (event.getEffectInstance().getEffect().is(ModEffects.RESTRAINED)) {
            clearVinesData(living);
            clearFangsRestraint(living);
            if (SOURCE_COBWEB.equals(living.getPersistentData().getString(NBT_RESTRAINED_SOURCE))
                    || living.getPersistentData().getBoolean(NBT_COBWEB_VISUAL)) {
                releaseCobwebRestraint(living, false);
            }
        } else if (event.getEffectInstance().getEffect().is(ModEffects.PRONE)) {
            clearPronePose(living);
        } else if (event.getEffectInstance().getEffect().is(ModEffects.FAERIE_FIRE)) {
            living.removeEffect(net.minecraft.world.effect.MobEffects.GLOWING);
        } else if (event.getEffectInstance().getEffect().is(ModEffects.FRIGHTENED) && living instanceof ServerPlayer sp) {
            sp.getPersistentData().remove("FrightenedSource");
            sp.getPersistentData().remove("FrightenedOutOfSightTicks");
            PacketDistributor.sendToPlayer(sp, new com.dndmod.dndmod.network.packet.SyncFearSourcePacket(-1, 0, 0, 0, false));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof LivingEntity living)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer viewer)) {
            return;
        }
        CompoundTag nbt = living.getPersistentData();
        boolean cobweb = nbt.getBoolean(NBT_COBWEB_VISUAL);
        byte variant = nbt.getByte(NBT_COBWEB_VARIANT);
        boolean prone = nbt.getBoolean(NBT_PRONE_POSE_ACTIVE);
        boolean fangs = nbt.getBoolean(NBT_FANGS_VISUAL);
        if (cobweb || prone || fangs) {
            PacketDistributor.sendToPlayer(viewer, new SyncConditionVisualPacket(living.getId(), cobweb, variant, prone, fangs));
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity living = event.getEntity();
        if (living == null || living.level().isClientSide()) {
            return;
        }
        clearVinesData(living);
        clearFangsRestraint(living);
        if (living.getPersistentData().getBoolean(NBT_COBWEB_VISUAL)
                || living.getPersistentData().contains(NBT_COBWEB_BLOCKS)) {
            releaseCobwebRestraint(living, false);
        }
        if (living.getPersistentData().getBoolean(NBT_PRONE_POSE_ACTIVE)) {
            clearPronePose(living);
        }
    }

    private static void updatePronePose(LivingEntity living) {
        if (!(living instanceof ServerPlayer sp)) {
            return;
        }
        boolean shouldBeProne = sp.hasEffect(ModEffects.PRONE)
                && sp.isAlive()
                && !sp.isSpectator()
                && sp.getPersistentData().getString("ActiveWildShape").isEmpty();
        CompoundTag nbt = sp.getPersistentData();

        if (shouldBeProne) {
            if (nbt.getBoolean(NbtKeys.IS_SITTING)) {
                RestSystemHandler.standUp(sp);
            }
            if (sp.getForcedPose() != Pose.SWIMMING || !nbt.getBoolean(NBT_PRONE_POSE_ACTIVE)) {
                sp.setForcedPose(Pose.SWIMMING);
                sp.refreshDimensions();
                nbt.putBoolean(NBT_PRONE_POSE_ACTIVE, true);
                syncVisual(sp);
            }
        } else if (nbt.getBoolean(NBT_PRONE_POSE_ACTIVE)) {
            clearPronePose(sp);
        }
    }

    private static void clearPronePose(LivingEntity living) {
        CompoundTag nbt = living.getPersistentData();
        boolean hadProne = nbt.getBoolean(NBT_PRONE_POSE_ACTIVE);
        nbt.putBoolean(NBT_PRONE_POSE_ACTIVE, false);
        if (living instanceof Player p && p.getForcedPose() == Pose.SWIMMING) {
            p.setForcedPose(null);
            p.refreshDimensions();
        }
        if (hadProne) {
            syncVisual(living);
        }
    }

    private static void tickCobwebRestraint(LivingEntity living) {
        if (!living.isAlive() || living.isRemoved()) {
            return;
        }
        // Пауки (обычный и пещерный) полностью иммунны к опутыванию паутиной
        if (living instanceof Spider) {
            return;
        }
        if (living instanceof Player p && (p.isCreative() || p.isSpectator())) {
            if (SOURCE_COBWEB.equals(p.getPersistentData().getString(NBT_RESTRAINED_SOURCE))) {
                releaseCobwebRestraint(p, false);
                p.removeEffect(ModEffects.RESTRAINED);
            }
            return;
        }

        CompoundTag nbt = living.getPersistentData();
        long gameTime = living.level().getGameTime();
        boolean isCobwebSource = SOURCE_COBWEB.equals(nbt.getString(NBT_RESTRAINED_SOURCE));

        if (isFreeFromDifficultTerrain(living, gameTime)) {
            if (isCobwebSource) {
                releaseCobwebRestraint(living, false);
                living.removeEffect(ModEffects.RESTRAINED);
            }
            return;
        }

        List<BlockPos> touching = findTouchingCobwebs(living);

        // Случай A: существо уже удерживается паутиной
        if (isCobwebSource) {
            if (!living.hasEffect(ModEffects.RESTRAINED)) {
                releaseCobwebRestraint(living, false);
                return;
            }
            Set<Long> stored = readCobwebSet(nbt);
            for (BlockPos bp : touching) {
                stored.add(bp.asLong());
            }
            stored.removeIf(posLong -> !living.level().getBlockState(BlockPos.of(posLong)).is(Blocks.COBWEB));
            if (stored.isEmpty()) {
                living.removeEffect(ModEffects.RESTRAINED);
                releaseCobwebRestraint(living, false);
                return;
            }
            writeCobwebSet(nbt, stored);

            if (living instanceof Mob mob
                    && !ModEvents.isActionOnCooldown(mob)
                    && !ModEffects.isIncapacitated(mob)) {
                ModEvents.triggerAction(mob);
                int dc = Math.max(1, nbt.getInt(NBT_RESTRAINED_DC));
                AbilityType stat = chooseStrongerStrOrDex(mob);
                SaveCheckResult result = rollEntitySavingThrow(mob, stat, dc);
                if (result.succeeded) {
                    mob.removeEffect(ModEffects.RESTRAINED);
                    releaseCobwebRestraint(mob, true);
                    mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                            SoundEvents.ITEM_BREAK, SoundSource.HOSTILE, 0.9f, 1.2f);
                }
            }
            return;
        }

        // Случай B: существо не в паутине, проверяем вход (строго 1 спасбросок на все 1..4 блока паутины)
        if (touching.isEmpty() || gameTime < nbt.getLong(NBT_COBWEB_IMMUNITY_UNTIL)) {
            return;
        }
        if (living.hasEffect(ModEffects.RESTRAINED)) {
            return;
        }

        AbilityType stat = chooseStrongerStrOrDex(living);
        SaveCheckResult result = rollEntitySavingThrow(living, stat, COBWEB_ESCAPE_DC);
        String statShort = stat == AbilityType.STRENGTH ? "(STR)" : "(DEX)";

        if (result.succeeded) {
            destroyCobwebBlocks(living, touching);
            nbt.putLong(NBT_COBWEB_IMMUNITY_UNTIL, gameTime + COBWEB_IMMUNITY_TICKS);
            living.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.0f, 1.2f);
            if (living instanceof ServerPlayer sp) {
                CombatLogManager.logAndSync("[Паутина] Спасбросок от паутины [" + sp.getName().getString() + "]: "
                        + result.formattedRoll + " + " + result.totalBonus + " " + statShort + " = " + result.total
                        + " vs DC " + COBWEB_ESCAPE_DC + " → Success (" + sp.getName().getString()
                        + " разорвал паутину).", sp);
            }
        } else {
            Set<Long> holding = new LinkedHashSet<>();
            for (BlockPos bp : touching) {
                holding.add(bp.asLong());
            }
            writeCobwebSet(nbt, holding);
            nbt.putString(NBT_RESTRAINED_SOURCE, SOURCE_COBWEB);
            nbt.putInt(NBT_RESTRAINED_DC, COBWEB_ESCAPE_DC);
            nbt.putBoolean(NBT_COBWEB_VISUAL, true);
            byte variant = (byte) Math.floorMod(living.getUUID().hashCode(), 3);
            nbt.putByte(NBT_COBWEB_VARIANT, variant);

            living.addEffect(new MobEffectInstance(
                    ModEffects.RESTRAINED,
                    MobEffectInstance.INFINITE_DURATION,
                    0,
                    false,
                    true,
                    true
            ));
            living.setDeltaMovement(0, living.getDeltaMovement().y, 0);
            syncVisual(living);

            living.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.COBWEB_PLACE, SoundSource.BLOCKS, 1.0f, 0.9f);
            if (living instanceof ServerPlayer sp) {
                CombatLogManager.logAndSync("[Паутина] Спасбросок от паутины [" + sp.getName().getString() + "]: "
                        + result.formattedRoll + " + " + result.totalBonus + " " + statShort + " = " + result.total
                        + " vs DC " + COBWEB_ESCAPE_DC + " → Failed (" + sp.getName().getString()
                        + " запутался в паутине (Опутан)).", sp);
            }
        }
    }

    private static void tickIceSlip(ServerPlayer sp) {
        CompoundTag nbt = sp.getPersistentData();
        double curX = sp.getX();
        double curZ = sp.getZ();
        boolean hasPrev = nbt.getBoolean(NBT_HAS_LAST_ICE);
        double prevX = nbt.getDouble(NBT_LAST_ICE_X);
        double prevZ = nbt.getDouble(NBT_LAST_ICE_Z);
        nbt.putBoolean(NBT_HAS_LAST_ICE, true);
        nbt.putDouble(NBT_LAST_ICE_X, curX);
        nbt.putDouble(NBT_LAST_ICE_Z, curZ);

        if (!hasPrev || !sp.isAlive() || sp.isCreative() || sp.isSpectator() || !sp.onGround()) {
            return;
        }
        if (sp.hasEffect(ModEffects.PRONE) || ModEffects.isImmobilized(sp)) {
            return;
        }
        long gameTime = sp.level().getGameTime();
        if (isFreeFromDifficultTerrain(sp, gameTime)) {
            return;
        }

        double dx = curX - prevX;
        double dz = curZ - prevZ;
        double distSq = dx * dx + dz * dz;
        // Должно быть реальное перемещение (не стояние на месте и не телепорт)
        if (distSq <= 0.0004 || distSq >= 4.0) {
            return;
        }

        BlockPos below = sp.getBlockPosBelowThatAffectsMyMovement();
        if (!sp.level().getBlockState(below).is(BlockTags.ICE)) {
            return;
        }
        if (gameTime < nbt.getLong(NBT_ICE_SLIP_COOLDOWN_UNTIL)) {
            return;
        }

        nbt.putLong(NBT_ICE_SLIP_COOLDOWN_UNTIL, gameTime + ICE_SLIP_COOLDOWN_TICKS);
        SaveCheckResult result = rollEntitySavingThrow(sp, AbilityType.DEXTERITY, ICE_SLIP_DC);

        if (result.succeeded) {
            CombatLogManager.logAndSync("[Лёд] Спасбросок на льду [" + sp.getName().getString() + "]: "
                    + result.formattedRoll + " + " + result.totalBonus + " (DEX) = " + result.total
                    + " vs DC " + ICE_SLIP_DC + " → Success", sp);
        } else {
            sp.addEffect(new MobEffectInstance(
                    ModEffects.PRONE,
                    MobEffectInstance.INFINITE_DURATION,
                    0,
                    false,
                    true,
                    true
            ));
            updatePronePose(sp);
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 0.9f, 0.9f);
            CombatLogManager.logAndSync("[Лёд] Спасбросок на льду [" + sp.getName().getString() + "]: "
                    + result.formattedRoll + " + " + result.totalBonus + " (DEX) = " + result.total
                    + " vs DC " + ICE_SLIP_DC + " → Failed (" + sp.getName().getString()
                    + " поскользнулся на льду и стал Распластан).", sp);
        }
    }

    public static void releaseCobwebRestraint(LivingEntity living, boolean destroyBlocks) {
        if (living == null) {
            return;
        }
        CompoundTag nbt = living.getPersistentData();
        Set<Long> stored = readCobwebSet(nbt);
        if (destroyBlocks && !stored.isEmpty()) {
            List<BlockPos> positions = new ArrayList<>(stored.size());
            for (Long posLong : stored) {
                positions.add(BlockPos.of(posLong));
            }
            destroyCobwebBlocks(living, positions);
            nbt.putLong(NBT_COBWEB_IMMUNITY_UNTIL, living.level().getGameTime() + COBWEB_IMMUNITY_TICKS);
        }
        nbt.remove(NBT_COBWEB_BLOCKS);
        if (SOURCE_COBWEB.equals(nbt.getString(NBT_RESTRAINED_SOURCE))) {
            nbt.remove(NBT_RESTRAINED_SOURCE);
            nbt.remove(NBT_RESTRAINED_DC);
        }
        boolean hadVisual = nbt.getBoolean(NBT_COBWEB_VISUAL);
        nbt.putBoolean(NBT_COBWEB_VISUAL, false);
        if (hadVisual) {
            syncVisual(living);
        }
    }

    private static void clearVinesData(LivingEntity living) {
        CompoundTag nbt = living.getPersistentData();
        nbt.remove("RestrainedVinesTicks");
        nbt.remove("RestrainedCasterUuid");
        nbt.remove("RestrainedVinesDC");
        if (SOURCE_VINES.equals(nbt.getString(NBT_RESTRAINED_SOURCE))) {
            nbt.remove(NBT_RESTRAINED_SOURCE);
            nbt.remove(NBT_RESTRAINED_DC);
        }
    }

    private static boolean isFreeFromDifficultTerrain(LivingEntity living, long gameTime) {
        CompoundTag nbt = living.getPersistentData();
        if (nbt.getLong("FreedomOfMovementExpiry") > gameTime) {
            return true;
        }
        if (nbt.contains("GaseousFormExpiry")) {
            return true;
        }
        if (living instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated() && data.hasFeature(ClassFeatureType.LANDS_STRIDE)) {
                return true;
            }
        }
        return false;
    }

    private static List<BlockPos> findTouchingCobwebs(LivingEntity living) {
        AABB box = living.getBoundingBox().deflate(0.01);
        int minX = Mth.floor(box.minX);
        int minY = Mth.floor(box.minY);
        int minZ = Mth.floor(box.minZ);
        int maxX = Mth.floor(box.maxX);
        int maxY = Mth.floor(box.maxY);
        int maxZ = Mth.floor(box.maxZ);

        List<BlockPos> result = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    if (living.level().getBlockState(cursor).is(Blocks.COBWEB)) {
                        result.add(cursor.immutable());
                    }
                }
            }
        }
        return result;
    }

    private static void destroyCobwebBlocks(LivingEntity living, List<BlockPos> positions) {
        if (!(living.level() instanceof ServerLevel sl)) {
            return;
        }
        for (BlockPos pos : positions) {
            if (sl.getBlockState(pos).is(Blocks.COBWEB)) {
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()),
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        8, 0.25, 0.25, 0.25, 0.05);
                sl.destroyBlock(pos, false);
            }
        }
    }

    private static Set<Long> readCobwebSet(CompoundTag nbt) {
        Set<Long> set = new LinkedHashSet<>();
        if (nbt.contains(NBT_COBWEB_BLOCKS)) {
            for (long l : nbt.getLongArray(NBT_COBWEB_BLOCKS)) {
                set.add(l);
            }
        }
        return set;
    }

    private static void writeCobwebSet(CompoundTag nbt, Set<Long> set) {
        long[] arr = new long[set.size()];
        int i = 0;
        for (Long l : set) {
            arr[i++] = l;
        }
        nbt.putLongArray(NBT_COBWEB_BLOCKS, arr);
    }

    /**
     * Накладывает «Опутан» от челюстей Эвокера с собственной 3D-моделью челюстей (без паутины!).
     */
    public static void applyEvokerFangsRestraint(LivingEntity living, int durationTicks, int dc) {
        if (living == null || !living.isAlive() || living.level().isClientSide()) {
            return;
        }
        if (living instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return;
        }
        CompoundTag nbt = living.getPersistentData();
        nbt.putInt(NBT_RESTRAINED_DC, dc);
        nbt.putString(NBT_RESTRAINED_SOURCE, SOURCE_EVOKER_FANGS);
        nbt.putBoolean(NBT_FANGS_VISUAL, true);
        nbt.putBoolean(NBT_COBWEB_VISUAL, false);
        living.addEffect(new MobEffectInstance(ModEffects.RESTRAINED, durationTicks, 0, false, true, true));
        syncVisual(living);
    }

    public static void clearFangsRestraint(LivingEntity living) {
        if (living == null) {
            return;
        }
        CompoundTag nbt = living.getPersistentData();
        boolean hadVisual = nbt.getBoolean(NBT_FANGS_VISUAL);
        nbt.remove(NBT_FANGS_VISUAL);
        if (SOURCE_EVOKER_FANGS.equals(nbt.getString(NBT_RESTRAINED_SOURCE))) {
            nbt.remove(NBT_RESTRAINED_SOURCE);
            nbt.remove(NBT_RESTRAINED_DC);
        }
        if (hadVisual && !living.level().isClientSide()) {
            syncVisual(living);
        }
    }

    public static void syncVisual(LivingEntity living) {
        CompoundTag nbt = living.getPersistentData();
        boolean cobweb = nbt.getBoolean(NBT_COBWEB_VISUAL);
        byte variant = nbt.getByte(NBT_COBWEB_VARIANT);
        boolean prone = nbt.getBoolean(NBT_PRONE_POSE_ACTIVE);
        boolean fangs = nbt.getBoolean(NBT_FANGS_VISUAL);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                living, new SyncConditionVisualPacket(living.getId(), cobweb, variant, prone, fangs));
    }

    public static AbilityType chooseStrongerStrOrDex(LivingEntity entity) {
        int strBonus;
        int dexBonus;
        if (entity instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated()) {
                strBonus = data.getAbilityModifier(AbilityType.STRENGTH)
                        + (data.hasProficiency(Skill.STRENGTH_SAVE) ? data.getProficiencyBonus() : 0);
                dexBonus = data.getAbilityModifier(AbilityType.DEXTERITY)
                        + (data.hasProficiency(Skill.DEXTERITY_SAVE) ? data.getProficiencyBonus() : 0);
                return dexBonus > strBonus ? AbilityType.DEXTERITY : AbilityType.STRENGTH;
            }
        }
        MobAbilityScores mobScores = MobStats.getMobScores(entity);
        if (mobScores != null) {
            strBonus = mobScores.getModifier(AbilityType.STRENGTH);
            dexBonus = mobScores.getModifier(AbilityType.DEXTERITY);
            return dexBonus > strBonus ? AbilityType.DEXTERITY : AbilityType.STRENGTH;
        }
        return AbilityType.STRENGTH;
    }

    private record SaveCheckResult(int total, int totalBonus, String formattedRoll, boolean succeeded) {
    }

    private static SaveCheckResult rollPlainStrengthCheck(ServerPlayer player, int dc) {
        CharacterData data = CharacterCapability.getCharacterData(player);
        boolean hasLucky = data != null && data.isCharacterCreated() && data.getCharacterRace() == CharacterRace.HALFLING;
        boolean hasAdv = false;
        boolean hasDisadv = false;

        if (data != null && data.isCharacterCreated()) {
            // Аспект медведя и Ярость варвара дают преимущество на проверки Силы
            if (data.hasSubclassOption("aspect_bear") || player.getPersistentData().getInt("RageTicks") > 0) {
                hasAdv = true;
            }
            if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, data.getCharacterClass())) {
                hasDisadv = true;
            }
        }
        if (player.getPersistentData().getInt("ExhaustionLevel") >= 1
                || player.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
            hasDisadv = true;
        }
        RollType rollType = CustomSpellRuntimeManager.combineRollType(RollType.NORMAL, hasAdv, hasDisadv);
        D20RollResult rollResult = WeaponManager.rollD20(
                player, rollType, hasLucky, 0,
                WeaponManager.RollContext.SKILL_CHECK, true, AbilityType.STRENGTH, null);
        int strMod = data != null ? data.getAbilityModifier(AbilityType.STRENGTH) : 0;
        int joatBonus = 0;
        if (data != null && data.isCharacterCreated() && data.hasFeature(ClassFeatureType.JACK_OF_ALL_TRADES)) {
            joatBonus = data.getProficiencyBonus() / 2;
        }
        int bonus = strMod + joatBonus;
        int total = rollResult.getFinalRoll() + bonus;
        // Простая проверка характеристики: натур. 20/1 не дают авто-успеха/провала
        boolean succeeded = total >= dc;
        int outcome = succeeded
                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL;
        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncDiceRollPacket(
                com.dndmod.dndmod.weapon.DiceRollVisual.SLOT_HUD_PRIMARY, outcome, false, rollResult.toVisualDice()));
        return new SaveCheckResult(total, bonus, rollResult.getFormattedRolls(), succeeded);
    }

    private static SaveCheckResult rollEntitySavingThrow(LivingEntity entity, AbilityType stat, int dc) {
        if (entity instanceof ServerPlayer sp) {
            D20RollResult rollResult = WeaponManager.rollSavingThrow(sp, stat, null, true, dc);
            CharacterData data = CharacterCapability.getCharacterData(sp);
            int mod = data != null ? data.getAbilityModifier(stat) : 0;
            Skill saveSkill = stat == AbilityType.STRENGTH ? Skill.STRENGTH_SAVE : Skill.DEXTERITY_SAVE;
            int prof = (data != null && data.hasProficiency(saveSkill)) ? data.getProficiencyBonus() : 0;
            int bonus = mod + prof;
            int total = rollResult.getFinalRoll() + bonus;
            boolean succeeded = total >= dc;
            WeaponManager.syncSavingThrow(sp, rollResult, total, succeeded);
            return new SaveCheckResult(total, bonus, rollResult.getFormattedRolls(), succeeded);
        }

        RollType baseRoll = (stat == AbilityType.DEXTERITY && entity.hasEffect(ModEffects.RESTRAINED))
                ? RollType.DISADVANTAGE : RollType.NORMAL;
        RollType rollType = CustomSpellRuntimeManager.applyCustomSaveModifiers(entity, baseRoll);
        int r1 = WeaponManager.roll(20);
        int roll = r1;
        String formatted = String.valueOf(r1);
        if (rollType == RollType.ADVANTAGE) {
            int r2 = WeaponManager.roll(20);
            roll = Math.max(r1, r2);
            formatted = roll + " (Advantage: " + r1 + ", " + r2 + ")";
        } else if (rollType == RollType.DISADVANTAGE) {
            int r2 = WeaponManager.roll(20);
            roll = Math.min(r1, r2);
            formatted = roll + " (Disadvantage: " + r1 + ", " + r2 + ")";
        }
        MobAbilityScores mobScores = MobStats.getMobScores(entity);
        int mod = mobScores != null ? mobScores.getModifier(stat) : 0;
        int auraBonus = WeaponManager.getAuraOfProtectionBonus(entity);
        int customBonus = CustomSpellRuntimeManager.consumeRollBonuses(entity, WeaponManager.RollContext.SAVING_THROW, stat, null);
        int bonus = mod + auraBonus + customBonus;
        int total = roll + bonus;
        boolean succeeded = total >= dc;
        succeeded = WeaponManager.checkMobSave(entity, stat, succeeded);
        return new SaveCheckResult(total, bonus, formatted, succeeded);
    }
}

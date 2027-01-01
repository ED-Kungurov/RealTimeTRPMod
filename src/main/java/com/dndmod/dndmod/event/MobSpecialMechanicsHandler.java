package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.MobAbilityScores;
import com.dndmod.dndmod.character.MobStats;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.network.packet.SyncFearSourcePacket;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/**
 * Централизованный обработчик усиленных D&D-механик и состояний мобов:
 * - Поборник и Жестокий пиглин: удар в спину -> спасбросок СИЛ DC 15 -> Распластан (PRONE).
 * - Эндермен: телепортирует недосягаемую цель к себе (низкий потолок, столб, нет пути).
 * - Ведьма: бросает зелья немоты (кастерам), очарования и сна (ближникам) со спасбросками.
 * - Разоритель: рёв с одним спасброском СИЛ DC 16 на откидывание и Распластан (PRONE).
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class MobSpecialMechanicsHandler {

    private static final String NBT_WITCH_POTION = "DndWitchPotion";
    private static final String NBT_WITCH_POTION_CD = "WitchSpecialPotionCooldown";
    private static final String NBT_ENDERMAN_UNREACHABLE = "EndermanUnreachableTicks";
    private static final String NBT_ENDERMAN_PULL_CD = "EndermanPullCooldown";

    private static final String POTION_SILENCE = "silence";
    private static final String POTION_CHARM = "charm";
    private static final String POTION_SLEEP = "sleep";

    private MobSpecialMechanicsHandler() {
    }

    /**
     * Удар в спину Поборника или Жестокого пиглина: при атаке со спины (~110°)
     * цель совершает спасбросок СИЛ DC 15 или падает в состояние «Распластан» на 5 сек.
     */
    public static void onBackstabMeleeHit(LivingEntity attacker, LivingEntity target) {
        if (!(attacker instanceof Vindicator) && !(attacker instanceof PiglinBrute)) {
            return;
        }
        if (target == null || !target.isAlive() || attacker.level().isClientSide()) {
            return;
        }
        Vec3 toAttacker = new Vec3(attacker.getX() - target.getX(), 0.0, attacker.getZ() - target.getZ());
        if (toAttacker.lengthSqr() < 1.0E-4) {
            return;
        }
        Vec3 toAttNorm = toAttacker.normalize();
        double yawRad = Math.toRadians(target.getYRot());
        Vec3 targetLook = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        if (targetLook.dot(toAttNorm) >= -0.35) {
            return;
        }

        int dc = 15;
        boolean saved = rollSaveWithLog(
                target, attacker, AbilityType.STRENGTH, Skill.STRENGTH_SAVE,
                DamageType.BLUDGEONING, dc,
                attacker.getName().getString() + " Backstab Strike",
                "Failed (Prone 5s)", "Success (Stayed on feet)"
        );
        if (!saved) {
            target.addEffect(new MobEffectInstance(ModEffects.PRONE, 100, 0, false, true, true));
            ConditionHandler.syncVisual(target);
        }
    }

    /**
     * Рёв Разорителя: ОДИН спасбросок СИЛ DC 16 на оба эффекта (откидывание + Распластан).
     */
    public static void handleRavagerRoar(Ravager ravager) {
        if (!(ravager.level() instanceof ServerLevel sl)) {
            return;
        }
        sl.playSound(null, ravager.getX(), ravager.getY(), ravager.getZ(),
                SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 1.0F);
        sl.sendParticles(ParticleTypes.POOF, ravager.getX(), ravager.getY() + 1.2, ravager.getZ(),
                24, 1.2, 0.7, 1.2, 0.12);
        sl.sendParticles(ParticleTypes.CLOUD, ravager.getX(), ravager.getY() + 0.5, ravager.getZ(),
                18, 1.5, 0.3, 1.5, 0.08);

        int dc = 16;
        List<LivingEntity> victims = sl.getEntitiesOfClass(
                LivingEntity.class,
                ravager.getBoundingBox().inflate(4.0),
                e -> e != ravager && e.isAlive() && !(e instanceof Raider)
        );
        for (LivingEntity victim : victims) {
            boolean saved = rollSaveWithLog(
                    victim, ravager, AbilityType.STRENGTH, Skill.STRENGTH_SAVE,
                    DamageType.BLUDGEONING, dc,
                    "Ravager Roar",
                    "Failed (Knockback & Prone 5s)", "Success (No effect)"
            );
            if (!saved) {
                double dx = victim.getX() - ravager.getX();
                double dz = victim.getZ() - ravager.getZ();
                double distSq = Math.max(0.01, dx * dx + dz * dz);
                double inv = 1.0 / Math.sqrt(distSq);
                victim.push(dx * inv * 2.0, 0.45, dz * inv * 2.0);
                victim.hurtMarked = true;
                victim.addEffect(new MobEffectInstance(ModEffects.PRONE, 100, 0, false, true, true));
                ConditionHandler.syncVisual(victim);
                victim.hurt(ravager.damageSources().mobAttack(ravager), 6.0F);
            }
        }
    }

    /**
     * Ведьма выбирает особое D&D-зелье:
     * - против заклинателя: Немота (SILENCED);
     * - против ближника/не-кастера: Очарование (CHARMED) или Сон (SLEEP).
     * Возвращает true, если особое зелье брошено и ванильный бросок нужно отменить.
     */
    public static boolean tryThrowSpecialWitchPotion(Witch witch, LivingEntity target) {
        if (witch.level().isClientSide() || witch.isDrinkingPotion() || target == null || !target.isAlive() || target instanceof Raider) {
            return false;
        }
        CompoundTag nbt = witch.getPersistentData();
        if (nbt.getInt(NBT_WITCH_POTION_CD) > 0) {
            return false;
        }

        String kind = null;
        int color = 0xFFFFFF;
        if (isSpellcasterTarget(target)) {
            if (!target.hasEffect(ModEffects.SILENCED)) {
                kind = POTION_SILENCE;
                color = 0x6A5ACD;
            }
        } else {
            boolean canCharm = !target.hasEffect(ModEffects.CHARMED) && !WeaponManager.hasAuraOfDevotion(target);
            boolean canSleep = !target.hasEffect(ModEffects.SLEEP) && !target.getType().is(EntityTypeTags.UNDEAD);
            if (canCharm && canSleep) {
                if (witch.getRandom().nextBoolean()) {
                    kind = POTION_CHARM;
                    color = 0xFF77CC;
                } else {
                    kind = POTION_SLEEP;
                    color = 0x88A8FF;
                }
            } else if (canCharm) {
                kind = POTION_CHARM;
                color = 0xFF77CC;
            } else if (canSleep) {
                kind = POTION_SLEEP;
                color = 0x88A8FF;
            }
        }

        if (kind == null) {
            return false;
        }

        ItemStack potionStack = new ItemStack(Items.SPLASH_POTION);
        potionStack.set(
                net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                new PotionContents(Optional.empty(), Optional.of(color), List.of())
        );

        ThrownPotion thrown = new ThrownPotion(witch.level(), witch);
        thrown.setItem(potionStack);
        thrown.getPersistentData().putString(NBT_WITCH_POTION, kind);
        thrown.getPersistentData().putUUID("DndWitchOwner", witch.getUUID());

        Vec3 delta = target.getDeltaMovement();
        double dx = target.getX() + delta.x - witch.getX();
        double dy = target.getEyeY() - 1.1 - witch.getY();
        double dz = target.getZ() + delta.z - witch.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        thrown.setXRot(thrown.getXRot() - (-20.0F));
        thrown.shoot(dx, dy + horiz * 0.2, dz, 0.75F, 8.0F);
        if (!witch.isSilent()) {
            witch.level().playSound(null, witch.getX(), witch.getY(), witch.getZ(),
                    SoundEvents.WITCH_THROW, witch.getSoundSource(),
                    1.0F, 0.8F + witch.getRandom().nextFloat() * 0.4F);
        }
        witch.level().addFreshEntity(thrown);
        nbt.putInt(NBT_WITCH_POTION_CD, 100); // 5 секунд
        return true;
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion)) {
            return;
        }
        if (!(potion.level() instanceof ServerLevel sl)) {
            return;
        }
        String kind = potion.getPersistentData().getString(NBT_WITCH_POTION);
        if (kind.isEmpty()) {
            return;
        }

        LivingEntity owner = potion.getOwner() instanceof LivingEntity le ? le : null;
        sl.playSound(null, potion.getX(), potion.getY(), potion.getZ(),
                SoundEvents.SPLASH_POTION_BREAK, SoundSource.HOSTILE, 1.0F, 0.9F + sl.random.nextFloat() * 0.2F);
        var particle = switch (kind) {
            case POTION_SILENCE -> ParticleTypes.SQUID_INK;
            case POTION_CHARM -> ParticleTypes.HEART;
            default -> ParticleTypes.ENCHANT;
        };
        sl.sendParticles(particle, potion.getX(), potion.getY() + 0.25, potion.getZ(),
                18, 0.75, 0.45, 0.75, 0.08);

        AABB area = potion.getBoundingBox().inflate(3.5, 2.0, 3.5);
        List<LivingEntity> victims = sl.getEntitiesOfClass(
                LivingEntity.class, area,
                e -> e.isAlive() && e != owner && !(e instanceof Raider)
        );

        for (LivingEntity victim : victims) {
            switch (kind) {
                case POTION_SILENCE -> {
                    boolean saved = rollSaveWithLog(
                            victim, owner, AbilityType.CONSTITUTION, Skill.CONSTITUTION_SAVE,
                            DamageType.NECROTIC, 14,
                            "Witch Potion of Silence",
                            "Failed (Silenced 6s)", "Success (No effect)"
                    );
                    if (!saved) {
                        victim.addEffect(new MobEffectInstance(ModEffects.SILENCED, 120, 0, false, true, true));
                    }
                }
                case POTION_CHARM -> {
                    if (isImmuneToCharm(victim)) {
                        logSimpleImmune(victim, "Witch Potion of Charm", "Immune to Charmed");
                        continue;
                    }
                    boolean saved = rollSaveWithLog(
                            victim, owner, AbilityType.WISDOM, Skill.WISDOM_SAVE,
                            DamageType.PSYCHIC, 14,
                            "Witch Potion of Charm",
                            "Failed (Charmed 6s)", "Success (No effect)"
                    );
                    if (!saved) {
                        if (owner != null) {
                            victim.getPersistentData().putUUID("CharmedSource", owner.getUUID());
                        }
                        victim.addEffect(new MobEffectInstance(ModEffects.CHARMED, 120, 0, false, true, true));
                    }
                }
                case POTION_SLEEP -> {
                    if (isImmuneToMagicSleep(victim)) {
                        logSimpleImmune(victim, "Witch Potion of Sleep", "Immune to Magic Sleep");
                        continue;
                    }
                    boolean saved = rollSaveWithLog(
                            victim, owner, AbilityType.WISDOM, Skill.WISDOM_SAVE,
                            DamageType.PSYCHIC, 13,
                            "Witch Potion of Sleep",
                            "Failed (Sleep 5s)", "Success (No effect)"
                    );
                    if (!saved) {
                        victim.addEffect(new MobEffectInstance(ModEffects.SLEEP, 100, 0, false, true, true));
                    }
                }
                default -> { }
            }
        }

        potion.discard();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide()) {
            return;
        }

        if (living instanceof Witch witch) {
            int cd = witch.getPersistentData().getInt(NBT_WITCH_POTION_CD);
            if (cd > 0) {
                witch.getPersistentData().putInt(NBT_WITCH_POTION_CD, cd - 1);
            }
            return;
        }

        if (!(living instanceof EnderMan enderman) || enderman.tickCount % 10 != 0) {
            return;
        }
        CompoundTag nbt = enderman.getPersistentData();
        int pullCd = nbt.getInt(NBT_ENDERMAN_PULL_CD);
        if (pullCd > 0) {
            nbt.putInt(NBT_ENDERMAN_PULL_CD, Math.max(0, pullCd - 10));
        }
        LivingEntity target = enderman.getTarget();
        if (target == null || !target.isAlive() || !(enderman.level() instanceof ServerLevel sl)) {
            nbt.putInt(NBT_ENDERMAN_UNREACHABLE, 0);
            return;
        }
        double dist = enderman.distanceTo(target);
        if (dist < 2.5 || dist > 18.0) {
            nbt.putInt(NBT_ENDERMAN_UNREACHABLE, 0);
            return;
        }

        if (isTargetUnreachableForEnderman(enderman, target)) {
            int ticks = nbt.getInt(NBT_ENDERMAN_UNREACHABLE) + 10;
            nbt.putInt(NBT_ENDERMAN_UNREACHABLE, ticks);
            if (ticks >= 40 && nbt.getInt(NBT_ENDERMAN_PULL_CD) <= 0) {
                Vec3 dest = findSafePullSpot(sl, enderman);
                if (dest != null) {
                    teleportTargetToEnderman(sl, enderman, target, dest);
                    nbt.putInt(NBT_ENDERMAN_PULL_CD, 160); // 8 секунд
                    nbt.putInt(NBT_ENDERMAN_UNREACHABLE, 0);
                }
            }
        } else {
            nbt.putInt(NBT_ENDERMAN_UNREACHABLE, 0);
        }
    }

    private static boolean isTargetUnreachableForEnderman(EnderMan enderman, LivingEntity target) {
        Level level = enderman.level();
        BlockPos tPos = target.blockPosition();
        // 1. Низкий потолок (< 3 блоков свободной высоты над целью)
        BlockPos head2 = tPos.above(2);
        if (!level.getBlockState(head2).getCollisionShape(level, head2).isEmpty()) {
            return true;
        }
        // 2. Цель стоит высоко на столбе/уступе
        if (target.getY() - enderman.getY() >= 2.2) {
            return true;
        }
        // 3. Навигация не может дотянуться (дверь, стена, ров)
        Path path = enderman.getNavigation().createPath(target, 0);
        return path == null || !path.canReach();
    }

    private static Vec3 findSafePullSpot(ServerLevel sl, EnderMan enderman) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = enderman.getRandom().nextDouble() * Mth.TWO_PI;
            double radius = 1.8 + enderman.getRandom().nextDouble() * 1.7;
            int bx = Mth.floor(enderman.getX() + Math.cos(angle) * radius);
            int bz = Mth.floor(enderman.getZ() + Math.sin(angle) * radius);
            int baseY = Mth.floor(enderman.getY());
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos feet = new BlockPos(bx, baseY + dy, bz);
                BlockPos below = feet.below();
                BlockState belowState = sl.getBlockState(below);
                if (!belowState.isSolidRender(sl, below) || belowState.is(Blocks.LAVA) || belowState.is(Blocks.FIRE) || belowState.is(Blocks.CACTUS)) {
                    continue;
                }
                boolean clear = true;
                for (int h = 0; h < 3; h++) {
                    BlockPos p = feet.above(h);
                    BlockState s = sl.getBlockState(p);
                    if (!s.getCollisionShape(sl, p).isEmpty() || s.is(Blocks.LAVA) || s.is(Blocks.FIRE)) {
                        clear = false;
                        break;
                    }
                }
                if (clear) {
                    return new Vec3(bx + 0.5, feet.getY(), bz + 0.5);
                }
            }
        }
        return null;
    }

    private static void teleportTargetToEnderman(ServerLevel sl, EnderMan enderman, LivingEntity target, Vec3 dest) {
        sl.sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + 1.0, target.getZ(), 24, 0.35, 0.6, 0.35, 0.25);
        sl.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.9F);
        target.teleportTo(dest.x, dest.y, dest.z);
        target.fallDistance = 0.0F;
        sl.sendParticles(ParticleTypes.PORTAL, dest.x, dest.y + 1.0, dest.z, 24, 0.35, 0.6, 0.35, 0.25);
        sl.playSound(null, dest.x, dest.y, dest.z,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.1F);
        if (target instanceof ServerPlayer sp) {
            CombatLogManager.logAndSync("Enderman teleported " + sp.getName().getString() + " out of reach!", sp);
        }
    }

    public static boolean isSpellcasterTarget(LivingEntity target) {
        if (target instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data == null || !data.isCharacterCreated()) {
                return false;
            }
            CharacterClass cls = data.getCharacterClass();
            if (cls == CharacterClass.WIZARD || cls == CharacterClass.SORCERER || cls == CharacterClass.WARLOCK
                    || cls == CharacterClass.CLERIC || cls == CharacterClass.DRUID || cls == CharacterClass.BARD
                    || cls == CharacterClass.PALADIN || cls == CharacterClass.RANGER) {
                return true;
            }
            String sub = data.getCharacterSubclass();
            return SubclassIdentifiers.ELDRITCH_KNIGHT.equals(sub) || SubclassIdentifiers.ARCANE_TRICKSTER.equals(sub);
        }
        return target instanceof Evoker || target instanceof Witch
                || target instanceof Illusioner || target instanceof ElderGuardian;
    }

    private static boolean isImmuneToCharm(LivingEntity entity) {
        if (WeaponManager.hasAuraOfDevotion(entity)) {
            return true;
        }
        if (entity instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated() && data.getLevel() >= 6
                    && SubclassIdentifiers.BERSERKER.equals(data.getCharacterSubclass())
                    && sp.getPersistentData().getBoolean("IsRaging")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isImmuneToMagicSleep(LivingEntity entity) {
        if (entity.getType().is(EntityTypeTags.UNDEAD)) {
            return true;
        }
        if (entity instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated()) {
                CharacterRace race = data.getCharacterRace();
                return race == CharacterRace.ELF || race == CharacterRace.HALF_ELF;
            }
        }
        return false;
    }

    /**
     * Общая утилита спасброска с синхронизацией 3D-куба и лога боя для ServerPlayer.
     */
    private static boolean rollSaveWithLog(
            LivingEntity target, LivingEntity attacker,
            AbilityType ability, Skill saveSkill, DamageType dmgType, int dc,
            String title, String failLabel, String successLabel) {
        if (target instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated()) {
                D20RollResult rollResult = WeaponManager.rollSavingThrow(sp, ability, dmgType, false, dc);
                int mod = data.getAbilityModifier(ability);
                boolean prof = data.hasProficiency(saveSkill);
                int profBonus = prof ? data.getProficiencyBonus() : 0;
                int total = rollResult.getFinalRoll() + mod + profBonus;
                boolean saved = total >= dc;
                WeaponManager.syncSavingThrow(sp, rollResult, total, saved);

                StringBuilder sb = new StringBuilder();
                sb.append(title).append("\n");
                sb.append(ability.name()).append(" Saving Throw: ").append(rollResult.getFormattedRolls())
                        .append(" + ").append(mod).append(" (").append(ability.name()).append(")");
                if (prof) {
                    sb.append(" + ").append(profBonus).append(" (Prof)");
                }
                sb.append(" = ").append(total).append(" vs DC ").append(dc).append("\n");
                sb.append("Result: ").append(saved ? successLabel : failLabel);
                CombatLogManager.logAndSync(sb.toString(), sp);
                return saved;
            }
        }
        MobAbilityScores scores = MobStats.getMobScores(target);
        int mod = scores != null ? scores.getModifier(ability) : 0;
        int roll = target.getRandom().nextInt(20) + 1;
        return (roll + mod) >= dc;
    }

    private static void logSimpleImmune(LivingEntity target, String title, String reason) {
        if (target instanceof ServerPlayer sp) {
            CombatLogManager.logAndSync(title + "\nResult: " + reason, sp);
        }
    }

    /**
     * Синхронизация источника испуга для клиента (чтобы работали камера страха и бегство).
     */
    public static void applyFrightenedWithSource(ServerPlayer player, LivingEntity source, int durationTicks) {
        if (source != null) {
            player.getPersistentData().putUUID("FrightenedSource", source.getUUID());
            player.getPersistentData().remove("FrightenedOutOfSightTicks");
            PacketDistributor.sendToPlayer(player, new SyncFearSourcePacket(
                    source.getId(), source.getX(), source.getY(), source.getZ(), true));
        }
        player.addEffect(new MobEffectInstance(ModEffects.FRIGHTENED, durationTicks, 0, false, true, true));
    }
}

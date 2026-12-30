package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.MobDangerRating;
import com.dndmod.dndmod.character.AbilityScores;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.combat.CombatSystem;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.command.ModCommands;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.character.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Mob;
import com.dndmod.dndmod.ai.NoiseManager;
import com.dndmod.dndmod.ai.MobGroupAlertManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;


@EventBusSubscriber(modid = DnDMod.MOD_ID)
public class EntityAiEventHandler {

    @SubscribeEvent
    public static void onLivingChangeTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        handleLivingChangeTargetMain(event);
        handleEndermanSetTarget(event);
    }

    @SubscribeEvent
    public static void onLivingUseItemStart(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start event) {
        handleLivingUseItemStart(event);
        handleUseItemStart(event);
    }

    public static net.minecraft.world.entity.LivingEntity getEntityOwner(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof net.minecraft.world.entity.projectile.Projectile proj) {
            if (proj.getOwner() instanceof net.minecraft.world.entity.LivingEntity le) {
                return le;
            }
        }
        if (entity instanceof net.minecraft.world.entity.projectile.EvokerFangs fangs) {
            return fangs.getOwner();
        }
        if (entity instanceof net.minecraft.world.entity.monster.Vex vex) {
            return vex.getOwner();
        }
        return null;
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            net.minecraft.world.entity.Entity ent = event.getEntity();
            net.minecraft.world.entity.LivingEntity owner = getEntityOwner(ent);
            if (owner instanceof net.minecraft.world.entity.Mob mob) {
                if (!(mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
                      mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)) {
                    
                    if (ent instanceof net.minecraft.world.entity.projectile.SmallFireball) {
                        long lastFireball = mob.getPersistentData().getLong("BlazeLastFireballTick");
                        long currentTick = mob.level().getGameTime();
                        if (currentTick - lastFireball > 20) {
                            if (ModEvents.isActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob)) {
                                event.setCanceled(true);
                                return;
                            } else {
                                ModEvents.triggerAction(mob);
                                mob.getPersistentData().putLong("BlazeLastFireballTick", currentTick);
                            }
                        } else {
                            mob.getPersistentData().putLong("BlazeLastFireballTick", currentTick);
                        }
                    }
                    else if (ent instanceof net.minecraft.world.entity.projectile.LargeFireball ||
                             ent instanceof net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge ||
                             ent instanceof net.minecraft.world.entity.projectile.ThrownPotion ||
                             ent instanceof net.minecraft.world.entity.projectile.AbstractArrow ||
                             ent instanceof net.minecraft.world.entity.projectile.ThrownTrident) {
                        if (ModEvents.isActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob)) {
                            event.setCanceled(true);
                            return;
                        } else {
                            ModEvents.triggerAction(mob);
                        }
                    }
                    else if (ent instanceof net.minecraft.world.entity.projectile.EvokerFangs) {
                        // ФИКС БАГА: Спавнился только один клык заклинания EvokerFangs, а остальные отменялись.
                        // ПРИЧИНА СБОЯ: Спавн первого клыка вызывал triggerAction, из-за чего последующие клыки в том же тике блокировались кулдауном.
                        // РЕШЕНИЕ: Разрешаем спавн нескольких клыков в тот же игровой тик.
                        long lastActionTick = mob.getPersistentData().getLong("DndLastActionTick");
                        long currentTick = mob.level().getGameTime();
                        if (currentTick != lastActionTick) {
                            if (!ModEvents.isActionOnCooldown(mob) && !ModEvents.hasJustActedInSameTick(mob)) {
                                ModEvents.triggerAction(mob);
                            } else {
                                boolean hasVexes = !mob.level().getEntitiesOfClass(
                                        net.minecraft.world.entity.monster.Vex.class,
                                        mob.getBoundingBox().inflate(32.0),
                                        vex -> vex.getOwner() == mob
                                ).isEmpty();
                                if (hasVexes && !ModEvents.isBonusActionOnCooldown(mob) && !ModEvents.hasJustActedInSameTick(mob)) {
                                    ModEvents.triggerBonusAction(mob);
                                } else {
                                    event.setCanceled(true);
                                    return;
                                }
                            }
                        }
                    }
                    else if (ent instanceof net.minecraft.world.entity.monster.Vex) {
                        // ФИКС БАГА: Спавнился только один Векс вместо 3 или 5 при призыве Вызывателем.
                        // ПРИЧИНА СБОЯ: Спавн первого Векса вешал кулдаун бонусного действия, блокируя остальных Вексов в том же тике.
                        // РЕШЕНИЕ: Разрешаем спавн нескольких Вексов в тот же игровой тик.
                        long lastActionTick = mob.getPersistentData().getLong("DndLastActionTick");
                        long currentTick = mob.level().getGameTime();
                        if (currentTick != lastActionTick) {
                            if (ModEvents.isBonusActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob)) {
                                event.setCanceled(true);
                                return;
                            } else {
                                ModEvents.triggerBonusAction(mob);
                            }
                        }
                    }
                }
            }
        }

        if (!event.getLevel().isClientSide() && event.getEntity() instanceof net.minecraft.world.entity.monster.warden.Warden warden) {
            // ФИКС БАГА: Новые Вардены спавнились слишком близко к игрокам, у которых уже был один активный Варден в радиусе 40 блоков.
            // ПРИЧИНА СБОЯ: В ванильном коде SculkShrieker проверяет наличие Варденов только в радиусе 24 блоков вокруг крикуна.
            // РЕШЕНИЕ: Отменяем спавн Вардена, если в радиусе 40 блоков от любого ближайшего игрока уже есть живой Варден.
            double radius = 40.0;
            java.util.List<ServerPlayer> players = event.getLevel().getEntitiesOfClass(
                    ServerPlayer.class,
                    warden.getBoundingBox().inflate(radius)
            );
            for (ServerPlayer player : players) {
                java.util.List<net.minecraft.world.entity.monster.warden.Warden> nearbyWardens = player.level().getEntitiesOfClass(
                        net.minecraft.world.entity.monster.warden.Warden.class,
                        player.getBoundingBox().inflate(radius),
                        otherWarden -> otherWarden != warden && otherWarden.isAlive()
                );
                if (!nearbyWardens.isEmpty()) {
                    event.setCanceled(true);
                    return;
                }
            }
        }

        // СИСТЕМА СТЕЛСА: Регистрация Goal преследования LKP

        // ФИКС БАГА: При потере игрока из вида мобы не двигались к последней позиции.
        // ПРИЧИНА СБОЯ: MobGoToLKPGoal не добавлялся в goalSelector — его нужно регистрировать на каждом мобе.
        // РЕШЕНИЕ: При появлении/загрузке моба добавляем Goal с приоритетом 4.
        //   Флаг DndLkpGoalAdded предотвращает дублирование при перезагрузке чанков.
        if (!event.getLevel().isClientSide()
                && event.getEntity() instanceof net.minecraft.world.entity.Mob mobJoin
                && com.dndmod.dndmod.ai.MobCategoryHelper.isHostileOrNeutral(mobJoin)
                && !com.dndmod.dndmod.ai.MobStealthManager.isLKPGoalRegistered(mobJoin)) {
            mobJoin.goalSelector.addGoal(4, new com.dndmod.dndmod.ai.MobGoToLKPGoal(mobJoin));
            com.dndmod.dndmod.ai.MobStealthManager.markLKPGoalRegistered(mobJoin);
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {

            if (arrow.getOwner() instanceof net.minecraft.world.entity.LivingEntity owner
                    && !owner.level().isClientSide()) {
                com.dndmod.dndmod.spell.SpellRegistry.breakInvisibilityForTarget(owner);

                ItemStack firedWeapon = owner.getMainHandItem();
                if (firedWeapon.isEmpty() || !(firedWeapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || firedWeapon.getItem() instanceof net.minecraft.world.item.CrossbowItem)) {
                    firedWeapon = owner.getOffhandItem();
                }
                if (!firedWeapon.isEmpty() && (firedWeapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || firedWeapon.getItem() instanceof net.minecraft.world.item.CrossbowItem)) {
                    ItemEnchantments enchants = firedWeapon.getEnchantments();
                    if (enchants != null) {
                        for (Holder<Enchantment> holder : enchants.keySet()) {
                            if (holder.is(Enchantments.FLAME)) {
                                arrow.getPersistentData().putBoolean("FiredWithFlame", true);
                            }
                            if (holder.is(Enchantments.CHANNELING)) {
                                arrow.getPersistentData().putBoolean("FiredWithChanneling", true);
                            }
                            if (holder.is(Enchantments.BANE_OF_ARTHROPODS)) {
                                arrow.getPersistentData().putBoolean("FiredWithBaneOfArthropods", true);
                                arrow.getPersistentData().putInt("BaneOfArthropodsLevel", enchants.getLevel(holder));
                            }
                            if (holder.is(Enchantments.SMITE)) {
                                arrow.getPersistentData().putBoolean("FiredWithSmite", true);
                                arrow.getPersistentData().putInt("SmiteLevel", enchants.getLevel(holder));
                            }
                            if (holder.is(Enchantments.PIERCING)) {
                                arrow.setPierceLevel((byte) enchants.getLevel(holder));
                            }
                        }
                    }
                }
            }
            if (arrow.getOwner() instanceof net.minecraft.world.entity.player.Player owner) {
                if (owner.getPersistentData().contains("LastBowTension")) {
                    float tension = owner.getPersistentData().getFloat("LastBowTension");
                    if (owner.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem) {
                        arrow.getPersistentData().putFloat("BowTension", tension);
                    }
                    owner.getPersistentData().remove("LastBowTension");
                }
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.animal.Bee bee) {
            if (!bee.level().isClientSide() && bee.getPersistentData().getBoolean("TamedByGnome")) {
                bee.goalSelector.addGoal(0, new CompanionGoals.TamedMobHelpOwnerGoal(bee));
                bee.goalSelector.addGoal(1, new CompanionGoals.BeeFollowOwnerGoal(bee));
                bee.goalSelector.addGoal(2, new CompanionGoals.BeeMeleeAttackGoal(bee));
                bee.targetSelector.addGoal(1, new CompanionGoals.BeeOwnerHurtByTargetGoal(bee));
                bee.targetSelector.addGoal(2, new CompanionGoals.BeeOwnerHurtTargetGoal(bee));
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob) {
            if (!mob.level().isClientSide() && mob.getPersistentData().getBoolean("IsRangerCompanion")) {
                mob.goalSelector.removeAllGoals(g -> true);
                mob.targetSelector.removeAllGoals(g -> true);

                mob.goalSelector.addGoal(0, new CompanionGoals.TamedMobHelpOwnerGoal(mob));
                mob.goalSelector.addGoal(1, new CompanionGoals.RangerCompanionFollowOwnerGoal(mob));
                mob.goalSelector.addGoal(2, new CompanionGoals.CompanionMeleeAttackGoal(mob));
                mob.targetSelector.addGoal(1, new CompanionGoals.CompanionOwnerHurtByTargetGoal(mob));
                mob.targetSelector.addGoal(2, new CompanionGoals.CompanionOwnerHurtTargetGoal(mob));
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.TamableAnimal tamed) {
            if (!tamed.level().isClientSide()) {
                tamed.goalSelector.addGoal(0, new CompanionGoals.TamedMobHelpOwnerGoal(tamed));
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) {
            if (living instanceof net.minecraft.world.entity.player.Player player) {
                var attackSpeed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
                if (attackSpeed != null) {
                    attackSpeed.setBaseValue(2.0);
                }
            }

            double customMaxHp = -1;

            if (living instanceof net.minecraft.world.entity.monster.Creeper) {
                customMaxHp = 30.0;
            } else if (living instanceof net.minecraft.world.entity.monster.EnderMan) {
                customMaxHp = 60.0;
            } else if (living instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute) {
                customMaxHp = 90.0;
            } else if (living instanceof net.minecraft.world.entity.monster.piglin.Piglin) {
                customMaxHp = 30.0;
            } else if (living instanceof net.minecraft.world.entity.monster.WitherSkeleton) {
                customMaxHp = 30.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Blaze) {
                customMaxHp = 25.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Ghast) {
                customMaxHp = 20.0;
            } else if (living instanceof net.minecraft.world.entity.monster.ElderGuardian) {
                customMaxHp = 130.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Guardian) {
                customMaxHp = 16.0;
            } else if (living instanceof net.minecraft.world.entity.animal.IronGolem) {
                customMaxHp = 150.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Ravager) {
                customMaxHp = 150.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Pillager) {
                customMaxHp = 25.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Vindicator) {
                customMaxHp = 70.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Evoker) {
                customMaxHp = 85.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Vex) {
                customMaxHp = 12.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Witch) {
                customMaxHp = 40.0;
            } else if (living instanceof net.minecraft.world.entity.monster.hoglin.Hoglin) {
                customMaxHp = 30.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Husk) {
                customMaxHp = 30.0;
            } else if (living instanceof net.minecraft.world.entity.animal.PolarBear) {
                customMaxHp = 45.0;
            } else if (living instanceof net.minecraft.world.entity.animal.Panda) {
                customMaxHp = 30.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Zoglin) {
                customMaxHp = 70.0;
            } else if (living instanceof net.minecraft.world.entity.monster.Slime slime) {
                if (slime.getSize() >= 4) {
                    customMaxHp = 30.0;
                }
            } else if (living instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
                customMaxHp = 250.0;
            } else if (living instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
                customMaxHp = 300.0;
            }

            if (customMaxHp > 0) {
                var attr = living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (attr != null) {
                    attr.setBaseValue(customMaxHp);
                    if (!event.loadedFromDisk()) {
                        living.setHealth((float) customMaxHp);
                    }
                }
            }

            if (!event.getLevel().isClientSide() && living instanceof net.minecraft.world.entity.Mob mob) {
                // Skeletons: Stray, Bogged, Skeleton -> target all illagers and villagers
                if (mob instanceof net.minecraft.world.entity.monster.AbstractSkeleton skeleton) {
                    skeleton.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(skeleton,
                                    net.minecraft.world.entity.monster.Pillager.class, true));
                    skeleton.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(skeleton,
                                    net.minecraft.world.entity.monster.Vindicator.class, true));
                    skeleton.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(skeleton,
                                    net.minecraft.world.entity.monster.Evoker.class, true));
                    skeleton.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(skeleton,
                                    net.minecraft.world.entity.monster.Vex.class, true));
                    skeleton.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(skeleton,
                                    net.minecraft.world.entity.monster.Ravager.class, true));

                    skeleton.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(skeleton,
                                    net.minecraft.world.entity.npc.Villager.class, true));
                }

                // Zombies: Zombie, Husk -> target all illagers
                if (mob instanceof net.minecraft.world.entity.monster.Zombie zombie) {
                    zombie.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(zombie,
                                    net.minecraft.world.entity.monster.Pillager.class, true));
                    zombie.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(zombie,
                                    net.minecraft.world.entity.monster.Vindicator.class, true));
                    zombie.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(zombie,
                                    net.minecraft.world.entity.monster.Evoker.class, true));
                    zombie.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(zombie,
                                    net.minecraft.world.entity.monster.Vex.class, true));
                    zombie.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(zombie,
                                    net.minecraft.world.entity.monster.Ravager.class, true));
                }

                // Spiders: Spider, CaveSpider -> target all illagers and villagers
                if (mob instanceof net.minecraft.world.entity.monster.Spider spider) {
                    spider.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(spider,
                                    net.minecraft.world.entity.monster.Pillager.class, true));
                    spider.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(spider,
                                    net.minecraft.world.entity.monster.Vindicator.class, true));
                    spider.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(spider,
                                    net.minecraft.world.entity.monster.Evoker.class, true));
                    spider.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(spider,
                                    net.minecraft.world.entity.monster.Vex.class, true));
                    spider.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(spider,
                                    net.minecraft.world.entity.monster.Ravager.class, true));

                    spider.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(spider,
                                    net.minecraft.world.entity.npc.Villager.class, true));
                }

                // Raiders (Pillager, Vindicator, Evoker, Ravager) & Vexes -> target skeletons,
                // zombies, spiders
                if (mob instanceof net.minecraft.world.entity.raid.Raider
                        || mob instanceof net.minecraft.world.entity.monster.Vex) {
                    mob.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(mob,
                                    net.minecraft.world.entity.monster.AbstractSkeleton.class, true));
                    mob.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(mob,
                                    net.minecraft.world.entity.monster.Zombie.class, true));
                    mob.targetSelector.addGoal(3,
                            new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(mob,
                                    net.minecraft.world.entity.monster.Spider.class, true));
                }
            }
        }
    }

    public static void setCreeperPowered(net.minecraft.world.entity.monster.Creeper creeper, boolean powered) {
        creeper.getEntityData().set(net.minecraft.world.entity.monster.Creeper.DATA_IS_POWERED, powered);
    }

    @SubscribeEvent
    public static void onMobFinalizeSpawn(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event) {
        net.minecraft.world.level.LevelAccessor levelAccessor = event.getLevel();
        if (levelAccessor instanceof net.minecraft.world.level.Level level && !level.isClientSide()) {
            if (event.getEntity() instanceof net.minecraft.world.entity.monster.Creeper creeper) {
                if (level.isRaining() || level.isThundering()) {
                    boolean isNight = level.isNight();
                    boolean isCave = !level.canSeeSky(creeper.blockPosition());
                    boolean isThunder = level.isThundering();
                    if (isNight || isCave || isThunder) {
                        if (level.getRandom().nextFloat() < 0.5f) {
                            setCreeperPowered(creeper, true);
                        }
                    }
                }
            } else if (event.getEntity() instanceof net.minecraft.world.entity.monster.hoglin.Hoglin hoglin) {
                if (level.dimension() == net.minecraft.world.level.Level.NETHER) {
                    if (level.getRandom().nextFloat() < 0.30f) {
                        net.minecraft.world.entity.monster.Zoglin zoglin = net.minecraft.world.entity.EntityType.ZOGLIN
                                .create(level);
                        if (zoglin != null) {
                            zoglin.moveTo(hoglin.getX(), hoglin.getY(), hoglin.getZ(), hoglin.getYRot(),
                                    hoglin.getXRot());
                            zoglin.setBaby(hoglin.isBaby());
                            zoglin.finalizeSpawn((net.minecraft.world.level.ServerLevelAccessor) level,
                                    level.getCurrentDifficultyAt(zoglin.blockPosition()), event.getSpawnType(),
                                    event.getSpawnData());
                            level.addFreshEntity(zoglin);
                            hoglin.discard();
                        }
                    }
                }
            }
        }
    }

    public static boolean isParrotFood(net.minecraft.world.item.ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS)
                || stack.is(net.minecraft.world.item.Items.MELON_SEEDS)
                || stack.is(net.minecraft.world.item.Items.PUMPKIN_SEEDS)
                || stack.is(net.minecraft.world.item.Items.BEETROOT_SEEDS)
                || stack.is(net.minecraft.world.item.Items.PITCHER_POD)
                || stack.is(net.minecraft.world.item.Items.TORCHFLOWER_SEEDS);
    }


    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        ModCommands.register(event.getDispatcher());
    }


    public static boolean hasTamedMobClose(Player player) {
        net.minecraft.world.phys.AABB area = player.getBoundingBox().inflate(2.0);
        for (net.minecraft.world.entity.LivingEntity entity : player.level()
                .getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area)) {
            if (entity == player)
                continue;
            if (entity.isAlive()) {
                if (entity.getPersistentData().getBoolean("IsRangerCompanion")) {
                    if (player.getUUID().equals(entity.getPersistentData().getUUID("RangerOwner"))) {
                        return true;
                    }
                }
                if (entity.getPersistentData().getBoolean("TamedByGnome")) {
                    if (player.getUUID().equals(entity.getPersistentData().getUUID("GnomeOwner"))) {
                        return true;
                    }
                }
                if (entity instanceof net.minecraft.world.entity.TamableAnimal tamable) {
                    if (tamable.isTame() && player.getUUID().equals(tamable.getOwnerUUID())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }


    /**
     * Единая проверка нейтральности рейдера (включая заклинателя/Evoker) к плуту с особенностью «Воровской жаргон».
     *
     * ФИКС БАГА 1: Заклинатель (Evoker) продолжал убегать от плутов с THIEVES_CANT, так как ванильный
     * AvoidEntityGoal не проверял нейтральность рейдеров (исправлено в AvoidEntityGoalMixin).
     *
     * ФИКС БАГА 2: В новом мире (gameTime <= 12000, первые 10 минут) вызов getLong("LastRaiderAttackTime")
     * возвращал 0L при отсутствии тега, из-за чего условие (currentTime - 0L > 12000) было ложным и рейдеры
     * ошибочно считали плута враждебным, даже если он ни разу на них не нападал.
     */
    public static boolean isRaiderNeutralToPlayer(net.minecraft.world.entity.raid.Raider raider, Player player) {
        if (raider == null || player == null || raider.hasActiveRaid()) {
            return false;
        }
        if (raider.getLastHurtByMob() == player) {
            return false;
        }
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (!data.isCharacterCreated()
                || !data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.THIEVES_CANT)) {
            return false;
        }
        net.minecraft.nbt.CompoundTag nbt = player.getPersistentData();
        if (nbt.contains("LastRaiderAttackTime")) {
            long elapsed = player.level().getGameTime() - nbt.getLong("LastRaiderAttackTime");
            if (elapsed >= 0L && elapsed <= 12000L) {
                return false;
            }
        }
        return true;
    }

    private static void handleLivingChangeTargetMain(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getNewAboutToBeSetTarget() != null
                && !com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.hasBlindsightOrDevilsSight(mob)) {
            net.minecraft.world.entity.LivingEntity newTgt = event.getNewAboutToBeSetTarget();
            if (com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.isEntityInDarkness(mob)
                    || com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.isEntityInDarkness(newTgt)
                    || com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.isSightBlockedByDarkness(
                            mob.level(), mob.getEyePosition(), newTgt.getEyePosition())) {
                event.setNewAboutToBeSetTarget(null);
                return;
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.monster.Slime slime) {
            if (slime.getPersistentData().getBoolean("SlimePet")) {
                net.minecraft.world.entity.LivingEntity newTarget = event.getNewAboutToBeSetTarget();
                if (newTarget != null && newTarget.getUUID().equals(slime.getPersistentData().getUUID("SummonerUuid"))) {
                    event.setNewAboutToBeSetTarget(null);
                    return;
                }
            }
        }

        if (event.getNewAboutToBeSetTarget() instanceof Player player) {
            if (player instanceof ServerPlayer sp && event.getEntity() instanceof Mob mob) {
                boolean inCover = sp.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
                        || com.dndmod.dndmod.ai.MobStealthManager.isVegetationCover(sp.level().getBlockState(sp.blockPosition()))
                        || com.dndmod.dndmod.ai.MobStealthManager.isVegetationCover(sp.level().getBlockState(sp.blockPosition().above()));
                
                if (sp.isShiftKeyDown() && inCover) {
                    net.minecraft.nbt.CompoundTag tag = sp.getPersistentData();
                    if (!tag.contains("DndStealthActiveRoll")) {
                        com.dndmod.dndmod.character.CharacterData spData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                        if (spData != null) {
                            int roll = com.dndmod.dndmod.ai.MobStealthManager.getStealthRollValue(sp, spData);
                            tag.putInt("DndStealthActiveRoll", roll);
                        }
                    }
                    
                    int activeRoll = tag.getInt("DndStealthActiveRoll");
                    int wisMod = com.dndmod.dndmod.ai.MobStealthManager.getMobWisdomModifier(mob);
                    int passivePerception = 10 + wisMod;
                    
                    if (!com.dndmod.dndmod.ai.MobStealthManager.isStealthCooldownActive(sp, mob)) {
                        com.dndmod.dndmod.ai.MobStealthManager.setStealthCooldown(sp, mob, 120);
                        
                        if (activeRoll >= passivePerception) {
                            event.setNewAboutToBeSetTarget(null);
                            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(mob,
                                    new com.dndmod.dndmod.network.packet.SpawnQuestionMarkPacket(
                                            mob.getX(), mob.getY() + mob.getBbHeight() + 0.3, mob.getZ()
                                    )
                            );
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                    mob.getName().getString() + " теряет из виду " + sp.getName().getString() 
                                    + " (Скрытность: " + activeRoll + " vs Внимательность: " + passivePerception + ")",
                                    sp
                            );
                            return;
                        } else {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                    mob.getName().getString() + " замечает " + sp.getName().getString() 
                                    + " (Скрытность: " + activeRoll + " vs Внимательность: " + passivePerception + ")",
                                    sp
                            );
                        }
                    } else {
                        if (activeRoll >= passivePerception) {
                            event.setNewAboutToBeSetTarget(null);
                            return;
                        }
                    }
                }
            }

            if (player.getPersistentData().hasUUID("ActiveTrickeryCloneUuid")) {
                java.util.UUID cloneUuid = player.getPersistentData().getUUID("ActiveTrickeryCloneUuid");
                net.minecraft.world.entity.Entity cloneEnt = player.level().getEntity(player.getPersistentData().getInt("ActiveTrickeryCloneId"));
                if (cloneEnt instanceof com.dndmod.dndmod.entity.TrickeryCloneEntity && cloneEnt.isAlive()) {
                    if (cloneEnt.distanceToSqr(event.getEntity()) <= 225.0) {
                        event.setNewAboutToBeSetTarget((com.dndmod.dndmod.entity.TrickeryCloneEntity) cloneEnt);
                    }
                }
            }

            // Charmed check: if the entity is charmed by this player, block targeting
            if (event.getEntity().hasEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED)) {
                java.util.UUID sourceUuid = event.getEntity().getPersistentData().getUUID("CharmedSource");
                if (player.getUUID().equals(sourceUuid)) {
                    event.setNewAboutToBeSetTarget(null);
                    return;
                }
            }

            if (player.getPersistentData().getBoolean("IsInDeathSaves")) {
                event.setNewAboutToBeSetTarget(null);
                return;
            }

            if (event.getEntity() instanceof net.minecraft.world.entity.animal.Wolf wolf) {
                if ("wolf".equals(player.getPersistentData().getString("ActiveWildShape"))) {
                    if (wolf.getLastHurtByMob() != player) {
                        event.setNewAboutToBeSetTarget(null);
                        return;
                    }
                }
            }
            if (event.getEntity() instanceof net.minecraft.world.entity.monster.Spider spider) {
                CharacterData data = CharacterCapability.getCharacterData(player);
                if (data.isCharacterCreated()
                        && data.getCharacterSubrace() == com.dndmod.dndmod.character.CharacterSubrace.FOREST_GNOME) {
                    if (spider.getLastHurtByMob() != player) {
                        event.setNewAboutToBeSetTarget(null);
                    }
                }
            }

            // "Воровской жаргон": разбойники (Raiders) нейтральны к плутам
            // ФИКС БАГА: Используется общая проверка isRaiderNeutralToPlayer, которая также исправляет баг
            // с отсутствующим LastRaiderAttackTime в первые 10 минут нового мира и предотвращает провал в LKP-логику.
            if (event.getEntity() instanceof net.minecraft.world.entity.raid.Raider raider) {
                if (isRaiderNeutralToPlayer(raider, player)) {
                    event.setNewAboutToBeSetTarget(null);
                    return;
                }
            }

            // "Друидический язык": криперы, bogged, хоглин, белый медведь, слайм и магма
            // куб пассивны
            if (event.getEntity() instanceof net.minecraft.world.entity.monster.Creeper ||
                    event.getEntity() instanceof net.minecraft.world.entity.monster.Bogged ||
                    event.getEntity() instanceof net.minecraft.world.entity.monster.hoglin.Hoglin ||
                    event.getEntity() instanceof net.minecraft.world.entity.animal.PolarBear ||
                    event.getEntity() instanceof net.minecraft.world.entity.monster.Slime) {

                CharacterData data = CharacterCapability.getCharacterData(player);
                if (data.isCharacterCreated()
                        && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DRUIDIC)) {
                    if (event.getEntity().getLastHurtByMob() != player) {
                        event.setNewAboutToBeSetTarget(null);
                    }
                }
            }
        }

        // ── СИСТЕМА СТЕЛСА: FOV-обнаружение и LKP-активация ──────────────────
        // ФИКС БАГА: Ванильные мобы агрились на игрока сразу как он вошёл в радиус,
        //   без учёта смотрит ли моб в сторону игрока.
        // ПРИЧИНА СБОЯ: NearestAttackableTargetGoal не проверяет угол взгляда.
        // РЕШЕНИЕ: При первичном обнаружении (currentTarget==null) блокируем
        //   цель если игрок вне конуса зрения ±45° ИЛИ нет LoS.
        //   При потере игрока — активируем LKP-погоню если есть свежие данные.
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob && !mob.level().isClientSide()) {
            if (com.dndmod.dndmod.ai.MobCategoryHelper.isHostileOrNeutral(mob)) {
                net.minecraft.world.entity.LivingEntity currentTarget = mob.getTarget();
                net.minecraft.world.entity.LivingEntity newTarget = event.getNewAboutToBeSetTarget();

                // СИСТЕМА СТЕЛСА: Невозможность взять в цель невидимую сущность
                // ФИКС БАГА: Мобы могли брать в цель невидимых игроков, если те подошли близко или если сработал NearestAttackableTargetGoal.
                // ПРИЧИНА СБОЯ: Ванильный ИИ учитывает невидимость лишь как процентное снижение дальности обзора, а не как полную невидимость.
                // РЕШЕНИЕ: Блокируем установку цели (устанавливаем в null), если цель невидима (и это не форсированное знание).
                if (newTarget != null && newTarget.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)) {
                    if (!(newTarget instanceof Player player && com.dndmod.dndmod.ai.MobStealthManager.isForceKnowing(mob, player))) {
                        event.setNewAboutToBeSetTarget(null);
                        return;
                    }
                }

                // Моб ТЕРЯЕТ цель-игрока → активируем LKP-погоню
                if (currentTarget instanceof ServerPlayer && newTarget == null) {
                    if (com.dndmod.dndmod.ai.MobStealthManager.hasRecentLKP(mob)) {
                        com.dndmod.dndmod.ai.MobStealthManager.activateLKPPursuit(mob);
                    }
                    // ГРУППОВОЕ ОПОВЕЩЕНИЕ: сбрасываем таймер осведомлённости при потере цели.
                    com.dndmod.dndmod.ai.MobGroupAlertManager.onMobLostTarget(mob);
                }

                // Моб ВПЕРВЫЕ берёт игрока в цель → проверяем FOV
                if (newTarget instanceof ServerPlayer sp2 && currentTarget == null) {
                    if (com.dndmod.dndmod.ai.MobStealthManager.isForceIgnoring(mob, sp2)) {
                        // Форс-игнор: скрыт принудительно (например, Mislead)
                        event.setNewAboutToBeSetTarget(null);
                    } else if (!com.dndmod.dndmod.ai.MobStealthManager.isForceKnowing(mob, sp2)) {
                        // Обычная ситуация: проверяем конус зрения, если только атака не раскрыла игрока принудительно
                        // ФИКС БАГА: атакованный вне FOV моб не мог принять игрока в цель даже после удара.
                        // ПРИЧИНА СБОЯ: consumeAttackReveal раньше не проверялся в этой ветке.
                        boolean revealedByAttack = com.dndmod.dndmod.ai.MobStealthManager.consumeAttackReveal(mob);
                        boolean inFov = com.dndmod.dndmod.ai.MobStealthManager.isInFOV(mob, sp2);
                        if (!revealedByAttack && !inFov) {
                            event.setNewAboutToBeSetTarget(null);
                        } else {
                            // ГРУППОВОЕ ОПОВЕЩЕНИЕ: таймер созыва сородичей запускается при любом успешном обнаружении (FOV или атака)
                            com.dndmod.dndmod.ai.MobGroupAlertManager.onMobSpottedPlayer(mob, sp2);
                        }
                    } else {
                        // ГРУППОВОЕ ОПОВЕЩЕНИЕ: также запускаем при форсированном знании цели
                        com.dndmod.dndmod.ai.MobGroupAlertManager.onMobSpottedPlayer(mob, sp2);
                    }
                }
            }
        }
    }


    public static void handleWildShapeLmbAttack(ServerPlayer sp, net.minecraft.world.entity.Entity targetEntity) {
        String activeForm = sp.getPersistentData().getString("ActiveWildShape");
        if (activeForm.isEmpty()) return;

        com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo form = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(activeForm);
        if (form == null) return;

        CharacterData data = CharacterCapability.getCharacterData(sp);

        if ("armadillo".equals(activeForm)) {
            boolean hunkered = !sp.getPersistentData().getBoolean("ArmadilloHunkered");
            sp.getPersistentData().putBoolean("ArmadilloHunkered", hunkered);
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(hunkered ? "Броненосец сворачивается в защитную стойку (+5 к КД)!" : "Броненосец выходит из защитной стойки.", sp);
            return;
        }

        if ("creeper".equals(activeForm)) {
            if (sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                sp.getPersistentData().putBoolean("CreeperDetonating", true);
                sl.explode(sp, sp.getX(), sp.getY(), sp.getZ(), 3.0f, false, net.minecraft.world.level.Level.ExplosionInteraction.MOB);
                net.minecraft.world.phys.AABB box = sp.getBoundingBox().inflate(4.0);
                java.util.List<net.minecraft.world.entity.LivingEntity> targets = sl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box, e -> e != sp && e.isAlive());
                for (net.minecraft.world.entity.LivingEntity t : targets) {
                    int totalDmg = 0;
                    for (int i = 0; i < 8; i++) totalDmg += WeaponManager.roll(6);
                    com.dndmod.dndmod.combat.DamageRelations.Result res = com.dndmod.dndmod.combat.DamageRelations.calculate(t, DamageType.FIRE, totalDmg);
                    t.hurt(sp.damageSources().explosion(sp, sp), res.finalDamage);
                }
                sp.getPersistentData().remove("CreeperDetonating");
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Крипер детонирует! Взрыв Огнем (8d6) наносит урон окружению.", sp);
                com.dndmod.dndmod.event.WildShapeManager.revertWildShape(sp, data);
            }
            return;
        }

        if ("blaze".equals(activeForm)) {
            if (sp.getPersistentData().getInt("BlazeFireballsLeft") <= 0) {
                sp.getPersistentData().putInt("BlazeFireballsLeft", 3);
                sp.getPersistentData().putInt("BlazeFireballTimer", 1);
            }
            return;
        }

        if ("goat".equals(activeForm)) {
            net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
            sp.setDeltaMovement(look.x * 1.2, 0.15, look.z * 1.2);
            sp.hurtMarked = true;
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    net.minecraft.sounds.SoundEvents.GOAT_PREPARE_RAM, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
            sp.getPersistentData().putInt("GoatRamTicks", 15);
            sp.getPersistentData().putString("GoatRamHitList", "");
        }

        if ("guardian".equals(activeForm)) {
            if (sp.getPersistentData().getInt("GuardianAttackTicks") <= 0) {
                if (sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    net.minecraft.world.entity.LivingEntity target = targetEntity instanceof net.minecraft.world.entity.LivingEntity le ? le : null;
                    if (target == null) {
                        net.minecraft.world.phys.Vec3 start = sp.getEyePosition();
                        net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                        net.minecraft.world.phys.Vec3 end = start.add(look.scale(16.0));
                        java.util.List<net.minecraft.world.entity.LivingEntity> list = sl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(start, end).inflate(1.5), e -> e != sp && e.isAlive());
                        if (!list.isEmpty()) target = list.get(0);
                    }
                    if (target != null) {
                        sp.getPersistentData().putInt("GuardianAttackTargetId", target.getId());
                        sp.getPersistentData().putInt("GuardianAttackTicks", 40);

                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                                new com.dndmod.dndmod.network.packet.SyncGuardianAttackPacket(sp.getId(), target.getId(), 40)
                        );

                        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                                net.minecraft.sounds.SoundEvents.GUARDIAN_ATTACK, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                    }
                }
            }
            return;
        }

        if ("breeze".equals(activeForm)) {
            if (sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                net.minecraft.world.entity.projectile.windcharge.WindCharge windCharge = new net.minecraft.world.entity.projectile.windcharge.WindCharge(
                        sp, sl, sp.getX() + look.x * 1.2, sp.getEyeY() - 0.1, sp.getZ() + look.z * 1.2
                );
                windCharge.shoot(look.x, look.y, look.z, 1.5F, 1.0F);
                sl.addFreshEntity(windCharge);
                sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        net.minecraft.sounds.SoundEvents.BREEZE_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
            }
            return;
        }

        if (targetEntity instanceof net.minecraft.world.entity.LivingEntity target && form.attackDiceCount() > 0) {
            int strMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.STRENGTH);
            int attackMod = strMod;

            com.dndmod.dndmod.weapon.D20RollResult attackRollResult = WeaponManager.rollD20(sp, com.dndmod.dndmod.weapon.RollType.NORMAL, data.hasFeat("lucky"));
            int attackRoll = attackRollResult.getFinalRoll();
            int profBonus = data.getProficiencyBonus();
            int totalAttack = attackRoll + attackMod + profBonus;

            int targetAC = 10;
            if (target instanceof Player targetPlayer) {
                targetAC = com.dndmod.dndmod.combat.CombatSystem.calculateAC(targetPlayer, CharacterCapability.getCharacterData(targetPlayer).getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY));
            } else {
                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                targetAC = mobScores != null ? mobScores.getArmorClass() : 10 + target.getArmorValue();
            }

            boolean hit = attackRollResult.isCritSuccess() || (!attackRollResult.isCritFailure() && totalAttack >= targetAC);
            if (hit) {
                int diceCount = attackRollResult.isCritSuccess() ? form.attackDiceCount() * 2 : form.attackDiceCount();
                int totalDmg = attackMod;
                for (int i = 0; i < diceCount; i++) {
                    totalDmg += WeaponManager.roll(form.attackDiceSides());
                }
                totalDmg = Math.max(1, totalDmg);
                 com.dndmod.dndmod.weapon.DamageType dmgType = form.attackDamageType();
                 if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PRIMAL_STRIKE)) {
                     if (com.dndmod.dndmod.combat.DamageRelations.isResistant(target, dmgType) 
                             || com.dndmod.dndmod.combat.DamageRelations.isImmune(target, dmgType)
                             || com.dndmod.dndmod.combat.DamageRelations.isVulnerable(target, com.dndmod.dndmod.weapon.DamageType.FORCE, null)) {
                         dmgType = com.dndmod.dndmod.weapon.DamageType.FORCE;
                     }
                 }
                com.dndmod.dndmod.combat.DamageRelations.Result res = com.dndmod.dndmod.combat.DamageRelations.calculate(target, dmgType, totalDmg);
                target.hurt(sp.damageSources().playerAttack(sp), res.finalDamage);
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Атака в диком облике (" + form.nameRu() + "): Попадание! Урон: " + res.finalDamage + " (" + dmgType.name() + ")", sp);

                if ("spider".equals(activeForm)) {
                    target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 80, 0));
                }
            } else {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Атака в диком облике (" + form.nameRu() + "): Промах! (Бросок: " + totalAttack + " vs КД " + targetAC + ")", sp);
            }
        }
    }


    @SubscribeEvent
    public static void onEntitySize(net.neoforged.neoforge.event.entity.EntityEvent.Size event) {
        if (event.getEntity() instanceof Player player) {
            if (event.getPose() == net.minecraft.world.entity.Pose.SITTING) {
                event.setNewSize(net.minecraft.world.entity.EntityDimensions.scalable(0.6F, 1.0F).withEyeHeight(1.2F));
                return;
            }
            if (player.getPersistentData().contains("GaseousFormExpiry")) {
                event.setNewSize(net.minecraft.world.entity.EntityDimensions.scalable(0.6F, 1.0F).withEyeHeight(0.8F));
                return;
            }
            String activeShape = player.getPersistentData().getString("ActiveWildShape");
            if (!activeShape.isEmpty()) {
                com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo form = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(activeShape);
                if (form != null) {
                    net.minecraft.world.entity.EntityDimensions dimensions = form.entityType().getDimensions();
                    if ("slime".equals(activeShape)) {
                        int stage = player.getPersistentData().getInt("SlimeStage");
                        float size = (stage == 0) ? 4.0f : (stage == 1) ? 2.0f : 1.0f;
                        float width = 0.52f * size;
                        float height = 0.52f * size;
                        float eyeHeight = (stage == 0) ? 1.6f : (stage == 1) ? 0.85f : 0.45f; // Фикс: устанавливаем комфортную высоту взгляда для игрока в зависимости от стадии разделения
                        dimensions = net.minecraft.world.entity.EntityDimensions.scalable(width, height).withEyeHeight(eyeHeight);
                    }
                    event.setNewSize(dimensions);
                }
            }
        }
    }


    @SubscribeEvent
    public static void onLivingJump(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent event) {

        // БАГФИКС: Опутанное/обездвиженное или распластанное существо могло прыгать.
        // ПРИЧИНА: Проверялся только RestrainedVinesTicks без ModEffects.isImmobilized и ModEffects.PRONE.
        if (event.getEntity().getPersistentData().contains("RestrainedVinesTicks")
                || com.dndmod.dndmod.effect.ModEffects.isImmobilized(event.getEntity())
                || event.getEntity().hasEffect(com.dndmod.dndmod.effect.ModEffects.PRONE)) {
            event.getEntity().setDeltaMovement(event.getEntity().getDeltaMovement().x, 0.0,
                    event.getEntity().getDeltaMovement().z);
            return;
        }

        if (event.getEntity().getPersistentData().contains("JumpSpellTicks")) {
            net.minecraft.world.phys.Vec3 velocity = event.getEntity().getDeltaMovement();
            event.getEntity().setDeltaMovement(velocity.x * 3.0, velocity.y * 1.732, velocity.z * 3.0);
            if (!event.getEntity().level().isClientSide()) {
                event.getEntity().hurtMarked = true;
            }
        }

        if (event.getEntity() instanceof Player player) {
            if (player.getPersistentData().getBoolean("IsInDeathSaves")) {
                player.setDeltaMovement(player.getDeltaMovement().x, 0.0, player.getDeltaMovement().z);
            } else if (player.isSprinting()) {
                boolean hasAthlete = false;
                int strMod = 0;
                boolean hasThief = false;
                int dexMod = 0;
                if (player.level().isClientSide()) {
                    hasAthlete = com.dndmod.dndmod.util.ClientBridge
                            .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.REMARKABLE_ATHLETE);
                    strMod = com.dndmod.dndmod.util.ClientBridge
                            .getAbilityModifier(com.dndmod.dndmod.character.AbilityType.STRENGTH);
                    hasThief = com.dndmod.dndmod.util.ClientBridge
                            .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SECOND_STORY_WORK);
                    dexMod = com.dndmod.dndmod.util.ClientBridge
                            .getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY);
                } else {
                    com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability
                            .getCharacterData(player);
                    if (data != null && data.isCharacterCreated()) {
                        hasAthlete = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.REMARKABLE_ATHLETE);
                        strMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.STRENGTH);
                        hasThief = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SECOND_STORY_WORK);
                        dexMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY);
                    }
                }

                double factor = 1.0;
                boolean applyJump = false;
                if (hasAthlete && strMod > 0) {
                    factor += (strMod * 0.1);
                    applyJump = true;
                }
                if (hasThief && dexMod > 0) {
                    factor += (dexMod * 0.1);
                    applyJump = true;
                }

                if (applyJump && factor > 1.0) {
                    var velocity = player.getDeltaMovement();
                    player.setDeltaMovement(velocity.x * factor, velocity.y, velocity.z * factor);
                    if (!player.level().isClientSide()) {
                        player.hurtMarked = true;
                    }
                }
            }
        }
    }

    public static void resetMobAggression(net.minecraft.world.entity.Mob mob) {
        mob.setTarget(null);
        mob.setLastHurtByMob(null);
        mob.getNavigation().stop();
        if (mob instanceof net.minecraft.world.entity.NeutralMob neutral) {
            neutral.stopBeingAngry();
        }
        try {
            mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
            mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ANGRY_AT);
            mob.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        } catch (Exception ignored) {
        }
    }

    private static void handleLivingUseItemStart(
            net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player) {
            ItemStack weapon = event.getItem();
            if (!com.dndmod.dndmod.weapon.WeaponManager.isTwoHandedValid(player, weapon)) {
                event.setCanceled(true);
                if (!player.level().isClientSide()) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_NODAMAGE,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            1.0f, 1.0f);
                    String logEntry = "Для использования этого оружия левая рука должна быть свободна.";
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, (ServerPlayer) player);
                }
            }
        } else if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob) {
            boolean isBonus = mob instanceof net.minecraft.world.entity.monster.Witch;
            boolean onCooldown = isBonus
                    ? (ModEvents.isBonusActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob))
                    : (ModEvents.isActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob));
            if (onCooldown) {
                event.setCanceled(true);
            }
        }
    }


    private static void handleUseItemStart(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.Witch witch) {
            if (event.getItem().is(net.minecraft.world.item.Items.POTION)) {
                if (ModEvents.isBonusActionOnCooldown(witch) || ModEvents.hasJustActedInSameTick(witch)) {
                    event.setCanceled(true);
                } else {
                    ModEvents.triggerBonusAction(witch);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onUseItemStop(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Stop event) {
        if (event.getItem().is(net.minecraft.world.item.Items.TRIDENT) && event.getEntity() instanceof Player player) {
            boolean hasExtraAttack = false;
            if (player.level().isClientSide) {
                if (com.dndmod.dndmod.util.ClientBridge.isLocalPlayer(player)) {
                    hasExtraAttack = com.dndmod.dndmod.util.ClientBridge
                            .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
                } else {
                    com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability
                            .getCharacterData(player);
                    if (data != null) {
                        hasExtraAttack = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
                    }
                }
            } else {
                com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability
                        .getCharacterData(player);
                if (data != null) {
                    hasExtraAttack = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
                }
            }
            int requiredTicks = hasExtraAttack ? 60 : 120;
            int charge = event.getItem().getUseDuration(player) - event.getDuration();
            if (charge < requiredTicks) {
                event.setDuration(event.getItem().getUseDuration(player));
            }
        }
    }


    public static void setPhantomTargetPoint(net.minecraft.world.entity.monster.Phantom phantom,
            net.minecraft.world.phys.Vec3 pos) {
        phantom.moveTargetPoint = pos;
    }

    public static int calculateSpawnHeight(net.minecraft.world.level.Level level, double x, double y, double z) {
        int seaLevel = level.getSeaLevel();
        int startY = seaLevel + 20;

        net.minecraft.core.BlockPos.MutableBlockPos pos = new net.minecraft.core.BlockPos.MutableBlockPos(
                net.minecraft.util.Mth.floor(x),
                startY,
                net.minecraft.util.Mth.floor(z));

        if (level.getBlockState(pos).isAir()) {
            return startY;
        }

        int checkY = net.minecraft.util.Mth.floor(y);
        int maxH = level.getMaxBuildHeight();

        while (checkY < maxH) {
            pos.setY(checkY);
            if (level.getBlockState(pos).isAir()) {
                break;
            }
            checkY++;
        }

        int targetY = checkY + 20;
        if (targetY >= maxH) {
            targetY = maxH - 1;
        }

        while (targetY < maxH) {
            pos.setY(targetY);
            if (level.getBlockState(pos).isAir()) {
                return targetY;
            }
            targetY++;
        }

        return startY;
    }


    public static void spawnCompanion(ServerPlayer player, String type) {
        net.minecraft.world.entity.Mob companion = null;
        if ("beast_companion_wolf".equals(type)) {
            net.minecraft.world.entity.animal.Wolf wolf = net.minecraft.world.entity.EntityType.WOLF
                    .create(player.serverLevel());
            if (wolf != null) {
                wolf.setTame(true, false);
                wolf.setOwnerUUID(player.getUUID());
                companion = wolf;
            }
        } else if ("beast_companion_phantom".equals(type)) {
            net.minecraft.world.entity.monster.Phantom phantom = net.minecraft.world.entity.EntityType.PHANTOM
                    .create(player.serverLevel());
            companion = phantom;
        }

        if (companion != null) {
            companion.getPersistentData().putBoolean("IsRangerCompanion", true);
            companion.getPersistentData().putUUID("RangerOwner", player.getUUID());
            companion.getPersistentData().putString("CompanionType", type);

            if (companion instanceof net.minecraft.world.entity.monster.Phantom) {
                int spawnY = calculateSpawnHeight(player.level(), player.getX(), player.getY(), player.getZ());
                companion.moveTo(player.getX() + 0.5, spawnY, player.getZ() + 0.5);
            } else {
                companion.moveTo(player.getX() + 1.0, player.getY(), player.getZ() + 1.0);
            }

            CharacterData data = CharacterCapability.getCharacterData(player);
            double maxHp = 4.0 * data.getLevel();
            var attr = companion.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (attr != null) {
                attr.setBaseValue(maxHp);
                companion.setHealth((float) maxHp);
            }

            companion.goalSelector.removeAllGoals(g -> true);
            companion.targetSelector.removeAllGoals(g -> true);

            companion.goalSelector.addGoal(0, new CompanionGoals.TamedMobHelpOwnerGoal(companion));
            companion.goalSelector.addGoal(1, new CompanionGoals.RangerCompanionFollowOwnerGoal(companion));
            companion.goalSelector.addGoal(2, new CompanionGoals.CompanionMeleeAttackGoal(companion));
            companion.targetSelector.addGoal(1, new CompanionGoals.CompanionOwnerHurtByTargetGoal(companion));
            companion.targetSelector.addGoal(2, new CompanionGoals.CompanionOwnerHurtTargetGoal(companion));

            player.serverLevel().addFreshEntity(companion);
            ModEvents.sendNotification(player, "message.dndmod.companion_summoned", "");
        }
    }

    // ФИКС БАГА: Устранено 3 дублирующиеся проверки тяжелой брони (одна из них ошибочно считала золотую/железную броню тяжелой по подстроке имени).
    // ПРИЧИНА СБОЯ: isHeavyArmor проверял contains("gold"||"iron"||...), вместо единого реестра ArmorRegistry.

    @SubscribeEvent
    public static void onEnderTeleport(net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity event) {
        if (!event.getEntity().level().isClientSide() && event.getEntity() instanceof net.minecraft.world.entity.monster.EnderMan enderman) {
            if (ModEvents.isBonusActionOnCooldown(enderman) || ModEvents.hasJustActedInSameTick(enderman)) {
                event.setCanceled(true);
            } else {
                ModEvents.triggerBonusAction(enderman);
            }
        }
    }

    @SubscribeEvent
    public static void onPlaySound(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity event) {
        if (event.getEntity() != null && !event.getEntity().level().isClientSide()) {
            net.minecraft.world.entity.Entity entity = event.getEntity();
            if (entity instanceof net.minecraft.world.entity.monster.EnderMan enderman) {
                if (event.getSound().value() == net.minecraft.sounds.SoundEvents.ENDERMAN_SCREAM) {
                    if (ModEvents.isBonusActionOnCooldown(enderman) || ModEvents.hasJustActedInSameTick(enderman)) {
                        event.setCanceled(true);
                    } else {
                        ModEvents.triggerBonusAction(enderman);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingVisibility(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity().hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)) {
            event.modifyVisibility(0.0D);
        }
    }


    public static void teleportDragonToRandomSpot(net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
        double tx = (dragon.getRandom().nextDouble() - 0.5) * 120.0;
        double tz = (dragon.getRandom().nextDouble() - 0.5) * 120.0;
        double ty = 70.0 + dragon.getRandom().nextDouble() * 25.0;
        dragon.teleportTo(tx, ty, tz);
        dragon.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        dragon.level().playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(),
                net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 1.0F);
        if (dragon.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    dragon.getX(), dragon.getY() + 2, dragon.getZ(), 50, 1.5, 1.5, 1.5, 0.2);
        }
    }

    private static void handleEndermanSetTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.EnderMan enderman
                && !enderman.level().isClientSide()
                && event.getNewAboutToBeSetTarget() instanceof ServerPlayer player
                && enderman.hasBeenStaredAt()) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated()) {
                int dc = 14;
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager.rollSavingThrow(
                        player, com.dndmod.dndmod.character.AbilityType.WISDOM, null, false, dc);
                int saveRoll = saveRollResult.getFinalRoll();
                int wisMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                boolean wisProf = data.hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE);
                int saveProfBonus = wisProf ? data.getProficiencyBonus() : 0;
                int saveValue = saveRoll + wisMod + saveProfBonus;
                boolean saveSucceeded = saveValue >= dc;

                com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue, saveSucceeded);

                String saveRollDisplay = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess()) saveRollDisplay += " (Критический успех!)";
                else if (saveRollResult.isCritFailure()) saveRollDisplay += " (Критический провал!)";

                StringBuilder sbSave = new StringBuilder();
                sbSave.append("Взгляд Эндермена\n");
                sbSave.append("Спасбросок Мудрости: ").append(saveRollDisplay).append(" + ").append(wisMod).append(" (Муд)");
                if (saveProfBonus > 0) {
                    sbSave.append(" + ").append(saveProfBonus).append(" (Владение)");
                }
                sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                if (saveSucceeded) {
                    sbSave.append("Результат: Успех (Вербальный компонент сохранен)");
                } else {
                    sbSave.append("Результат: Провал (Вербальный компонент ограничен на 10 сек!)");
                    player.getPersistentData().putInt("SilenceTicks", 200);
                }
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
            }
        }
    }

    @SubscribeEvent
    public static void onWitherSkullImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof net.minecraft.world.entity.projectile.WitherSkull skull
                && skull.level() instanceof net.minecraft.server.level.ServerLevel serverLevel
                && !event.isCanceled()
                && serverLevel.getRandom().nextFloat() < 0.10F) {
            double x = skull.getX();
            double y = skull.getY();
            double z = skull.getZ();
            float yRot = skull.getYRot();
            float xRot = skull.getXRot();
            // Спавним скелета-иссушителя на следующий тик, чтобы он появился уже после взрыва черепа
            com.dndmod.dndmod.util.ServerTickScheduler.schedule(1, () -> {
                net.minecraft.world.entity.monster.WitherSkeleton skeleton = net.minecraft.world.entity.EntityType.WITHER_SKELETON.create(serverLevel);
                if (skeleton != null) {
                    skeleton.moveTo(x, y, z, yRot, xRot);
                    skeleton.finalizeSpawn(
                            serverLevel,
                            serverLevel.getCurrentDifficultyAt(skeleton.blockPosition()),
                            net.minecraft.world.entity.MobSpawnType.EVENT,
                            null
                    );
                    serverLevel.addFreshEntity(skeleton);
                }
            });
        }
    }


}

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


public class CompanionGoals {

    public static class BeeFollowOwnerGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private final net.minecraft.world.entity.animal.Bee bee;
        private final net.minecraft.world.entity.ai.navigation.PathNavigation navigation;
        private int timeToRecalcPath;

        public BeeFollowOwnerGoal(net.minecraft.world.entity.animal.Bee bee) {
            this.bee = bee;
            this.navigation = bee.getNavigation();
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!bee.getPersistentData().getBoolean("TamedByGnome"))
                return false;
            java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = bee.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;
            return bee.distanceToSqr(owner) >= 16.0;
        }

        @Override
        public void start() {
            this.timeToRecalcPath = 0;
        }

        @Override
        public void tick() {
            java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
            if (ownerUuid == null)
                return;
            net.minecraft.world.entity.player.Player owner = bee.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return;

            bee.getLookControl().setLookAt(owner, 10.0F, (float) bee.getMaxHeadXRot());

            if (bee.distanceToSqr(owner) > 256.0) {
                net.minecraft.core.BlockPos pos = owner.blockPosition();
                for (int i = 0; i < 10; i++) {
                    int dx = bee.getRandom().nextInt(3) - 1;
                    int dy = bee.getRandom().nextInt(3) - 1;
                    int dz = bee.getRandom().nextInt(3) - 1;
                    net.minecraft.core.BlockPos targetPos = pos.offset(dx, dy, dz);
                    if (bee.level().getBlockState(targetPos).isAir()) {
                        bee.moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5);
                        this.navigation.stop();
                        break;
                    }
                }
            } else if (--this.timeToRecalcPath <= 0) {
                this.timeToRecalcPath = 10;
                this.navigation.moveTo(owner, 1.25D);
            }
        }
    }

    public static class BeeOwnerHurtByTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final net.minecraft.world.entity.animal.Bee bee;
        private net.minecraft.world.entity.LivingEntity ownerLastHurtBy;
        private int timestamp;

        public BeeOwnerHurtByTargetGoal(net.minecraft.world.entity.animal.Bee bee) {
            super(bee, false);
            this.bee = bee;
            this.setFlags(java.util.EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!bee.getPersistentData().getBoolean("TamedByGnome"))
                return false;
            java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = bee.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            this.ownerLastHurtBy = owner.getLastHurtByMob();
            int i = owner.getLastHurtByMobTimestamp();
            return i != this.timestamp && this.canAttack(this.ownerLastHurtBy,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.ownerLastHurtBy);
            java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
            if (ownerUuid != null) {
                net.minecraft.world.entity.player.Player owner = bee.level().getPlayerByUUID(ownerUuid);
                if (owner != null) {
                    this.timestamp = owner.getLastHurtByMobTimestamp();
                }
            }
            super.start();
        }
    }

    public static class BeeOwnerHurtTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final net.minecraft.world.entity.animal.Bee bee;
        private net.minecraft.world.entity.LivingEntity ownerLastHurt;
        private int timestamp;

        public BeeOwnerHurtTargetGoal(net.minecraft.world.entity.animal.Bee bee) {
            super(bee, false);
            this.bee = bee;
            this.setFlags(java.util.EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!bee.getPersistentData().getBoolean("TamedByGnome"))
                return false;
            java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = bee.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            this.ownerLastHurt = owner.getLastHurtMob();
            int i = owner.getLastHurtMobTimestamp();
            return i != this.timestamp && this.canAttack(this.ownerLastHurt,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.ownerLastHurt);
            java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
            if (ownerUuid != null) {
                net.minecraft.world.entity.player.Player owner = bee.level().getPlayerByUUID(ownerUuid);
                if (owner != null) {
                    this.timestamp = owner.getLastHurtMobTimestamp();
                }
            }
            super.start();
        }
    }

    public static class SlimePetOwnerHurtByTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final net.minecraft.world.entity.monster.Slime slime;
        private net.minecraft.world.entity.LivingEntity ownerLastHurtBy;
        private int timestamp;

        public SlimePetOwnerHurtByTargetGoal(net.minecraft.world.entity.monster.Slime slime) {
            super(slime, false);
            this.slime = slime;
            this.setFlags(java.util.EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!slime.getPersistentData().getBoolean("SlimePet"))
                return false;
            java.util.UUID ownerUuid = slime.getPersistentData().getUUID("SummonerUuid");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = slime.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            this.ownerLastHurtBy = owner.getLastHurtByMob();
            int i = owner.getLastHurtByMobTimestamp();
            return i != this.timestamp && this.canAttack(this.ownerLastHurtBy,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.ownerLastHurtBy);
            java.util.UUID ownerUuid = slime.getPersistentData().getUUID("SummonerUuid");
            if (ownerUuid != null) {
                net.minecraft.world.entity.player.Player owner = slime.level().getPlayerByUUID(ownerUuid);
                if (owner != null) {
                    this.timestamp = owner.getLastHurtByMobTimestamp();
                }
            }
            super.start();
        }
    }

    public static class SlimePetOwnerHurtTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final net.minecraft.world.entity.monster.Slime slime;
        private net.minecraft.world.entity.LivingEntity ownerLastHurt;
        private int timestamp;

        public SlimePetOwnerHurtTargetGoal(net.minecraft.world.entity.monster.Slime slime) {
            super(slime, false);
            this.slime = slime;
            this.setFlags(java.util.EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!slime.getPersistentData().getBoolean("SlimePet"))
                return false;
            java.util.UUID ownerUuid = slime.getPersistentData().getUUID("SummonerUuid");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = slime.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            this.ownerLastHurt = owner.getLastHurtMob();
            int i = owner.getLastHurtMobTimestamp();
            return i != this.timestamp && this.canAttack(this.ownerLastHurt,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.ownerLastHurt);
            java.util.UUID ownerUuid = slime.getPersistentData().getUUID("SummonerUuid");
            if (ownerUuid != null) {
                net.minecraft.world.entity.player.Player owner = slime.level().getPlayerByUUID(ownerUuid);
                if (owner != null) {
                    this.timestamp = owner.getLastHurtMobTimestamp();
                }
            }
            super.start();
        }
    }

    public static class BeeMeleeAttackGoal extends net.minecraft.world.entity.ai.goal.MeleeAttackGoal {
        private final net.minecraft.world.entity.animal.Bee bee;

        public BeeMeleeAttackGoal(net.minecraft.world.entity.animal.Bee bee) {
            super(bee, 1.25D, true);
            this.bee = bee;
        }

        @Override
        public boolean canUse() {
            return bee.getPersistentData().getBoolean("TamedByGnome") && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return bee.getPersistentData().getBoolean("TamedByGnome") && super.canContinueToUse();
        }
    }


    public static class TamedMobHelpOwnerGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private final net.minecraft.world.entity.Mob mob;
        private final net.minecraft.world.entity.ai.navigation.PathNavigation navigation;
        private net.minecraft.world.entity.player.Player owner;

        public TamedMobHelpOwnerGoal(net.minecraft.world.entity.Mob mob) {
            this.mob = mob;
            this.navigation = mob.getNavigation();
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private net.minecraft.world.entity.player.Player getOwner() {
            if (mob.getPersistentData().getBoolean("IsRangerCompanion")) {
                java.util.UUID uuid = mob.getPersistentData().getUUID("RangerOwner");
                if (uuid != null)
                    return mob.level().getPlayerByUUID(uuid);
            }
            if (mob.getPersistentData().getBoolean("TamedByGnome")) {
                java.util.UUID uuid = mob.getPersistentData().getUUID("GnomeOwner");
                if (uuid != null)
                    return mob.level().getPlayerByUUID(uuid);
            }
            if (mob instanceof net.minecraft.world.entity.TamableAnimal tamed && tamed.isTame()) {
                if (tamed.getOwner() instanceof net.minecraft.world.entity.player.Player p) {
                    return p;
                }
            }
            return null;
        }

        @Override
        public boolean canUse() {
            this.owner = getOwner();
            if (this.owner == null || !this.owner.isAlive())
                return false;
            return this.owner.getPersistentData().getBoolean("IsInDeathSaves");
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            this.mob.setTarget(null);
            if (this.mob instanceof net.minecraft.world.entity.TamableAnimal tamed) {
                tamed.setOrderedToSit(false);
            }
            if (this.navigation != null) {
                this.navigation.moveTo(this.owner, 1.5D);
            }
        }

        @Override
        public void tick() {
            if (this.owner == null)
                return;
            this.mob.getLookControl().setLookAt(this.owner, 30.0F, 30.0F);

            if (this.mob instanceof net.minecraft.world.entity.monster.Phantom phantom) {
                // Пикируем прямо на хозяина
                EntityAiEventHandler.setPhantomTargetPoint(phantom, new net.minecraft.world.phys.Vec3(this.owner.getX(),
                        this.owner.getY() + 0.5, this.owner.getZ()));
            } else {
                if (this.mob instanceof net.minecraft.world.entity.TamableAnimal tamed) {
                    tamed.setOrderedToSit(false);
                }
                if (this.navigation != null) {
                    this.navigation.moveTo(this.owner, 1.5D);
                }
            }
        }
    }

    public static class RangerCompanionFollowOwnerGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private final net.minecraft.world.entity.Mob companion;
        private final net.minecraft.world.entity.ai.navigation.PathNavigation navigation;
        private int timeToRecalcPath;

        public RangerCompanionFollowOwnerGoal(net.minecraft.world.entity.Mob companion) {
            this.companion = companion;
            this.navigation = companion.getNavigation();
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!companion.getPersistentData().getBoolean("IsRangerCompanion"))
                return false;
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            if (companion instanceof net.minecraft.world.entity.monster.Phantom) {
                return companion.getTarget() == null || companion.getPersistentData().getInt("PhantomRetreatTicks") > 0;
            }

            double dx = companion.getX() - owner.getX();
            double dz = companion.getZ() - owner.getZ();
            double distSq = dx * dx + dz * dz;

            return distSq >= 16.0;
        }

        @Override
        public boolean canContinueToUse() {
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            if (companion instanceof net.minecraft.world.entity.monster.Phantom) {
                return companion.getTarget() == null || companion.getPersistentData().getInt("PhantomRetreatTicks") > 0;
            }

            double dx = companion.getX() - owner.getX();
            double dz = companion.getZ() - owner.getZ();
            double distSq = dx * dx + dz * dz;

            return distSq >= 9.0;
        }

        @Override
        public void start() {
            this.timeToRecalcPath = 0;
        }

        @Override
        public void tick() {
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid == null)
                return;
            net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return;

            companion.getLookControl().setLookAt(owner, 10.0F, (float) companion.getMaxHeadXRot());

            double dx = companion.getX() - owner.getX();
            double dz = companion.getZ() - owner.getZ();
            double distSq = dx * dx + dz * dz;

            if (distSq > 1600.0) {
                teleportToOwner(owner);
            } else {
                if (companion instanceof net.minecraft.world.entity.monster.Phantom phantom) {
                    int retreat = phantom.getPersistentData().getInt("PhantomRetreatTicks");
                    if (retreat > 0) {
                        phantom.getPersistentData().putInt("PhantomRetreatTicks", retreat - 1);
                    }

                    double angle = companion.tickCount * 0.05;
                    double radius = 6.0;

                    net.minecraft.core.BlockPos ownerPos = owner.blockPosition();
                    int airSpace = 0;
                    for (int i = 1; i <= 10; i++) {
                        if (companion.level().getBlockState(ownerPos.above(i)).isAir()) {
                            airSpace = i;
                        } else {
                            break;
                        }
                    }
                    double heightOffset = airSpace >= 3 ? airSpace : 2.0;

                    double targetX = owner.getX() + radius * Math.cos(angle);
                    double targetZ = owner.getZ() + radius * Math.sin(angle);
                    double targetY = owner.getY() + heightOffset;

                    EntityAiEventHandler.setPhantomTargetPoint(phantom, new net.minecraft.world.phys.Vec3(targetX, targetY, targetZ));
                } else if (--this.timeToRecalcPath <= 0) {
                    this.timeToRecalcPath = 10;
                    this.navigation.moveTo(owner, 1.25D);
                }
            }
        }

        private void teleportToOwner(net.minecraft.world.entity.player.Player owner) {
            if (companion instanceof net.minecraft.world.entity.monster.Phantom) {
                int spawnY = EntityAiEventHandler.calculateSpawnHeight(owner.level(), owner.getX(), owner.getY(), owner.getZ());
                companion.moveTo(owner.getX() + 0.5, spawnY, owner.getZ() + 0.5);
                companion.getNavigation().stop();
            } else {
                net.minecraft.core.BlockPos pos = owner.blockPosition();
                for (int i = 0; i < 10; i++) {
                    int dx = companion.getRandom().nextInt(3) - 1;
                    int dy = companion.getRandom().nextInt(3) - 1;
                    int dz = companion.getRandom().nextInt(3) - 1;
                    net.minecraft.core.BlockPos targetPos = pos.offset(dx, dy, dz);
                    if (companion.level().getBlockState(targetPos).isAir()) {
                        companion.moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5);
                        companion.getNavigation().stop();
                        break;
                    }
                }
            }
        }
    }

    public static class CompanionOwnerHurtByTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final net.minecraft.world.entity.Mob companion;
        private net.minecraft.world.entity.LivingEntity ownerLastHurtBy;
        private int timestamp;

        public CompanionOwnerHurtByTargetGoal(net.minecraft.world.entity.Mob companion) {
            super(companion, false);
            this.companion = companion;
            this.setFlags(java.util.EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!companion.getPersistentData().getBoolean("IsRangerCompanion"))
                return false;
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            this.ownerLastHurtBy = owner.getLastHurtByMob();
            int i = owner.getLastHurtByMobTimestamp();
            return i != this.timestamp && this.canAttack(this.ownerLastHurtBy,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.ownerLastHurtBy);
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid != null) {
                net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
                if (owner != null) {
                    this.timestamp = owner.getLastHurtByMobTimestamp();
                }
            }
            super.start();
        }
    }

    public static class CompanionOwnerHurtTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final net.minecraft.world.entity.Mob companion;
        private net.minecraft.world.entity.LivingEntity ownerLastHurt;
        private int timestamp;

        public CompanionOwnerHurtTargetGoal(net.minecraft.world.entity.Mob companion) {
            super(companion, false);
            this.companion = companion;
            this.setFlags(java.util.EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!companion.getPersistentData().getBoolean("IsRangerCompanion"))
                return false;
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid == null)
                return false;
            net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
            if (owner == null)
                return false;

            this.ownerLastHurt = owner.getLastHurtMob();
            int i = owner.getLastHurtMobTimestamp();
            return i != this.timestamp && this.canAttack(this.ownerLastHurt,
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.ownerLastHurt);
            java.util.UUID ownerUuid = companion.getPersistentData().getUUID("RangerOwner");
            if (ownerUuid != null) {
                net.minecraft.world.entity.player.Player owner = companion.level().getPlayerByUUID(ownerUuid);
                if (owner != null) {
                    this.timestamp = owner.getLastHurtMobTimestamp();
                }
            }
            super.start();
        }
    }

    public static class CompanionMeleeAttackGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private final net.minecraft.world.entity.Mob companion;
        private int attackInterval = 20;
        private int ticksUntilNextAttack = 0;

        public CompanionMeleeAttackGoal(net.minecraft.world.entity.Mob companion) {
            this.companion = companion;
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            int retreat = companion.getPersistentData().getInt("PhantomRetreatTicks");
            if (retreat > 0) {
                companion.getPersistentData().putInt("PhantomRetreatTicks", retreat - 1);
                return false;
            }
            if (!companion.getPersistentData().getBoolean("IsRangerCompanion"))
                return false;
            net.minecraft.world.entity.LivingEntity target = companion.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            if (companion.getPersistentData().getInt("PhantomRetreatTicks") > 0) {
                return false;
            }
            net.minecraft.world.entity.LivingEntity target = companion.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public void start() {
            ticksUntilNextAttack = 0;
            companion.getPersistentData().putInt("PhantomSwoopTimer", 0);
        }

        @Override
        public void tick() {
            net.minecraft.world.entity.LivingEntity target = companion.getTarget();
            if (target == null)
                return;

            companion.getLookControl().setLookAt(target, 30.0F, 30.0F);

            if (companion instanceof net.minecraft.world.entity.monster.Phantom phantom) {
                int swoopTimer = phantom.getPersistentData().getInt("PhantomSwoopTimer") + 1;
                phantom.getPersistentData().putInt("PhantomSwoopTimer", swoopTimer);
                if (swoopTimer > 100) {
                    phantom.getPersistentData().putInt("PhantomRetreatTicks", 40);
                    phantom.getPersistentData().putInt("PhantomSwoopTimer", 0);
                    return;
                }

                if (phantom.getBoundingBox().inflate(0.2F).intersects(target.getBoundingBox())) {
                    phantom.doHurtTarget(target);
                    if (!phantom.isSilent()) {
                        phantom.level().levelEvent(1039, phantom.blockPosition(), 0);
                    }
                    phantom.getPersistentData().putInt("PhantomRetreatTicks", 60 + phantom.getRandom().nextInt(40));
                    phantom.getPersistentData().putInt("PhantomSwoopTimer", 0);
                    return;
                }

                if (phantom.horizontalCollision || phantom.hurtTime > 0) {
                    phantom.getPersistentData().putInt("PhantomRetreatTicks", 40);
                    phantom.getPersistentData().putInt("PhantomSwoopTimer", 0);
                    return;
                }

                EntityAiEventHandler.setPhantomTargetPoint(phantom,
                        new net.minecraft.world.phys.Vec3(target.getX(), target.getY(0.5), target.getZ()));
            } else {
                companion.getNavigation().moveTo(target, 1.25D);

                double distSq = companion.distanceToSqr(target.getX(), target.getY(), target.getZ());
                double reach = (double) (companion.getBbWidth() * companion.getBbWidth() + target.getBbWidth());

                ticksUntilNextAttack = Math.max(ticksUntilNextAttack - 1, 0);

                if (distSq <= reach && ticksUntilNextAttack <= 0) {
                    ticksUntilNextAttack = attackInterval;
                    companion.doHurtTarget(target);
                }
            }
        }
    }


    public static class IllagerMerchant implements net.minecraft.world.item.trading.Merchant {
        private final ServerPlayer player;
        private final net.minecraft.world.entity.Entity illager;
        private net.minecraft.world.item.trading.MerchantOffers offers;

        public IllagerMerchant(ServerPlayer player, net.minecraft.world.entity.Entity illager,
                net.minecraft.world.item.trading.MerchantOffers offers) {
            this.player = player;
            this.illager = illager;
            this.offers = offers;
        }

        @Override
        public void setTradingPlayer(@org.jetbrains.annotations.Nullable Player player) {
        }

        @Override
        @org.jetbrains.annotations.Nullable
        public Player getTradingPlayer() {
            return this.player;
        }

        @Override
        public net.minecraft.world.item.trading.MerchantOffers getOffers() {
            return this.offers;
        }

        @Override
        public void overrideOffers(net.minecraft.world.item.trading.MerchantOffers offers) {
            this.offers = offers;
        }

        @Override
        public void notifyTrade(net.minecraft.world.item.trading.MerchantOffer offer) {
            offer.increaseUses();
            net.minecraft.nbt.CompoundTag dataTag = illager.getPersistentData();
            net.minecraft.core.HolderLookup.Provider registryAccess = illager.level().registryAccess();
            com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops = registryAccess
                    .createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            net.minecraft.world.item.trading.MerchantOffers.CODEC
                    .encodeStart(ops, this.offers)
                    .resultOrPartial(msg -> {
                    })
                    .ifPresent(tag -> dataTag.put("IllagerOffers", tag));
        }

        @Override
        public void notifyTradeUpdated(net.minecraft.world.item.ItemStack stack) {
        }

        @Override
        public int getVillagerXp() {
            return 0;
        }

        @Override
        public void overrideXp(int xp) {
        }

        @Override
        public boolean showProgressBar() {
            return false;
        }

        @Override
        public net.minecraft.sounds.SoundEvent getNotifyTradeSound() {
            return net.minecraft.sounds.SoundEvents.VILLAGER_YES;
        }

        @Override
        public boolean isClientSide() {
            return false;
        }
    }


}

package com.dndmod.dndmod.character;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Husk;

import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Endermite;

public class MobStats {
    private static final MobAbilityScores WARDEN_SCORES = new MobAbilityScores(20, 12, 18, 14, 10, 10, 18);
    private static final MobAbilityScores ZOMBIE_SCORES = new MobAbilityScores(8, 6, 10, 2, 4, 5, 8);
    private static final MobAbilityScores SKELETON_SCORES = new MobAbilityScores(6, 12, 7, 4, 6, 5, 10);
    private static final MobAbilityScores SPIDER_SCORES = new MobAbilityScores(6, 12, 10, 6, 6, 5, 8);
    private static final MobAbilityScores CREEPER_SCORES = new MobAbilityScores(2, 12, 10, 6, 1, 5, 12);

    private static final MobAbilityScores ENDERMAN_SCORES = new MobAbilityScores(8, 16, 7, 12, 12, 8, 15);
    private static final MobAbilityScores WOLF_SCORES = new MobAbilityScores(10, 10, 7, 7, 7, 10, 10);
    private static final MobAbilityScores BEE_SCORES = new MobAbilityScores(5, 8, 5, 6, 10, 8, 10);
    private static final MobAbilityScores PHANTOM_SCORES = new MobAbilityScores(8, 11, 7, 11, 7, 7, 10);
    private static final MobAbilityScores MAGE_HAND_SCORES = new MobAbilityScores(4, 10, 10, 1, 1, 1, 10);
    private static final MobAbilityScores PIGLIN_BRUTE_SCORES = new MobAbilityScores(17, 10, 14, 10, 6, 7, 16);
    private static final MobAbilityScores WITHER_SKELETON_SCORES = new MobAbilityScores(12, 10, 10, 6, 7, 7, 12);
    private static final MobAbilityScores WITHER_SCORES = new MobAbilityScores(16, 18, 18, 12, 15, 12, 17);
    private static final MobAbilityScores CAVE_SPIDER_SCORES = new MobAbilityScores(6, 12, 10, 6, 6, 5, 10);

    private static final MobAbilityScores BLAZE_SCORES = new MobAbilityScores(6, 15, 6, 6, 7, 7, 12);
    private static final MobAbilityScores BOGGED_SCORES = new MobAbilityScores(6, 12, 7, 4, 6, 5, 10);
    private static final MobAbilityScores BREEZE_SCORES = new MobAbilityScores(6, 15, 6, 6, 7, 7, 10);
    private static final MobAbilityScores GHAST_SCORES = new MobAbilityScores(12, 8, 10, 6, 6, 6, 14);
    private static final MobAbilityScores GUARDIAN_SCORES = new MobAbilityScores(7, 12, 10, 12, 12, 6, 15);
    private static final MobAbilityScores ELDER_GUARDIAN_SCORES = new MobAbilityScores(10, 16, 13, 14, 18, 6, 18);
    private static final MobAbilityScores IRON_GOLEM_SCORES = new MobAbilityScores(18, 8, 16, 8, 18, 11, 16);
    private static final MobAbilityScores RAVAGER_SCORES = new MobAbilityScores(20, 7, 16, 7, 7, 14, 14);
    private static final MobAbilityScores PILLAGER_SCORES = new MobAbilityScores(11, 12, 11, 10, 7, 12, 14);
    private static final MobAbilityScores VINDICATOR_SCORES = new MobAbilityScores(14, 10, 11, 10, 7, 12, 15);
    private static final MobAbilityScores EVOKER_SCORES = new MobAbilityScores(7, 16, 7, 18, 10, 12, 13);
    private static final MobAbilityScores VEX_SCORES = new MobAbilityScores(6, 8, 7, 6, 7, 6, 10);
    private static final MobAbilityScores WITCH_SCORES = new MobAbilityScores(7, 12, 7, 14, 9, 10, 13);
    private static final MobAbilityScores STRAY_SCORES = new MobAbilityScores(6, 12, 7, 4, 6, 5, 9);
    private static final MobAbilityScores HOGLIN_SCORES = new MobAbilityScores(12, 8, 10, 5, 5, 6, 10);
    private static final MobAbilityScores HUSK_SCORES = new MobAbilityScores(8, 6, 10, 2, 4, 5, 8);
    private static final MobAbilityScores DROWNED_SCORES = new MobAbilityScores(12, 6, 10, 2, 4, 5, 11);
    private static final MobAbilityScores POLAR_BEAR_SCORES = new MobAbilityScores(16, 6, 15, 4, 5, 6, 11);
    private static final MobAbilityScores DOLPHIN_SCORES = new MobAbilityScores(9, 14, 8, 9, 5, 9, 10);
    private static final MobAbilityScores ZOMBIFIED_PIGLIN_SCORES = new MobAbilityScores(10, 7, 11, 7, 7, 12, 13);
    private static final MobAbilityScores PUFFERFISH_SCORES = new MobAbilityScores(4, 12, 6, 6, 5, 8, 8);
    private static final MobAbilityScores GOAT_SCORES = new MobAbilityScores(8, 7, 6, 6, 5, 5, 10);
    private static final MobAbilityScores LLAMA_SCORES = new MobAbilityScores(5, 8, 6, 6, 5, 5, 9);
    private static final MobAbilityScores FOX_SCORES = new MobAbilityScores(5, 14, 6, 7, 5, 6, 12);
    private static final MobAbilityScores PANDA_SCORES = new MobAbilityScores(10, 6, 11, 4, 5, 6, 11);
    private static final MobAbilityScores ZOGLIN_SCORES = new MobAbilityScores(15, 8, 14, 4, 5, 6, 13);
    private static final MobAbilityScores SILVERFISH_SCORES = new MobAbilityScores(4, 16, 8, 6, 6, 5, 14);
    private static final MobAbilityScores ENDERMITE_SCORES = new MobAbilityScores(4, 16, 8, 6, 6, 5, 14);
    private static final MobAbilityScores ENDER_DRAGON_SCORES = new MobAbilityScores(20, 18, 18, 12, 15, 16, 18);
    private static final MobAbilityScores END_CRYSTAL_SCORES = new MobAbilityScores(14, 14, 14, 14, 14, 14, 14);


    public static class SlimeAbilityScores extends MobAbilityScores {
        private final Slime slime;

        public SlimeAbilityScores(Slime slime) {
            super(8, 10, 10, 4, 6, 5, 10);
            this.slime = slime;
        }

        private int getStep() {
            if (slime == null)
                return 0;
            return Integer.numberOfTrailingZeros(slime.getSize());
        }

        @Override
        public int getBase(AbilityType type) {
            if (type == AbilityType.STRENGTH)
                return 8;
            if (type == AbilityType.DEXTERITY)
                return Math.max(1, 10 - 2 * getStep());
            if (type == AbilityType.CONSTITUTION)
                return 10 + 2 * getStep();
            if (type == AbilityType.INTELLIGENCE)
                return 4;
            if (type == AbilityType.WISDOM)
                return 6;
            if (type == AbilityType.CHARISMA)
                return 5;
            return super.getBase(type);
        }

        @Override
        public int getArmorClass() {
            int dex = getBase(AbilityType.DEXTERITY);
            return 10 + AbilityType.modifier(dex);
        }
    }

    public static class MagmaCubeAbilityScores extends MobAbilityScores {
        private final MagmaCube magmaCube;

        public MagmaCubeAbilityScores(MagmaCube magmaCube) {
            super(9, 12, 12, 4, 6, 5, 11);
            this.magmaCube = magmaCube;
        }

        private int getStep() {
            if (magmaCube == null)
                return 0;
            return Integer.numberOfTrailingZeros(magmaCube.getSize());
        }

        @Override
        public int getBase(AbilityType type) {
            if (type == AbilityType.STRENGTH)
                return 9;
            if (type == AbilityType.DEXTERITY)
                return Math.max(1, 12 - 2 * getStep());
            if (type == AbilityType.CONSTITUTION)
                return 12 + 2 * getStep();
            if (type == AbilityType.INTELLIGENCE)
                return 4;
            if (type == AbilityType.WISDOM)
                return 6;
            if (type == AbilityType.CHARISMA)
                return 5;
            return super.getBase(type);
        }

        @Override
        public int getArmorClass() {
            int dex = getBase(AbilityType.DEXTERITY);
            return 10 + AbilityType.modifier(dex);
        }
    }

    public static class ShulkerAbilityScores extends MobAbilityScores {
        private final Shulker shulker;

        public ShulkerAbilityScores(Shulker shulker) {
            super(4, 1, 10, 16, 12, 6, 16);
            this.shulker = shulker;
        }

        @Override
        public int getArmorClass() {
            if (shulker != null && shulker.isClosed()) {
                return 22;
            }
            return 16;
        }
    }

    public static class PiglinAbilityScores extends MobAbilityScores {
        private final Piglin piglin;

        public PiglinAbilityScores(Piglin piglin) {
            super(12, 10, 11, 10, 7, 12, 14);
            this.piglin = piglin;
        }

        @Override
        public int getArmorClass() {
            if (piglin != null) {
                ItemStack chest = piglin.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
                ItemStack legs = piglin.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS);
                if (!chest.isEmpty() && !legs.isEmpty()) {
                    return 16;
                }
            }
            return 14;
        }
    }

    private static final java.util.Map<net.minecraft.world.entity.EntityType<?>, MobAbilityScores> SCORES_BY_TYPE = new java.util.IdentityHashMap<>();

    static {
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ENDER_DRAGON, ENDER_DRAGON_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.WARDEN, WARDEN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.END_CRYSTAL, END_CRYSTAL_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.DROWNED, DROWNED_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.HUSK, HUSK_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ZOMBIE, ZOMBIE_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ELDER_GUARDIAN, ELDER_GUARDIAN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.GUARDIAN, GUARDIAN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.BOGGED, BOGGED_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.STRAY, STRAY_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.SKELETON, SKELETON_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.CAVE_SPIDER, CAVE_SPIDER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.SPIDER, SPIDER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.CREEPER, CREEPER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ENDERMAN, ENDERMAN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.PIGLIN_BRUTE, PIGLIN_BRUTE_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.WITHER_SKELETON, WITHER_SKELETON_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.WITHER, WITHER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.WOLF, WOLF_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.PHANTOM, PHANTOM_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.BEE, BEE_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.BLAZE, BLAZE_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.BREEZE, BREEZE_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.GHAST, GHAST_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.IRON_GOLEM, IRON_GOLEM_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.RAVAGER, RAVAGER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.PILLAGER, PILLAGER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.VINDICATOR, VINDICATOR_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.EVOKER, EVOKER_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.VEX, VEX_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.WITCH, WITCH_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.HOGLIN, HOGLIN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.POLAR_BEAR, POLAR_BEAR_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.DOLPHIN, DOLPHIN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ZOMBIFIED_PIGLIN, ZOMBIFIED_PIGLIN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.PUFFERFISH, PUFFERFISH_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.GOAT, GOAT_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.LLAMA, LLAMA_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.FOX, FOX_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.PANDA, PANDA_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ZOGLIN, ZOGLIN_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.SILVERFISH, SILVERFISH_SCORES);
        SCORES_BY_TYPE.put(net.minecraft.world.entity.EntityType.ENDERMITE, ENDERMITE_SCORES);
    }

    public static MobAbilityScores getMobScores(Entity entity) {
        if (entity == null) return null;
        if (entity.getPersistentData().contains("PolymorphedMobNbt")) {
            // ФИКС БАГА: Цели Превращения (Polymorph) теряли свои ментальные характеристики или сохраняли статы мобов без изменений.
            // ПРИЧИНА СБОЯ: В MobStats отсутствовала обработка для полиморфированных овец-мобов.
            // РЕШЕНИЕ: Возвращаем динамический набор характеристик, где физические равны овечьим (8/10/10, AC 10), а ментальные берутся из оригинального моба.
            int intel = entity.getPersistentData().getInt("PolymorphedIntel");
            int wis = entity.getPersistentData().getInt("PolymorphedWis");
            int cha = entity.getPersistentData().getInt("PolymorphedCha");
            return new MobAbilityScores(8, 10, 10, intel, wis, cha, 10);
        }
        // Для призванных через EFF_SPAWN_MOB существ учитываем заданный КД из NBT.
        if (entity.getPersistentData().contains("CustomSummonAC")) {
            int ac = Math.max(1, entity.getPersistentData().getInt("CustomSummonAC"));
            return new MobAbilityScores(10, 10, 10, 10, 10, 10, ac);
        }

        if (entity instanceof com.dndmod.dndmod.entity.MageHandEntity) {
            return MAGE_HAND_SCORES;
        }
        if (entity instanceof Piglin piglin) {
            return new PiglinAbilityScores(piglin);
        } else if (entity instanceof Shulker shulker) {
            return new ShulkerAbilityScores(shulker);
        } else if (entity instanceof MagmaCube magmaCube) {
            return new MagmaCubeAbilityScores(magmaCube);
        } else if (entity instanceof Slime slime) {
            return new SlimeAbilityScores(slime);
        }

        MobAbilityScores direct = SCORES_BY_TYPE.get(entity.getType());
        if (direct != null) {
            return direct;
        }
        // Полиморфные фолбэки для подклассов (Drowned/Husk/ElderGuardian и др.)
        if (entity instanceof Zombie) return ZOMBIE_SCORES;
        if (entity instanceof ElderGuardian) return ELDER_GUARDIAN_SCORES;
        if (entity instanceof Guardian) return GUARDIAN_SCORES;
        if (entity instanceof Spider) return SPIDER_SCORES;
        return null;
    }
}

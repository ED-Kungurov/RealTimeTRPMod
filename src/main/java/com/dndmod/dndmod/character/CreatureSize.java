package com.dndmod.dndmod.character;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

public enum CreatureSize {
    TINY,
    SMALL,
    MEDIUM,
    LARGE,
    HUGE,
    GARGANTUAN;

    public String getDisplayName() {
        // ФИКС БАГА: Ранее CreatureSize возвращал захардкоженные русские названия даже на английском клиенте.
        // ПРИЧИНА СБОЯ: В enum хранилась строка displayName вместо обращения к ключам локализации creature_size.dndmod.*.
        return Component.translatable("creature_size.dndmod." + name().toLowerCase(java.util.Locale.ROOT)).getString();
    }

    public static CreatureSize get(Entity entity) {
        if (entity == null) return MEDIUM;

        CreatureSize base = getBaseSize(entity);
        if (entity.getPersistentData().getBoolean("EnlargedBySpell")) {
            return shiftSize(base, 1);
        } else if (entity.getPersistentData().getBoolean("ReducedBySpell")) {
            return shiftSize(base, -1);
        }
        return base;
    }

    private static CreatureSize shiftSize(CreatureSize base, int direction) {
        int index = base.ordinal() + direction;
        if (index < 0) index = 0;
        if (index >= values().length) index = values().length - 1;
        return values()[index];
    }

    private static CreatureSize getBaseSize(Entity entity) {
        // Players are Medium
        if (entity instanceof net.minecraft.world.entity.player.Player) {
            return MEDIUM;
        }

        // Tiny
        if (entity instanceof net.minecraft.world.entity.animal.allay.Allay ||
            entity instanceof net.minecraft.world.entity.ambient.Bat ||
            entity instanceof net.minecraft.world.entity.monster.Endermite ||
            entity instanceof net.minecraft.world.entity.animal.Parrot ||
            entity instanceof net.minecraft.world.entity.animal.Rabbit ||
            entity instanceof net.minecraft.world.entity.monster.Silverfish ||
            entity instanceof net.minecraft.world.entity.animal.frog.Tadpole ||
            entity instanceof net.minecraft.world.entity.animal.TropicalFish ||
            entity instanceof net.minecraft.world.entity.monster.Vex) {
            return TINY;
        }

        // Slimes and Magma Cubes depend on size
        if (entity instanceof net.minecraft.world.entity.monster.Slime slime) {
            int size = slime.getSize();
            if (size <= 1) return SMALL;
            if (size == 2) return MEDIUM;
            return HUGE; // size >= 4
        }

        // Small
        if (entity instanceof net.minecraft.world.entity.animal.armadillo.Armadillo ||
            entity instanceof net.minecraft.world.entity.animal.axolotl.Axolotl ||
            entity instanceof net.minecraft.world.entity.animal.Bee ||
            entity instanceof net.minecraft.world.entity.animal.Cat ||
            entity instanceof net.minecraft.world.entity.monster.CaveSpider ||
            entity instanceof net.minecraft.world.entity.animal.Chicken ||
            entity instanceof net.minecraft.world.entity.animal.Cod ||
            entity instanceof net.minecraft.world.entity.animal.Fox ||
            entity instanceof net.minecraft.world.entity.animal.frog.Frog ||
            entity instanceof net.minecraft.world.entity.animal.Ocelot ||
            entity instanceof net.minecraft.world.entity.monster.Phantom ||
            entity instanceof net.minecraft.world.entity.animal.Pufferfish ||
            entity instanceof net.minecraft.world.entity.animal.Salmon) {
            return SMALL;
        }

        // Huge
        if (entity instanceof net.minecraft.world.entity.monster.Ravager ||
            entity instanceof net.minecraft.world.entity.monster.ElderGuardian ||
            entity instanceof net.minecraft.world.entity.monster.warden.Warden) {
            return HUGE;
        }

        // Gargantuan
        if (entity instanceof net.minecraft.world.entity.monster.Ghast ||
            entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            return GARGANTUAN;
        }

        // Large
        if (entity instanceof net.minecraft.world.entity.monster.EnderMan ||
            entity instanceof net.minecraft.world.entity.monster.hoglin.Hoglin ||
            entity instanceof net.minecraft.world.entity.animal.IronGolem ||
            entity instanceof net.minecraft.world.entity.animal.Panda ||
            entity instanceof net.minecraft.world.entity.animal.PolarBear ||
            entity instanceof net.minecraft.world.entity.animal.sniffer.Sniffer ||
            entity instanceof net.minecraft.world.entity.monster.Zoglin ||
            entity instanceof net.minecraft.world.entity.animal.camel.Camel ||
            entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
            return LARGE;
        }

        // Medium (Default for other listed and general mobs)
        if (entity instanceof net.minecraft.world.entity.monster.Blaze ||
            entity instanceof net.minecraft.world.entity.monster.Bogged ||
            entity instanceof net.minecraft.world.entity.monster.breeze.Breeze ||
            entity instanceof net.minecraft.world.entity.animal.Cow ||
            entity instanceof net.minecraft.world.entity.monster.Creeper ||
            entity instanceof net.minecraft.world.entity.animal.Dolphin ||
            entity instanceof net.minecraft.world.entity.animal.horse.Donkey ||
            entity instanceof net.minecraft.world.entity.monster.Drowned ||
            entity instanceof net.minecraft.world.entity.monster.Evoker ||
            entity instanceof net.minecraft.world.entity.GlowSquid ||
            entity instanceof net.minecraft.world.entity.animal.goat.Goat ||
            entity instanceof net.minecraft.world.entity.monster.Guardian ||
            entity instanceof net.minecraft.world.entity.animal.horse.Horse ||
            entity instanceof net.minecraft.world.entity.monster.Husk ||
            entity instanceof net.minecraft.world.entity.animal.horse.Llama ||
            entity instanceof net.minecraft.world.entity.animal.MushroomCow ||
            entity instanceof net.minecraft.world.entity.animal.horse.Mule ||
            entity instanceof net.minecraft.world.entity.animal.Pig ||
            entity instanceof net.minecraft.world.entity.monster.piglin.Piglin ||
            entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute ||
            entity instanceof net.minecraft.world.entity.monster.Pillager ||
            entity instanceof net.minecraft.world.entity.animal.Sheep ||
            entity instanceof net.minecraft.world.entity.monster.Shulker ||
            entity instanceof net.minecraft.world.entity.monster.Skeleton ||
            entity instanceof net.minecraft.world.entity.animal.horse.SkeletonHorse ||
            entity instanceof net.minecraft.world.entity.animal.SnowGolem ||
            entity instanceof net.minecraft.world.entity.monster.Spider ||
            entity instanceof net.minecraft.world.entity.animal.Squid ||
            entity instanceof net.minecraft.world.entity.monster.Stray ||
            entity instanceof net.minecraft.world.entity.animal.Turtle ||
            entity instanceof net.minecraft.world.entity.npc.Villager ||
            entity instanceof net.minecraft.world.entity.monster.Vindicator ||
            entity instanceof net.minecraft.world.entity.npc.WanderingTrader ||
            entity instanceof net.minecraft.world.entity.monster.Witch ||
            entity instanceof net.minecraft.world.entity.monster.WitherSkeleton ||
            entity instanceof net.minecraft.world.entity.animal.Wolf ||
            entity instanceof net.minecraft.world.entity.monster.Zombie ||
            entity instanceof net.minecraft.world.entity.animal.horse.ZombieHorse ||
            entity instanceof net.minecraft.world.entity.monster.ZombieVillager ||
            entity instanceof net.minecraft.world.entity.monster.ZombifiedPiglin) {
            return MEDIUM;
        }

        // Fallback to bounding box estimation if not explicitly matched above
        double width = entity.getBbWidth();
        double height = entity.getBbHeight();
        double size = Math.max(width, height);

        if (size < 0.4) return TINY;
        if (size < 0.9) return SMALL;
        if (size < 2.0) return MEDIUM;
        if (size < 3.0) return LARGE;
        if (size < 5.0) return HUGE;
        return GARGANTUAN;
    }
}

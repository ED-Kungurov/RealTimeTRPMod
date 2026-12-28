package com.dndmod.dndmod.weapon;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public enum DamageType {
    BLUDGEONING, // Дробящий
    SLASHING, // Режущий
    PIERCING, // Колющий
    FIRE, // Огненный
    POISON, // Яд
    LIGHTNING, // Электрический
    COLD, // Ледяной
    NECROTIC, // Некротический
    FORCE, // Силовой
    RADIANT, // Излучение
    PSYCHIC, // Психический
    THUNDER, // Звуковой
    ACID; // Кислота

    public String getTranslationKey() {
        return "damage_type.dndmod." + this.name().toLowerCase();
    }

    public int getColor() {
        return switch (this) {
            case COLD -> 0xFF55FFFF; // Голубой / Cyan
            case FIRE -> 0xFFFFAA00; // Оранжевый / Gold
            case POISON -> 0xFF2CBA15; // Зеленый / Poison Green
            case LIGHTNING -> 0xFF5555FF; // Синий / Blue
            case NECROTIC -> 0xFF333333; // Черный / Dark Gray
            case FORCE -> 0xFFFF55FF; // Пурпурный / Purple
            case BLUDGEONING -> 0xFFAAAAAA;// Серый / Gray
            case SLASHING -> 0xFFFF5555; // Светло-красный / Light Red
            case PIERCING -> 0xFFAA0000; // Темно-красный / Dark Red
            case RADIANT -> 0xFFFFFF55; // Светло-желтый / Light Yellow
            case PSYCHIC -> 0xFFAA00AA; // Фиолетовый / Purple
            case THUNDER -> 0xFF8899CC; // Звуковой / Grayish Blue (#8899CC)
            case ACID -> 0xFF7FFF00; // Кислотный / Light Green
        };
    }

    public static DamageType getItemDamageType(ItemStack stack) {
        return getItemDamageTypeInternal(stack, false);
    }

    /**
     * Возвращает тип урона предмета только с учётом раскрытых зачарований (для тултипов).
     * В бою по-прежнему используется {@link #getItemDamageType(ItemStack)}, чтобы скрытые чары продолжали работать.
     */
    public static DamageType getRevealedItemDamageType(ItemStack stack) {
        return getItemDamageTypeInternal(stack, true);
    }

    private static DamageType getItemDamageTypeInternal(ItemStack stack, boolean onlyRevealed) {
        if (stack.isEmpty())
            return DamageType.BLUDGEONING;
        Item item = stack.getItem();

        // 1. Check enchantments that modify damage type on the weapon
        ItemEnchantments enchants = stack.getEnchantments();
        if (enchants != null) {
            for (Holder<Enchantment> holder : enchants.keySet()) {
                if (onlyRevealed && !com.dndmod.dndmod.item.ItemIdentificationManager.isEnchantmentRevealed(stack, holder)) {
                    continue;
                }
                if (holder.is(Enchantments.BANE_OF_ARTHROPODS)) {
                    return DamageType.POISON;
                }
                if (holder.is(Enchantments.CHANNELING)) {
                    return DamageType.LIGHTNING;
                }
                if (holder.is(Enchantments.FIRE_ASPECT)) {
                    return DamageType.FIRE;
                }
                if (holder.is(Enchantments.FLAME)) {
                    return DamageType.FIRE;
                }
                if (holder.is(Enchantments.SMITE)) {
                    return DamageType.RADIANT;
                }
            }
        }

        // 2. Explicit custom item mappings
        if (item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.BLAZE_POWDER || item == Items.BLAZE_ROD) {
            return DamageType.FIRE;
        }
        if (item == Items.SLIME_BALL) {
            return DamageType.POISON;
        }
        if (item == Items.REDSTONE_TORCH) {
            return DamageType.LIGHTNING;
        }
        if (item == Items.SNOWBALL) {
            return DamageType.COLD;
        }
        if (item == Items.WITHER_ROSE) {
            return DamageType.NECROTIC;
        }
        if (item == Items.ENDER_PEARL) {
            return DamageType.FORCE;
        }
        if (item == Items.FLINT || item == Items.PRISMARINE_SHARD || item == Items.NAUTILUS_SHELL
                || item == Items.NETHER_STAR || item == Items.SHEARS) {
            return DamageType.SLASHING;
        }

        // 2.5. Кастомное оружие из ModItems (зарегистрированное как SwordItem, но имеющее иной тип урона)
        // ФИКС БАГА: Дубинка, лёгкий молот, боевой посох, кинжалы и рапиры наследовали SwordItem и ошибочно считались SLASHING.
        if (item == com.dndmod.dndmod.item.ModItems.CLUB.get()
                || item == com.dndmod.dndmod.item.ModItems.LIGHT_HAMMER.get()
                || item == com.dndmod.dndmod.item.ModItems.QUARTERSTAFF.get()) {
            return DamageType.BLUDGEONING;
        }
        if (item == com.dndmod.dndmod.item.ModItems.IRON_DAGGER.get()
                || item == com.dndmod.dndmod.item.ModItems.GOLDEN_DAGGER.get()
                || item == com.dndmod.dndmod.item.ModItems.DIAMOND_DAGGER.get()
                || item == com.dndmod.dndmod.item.ModItems.NETHERITE_DAGGER.get()
                || item == com.dndmod.dndmod.item.ModItems.IRON_RAPIER.get()
                || item == com.dndmod.dndmod.item.ModItems.GOLDEN_RAPIER.get()
                || item == com.dndmod.dndmod.item.ModItems.DIAMOND_RAPIER.get()
                || item == com.dndmod.dndmod.item.ModItems.NETHERITE_RAPIER.get()) {
            return DamageType.PIERCING;
        }

        // 3. Standard classes
        if (item instanceof SwordItem || item instanceof AxeItem) {
            return DamageType.SLASHING;
        }
        if (item instanceof PickaxeItem || item instanceof TridentItem || item instanceof BowItem
                || item instanceof CrossbowItem) {
            return DamageType.PIERCING;
        }
        if (item instanceof ShovelItem || item instanceof HoeItem) {
            return DamageType.BLUDGEONING;
        }

        // 4. Arrow items
        if (item instanceof net.minecraft.world.item.ArrowItem) {
            if (item == Items.SPECTRAL_ARROW) {
                return DamageType.FORCE;
            }
            PotionContents contents = stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                    PotionContents.EMPTY);
            for (MobEffectInstance effect : contents.customEffects()) {
                Holder<MobEffect> effectHolder = effect.getEffect();
                if (effectHolder.is(MobEffects.POISON))
                    return DamageType.POISON;
                if (effectHolder.is(MobEffects.OOZING))
                    return DamageType.ACID;
                if (effectHolder.is(MobEffects.HEAL) || effectHolder.is(MobEffects.REGENERATION))
                    return DamageType.RADIANT;
                if (effectHolder.is(MobEffects.MOVEMENT_SPEED))
                    return DamageType.LIGHTNING;
                if (effectHolder.is(MobEffects.MOVEMENT_SLOWDOWN))
                    return DamageType.COLD;
                if (effectHolder.is(MobEffects.HARM) || effectHolder.is(MobEffects.WEAVING)
                        || effectHolder.is(MobEffects.INFESTED))
                    return DamageType.NECROTIC;
                if (effectHolder.is(MobEffects.WEAKNESS) || effectHolder.is(MobEffects.WIND_CHARGED))
                    return DamageType.BLUDGEONING;
            }
            if (contents.potion().isPresent()) {
                var potionHolder = contents.potion().get();
                for (MobEffectInstance effect : potionHolder.value().getEffects()) {
                    Holder<MobEffect> effectHolder = effect.getEffect();
                    if (effectHolder.is(MobEffects.POISON))
                        return DamageType.POISON;
                    if (effectHolder.is(MobEffects.OOZING))
                        return DamageType.ACID;
                    if (effectHolder.is(MobEffects.HEAL) || effectHolder.is(MobEffects.REGENERATION))
                        return DamageType.RADIANT;
                    if (effectHolder.is(MobEffects.MOVEMENT_SPEED))
                        return DamageType.LIGHTNING;
                    if (effectHolder.is(MobEffects.MOVEMENT_SLOWDOWN))
                        return DamageType.COLD;
                    if (effectHolder.is(MobEffects.HARM) || effectHolder.is(MobEffects.WEAVING)
                            || effectHolder.is(MobEffects.INFESTED))
                        return DamageType.NECROTIC;
                    if (effectHolder.is(MobEffects.WEAKNESS) || effectHolder.is(MobEffects.WIND_CHARGED))
                        return DamageType.BLUDGEONING;
                }
            }
            return DamageType.PIERCING;
        }

        return DamageType.BLUDGEONING;
    }

    public static boolean canDealDamage(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        Item item = stack.getItem();

        if (item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.BLAZE_POWDER || item == Items.BLAZE_ROD ||
                item == Items.SLIME_BALL || item == Items.REDSTONE_TORCH || item == Items.SNOWBALL ||
                item == Items.WITHER_ROSE || item == Items.ENDER_PEARL || item == Items.FLINT ||
                item == Items.PRISMARINE_SHARD || item == Items.NAUTILUS_SHELL || item == Items.NETHER_STAR ||
                item == Items.SHEARS) {
            return true;
        }

        if (item instanceof net.minecraft.world.item.TieredItem ||
                item instanceof net.minecraft.world.item.ProjectileWeaponItem ||
                item instanceof net.minecraft.world.item.ArrowItem ||
                item instanceof TridentItem ||
                WeaponStatsRegistry.isWeapon(item)) {
            return true;
        }

        return false;
    }

    public static DamageType getMobAttackDamageType(LivingEntity attacker) {
        ItemStack hand = attacker.getMainHandItem();
        if (!hand.isEmpty()) {
            if (hand.getItem() instanceof net.minecraft.world.item.TieredItem ||
                    hand.getItem() instanceof TridentItem ||
                    WeaponStatsRegistry.isWeapon(hand.getItem())) {
                return getItemDamageType(hand);
            }
        }

        if (attacker instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            return DamageType.FORCE;
        }
        if (attacker instanceof net.minecraft.world.entity.monster.Bogged) {
            return DamageType.POISON;
        }
        if (attacker instanceof Blaze) {
            return DamageType.FIRE;
        }
        if (attacker instanceof MagmaCube) {
            return DamageType.FIRE;
        }
        if (attacker instanceof WitherBoss) {
            return DamageType.NECROTIC;
        }
        if (attacker instanceof WitherSkeleton) {
            return DamageType.NECROTIC;
        }
        if (attacker instanceof CaveSpider || attacker instanceof Spider) {
            return DamageType.POISON;
        }
        if (attacker instanceof Slime) {
            return DamageType.ACID;
        }
        if (attacker instanceof Silverfish) {
            return DamageType.POISON;
        }
        if (attacker instanceof Endermite) {
            return DamageType.POISON;
        }
        if (attacker instanceof Bee) {
            return DamageType.POISON;
        }
        if (attacker instanceof Pufferfish) {
            return DamageType.POISON;
        }
        if (attacker instanceof Guardian) {
            return DamageType.LIGHTNING;
        }
        if (attacker instanceof Drowned drowned) {
            if (drowned.getMainHandItem().is(Items.TRIDENT)) {
                return DamageType.PIERCING;
            }
            return DamageType.SLASHING;
        }
        if (attacker instanceof Zombie) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof PolarBear) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof Panda) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof Wolf) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof Phantom) {
            return DamageType.PSYCHIC;
        }
        if (attacker instanceof Dolphin) {
            return DamageType.BLUDGEONING;
        }
        if (attacker instanceof Llama) {
            return DamageType.POISON;
        }
        if (attacker instanceof ZombifiedPiglin) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof Fox) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof Hoglin) {
            return DamageType.PIERCING;
        }
        if (attacker instanceof Zoglin) {
            return DamageType.PIERCING;
        }
        if (attacker instanceof net.minecraft.world.entity.monster.Vindicator ||
                attacker instanceof net.minecraft.world.entity.monster.Evoker ||
                attacker instanceof net.minecraft.world.entity.monster.Vex) {
            return DamageType.SLASHING;
        }
        if (attacker instanceof net.minecraft.world.entity.monster.Pillager) {
            return DamageType.PIERCING;
        }
        if (attacker instanceof net.minecraft.world.entity.monster.Shulker) {
            return DamageType.SLASHING;
        }

        return DamageType.BLUDGEONING;
    }

    public static DamageType getArrowDamageType(AbstractArrow arrow) {
        if (arrow.getPersistentData().getBoolean("FiredWithFlame")) {
            return DamageType.FIRE;
        }
        if (arrow.getPersistentData().getBoolean("FiredWithChanneling")) {
            return DamageType.LIGHTNING;
        }
        if (arrow.getPersistentData().getBoolean("FiredWithBaneOfArthropods")) {
            return DamageType.POISON;
        }
        if (arrow.getPersistentData().getBoolean("FiredWithSmite")) {
            return DamageType.RADIANT;
        }

        ItemStack stack = arrow.getPickupItemStackOrigin();
        if (stack != null && !stack.isEmpty()) {
            return getItemDamageType(stack);
        }
        return DamageType.PIERCING;
    }

    public String getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("damage_type.dndmod." + name().toLowerCase(java.util.Locale.ROOT)).getString();
    }

    public String getDisplayNameRu() {
        return switch (this) {
            case BLUDGEONING -> "Дробящий";
            case SLASHING -> "Режущий";
            case PIERCING -> "Колющий";
            case FIRE -> "Огонь";
            case POISON -> "Яд";
            case LIGHTNING -> "Электричество";
            case COLD -> "Холод";
            case NECROTIC -> "Некротический";
            case FORCE -> "Сила";
            case RADIANT -> "Излучение";
            case PSYCHIC -> "Психический";
            case THUNDER -> "Звуковой";
            case ACID -> "Кислотный";
        };
    }
}

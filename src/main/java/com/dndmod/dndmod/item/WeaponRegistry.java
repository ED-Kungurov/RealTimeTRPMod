package com.dndmod.dndmod.item;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class WeaponRegistry {

    public enum WeaponCategory {
        SIMPLE,
        MARTIAL,
        NONE
    }

    public static WeaponCategory getWeaponCategory(Item item) {
        if (item == ModItems.IRON_DAGGER.get() || item == ModItems.GOLDEN_DAGGER.get() ||
            item == ModItems.DIAMOND_DAGGER.get() || item == ModItems.NETHERITE_DAGGER.get() ||
            item == ModItems.IRON_SICKLE.get() || item == ModItems.GOLDEN_SICKLE.get() ||
            item == ModItems.DIAMOND_SICKLE.get() || item == ModItems.NETHERITE_SICKLE.get() ||
            item == ModItems.LIGHT_HAMMER.get() || item == ModItems.QUARTERSTAFF.get() ||
            item == ModItems.CLUB.get() || item == Items.BOW ||
            item == Items.WOODEN_SWORD || item == Items.STONE_SWORD ||
            item == Items.WOODEN_AXE || item == Items.STONE_AXE) {
            return WeaponCategory.SIMPLE;
        }

        if (item == Items.IRON_SWORD || item == Items.GOLDEN_SWORD ||
            item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD ||
            item == Items.IRON_AXE || item == Items.GOLDEN_AXE ||
            item == Items.DIAMOND_AXE || item == Items.NETHERITE_AXE ||
            item == Items.TRIDENT || item == Items.MACE || item == Items.CROSSBOW ||
            item == ModItems.IRON_SHORT_SWORD.get() || item == ModItems.GOLDEN_SHORT_SWORD.get() ||
            item == ModItems.DIAMOND_SHORT_SWORD.get() || item == ModItems.NETHERITE_SHORT_SWORD.get() ||
            item == ModItems.IRON_TWO_HANDED_SWORD.get() || item == ModItems.GOLDEN_TWO_HANDED_SWORD.get() ||
            item == ModItems.DIAMOND_TWO_HANDED_SWORD.get() || item == ModItems.NETHERITE_TWO_HANDED_SWORD.get() ||
            item == ModItems.IRON_RAPIER.get() || item == ModItems.GOLDEN_RAPIER.get() ||
            item == ModItems.DIAMOND_RAPIER.get() || item == ModItems.NETHERITE_RAPIER.get() ||
            item == ModItems.IRON_SCIMITAR.get() || item == ModItems.GOLDEN_SCIMITAR.get() ||
            item == ModItems.DIAMOND_SCIMITAR.get() || item == ModItems.NETHERITE_SCIMITAR.get()) {
            return WeaponCategory.MARTIAL;
        }

        return WeaponCategory.NONE;
    }

    public static boolean isSimpleWeapon(Item item) {
        return getWeaponCategory(item) == WeaponCategory.SIMPLE;
    }

    public static boolean isMartialWeapon(Item item) {
        return getWeaponCategory(item) == WeaponCategory.MARTIAL;
    }

    public static boolean isDagger(Item item) {
        return item == ModItems.IRON_DAGGER.get() || item == ModItems.GOLDEN_DAGGER.get() ||
               item == ModItems.DIAMOND_DAGGER.get() || item == ModItems.NETHERITE_DAGGER.get();
    }

    public static boolean isSickle(Item item) {
        return item == ModItems.IRON_SICKLE.get() || item == ModItems.GOLDEN_SICKLE.get() ||
               item == ModItems.DIAMOND_SICKLE.get() || item == ModItems.NETHERITE_SICKLE.get();
    }

    public static boolean isQuarterstaff(Item item) {
        return item == ModItems.QUARTERSTAFF.get();
    }

    public static boolean isClub(Item item) {
        return item == ModItems.CLUB.get();
    }

    public static boolean isLightHammer(Item item) {
        return item == ModItems.LIGHT_HAMMER.get();
    }

    public static boolean isMace(Item item) {
        return item == Items.MACE;
    }

    public static boolean isBow(Item item) {
        return item == Items.BOW;
    }

    public static boolean isCrossbow(Item item) {
        return item == Items.CROSSBOW;
    }

    public static boolean isSword(Item item) {
        return item == Items.WOODEN_SWORD || item == Items.STONE_SWORD ||
               item == Items.IRON_SWORD || item == Items.GOLDEN_SWORD ||
               item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD ||
               item == ModItems.IRON_SHORT_SWORD.get() || item == ModItems.GOLDEN_SHORT_SWORD.get() ||
               item == ModItems.DIAMOND_SHORT_SWORD.get() || item == ModItems.NETHERITE_SHORT_SWORD.get() ||
               item == ModItems.IRON_TWO_HANDED_SWORD.get() || item == ModItems.GOLDEN_TWO_HANDED_SWORD.get() ||
               item == ModItems.DIAMOND_TWO_HANDED_SWORD.get() || item == ModItems.NETHERITE_TWO_HANDED_SWORD.get() ||
               item == ModItems.IRON_RAPIER.get() || item == ModItems.GOLDEN_RAPIER.get() ||
               item == ModItems.DIAMOND_RAPIER.get() || item == ModItems.NETHERITE_RAPIER.get() ||
               item == ModItems.IRON_SCIMITAR.get() || item == ModItems.GOLDEN_SCIMITAR.get() ||
               item == ModItems.DIAMOND_SCIMITAR.get() || item == ModItems.NETHERITE_SCIMITAR.get();
    }

    public static boolean isLongSword(Item item) {
        return item == Items.WOODEN_SWORD || item == Items.STONE_SWORD ||
               item == Items.IRON_SWORD || item == Items.GOLDEN_SWORD ||
               item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD;
    }

    public static boolean isShortSword(Item item) {
        return item == ModItems.IRON_SHORT_SWORD.get() || item == ModItems.GOLDEN_SHORT_SWORD.get() ||
               item == ModItems.DIAMOND_SHORT_SWORD.get() || item == ModItems.NETHERITE_SHORT_SWORD.get();
    }

    public static boolean isRapier(Item item) {
        return item == ModItems.IRON_RAPIER.get() || item == ModItems.GOLDEN_RAPIER.get() ||
               item == ModItems.DIAMOND_RAPIER.get() || item == ModItems.NETHERITE_RAPIER.get();
    }

    public static boolean isScimitar(Item item) {
        return item == ModItems.IRON_SCIMITAR.get() || item == ModItems.GOLDEN_SCIMITAR.get() ||
               item == ModItems.DIAMOND_SCIMITAR.get() || item == ModItems.NETHERITE_SCIMITAR.get();
    }

    private static boolean isBardOrRogueSword(Item item) {
        return item == Items.WOODEN_SWORD || item == Items.STONE_SWORD ||
               item == Items.IRON_SWORD || item == Items.GOLDEN_SWORD ||
               item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD ||
               isShortSword(item) || isRapier(item);
    }

    public static boolean isProficient(Player player, CharacterClass cls, Item item) {
        if (cls == null) return false;
        WeaponCategory cat = getWeaponCategory(item);
        if (cat == WeaponCategory.NONE) return false;

        boolean classProf = false;
        switch (cls) {
            case BARBARIAN:
            case WARRIOR:
            case PALADIN:
            case RANGER:
                classProf = (cat == WeaponCategory.SIMPLE || cat == WeaponCategory.MARTIAL);
                break;
            case CLERIC:
            case WARLOCK:
                classProf = (cat == WeaponCategory.SIMPLE);
                break;
            case BARD:
                // БАГФИКС: Бард и Плут получали владение двуручными мечами и скимитарами.
                // ПРИЧИНА: Вызов isSword(item) включал TWO_HANDED_SWORD и SCIMITAR, хотя по PHB 5e им доступны только длинный меч, короткий меч и рапира.
                classProf = (cat == WeaponCategory.SIMPLE) || isBardOrRogueSword(item) || isCrossbow(item);
                break;
            case ROGUE:
                classProf = (cat == WeaponCategory.SIMPLE) || isCrossbow(item) || isBardOrRogueSword(item);
                break;
            case WIZARD:
            case SORCERER:
                classProf = isDagger(item) || isQuarterstaff(item) || isCrossbow(item);
                break;
            case DRUID:
                classProf = isQuarterstaff(item) || isMace(item) || isClub(item) || isDagger(item) || isSickle(item) || isScimitar(item);
                break;
        }

        if (classProf) return true;

        if (player != null) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated()) {
                if (cls == CharacterClass.CLERIC) {
                    String subclass = data.getCharacterSubclass();
                    if (com.dndmod.dndmod.character.SubclassIdentifiers.TEMPEST_DOMAIN.equals(subclass) ||
                        com.dndmod.dndmod.character.SubclassIdentifiers.WAR_DOMAIN.equals(subclass)) {
                        if (cat == WeaponCategory.MARTIAL) {
                            return true;
                        }
                    }
                }
                
                com.dndmod.dndmod.character.CharacterRace race = data.getCharacterRace();
                // БАГФИКС: Высшие и лесные эльфы получали владение двуручными мечами и рапирами через isSword(item),
                // а дроу не имели владения скимитарами.
                // ПРИЧИНА: Отсутствовала проверка isLongSword/isScimitar для расового владения оружием эльфов.
                if (data.getCharacterSubrace() == com.dndmod.dndmod.character.CharacterSubrace.DROW) {
                    if (isRapier(item) || isShortSword(item) || isScimitar(item) || isCrossbow(item)) {
                        return true;
                    }
                } else if (race == com.dndmod.dndmod.character.CharacterRace.ELF) {
                    if (isLongSword(item) || isShortSword(item) || isScimitar(item) || isBow(item)) {
                        return true;
                    }
                }
                
                if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.VALOR_BONUS_PROFICIENCIES)) {
                    if (cat == WeaponCategory.MARTIAL) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}

package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.DamageRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public abstract class Spell {
    private final String id;
    private final String name;
    private final MagicSchool school;
    private final int level; // 0 = Cantrip, 1-5
    private final boolean verbal;
    private final boolean somatic;
    private final boolean material;
    private final ItemStack requiredMaterialItem;
    private final int emeraldCost;
    private final boolean requiresConcentration;
    private final boolean isRitual;
    private final boolean guaranteedHit;
    private final AbilityType savingThrowStat; // null if none
    private final double rangeFeet; // Touch or feet
    private final DamageType primaryDamageType;
    private final Set<CharacterClass> allowedClasses;

    public static final double FEET_PER_BLOCK = 3.0D;

    public enum AoEShape {
        NONE,
        SPHERE,
        CONE,
        LINE,
        CYLINDER,
        CUBE
    }

    public enum TargetingMode {
        NONE,
        SINGLE,
        MULTI
    }

    public Spell(String id, String name, MagicSchool school, int level,
                 boolean verbal, boolean somatic, boolean material,
                 ItemStack requiredMaterialItem, int emeraldCost,
                 boolean requiresConcentration, boolean isRitual, boolean guaranteedHit,
                 AbilityType savingThrowStat, double rangeFeet, DamageType primaryDamageType,
                 Set<CharacterClass> allowedClasses) {
        this.id = id;
        this.name = name;
        this.school = school;
        this.level = level;
        this.verbal = verbal;
        this.somatic = somatic;
        this.material = material;
        this.requiredMaterialItem = requiredMaterialItem != null ? requiredMaterialItem : ItemStack.EMPTY;
        this.emeraldCost = emeraldCost;
        this.requiresConcentration = requiresConcentration;
        this.isRitual = isRitual;
        this.guaranteedHit = guaranteedHit;
        this.savingThrowStat = savingThrowStat;
        this.rangeFeet = rangeFeet;
        this.primaryDamageType = primaryDamageType;
        this.allowedClasses = allowedClasses;
    }

    public String getId() { return id; }
    public String getName() { return net.minecraft.network.chat.Component.translatable("spell.dndmod." + id).getString(); }
    public String getDescription() { return ""; }
    public String getIconPreset() { return ""; }
    public MagicSchool getSchool() { return school; }
    public int getLevel() { return level; }
    public boolean isBonusAction() { return false; }
    public boolean isVerbal() { return verbal; }
    public boolean isSomatic() { return somatic; }
    public boolean isMaterial() { return material; }
    public ItemStack getRequiredMaterialItem() { return requiredMaterialItem; }
    public int getEmeraldCost() { return emeraldCost; }
    public boolean isRequiresConcentration() { return requiresConcentration; }
    public boolean isRitual() { return isRitual; }
    public boolean isRequiresSight() { return false; }
    public boolean isGuaranteedHit() { return guaranteedHit; }
    public AbilityType getSavingThrowStat() { return savingThrowStat; }
    public double getRangeFeet() { return rangeFeet; }

    /**
     * Хук завершения концентрации на заклинании (вызывается из {@link ConcentrationManager}).
     */
    public void onConcentrationEnd(ServerPlayer caster) {
    }

    public int modifyCantripDamageIfNeeded(Player caster, int baseDamage) {
        if (this.getLevel() == 0 && this.getAllowedClasses().contains(CharacterClass.CLERIC)) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
            if (data != null && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.POTENT_CANTRIP)) {
                baseDamage += data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
            }
        }
        return baseDamage;
    }

    public static boolean shouldSculpt(LivingEntity target, ServerPlayer caster) {
        if (caster == null || target == null) return false;
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        if (data == null) return false;
        if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD 
            && com.dndmod.dndmod.character.SubclassIdentifiers.SCHOOL_OF_EVOCATION.equals(data.getCharacterSubclass()) 
            && data.getLevel() >= 2) {
            return com.dndmod.dndmod.event.ModEvents.isFriendlyTo(target, caster);
        }
        return false;
    }

    public static boolean hasPotentCantrip(ServerPlayer caster) {
        if (caster == null) return false;
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        return data != null && data.isCharacterCreated()
                && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD
                && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.POTENT_CANTRIP_WIZARD);
    }

    public static int modifyDamageWithEmpoweredEvocation(Player caster, Spell spell, int baseDamage) {
        if (caster == null || spell == null) return baseDamage;
        if (spell.getSchool() != MagicSchool.EVOCATION) return baseDamage;
        
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        if (data != null && data.isCharacterCreated() 
            && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WIZARD
            && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EMPOWERED_EVOCATION)) {
            baseDamage += data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.INTELLIGENCE);
        }
        return baseDamage;
    }

    public static double getSpellRange(Player caster, Spell spell) {
        double defaultRange = feetToBlocks(spell.getRangeFeet());
        if (spell.getId().equals("eldritch_blast") && caster != null) {
            boolean hasSpear = false;
            if (caster.level().isClientSide()) {
                hasSpear = com.dndmod.dndmod.util.ClientBridge.hasEldritchInvocation("eldritch_spear");
            } else {
                com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
                hasSpear = data != null && data.isCharacterCreated() && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                    && data.hasEldritchInvocation("eldritch_spear");
            }
            if (hasSpear) {
                defaultRange = 150.0;
            }
        }
        if (caster != null) {
            boolean isDistant = false;
            if (caster.level().isClientSide()) {
                isDistant = "distant_spell".equals(com.dndmod.dndmod.util.ClientBridge.getActiveMetamagic());
            } else {
                isDistant = "distant_spell".equals(caster.getPersistentData().getString("ActiveMetamagic"));
            }
            if (isDistant) {
                if (defaultRange <= 0.0) {
                    defaultRange = 10.0; // 30 feet (10 blocks) for Touch
                } else {
                    defaultRange *= 2.0; // Double range
                }
            }
        }
        if (caster != null && caster.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) {
            if (defaultRange > 4.5) {
                return 4.5;
            }
        }
        return defaultRange;
    }
    public DamageType getPrimaryDamageType() { return primaryDamageType; }
    public Set<CharacterClass> getAllowedClasses() { return allowedClasses; }

    public boolean isHarmful() {
        return primaryDamageType != null;
    }

    public boolean isHealingSpell() {
        return false;
    }

    public static int healTarget(ServerPlayer caster, LivingEntity target, int amount, Spell spell, int castLevel) {
        if (target == null || !target.isAlive()) return 0;
        
        int finalHeal = amount;
        
        CharacterData data = CharacterCapability.getCharacterData(caster);
        boolean hasDisciple = data != null && data.isCharacterCreated() 
                && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DISCIPLE_OF_LIFE);
        
        if (hasDisciple && spell.isHealingSpell() && castLevel >= 1) {
            finalHeal += 2 + castLevel;
        }
        
        target.heal((float) finalHeal);
        
        // Blessed Healer check
        boolean hasBlessedHealer = data != null && data.isCharacterCreated()
                && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.BLESSED_HEALER);
        
        if (hasBlessedHealer && spell.isHealingSpell() && castLevel >= 1 && target != caster) {
            if (!caster.getPersistentData().getBoolean("BlessedHealerTriggeredThisCast")) {
                caster.getPersistentData().putBoolean("BlessedHealerTriggeredThisCast", true);
                int selfHeal = 2 + castLevel;
                caster.heal((float) selfHeal);
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Благословенный целитель: жрец " + caster.getName().getString() + " восстановил себе " + selfHeal + " ОЗ.", caster);
                
                if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                            caster.getX(), caster.getY() + 1.0, caster.getZ(),
                            5, 0.2, 0.3, 0.2, 0.05
                    );
                }
            }
        }
        
        return finalHeal;
    }

    public abstract AoEShape getAoEShape();
    public abstract double getAoESizeFeet(); // Radius for Sphere, Length for Cone/Line
    public double getAoEHeightFeet() { return 0; }
    public double getAoEWidthFeet() { return 6.0; }
    public double getAoEAngleDeg() { return 30.0; }

    public abstract void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel);

    // --- Validation Helpers ---

    public boolean canCast(Player player, CharacterData data) {
        if (player.isCreative()) {
            return true;
        }
        boolean isSubtle = "subtle_spell".equals(player.getPersistentData().getString("ActiveMetamagic"));

        // ФИКС БАГА: Запрет колдовства в доспехах без владения ранее проверялся только при somatic && !isSubtle.
        // По PHB (с. 144, 201) доспехи без владения блокируют ЛЮБЫЕ заклинания (даже чисто вербальные и с Subtle Spell).
        if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, data.getCharacterClass())) {
            player.displayClientMessage(Component.translatable("message.dndmod.somatic_armor_restricted"), true);
            return false;
        }

        // 1. Verbal components check
        if (verbal && !isSubtle) {
            if (player.getPersistentData().getBoolean("Silenced") 
                    || player.getPersistentData().getInt("SilenceTicks") > 0 
                    || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.SILENCED) 
                    || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED) 
                    || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED)
                    || player.getPersistentData().contains("PetrifiedTicks")) {
                player.displayClientMessage(Component.translatable("message.dndmod.verbal_restricted_generic"), true);
                return false;
            }
            if (player.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)) {
                player.displayClientMessage(Component.translatable("message.dndmod.verbal_restricted_generic"), true);
                return false;
            }
        }

        // 2. Somatic components check
        if (somatic && !isSubtle) {
            ItemStack mainHand = player.getMainHandItem();
            if (!mainHand.isEmpty() && !isSpellcastingFocusFor(player, mainHand) && !mainHand.is(com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get()) && !mainHand.is(com.dndmod.dndmod.item.ModItems.FIREBALL_SCROLL.get()) && !mainHand.is(com.dndmod.dndmod.item.ModItems.FIREBOLT_SCROLL.get()) && !mainHand.is(com.dndmod.dndmod.item.ModItems.MAGIC_MISSILE_SCROLL.get()) && !mainHand.is(com.dndmod.dndmod.item.ModItems.MISTY_STEP_SCROLL.get()) && !mainHand.is(com.dndmod.dndmod.item.ModItems.SCORCHING_RAY_SCROLL.get())) {
                player.displayClientMessage(Component.translatable("message.dndmod.somatic_hand_busy"), true);
                return false;
            }
        }

        // 3. Material components check
        if (material && !requiredMaterialItem.isEmpty()) {
            boolean hasFocus = hasSpellcastingFocus(player);
            boolean needsItem = !hasFocus || emeraldCost > 0;
            if (needsItem) {
                // Check if player has the items in inventory
                int count = 0;
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack invStack = player.getInventory().getItem(i);
                    if (ItemStack.isSameItemSameComponents(invStack, requiredMaterialItem)) {
                        count += invStack.getCount();
                    } else {
                        count += getBundleMaterialCount(invStack, requiredMaterialItem);
                    }
                }

                // Scan inactive hotbars stored in player's NBT
                int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
                net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
                for (int layout = 0; layout <= 2; layout++) {
                    if (layout == activeLayout) continue;

                    String key = switch (layout) {
                        case 1 -> "DndHotbarAction";
                        case 2 -> "DndHotbarBonus";
                        default -> "DndHotbarNormal";
                    };
                    if (tag.contains(key, 9)) {
                        net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                        for (int i = 0; i < list.size(); i++) {
                            net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                            if (itemTag.contains("Item", 10)) {
                                net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                                ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                                if (!stackInLayout.isEmpty()) {
                                    if (ItemStack.isSameItemSameComponents(stackInLayout, requiredMaterialItem)) {
                                        count += stackInLayout.getCount();
                                    } else {
                                        count += getBundleMaterialCount(stackInLayout, requiredMaterialItem);
                                    }
                                }
                            }
                        }
                    }
                }

                if (count < requiredMaterialItem.getCount()) {
                    player.displayClientMessage(Component.translatable("message.dndmod.missing_material", requiredMaterialItem.getHoverName()), true);
                    return false;
                }
            }
        }

        return true;
    }

    // ФИКС БАГА: Игрок не мог использовать материальные компоненты из мешочка (Bundle), если кастовал заклинание без фокусировки.
    // ПРИЧИНА СБОЯ: Система проверки и расхода материальных компонентов сканировала только непосредственные слоты инвентаря игрока и игнорировала вложенные предметы в Bundle.
    private int getBundleMaterialCount(ItemStack stack, ItemStack target) {
        if (stack.isEmpty()) return 0;
        net.minecraft.world.item.component.BundleContents bundle = stack.get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS);
        if (bundle == null) return 0;
        int count = 0;
        for (ItemStack inner : bundle.items()) {
            if (!inner.isEmpty() && ItemStack.isSameItemSameComponents(inner, target)) {
                count += inner.getCount();
            }
        }
        return count;
    }

    private int consumeFromBundle(ItemStack bundleStack, ItemStack target, int toRemove) {
        if (bundleStack.isEmpty() || toRemove <= 0) return toRemove;
        net.minecraft.world.item.component.BundleContents bundle = bundleStack.get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS);
        if (bundle == null) return toRemove;

        java.util.List<ItemStack> items = new java.util.ArrayList<>();
        for (ItemStack inner : bundle.items()) {
            items.add(inner.copy());
        }

        boolean changed = false;
        for (int i = 0; i < items.size(); i++) {
            ItemStack inner = items.get(i);
            if (!inner.isEmpty() && ItemStack.isSameItemSameComponents(inner, target)) {
                int count = inner.getCount();
                if (count >= toRemove) {
                    inner.shrink(toRemove);
                    toRemove = 0;
                    changed = true;
                    break;
                } else {
                    toRemove -= count;
                    inner.setCount(0);
                    changed = true;
                }
            }
        }

        if (changed) {
            items.removeIf(ItemStack::isEmpty);
            bundleStack.set(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS, new net.minecraft.world.item.component.BundleContents(items));
        }

        return toRemove;
    }

    public void consumeMaterials(Player player) {
        if (player.isCreative()) {
            return;
        }
        if (material && !requiredMaterialItem.isEmpty()) {
            boolean hasFocus = hasSpellcastingFocus(player);
            boolean needsItem = !hasFocus || emeraldCost > 0;
            if (needsItem) {
                int toRemove = requiredMaterialItem.getCount();
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    if (toRemove <= 0) break;
                    ItemStack invStack = player.getInventory().getItem(i);
                    if (ItemStack.isSameItemSameComponents(invStack, requiredMaterialItem)) {
                        int count = invStack.getCount();
                        if (count >= toRemove) {
                            invStack.shrink(toRemove);
                            toRemove = 0;
                        } else {
                            toRemove -= count;
                            invStack.setCount(0);
                        }
                    } else {
                        toRemove = consumeFromBundle(invStack, requiredMaterialItem, toRemove);
                    }
                }

                // If items still need to be consumed, consume from inactive layout NBT lists
                if (toRemove > 0) {
                    int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
                    net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
                    for (int layout = 0; layout <= 2; layout++) {
                        if (layout == activeLayout) continue;
                        if (toRemove <= 0) break;

                        String key = switch (layout) {
                            case 1 -> "DndHotbarAction";
                            case 2 -> "DndHotbarBonus";
                            default -> "DndHotbarNormal";
                        };
                        if (tag.contains(key, 9)) {
                            net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                            boolean changed = false;
                            for (int i = 0; i < list.size(); i++) {
                                net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                                if (itemTag.contains("Item", 10)) {
                                    net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                                    ItemStack stackInLayout = ItemStack.parseOptional(player.registryAccess(), cTag);
                                    if (!stackInLayout.isEmpty()) {
                                        if (ItemStack.isSameItemSameComponents(stackInLayout, requiredMaterialItem)) {
                                            int count = stackInLayout.getCount();
                                            if (count >= toRemove) {
                                                stackInLayout.shrink(toRemove);
                                                toRemove = 0;
                                                net.minecraft.nbt.Tag savedTag = stackInLayout.saveOptional(player.registryAccess());
                                                if (savedTag instanceof net.minecraft.nbt.CompoundTag newCTag) {
                                                    itemTag.put("Item", newCTag);
                                                } else {
                                                    itemTag.remove("Item");
                                                }
                                                changed = true;
                                                break;
                                            } else {
                                                toRemove -= count;
                                                stackInLayout.setCount(0);
                                                itemTag.remove("Item");
                                                changed = true;
                                            }
                                        } else {
                                            int prevToRemove = toRemove;
                                            toRemove = consumeFromBundle(stackInLayout, requiredMaterialItem, toRemove);
                                            if (toRemove != prevToRemove) {
                                                net.minecraft.nbt.Tag savedTag = stackInLayout.saveOptional(player.registryAccess());
                                                if (savedTag instanceof net.minecraft.nbt.CompoundTag newCTag) {
                                                    itemTag.put("Item", newCTag);
                                                } else {
                                                    itemTag.remove("Item");
                                                }
                                                changed = true;
                                            }
                                        }
                                    }
                                }
                            }
                            if (changed) {
                                tag.put(key, list);
                            }
                        }
                    }
                }
            }
        }
    }

    public static boolean isSpellcastingFocus(ItemStack stack) {
        if (stack.isEmpty()) return false;
        net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null && customData.copyTag().getBoolean("IsSpellcastingFocus")) {
            return true;
        }
        String path = stack.getItem().builtInRegistryHolder().key().location().getPath();
        return path.contains("focus") || path.contains("staff") || path.contains("magic_wand");
    }

    public static boolean isSpellcastingFocusFor(Player player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (isSpellcastingFocus(stack)) return true;
        // Музыкальные инструменты барда (лютня, лира, флейта — все наследуют LuteItem) служат фокусировкой только бардам.
        if (stack.getItem() instanceof com.dndmod.dndmod.item.LuteItem && player != null) {
            if (player.level().isClientSide()) {
                return com.dndmod.dndmod.util.ClientBridge.isLocalPlayer(player)
                        && com.dndmod.dndmod.client.ClientCharacterData.characterCreated
                        && com.dndmod.dndmod.client.ClientCharacterData.characterClass == CharacterClass.BARD;
            }
            CharacterData data = CharacterCapability.getCharacterData(player);
            return data != null && data.isCharacterCreated() && data.getCharacterClass() == CharacterClass.BARD;
        }
        return false;
    }

    public static boolean hasSpellcastingFocus(Player player) {
        if (isSpellcastingFocusFor(player, player.getMainHandItem()) || isSpellcastingFocusFor(player, player.getOffhandItem())) {
            return true;
        }
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            ItemStack layout0Item = com.dndmod.dndmod.event.ModEvents.getNormalHotbarItem(player, player.getInventory().selected);
            if (isSpellcastingFocusFor(player, layout0Item)) {
                return true;
            }
        }
        return false;
    }

    public TargetingMode getTargetingMode(int casterLevel) {
        return switch (id) {
            case "hunters_mark", "blessing_of_the_trickster", "poison_spray" -> TargetingMode.SINGLE;
            case "eldritch_blast" -> casterLevel >= 5 ? TargetingMode.MULTI : TargetingMode.NONE;
            case "magic_missile", "longstrider", "feather_fall", "invisibility", "greater_invisibility",
                 "stoneskin", "death_ward", "rally", "feinting_attack", "bardic_inspiration",
                 "combat_inspiration", "lay_on_hands", "natures_wrath", "abjure_enemy",
                 "vow_of_enmity", "war_gods_blessing", "preserve_life", "projected_ward",
                 "crown_of_madness", "heat_metal", "freedom_of_movement", "enlarge", "reduce",
                 "scorching_ray", "water_walk", "water_breathing", "vampiric_touch",
                 "gaseous_form", "polymorph", "blight", "beacon_of_hope",
                 "cure_wounds", "healing_word", "spider_climb", "bless", "jump" -> TargetingMode.MULTI;
            default -> TargetingMode.NONE;
        };
    }

    public int getMaxTargets(int castLevel, int casterLevel) {
        return switch (id) {
            case "magic_missile" -> 3 + Math.max(0, castLevel - 1);
            case "eldritch_blast" -> 2;
            case "feather_fall", "preserve_life" -> 5;
            case "invisibility" -> 1 + Math.max(0, castLevel - 2);
            case "longstrider" -> Math.max(1, castLevel);
            case "bless" -> 3 + Math.max(0, castLevel - 1);
            case "scorching_ray" -> 3 + Math.max(0, castLevel - 2);
            case "water_walk", "water_breathing" -> 10;
            case "beacon_of_hope" -> 1024;
            default -> 1;
        };
    }

    public boolean isSelfTargetableOnAirRightClick() {
        return switch (id) {
            case "feather_fall", "invisibility", "greater_invisibility", "enlarge", "reduce",
                 "water_walk", "water_breathing", "vampiric_touch", "gaseous_form", "stoneskin",
                 "death_ward", "lay_on_hands", "longstrider", "cure_wounds", "healing_word",
                 "spider_climb", "bless", "jump", "crown_of_madness", "beacon_of_hope",
                 "freedom_of_movement", "polymorph" -> true;
            default -> false;
        };
    }

    public static double feetToBlocks(double feet) {
        return feet / FEET_PER_BLOCK;
    }

    // --- AoE Shape Target Scanning ---

    public List<LivingEntity> getAoETargets(ServerPlayer caster, Vec3 origin, Vec3 direction) {
        return getAoETargets(caster, origin, direction, true);
    }

    public List<LivingEntity> getAoETargets(ServerPlayer caster, Vec3 origin, Vec3 direction, boolean debugVisualize) {
        double sizeBlocks = feetToBlocks(getAoESizeFeet());
        double widthBlocks = feetToBlocks(getAoEWidthFeet());
        double heightBlocks = feetToBlocks(getAoEHeightFeet());
        double halfAngleDeg = getAoEAngleDeg();

        java.util.Set<BlockPos> affectedBlocks = AoEGeometryHelper.calculateArea(
                caster.level(), getAoEShape(), origin, direction,
                sizeBlocks, widthBlocks, heightBlocks, halfAngleDeg, debugVisualize);

        if (affectedBlocks.isEmpty()) {
            return new ArrayList<>();
        }

        // Caster can also be affected by their own AoE (e.g. Fireball)
        return AoEGeometryHelper.findAffectedEntities(caster.level(), affectedBlocks, null);
    }
}

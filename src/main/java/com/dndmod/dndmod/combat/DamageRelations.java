package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.CharacterSubrace;
import com.dndmod.dndmod.character.DragonAncestry;
import com.dndmod.dndmod.capability.CharacterCapability;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Ghast;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public class DamageRelations {

    private static final java.util.EnumMap<DamageType, String> DAMPEN_ELEMENTS_KEYS = new java.util.EnumMap<>(DamageType.class);
    static {
        for (DamageType t : DamageType.values()) {
            DAMPEN_ELEMENTS_KEYS.put(t, "DampenElements_" + t.name() + "_Ticks");
        }
    }

    public static class Result {
        public final int finalDamage;
        public final String relationText;
        public final boolean isModified;

        public Result(int finalDamage, String relationText, boolean isModified) {
            this.finalDamage = finalDamage;
            this.relationText = relationText;
            this.isModified = isModified;
        }
    }

    public static DamageType resolveDamageType(LivingIncomingDamageEvent event) {
        var src = event.getSource();
        var attacker = src.getEntity();
        
        if (attacker instanceof Player player && player.getPersistentData().getBoolean("LightningArrowActiveAttack")) {
            return DamageType.LIGHTNING;
        }
        
        // 1. Direct projectile entity
        if (src.getDirectEntity() != null) {
            var direct = src.getDirectEntity();
            if (direct instanceof net.minecraft.world.entity.projectile.Snowball) {
                return DamageType.COLD;
            } else if (direct instanceof net.minecraft.world.entity.projectile.ThrownEnderpearl) {
                return DamageType.FORCE;
            } else if (direct instanceof net.minecraft.world.entity.projectile.ShulkerBullet) {
                return DamageType.FORCE;
            } else if (direct instanceof net.minecraft.world.entity.projectile.SmallFireball ||
                    direct instanceof net.minecraft.world.entity.projectile.LargeFireball ||
                    direct instanceof net.minecraft.world.entity.projectile.DragonFireball) {
                return DamageType.FIRE;
            } else if (direct instanceof net.minecraft.world.entity.projectile.LlamaSpit) {
                return DamageType.POISON;
            } else if (direct instanceof net.minecraft.world.entity.projectile.WitherSkull) {
                return DamageType.NECROTIC;
            } else if (direct instanceof net.minecraft.world.entity.projectile.ThrownTrident) {
                return DamageType.PIERCING;
            } else if (direct instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                return DamageType.getArrowDamageType(arrow);
            }
        }

        // 2. Living attacker (player or mob)
        if (attacker instanceof LivingEntity livingAttacker) {
            if (livingAttacker instanceof Player player) {
                var weapon = player.getMainHandItem();
                return DamageType.getItemDamageType(weapon);
            } else if (livingAttacker instanceof net.minecraft.world.entity.monster.Creeper creeper) {
                return creeper.isPowered() ? DamageType.LIGHTNING : DamageType.BLUDGEONING;
            } else {
                return DamageType.getMobAttackDamageType(livingAttacker);
            }
        }

        // 3. Environmental / non-living sources
        if (src.is(net.minecraft.world.damagesource.DamageTypes.FALL)) {
            return DamageType.BLUDGEONING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.DROWN)) {
            return DamageType.NECROTIC;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            return DamageType.BLUDGEONING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)) {
            return DamageType.BLUDGEONING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.STARVE)) {
            return DamageType.BLUDGEONING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)) {
            return DamageType.FORCE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE)) {
            return DamageType.FIRE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE)) {
            return DamageType.FIRE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) {
            return DamageType.FIRE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.CAMPFIRE)) {
            return DamageType.FIRE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR)) {
            return DamageType.FIRE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.WITHER)) {
            return DamageType.NECROTIC;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)) {
            return DamageType.PIERCING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)) {
            return DamageType.SLASHING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.STALAGMITE)) {
            return DamageType.PIERCING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.FALLING_STALACTITE)) {
            return DamageType.PIERCING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT)) {
            return DamageType.LIGHTNING;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) {
            return DamageType.THUNDER;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.DRAGON_BREATH)) {
            return DamageType.FORCE;
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.EXPLOSION)
                || src.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_EXPLOSION)) {
            var dim = event.getEntity().level().dimension();
            if (dim == net.minecraft.world.level.Level.NETHER || dim == net.minecraft.world.level.Level.END) {
                return DamageType.FIRE;
            } else {
                return DamageType.BLUDGEONING;
            }
        } else if (src.is(net.minecraft.world.damagesource.DamageTypes.MAGIC)
                || src.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)) {
            if (event.getEntity().hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
                return DamageType.POISON;
            } else if (event.getEntity().isInvertedHealAndHarm()) {
                return DamageType.RADIANT;
            } else {
                return DamageType.NECROTIC;
            }
        }

        return DamageType.BLUDGEONING;
    }

    public static boolean isImmune(LivingEntity entity, DamageType type) {
        if (entity == null || type == null) return false;

        if (com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.hasCustomImmunity(entity, type)) {
            return true;
        }

        // Petrified: Immune to Poison
        if (entity.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED) || entity.getPersistentData().contains("PetrifiedTicks")) {
            if (type == DamageType.POISON) {
                return true;
            }
        }

        // 1. Mob Immunities
        if (!(entity instanceof Player)) {
            // Creeper, Guardian, Elder Guardian, Iron Golem: Immune to LIGHTNING
            if (type == DamageType.LIGHTNING && (entity instanceof net.minecraft.world.entity.monster.Creeper || entity instanceof net.minecraft.world.entity.monster.Guardian || entity instanceof net.minecraft.world.entity.animal.IronGolem)) {
                return true;
            }

            // Undead, Cave Spider, Ghast, Iron Golem, Ravager, Pillager, Vindicator, Evoker, Witch: Immune to POISON
            if (type == DamageType.POISON) {
                if (entity instanceof WitherBoss) {
                    return false;
                }
                if (entity.isInvertedHealAndHarm() ||
                    entity instanceof Zombie ||
                    entity instanceof AbstractSkeleton ||
                    entity instanceof net.minecraft.world.entity.monster.WitherSkeleton ||
                    entity instanceof net.minecraft.world.entity.monster.CaveSpider ||
                    entity instanceof Ghast ||
                    entity instanceof net.minecraft.world.entity.animal.IronGolem ||
                    entity instanceof net.minecraft.world.entity.monster.Ravager ||
                    entity instanceof net.minecraft.world.entity.monster.Pillager ||
                    entity instanceof net.minecraft.world.entity.monster.Vindicator ||
                    entity instanceof net.minecraft.world.entity.monster.Evoker ||
                    entity instanceof net.minecraft.world.entity.monster.Witch ||
                    (entity instanceof net.minecraft.world.entity.animal.Bee && entity.getPersistentData().getBoolean("TamedByGnome"))) {
                    return true;
                }
            }

            // Slime and Magma Cube: Immune to ACID
            if (type == DamageType.ACID) {
                if (entity instanceof net.minecraft.world.entity.monster.Slime) {
                    return true;
                }
            }

            // Nether creatures (Blaze, Slime/Magma Cube, Ghast, Piglin Brute): Immune to FIRE
            if (type == DamageType.FIRE) {
                if (entity instanceof Blaze ||
                    entity instanceof net.minecraft.world.entity.monster.Slime ||
                    entity instanceof Ghast ||
                    entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute ||
                    entity instanceof net.minecraft.world.entity.monster.ZombifiedPiglin ||
                    entity instanceof WitherBoss) {
                    return true;
                }
            }

            // Wither, Wither Skeleton, Iron Golem: Immune to NECROTIC
            if (type == DamageType.NECROTIC) {
                if (entity instanceof WitherBoss ||
                    entity instanceof WitherSkeleton ||
                    entity instanceof net.minecraft.world.entity.animal.IronGolem ||
                    entity instanceof net.minecraft.world.entity.monster.Drowned) {
                    return true;
                }
            }

            // Ravager, Pillager, Vindicator, Evoker, Witch: Immune to COLD
            if (type == DamageType.COLD) {
                if (entity instanceof net.minecraft.world.entity.monster.Ravager ||
                    entity instanceof net.minecraft.world.entity.monster.Pillager ||
                    entity instanceof net.minecraft.world.entity.monster.Vindicator ||
                    entity instanceof net.minecraft.world.entity.monster.Evoker ||
                    entity instanceof net.minecraft.world.entity.monster.Witch) {
                    return true;
                }
            }

            // Evoker, Shulker: Immune to FORCE
            if (type == DamageType.FORCE) {
                if (entity instanceof net.minecraft.world.entity.monster.Evoker ||
                    entity instanceof net.minecraft.world.entity.monster.Shulker) {
                    return true;
                }
            }
        }


        // 2. Player Immunities & Wild Shape Form Immunities
        if (entity instanceof Player player) {
            String activeForm = player.getPersistentData().getString("ActiveWildShape");
            if (!activeForm.isEmpty()) {
                if (type == DamageType.FIRE && ("strider".equals(activeForm) || "blaze".equals(activeForm))) return true;
                if (type == DamageType.LIGHTNING && ("guardian".equals(activeForm) || "creeper".equals(activeForm))) return true;
                if (type == DamageType.POISON && ("spider".equals(activeForm) || "ravager".equals(activeForm))) return true;
            }
        }
        return false;
    }

    public static boolean isResistant(LivingEntity entity, DamageType type) {
        if (entity == null || type == null) return false;

        if (com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.hasCustomResistance(entity, type)) {
            return true;
        }

        net.minecraft.nbt.CompoundTag nbt = entity.getPersistentData();
        if (nbt.contains("GaseousFormExpiry")) {
            if (type != DamageType.FORCE && type != DamageType.PSYCHIC) {
                return true;
            }
        }

        // ФИКС БАГА: Сопротивления Огненного и Ледяного щита не отображались в GUI/оверлее.
        // ПРИЧИНА СБОЯ: На клиенте время действия FireShieldExpiry/IceShieldExpiry синхронизировалось как 1L.
        // Из-за этого проверка getGameTime() < expiry проваливалась на клиенте, возвращая false.
        // РЕШЕНИЕ: На стороне клиента (isClientSide()) проверяем только наличие тега в NBT, игнорируя точное серверное время.
        if (nbt.contains("FireShieldExpiry")) {
            long expiry = nbt.getLong("FireShieldExpiry");
            if (entity.level().isClientSide() || entity.level().getGameTime() < expiry) {
                if (type == DamageType.COLD) {
                    return true;
                }
            }
        }
        if (nbt.contains("IceShieldExpiry")) {
            long expiry = nbt.getLong("IceShieldExpiry");
            if (entity.level().isClientSide() || entity.level().getGameTime() < expiry) {
                if (type == DamageType.FIRE) {
                    return true;
                }
            }
        }

        if (nbt.getInt(DAMPEN_ELEMENTS_KEYS.get(type)) > 0) {
            return true;
        }

        if (entity instanceof Player player) {
            String activeForm = nbt.getString("ActiveWildShape");
            if (!activeForm.isEmpty() && type == DamageType.COLD && ("guardian".equals(activeForm) || "ravager".equals(activeForm))) {
                return true;
            }
        }

        if (nbt.getInt("WildMagicAllResistanceTicks") > 0) {
            return true;
        }

        if (entity.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE) && type == DamageType.FIRE) {
            return true;
        }

        if (entity.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)) {
            String resType = nbt.getString("ResistanceEffectType");
            if (!resType.isEmpty()) {
                if ("slashing".equals(resType) && type == DamageType.SLASHING) return true;
                if ("bludgeoning".equals(resType) && type == DamageType.BLUDGEONING) return true;
                if ("piercing".equals(resType) && type == DamageType.PIERCING) return true;
            }
        }
        CharacterData playerData = (entity instanceof Player player) ? CharacterCapability.getCharacterData(player) : null;
        if (nbt.getInt("RageTicks") > 0) {
            if (entity instanceof Player player && playerData != null && playerData.hasSubclassOption("totem_bear")
                    && com.dndmod.dndmod.event.ModEvents.isWearingAccessory(player, com.dndmod.dndmod.item.ModItems.BEAR_TOOTH_NECKPLACE.get())) {
                if (type != DamageType.PSYCHIC) {
                    return true;
                }
            }
            if (type == DamageType.BLUDGEONING || type == DamageType.PIERCING || type == DamageType.SLASHING) {
                return true;
            }
        }
        if (nbt.getInt("StoneskinTicks") > 0) {
            if (type == DamageType.BLUDGEONING || type == DamageType.PIERCING || type == DamageType.SLASHING) {
                return true;
            }
        }
        if (nbt.getInt("ElementalAffinityTicks") > 0 && entity instanceof Player player) {
            String ancestryStr = player.level().isClientSide()
                    ? com.dndmod.dndmod.util.ClientBridge.getDragonAncestry()
                    : ((playerData != null && playerData.isCharacterCreated()) ? playerData.getDragonAncestry() : "");
            DragonAncestry ancestry = DragonAncestry.fromId(ancestryStr);
            if (ancestry != DragonAncestry.NONE && type == ancestry.getDamageType()) {
                return true;
            }
        }

        // 1. Player Racial Resistances
        if (entity instanceof Player player) {
            if (com.dndmod.dndmod.character.WizardSchoolMechanicsManager.hasTransmutersStoneResistance(player, type)) {
                return true;
            }
            boolean hasInuredToUndead = player.level().isClientSide()
                    ? com.dndmod.dndmod.util.ClientBridge.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.INURED_TO_UNDEAD)
                    : (playerData != null && playerData.isCharacterCreated() && playerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.INURED_TO_UNDEAD));
            if (hasInuredToUndead && type == DamageType.NECROTIC) {
                return true;
            }

            if (playerData != null && playerData.isCharacterCreated()) {
                if (playerData.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK) {
                    if (com.dndmod.dndmod.character.SubclassIdentifiers.GREAT_OLD_ONE_PATRON.equals(playerData.getCharacterSubclass())
                            && playerData.getLevel() >= 10 && type == DamageType.PSYCHIC) {
                        return true;
                    }
                    if (com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(playerData.getCharacterSubclass())
                            && playerData.getLevel() >= 10) {
                        String activeRes = playerData.getFiendishResilienceType();
                        if (activeRes != null && !activeRes.isEmpty() && type.name().equalsIgnoreCase(activeRes)) {
                            return true;
                        }
                    }
                }

                CharacterRace race = playerData.getCharacterRace();
                CharacterSubrace subrace = playerData.getCharacterSubrace();
                if (race == CharacterRace.DWARF && type == DamageType.POISON) return true;
                if (race == CharacterRace.TIEFLING && type == DamageType.FIRE) return true;
                if (subrace == CharacterSubrace.STOUT_HALFLING && type == DamageType.POISON) return true;
                if (race == CharacterRace.DRAGONBORN) {
                    DragonAncestry ancestry = DragonAncestry.fromId(playerData.getDragonAncestry());
                    if (ancestry != DragonAncestry.NONE && type == ancestry.getDamageType()) {
                        return true;
                    }
                }
            }
        }

        // 2. Mob Resistances
        if (!(entity instanceof Player)) {
            // Zombie, ZombifiedPiglin: Resistance to NECROTIC
            if (type == DamageType.NECROTIC && (entity instanceof Zombie || entity instanceof net.minecraft.world.entity.monster.ZombifiedPiglin)) {
                return true;
            }

            // Spider: Resistance to POISON
            if (type == DamageType.POISON && (entity instanceof net.minecraft.world.entity.monster.Spider || entity instanceof net.minecraft.world.entity.monster.CaveSpider)) {
                return true;
            }

            // Pufferfish: Resistance to POISON
            if (type == DamageType.POISON && entity instanceof net.minecraft.world.entity.animal.Pufferfish) {
                return true;
            }

            // Skeleton: Resistance to PIERCING, SLASHING, NECROTIC
            if (entity instanceof AbstractSkeleton && !(entity instanceof WitherSkeleton)) {
                if (type == DamageType.PIERCING || type == DamageType.SLASHING || type == DamageType.NECROTIC) {
                    return true;
                }
            }

            // Enderman: Resistance to FORCE
            if (type == DamageType.FORCE && entity instanceof net.minecraft.world.entity.monster.EnderMan) {
                return true;
            }

            // Piglin: Resistance to FIRE, POISON
            if (entity instanceof net.minecraft.world.entity.monster.piglin.Piglin && !(entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute)) {
                if (type == DamageType.FIRE || type == DamageType.POISON) {
                    return true;
                }
            }

            // Piglin Brute: Resistance to POISON
            if (type == DamageType.POISON && entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute) {
                return true;
            }

            // Hoglin: Resistance to FIRE, POISON
            if (entity instanceof net.minecraft.world.entity.monster.hoglin.Hoglin) {
                if (type == DamageType.FIRE || type == DamageType.POISON) {
                    return true;
                }
            }

            // Zoglin: Resistance to FIRE, POISON, NECROTIC
            if (entity instanceof net.minecraft.world.entity.monster.Zoglin) {
                if (type == DamageType.FIRE || type == DamageType.POISON || type == DamageType.NECROTIC) {
                    return true;
                }
            }

            // Slime & Magma Cube: Resistance to LIGHTNING
            if (type == DamageType.LIGHTNING && entity instanceof net.minecraft.world.entity.monster.Slime) {
                return true;
            }

            // Silverfish & Endermite: Resistance to POISON, BLUDGEONING
            if (entity instanceof net.minecraft.world.entity.monster.Silverfish || entity instanceof net.minecraft.world.entity.monster.Endermite) {
                if (type == DamageType.POISON || type == DamageType.BLUDGEONING) {
                    return true;
                }
            }

            // Shulker: Resistance to SLASHING, PIERCING, BLUDGEONING
            if (entity instanceof net.minecraft.world.entity.monster.Shulker) {
                if (type == DamageType.SLASHING || type == DamageType.PIERCING || type == DamageType.BLUDGEONING) {
                    return true;
                }
            }

            // Wither Skeleton: Resistance to FIRE, PIERCING, SLASHING
            if (entity instanceof WitherSkeleton) {
                if (type == DamageType.FIRE || type == DamageType.PIERCING || type == DamageType.SLASHING) {
                    return true;
                }
            }

            // Wither Boss: Resistance to PIERCING, SLASHING, POISON, ACID, LIGHTNING
            if (entity instanceof WitherBoss) {
                if (type == DamageType.PIERCING || type == DamageType.SLASHING || type == DamageType.POISON || type == DamageType.ACID || type == DamageType.LIGHTNING) {
                    return true;
                }
            }

            // Blaze, Breeze, Iron Golem, PolarBear, Panda: Resistance to SLASHING
            if (type == DamageType.SLASHING) {
                if (entity instanceof Blaze ||
                    entity instanceof net.minecraft.world.entity.monster.breeze.Breeze ||
                    entity instanceof net.minecraft.world.entity.animal.IronGolem ||
                    entity instanceof net.minecraft.world.entity.animal.PolarBear ||
                    entity instanceof net.minecraft.world.entity.animal.Panda) {
                    return true;
                }
            }

            // Iron Golem: Resistance to PIERCING
            if (type == DamageType.PIERCING) {
                if (entity instanceof net.minecraft.world.entity.animal.IronGolem) {
                    return true;
                }
            }

            // Guardian, Elder Guardian, PolarBear: Resistance to COLD
            if (type == DamageType.COLD) {
                if (entity instanceof net.minecraft.world.entity.monster.Guardian ||
                    entity instanceof net.minecraft.world.entity.animal.PolarBear) {
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean isVulnerable(LivingEntity entity, DamageType type, LivingIncomingDamageEvent event) {
        if (entity == null) return false;
        
        // General damage-type-based vulnerabilities
        if (isVulnerable(entity, type)) {
            return true;
        }
        
        // Ranged vulnerability for Blaze (any projectile)
        if (entity instanceof Blaze) {
            if (event != null && event.getSource().getDirectEntity() != null) {
                return true;
            }
        }
        
        return false;
    }

    public static boolean isVulnerable(LivingEntity entity, DamageType type) {
        if (entity == null || type == null) return false;

        if (com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.hasCustomVulnerability(entity, type)) {
            return true;
        }

        // Petrified: Vulnerable to all damage types except Poison (which is immune)
        if (entity.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED) || entity.getPersistentData().contains("PetrifiedTicks")) {
            return type != DamageType.POISON;
        }

        // Undead: Vulnerable to RADIANT
        if (type == DamageType.RADIANT) {
            if (entity.isInvertedHealAndHarm() ||
                entity instanceof WitherBoss ||
                entity instanceof net.minecraft.world.entity.monster.Drowned ||
                entity instanceof net.minecraft.world.entity.monster.ZombifiedPiglin ||
                entity instanceof net.minecraft.world.entity.monster.Zoglin ||
                entity instanceof net.minecraft.world.entity.monster.Silverfish ||
                entity instanceof net.minecraft.world.entity.monster.Endermite) {
                return true;
            }
        }

        // Влажность (вода/дождь) делает уязвимым к LIGHTNING и COLD любого моба и игрока
        if (type == DamageType.LIGHTNING || type == DamageType.COLD) {
            if (entity.getPersistentData().getInt("WaterVulnerabilityTicks") > 0) {
                return true;
            }
        }

        if (type == DamageType.BLUDGEONING && entity.getPersistentData().getInt("BludgeoningVulnerabilityTicks") > 0) {
            return true;
        }
        if (type == DamageType.PIERCING && entity.getPersistentData().getInt("PiercingVulnerabilityTicks") > 0) {
            return true;
        }
        if (type == DamageType.SLASHING && entity.getPersistentData().getInt("SlashingVulnerabilityTicks") > 0) {
            return true;
        }
        if (type == DamageType.FORCE && entity.getPersistentData().getInt("ForceVulnerabilityTicks") > 0) {
            return true;
        }

        // Player Vulnerabilities
        if (entity instanceof Player player) {
            if (type == DamageType.BLUDGEONING || type == DamageType.SLASHING || type == DamageType.PIERCING) {
                if (player.getPersistentData().getInt("BreezeVulnerabilityTicks") > 0) {
                    return true;
                }
            }
            if (type == DamageType.PIERCING) {
                if (player.getPersistentData().getInt("ElderGuardianFatigueTicks") > 0) {
                    return true;
                }
            }
            if (type == DamageType.SLASHING || type == DamageType.PIERCING) {
                if (player.getPersistentData().getInt("EvokerJawsVulnerabilityTicks") > 0) {
                    return true;
                }
            }
            if (type == DamageType.FORCE || type == DamageType.BLUDGEONING) {
                if (player.getPersistentData().getInt("ShulkerBulletVulnerabilityTicks") > 0) {
                    return true;
                }
            }
        }


        // 1. Mob Vulnerabilities
        if (!(entity instanceof Player)) {
            // Zombie, ZombifiedPiglin: Vulnerability to SLASHING
            if (type == DamageType.SLASHING) {
                if (entity instanceof Zombie || entity instanceof net.minecraft.world.entity.monster.ZombifiedPiglin) {
                    return true;
                }
            }

            // Phantom, Llama, Silverfish, Endermite: Vulnerability to FIRE
            if (type == DamageType.FIRE) {
                if (entity instanceof net.minecraft.world.entity.monster.Phantom ||
                    entity instanceof net.minecraft.world.entity.animal.horse.Llama ||
                    entity instanceof net.minecraft.world.entity.monster.Silverfish ||
                    entity instanceof net.minecraft.world.entity.monster.Endermite) {
                    return true;
                }
            }

            // Piglin and Piglin Brute: Vulnerability to COLD
            if (type == DamageType.COLD && (entity instanceof net.minecraft.world.entity.monster.piglin.Piglin || entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute)) {
                return true;
            }

            // Wolf, PolarBear, Panda, Goat, Llama: Vulnerability to POISON
            if (type == DamageType.POISON) {
                if (entity instanceof net.minecraft.world.entity.animal.Wolf ||
                    entity instanceof net.minecraft.world.entity.animal.PolarBear ||
                    entity instanceof net.minecraft.world.entity.animal.Panda ||
                    entity instanceof net.minecraft.world.entity.animal.goat.Goat ||
                    entity instanceof net.minecraft.world.entity.animal.horse.Llama) {
                    return true;
                }
            }

            // Wither Skeleton, Hoglin, Pufferfish, Zoglin: Vulnerability to FORCE
            if (type == DamageType.FORCE) {
                if (entity instanceof WitherSkeleton ||
                    entity instanceof net.minecraft.world.entity.monster.hoglin.Hoglin ||
                    entity instanceof net.minecraft.world.entity.animal.Pufferfish ||
                    entity instanceof net.minecraft.world.entity.monster.Zoglin) {
                    return true;
                }
            }

            // Blaze, Ghast, Stray, Husk, Slime/MagmaCube: Vulnerability to COLD
            if (type == DamageType.COLD) {
                if (entity instanceof Blaze ||
                    entity instanceof Ghast ||
                    entity instanceof net.minecraft.world.entity.monster.Stray ||
                    entity instanceof net.minecraft.world.entity.monster.Husk ||
                    entity instanceof net.minecraft.world.entity.monster.Slime) {
                    return true;
                }
            }

            // Guardian, Elder Guardian, Ravager, PolarBear, Panda: Vulnerability to PIERCING
            if (type == DamageType.PIERCING) {
                if (entity instanceof net.minecraft.world.entity.monster.Guardian ||
                    entity instanceof net.minecraft.world.entity.monster.Ravager ||
                    entity instanceof net.minecraft.world.entity.animal.PolarBear ||
                    entity instanceof net.minecraft.world.entity.animal.Panda) {
                    return true;
                }
            }

            // Iron Golem: Vulnerability to ACID, BLUDGEONING
            if (entity instanceof net.minecraft.world.entity.animal.IronGolem) {
                if (type == DamageType.ACID || type == DamageType.BLUDGEONING) {
                    return true;
                }
            }

            // Ravager: Vulnerability to BLUDGEONING
            if (type == DamageType.BLUDGEONING) {
                if (entity instanceof net.minecraft.world.entity.monster.Ravager) {
                    return true;
                }
            }
        }

        if (entity instanceof Player player) {
            String activeForm = player.getPersistentData().getString("ActiveWildShape");
            if (!activeForm.isEmpty()) {
                if (type == DamageType.COLD && "blaze".equals(activeForm)) return true;
                if (type == DamageType.PIERCING && ("guardian".equals(activeForm) || "ravager".equals(activeForm))) return true;
                if (type == DamageType.BLUDGEONING && "ravager".equals(activeForm)) return true;
            }
        }

        return false;
    }

    public static Result calculate(LivingEntity entity, DamageType type, int originalDamage) {
        return calculate(entity, type, originalDamage, null);
    }

    public static Result calculate(LivingEntity entity, DamageType type, int originalDamage, LivingIncomingDamageEvent event) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player) {
            boolean hasRes = isResistant(player, type);
            boolean hasVul = isVulnerable(player, type, event);
            boolean hasImm = isImmune(player, type);
            if (hasRes || hasVul || hasImm) {
                com.dndmod.dndmod.event.ModEvents.unlockResistsTutorial(player, hasRes, hasVul, hasImm);
            }
        }

        if (isImmune(entity, type)) {
            return new Result(0, "Immune", true);
        }

        int baseDmg = originalDamage;
        String suffix = null;
        if (entity.getPersistentData().getInt("BreezeVulnerabilityTicks") > 0) {
            int extra = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
            baseDmg += extra;
            suffix = "+ " + extra + " (Уязвимость к Бризу)";
        }

        boolean resistant = isResistant(entity, type);
        boolean vulnerable = isVulnerable(entity, type, event);

        if (resistant && vulnerable) {
            return new Result(baseDmg, suffix != null ? "Сопротивление и Уязвимость компенсированы (" + suffix + ")" : "Resistance and Vulnerability Cancelled", true);
        }

        if (resistant) {
            int finalDmg = (int) Math.ceil(baseDmg / 2.0);
            return new Result(finalDmg, suffix != null ? "Применено Сопротивление (" + suffix + ")" : "Resistance Applied", true);
        }

        if (vulnerable) {
            return new Result(baseDmg * 2, suffix != null ? "Применена Уязвимость (" + suffix + ")" : "Vulnerability Applied", true);
        }

        return new Result(baseDmg, suffix, suffix != null);
    }

    public static void setStatusTick(net.minecraft.world.entity.LivingEntity entity, String key, int value) {
        entity.getPersistentData().putInt(key, value);
        if (entity instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer, new com.dndmod.dndmod.network.packet.SyncVulnerabilityTicksPacket(key, value));
            
            if (value > 0) {
                String lowerKey = key.toLowerCase();
                boolean isVul = lowerKey.contains("vulnerability");
                boolean isRes = lowerKey.contains("resistance") || lowerKey.contains("rage") || lowerKey.contains("stoneskin") || lowerKey.contains("dampenelements");
                boolean isImm = lowerKey.contains("immune");
                if (isVul || isRes || isImm) {
                    com.dndmod.dndmod.event.ModEvents.unlockResistsTutorial(serverPlayer, isRes, isVul, isImm);
                }
            }
        }
    }
}

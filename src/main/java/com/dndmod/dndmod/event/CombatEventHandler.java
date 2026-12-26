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
public class CombatEventHandler {

    @SubscribeEvent
    public static void onMobEffectApplicable(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        handleMobEffectApplicable(event);
        handleEffectApplicable(event);
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        handleLivingIncomingDamageMain(event);
        handleEnderDragonHurt(event);
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onLivingIncomingDamageLowest(LivingIncomingDamageEvent event) {
        handleLivingIncomingDamageDeathSaves(event);
        handleLivingIncomingDamagePost(event);
    }

    @SubscribeEvent
    public static void onAttackEntity(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        handleAttackEntity(event);
        handlePlayerAttack(event);
    }

    public static boolean checkAndConsumeDestructiveWrath(ServerPlayer player, CharacterData data, DamageType dmgType) {
        if (dmgType == DamageType.LIGHTNING || dmgType == DamageType.THUNDER) {
            if (data != null && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DESTRUCTIVE_WRATH) 
                    && data.getClassResourceCharges() > 0) {
                data.setClassResourceCharges(data.getClassResourceCharges() - 1);
                PacketDistributor.sendToPlayer(player, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Разрушительный гнев: Автоматически потрачен заряд Божественного канала. Урон максимизирован.", player);
                return true;
            }
        }
        return false;
    }

    public static void pushTargetAway(net.minecraft.world.entity.LivingEntity source, net.minecraft.world.entity.LivingEntity target, double blocks) {
        net.minecraft.world.phys.Vec3 dir = target.position().subtract(source.position());
        if (dir.x == 0 && dir.z == 0) {
            dir = source.getLookAngle();
        }
        dir = new net.minecraft.world.phys.Vec3(dir.x, 0, dir.z).normalize();
        target.setDeltaMovement(dir.scale(1.2).add(0, 0.2, 0));
        target.hurtMarked = true;
        
        String logMsg = String.format("Удар грома: %s отброшен на 5 блоков от %s.", target.getName().getString(), source.getName().getString());
        if (source instanceof ServerPlayer sp) {
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, sp);
        }
        if (target instanceof ServerPlayer tp) {
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, tp);
        }
    }

    public static void tryTriggerWrathOfTheStorm(ServerPlayer targetPlayer, net.minecraft.world.entity.LivingEntity attacker, net.minecraft.world.damagesource.DamageSource source) {
        if (source.getDirectEntity() != attacker) {
            return; // Must be direct melee attack
        }
        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
        if (targetData == null || !targetData.isCharacterCreated()) return;
        if (targetData.getCharacterClass() != com.dndmod.dndmod.character.CharacterClass.CLERIC) return;
        if (!com.dndmod.dndmod.character.SubclassIdentifiers.TEMPEST_DOMAIN.equals(targetData.getCharacterSubclass())) return;
        if (targetData.getLevel() < 1) return;
        
        if (!com.dndmod.dndmod.effect.ModEffects.canSee(targetPlayer)) {
            return; // Player cannot see / is blind
        }
        
        int lastWrathTick = targetPlayer.getPersistentData().getInt("LastWrathOfTheStormTick");
        int currentTick = targetPlayer.tickCount;
        if (lastWrathTick != 0 && (currentTick - lastWrathTick) < 120) {
            return; // Cooldown 6 seconds
        }
        
        int wisMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
        int maxCharges = Math.max(1, wisMod);
        int spentCharges = targetPlayer.getPersistentData().getInt("WrathOfTheStormSpentCharges");
        if (spentCharges >= maxCharges) {
            return; // Out of charges
        }
        
        // Consume charge and update cooldown
        targetPlayer.getPersistentData().putInt("WrathOfTheStormSpentCharges", spentCharges + 1);
        targetPlayer.getPersistentData().putInt("LastWrathOfTheStormTick", currentTick);
        
        int dc = 8 + wisMod + targetData.getProficiencyBonus();
        boolean saveSucceeded = false;
        String rollFormatted = "";
        int saveValue = 0;
        int attackerDexMod = 0;
        
        if (attacker instanceof ServerPlayer attackerPlayer) {
            CharacterData attackerData = CharacterCapability.getCharacterData(attackerPlayer);
            if (attackerData != null) {
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager
                        .rollSavingThrow(attackerPlayer, com.dndmod.dndmod.character.AbilityType.DEXTERITY, DamageType.THUNDER, false, dc);
                int saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                attackerDexMod = attackerData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY);
                int attackerProfBonus = attackerData.hasProficiency(com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE)
                        ? attackerData.getProficiencyBonus() : 0;
                saveValue = saveRoll + attackerDexMod + attackerProfBonus;
                saveSucceeded = saveRollResult.isCritSuccess()
                        || (!saveRollResult.isCritFailure() && saveValue >= dc);
                WeaponManager.syncSavingThrow(attackerPlayer, saveRollResult, saveValue, saveSucceeded);
            }
        } else {
            int saveRoll = WeaponManager.roll(20);
            rollFormatted = String.valueOf(saveRoll);
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(attacker);
            if (mobScores != null) {
                attackerDexMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY);
            }
            saveValue = saveRoll + attackerDexMod;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
        }
        
        int r1 = WeaponManager.roll(8);
        int r2 = WeaponManager.roll(8);
        int baseDmg = r1 + r2;
        int finalDmg = saveSucceeded ? (baseDmg / 2) : baseDmg;
        
        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations.calculate(attacker, DamageType.THUNDER, finalDmg);
        float finalDealtDmg = relResult.finalDamage;
        
        attacker.hurt(targetPlayer.damageSources().magic(), finalDealtDmg);
        
        targetPlayer.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                
        if (targetPlayer.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    attacker.getX(), attacker.getY() + 1.0, attacker.getZ(),
                    15, 0.2, 0.2, 0.2, 0.1);
        }
        
        String logMsg = String.format("Гнев бури: %s промахнулся по %s. %s совершает спасбросок Ловкости: %s + %d (Лов) = %d vs DC %d (%s). " +
                "Нанесено %d урона звуком (исходно: %d). Зарядов осталось: %d/%d.",
                attacker.getName().getString(), targetPlayer.getName().getString(), attacker.getName().getString(),
                rollFormatted, attackerDexMod, saveValue, dc, saveSucceeded ? "Успех" : "Провал",
                (int) finalDealtDmg, baseDmg, maxCharges - (spentCharges + 1), maxCharges);
                
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
        if (attacker instanceof ServerPlayer attackerPlayer) {
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, attackerPlayer);
        }
    }

    public static boolean isDefaultWeaponMob(net.minecraft.world.entity.Entity entity) {
        return entity instanceof net.minecraft.world.entity.monster.Bogged ||
                entity instanceof net.minecraft.world.entity.monster.Vex ||
                entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute ||
                entity instanceof net.minecraft.world.entity.monster.Stray ||
                entity instanceof net.minecraft.world.entity.monster.Vindicator ||
                entity instanceof net.minecraft.world.entity.monster.Pillager ||
                entity instanceof net.minecraft.world.entity.monster.WitherSkeleton ||
                entity instanceof net.minecraft.world.entity.monster.Skeleton ||
                entity instanceof net.minecraft.world.entity.monster.piglin.Piglin ||
                entity instanceof net.minecraft.world.entity.monster.ZombifiedPiglin;
    }

    public static ItemStack getActualCombatWeapon(Player player, ItemStack heldItem) {
        if (heldItem.is(com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get())) {
            net.minecraft.world.item.component.CustomData customData = heldItem
                    .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String spellId = (customData != null) ? customData.copyTag().getString("SpellId") : "";
            if ("divine_punishment".equals(spellId)) {
                ItemStack realWeapon = HotbarLayoutManager.getNormalHotbarItem(player, player.getInventory().selected);
                if (realWeapon != null && !realWeapon.isEmpty()) {
                    return realWeapon;
                }
            }
        } else if (heldItem.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
            net.minecraft.world.item.component.CustomData customData = heldItem
                    .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
            if (abilityId.isEmpty() && customData != null) {
                abilityId = customData.copyTag().getString("SpellId");
            }
            if ("reckless_attack".equals(abilityId) || "frenzy_attack".equals(abilityId)
                    || "war_magic_attack".equals(abilityId) || "guided_strike".equals(abilityId)
                    || "war_priest_attack".equals(abilityId)) {
                ItemStack realWeapon = HotbarLayoutManager.getNormalHotbarItem(player, player.getInventory().selected);
                if (realWeapon != null && !realWeapon.isEmpty()) {
                    return realWeapon;
                }
            }
        } else if (heldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
            net.minecraft.world.item.component.CustomData customData = heldItem
                    .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
            if ("lunging_attack".equals(maneuverId) || "pushing_attack".equals(maneuverId)
                    || "precision_attack".equals(maneuverId)
                    || "goading_attack".equals(maneuverId) || "disarming_attack".equals(maneuverId)
                    || "distracting_strike".equals(maneuverId) || "sweeping_attack".equals(maneuverId)
                    || "parry".equals(maneuverId) || "riposte".equals(maneuverId)
                    || (com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(maneuverId) instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd
                            && dd.isWeaponStrikeManeuver())) {
                ItemStack realWeapon = HotbarLayoutManager.getNormalHotbarItem(player, player.getInventory().selected);
                if (realWeapon != null && !realWeapon.isEmpty()) {
                    return realWeapon;
                }
            }
        }
        return heldItem;
    }

    // Доработка перезарядки дополнительной атаки для приемов и кары паладина.
    // Фикс бага: перезарядка кары и приемов всегда составляла 6 секунд (120 тиков) вне зависимости от наличия Extra Attack.
    // Причина бага: отсутствие разделения перезарядки для боевых приемов/кары (3 сек) и остальных способностей (6 сек).
    // Решение: Разделили кулдауны на обычный DndLayout1Cooldown и боевой DndLayout1CombatCooldown.
    // Если применяется боевой прием/кара/атака, боевой кулдаун равен 3 сек, а остальные способности уходят на 6 сек (если еще не перезаряжались).
    // Если применяется другая способность, то все уходит на 6 сек. Работает только при наличии особенности EXTRA_ATTACK.

    @SubscribeEvent
    public static void onSweepAttack(net.neoforged.neoforge.event.entity.player.SweepAttackEvent event) {
        event.setSweeping(false);
        event.setCanceled(true);
    }


    private static void handleMobEffectApplicable(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player player) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURES_WARD)) {
                net.minecraft.world.effect.MobEffect effect = event.getEffectInstance().getEffect().value();
                if (effect == net.minecraft.world.effect.MobEffects.POISON 
                        || effect == com.dndmod.dndmod.effect.ModEffects.CHARMED.value() 
                        || effect == com.dndmod.dndmod.effect.ModEffects.FRIGHTENED.value()) {
                    event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                }
            }
        }
    }


    public static boolean isFriendlyTo(net.minecraft.world.entity.LivingEntity target, Player player) {
        if (target == player) return true;
        if (target instanceof Player) return true;
        if (target instanceof net.minecraft.world.entity.animal.Animal 
            || target instanceof net.minecraft.world.entity.ambient.AmbientCreature 
            || target instanceof net.minecraft.world.entity.npc.AbstractVillager) {
            return true;
        }
        if (target instanceof net.minecraft.world.entity.Mob mob) {
            if (mob instanceof net.minecraft.world.entity.monster.Enemy) {
                return false;
            }
            net.minecraft.world.entity.LivingEntity enemy = mob.getTarget();
            if (enemy != null) {
                if (enemy instanceof Player) return false;
                if (enemy instanceof net.minecraft.world.entity.animal.Animal 
                    || enemy instanceof net.minecraft.world.entity.ambient.AmbientCreature 
                    || enemy instanceof net.minecraft.world.entity.npc.AbstractVillager) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    public static boolean tryApplyWardingFlare(net.minecraft.world.entity.LivingEntity target, net.minecraft.world.entity.LivingEntity attacker, boolean isMobRoll) {
        if (target == null || attacker == null || target.level().isClientSide()) {
            return false;
        }

        if (attacker instanceof net.minecraft.world.entity.monster.AbstractSkeleton
                || attacker instanceof net.minecraft.world.entity.monster.warden.Warden
                || attacker instanceof net.minecraft.world.entity.monster.Blaze) {
            return false;
        }

        long gameTime = target.level().getGameTime();

        java.util.List<ServerPlayer> nearbyPlayers = target.level().getEntitiesOfClass(
                ServerPlayer.class,
                target.getBoundingBox().inflate(15.0)
        );

        for (ServerPlayer cleric : nearbyPlayers) {
            if (cleric == attacker) {
                continue;
            }

            CharacterData clericData = CharacterCapability.getCharacterData(cleric);
            if (clericData == null || !clericData.isCharacterCreated()) {
                continue;
            }

            if (!clericData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.WARDING_FLARE)) {
                continue;
            }

            if (cleric != target) {
                if (clericData.getLevel() < 6) {
                    continue;
                }
                boolean isTargetPlayerOrPet = (target instanceof Player);
                if (!isTargetPlayerOrPet) {
                    if (target instanceof net.minecraft.world.entity.TamableAnimal tamed && tamed.isTame()) {
                        isTargetPlayerOrPet = true;
                    } else if (target.getPersistentData().getBoolean("IsRangerCompanion")) {
                        isTargetPlayerOrPet = true;
                    }
                }
                if (!isTargetPlayerOrPet) {
                    continue;
                }
            }

            if (!com.dndmod.dndmod.effect.ModEffects.canSee(cleric)) {
                continue;
            }

            if (cleric.distanceTo(attacker) > 15.0) {
                continue;
            }

            long lastUse = cleric.getPersistentData().getLong("WardingFlareLastUseTick");
            if (gameTime - lastUse < 120 && lastUse != 0) {
                continue;
            }

            int wisMod = clericData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
            int maxCharges = Math.max(1, wisMod);
            if (!cleric.getPersistentData().contains("WardingFlareCharges")) {
                cleric.getPersistentData().putInt("WardingFlareCharges", maxCharges);
            }
            int charges = cleric.getPersistentData().getInt("WardingFlareCharges");
            if (charges <= 0) {
                continue;
            }

            cleric.getPersistentData().putInt("WardingFlareCharges", charges - 1);
            cleric.getPersistentData().putLong("WardingFlareLastUseTick", gameTime);

            if (cleric.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH,
                        attacker.getX(), attacker.getY() + attacker.getEyeHeight(), attacker.getZ(),
                        1, 0, 0, 0, 0.0);
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW,
                        attacker.getX(), attacker.getY() + attacker.getEyeHeight(), attacker.getZ(),
                        20, 0.5, 0.5, 0.5, 0.1);
            }
            cleric.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                    net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 1.8f);

            String msg = cleric == target 
                    ? String.format("Защищающая вспышка: %s вызывает вспышку света перед %s, давая помеху на атаку (осталось зарядов: %d/%d).", 
                            cleric.getName().getString(), attacker.getName().getString(), charges - 1, maxCharges)
                    : String.format("Улучшенная защищающая вспышка: %s защищает %s, вызывая вспышку перед %s (помеха на атаку, осталось зарядов: %d/%d).", 
                            cleric.getName().getString(), target.getName().getString(), attacker.getName().getString(), charges - 1, maxCharges);
            
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, cleric);
            if (target instanceof ServerPlayer sp && sp != cleric) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, sp);
            }

            return true;
        }

        return false;
    }

    public static void handleArcaneWardAbsorption(net.minecraft.world.entity.LivingEntity target, LivingIncomingDamageEvent event) {
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)
                || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
            return;
        }

        float incomingDamage = event.getAmount();
        if (incomingDamage <= 0.0f) return;

        java.util.List<ServerPlayer> wardOwners = new java.util.ArrayList<>();

        // 1. Сам таргет
        if (target instanceof ServerPlayer targetPlayer) {
            int currentWard = targetPlayer.getPersistentData().getInt("ArcaneWardHp");
            if (currentWard > 0) {
                wardOwners.add(targetPlayer);
            }
        }

        // 2. Владелец спроецированного щита
        if (target.getPersistentData().contains("ProjectedWardSharedWith")) {
            java.util.UUID sharerUuid = target.getPersistentData().getUUID("ProjectedWardSharedWith");
            if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                net.minecraft.server.MinecraftServer server = serverLevel.getServer();
                if (server != null) {
                    ServerPlayer sharer = server.getPlayerList().getPlayer(sharerUuid);
                    if (sharer != null && sharer != target) {
                        int sharerWard = sharer.getPersistentData().getInt("ArcaneWardHp");
                        int sharerTicks = sharer.getPersistentData().getInt("ProjectedWardTicks");
                        if (sharerWard > 0 && sharerTicks > 0) {
                            wardOwners.add(sharer);
                        }
                    }
                }
            }
        }

        if (wardOwners.isEmpty()) return;

        float totalAbsorbed = 0.0f;
        for (ServerPlayer owner : wardOwners) {
            if (incomingDamage <= 0.0f) break;

            int currentWard = owner.getPersistentData().getInt("ArcaneWardHp");
            int maxWard = owner.getPersistentData().getInt("ArcaneWardMaxHp");
            if (currentWard > 0) {
                float absorbed = Math.min(incomingDamage, (float) currentWard);
                currentWard -= (int) absorbed;
                incomingDamage -= absorbed;
                totalAbsorbed += absorbed;

                owner.getPersistentData().putInt("ArcaneWardHp", currentWard);
                // Синхронизация
                PacketDistributor.sendToPlayer(owner, new com.dndmod.dndmod.network.packet.SyncArcaneWardPacket(owner.getId(), currentWard, maxWard));

                if (owner != target) {
                    String msg = String.format("Проекция защиты: Магическая защита %s поглотила %d урона, предназначенного для %s. (Осталось щита: %d/%d)",
                            owner.getName().getString(), (int) absorbed, target.getName().getString(), currentWard, maxWard);
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, owner);
                    if (target instanceof ServerPlayer spTarget) {
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, spTarget);
                    }
                } else {
                    String msg = String.format("Магическая защита поглотила %d урона. (Осталось щита: %d/%d)",
                            (int) absorbed, currentWard, maxWard);
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, owner);
                }
            }
        }

        if (totalAbsorbed > 0.0f) {
            event.setAmount(incomingDamage);

            // Эффекты
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 1.2f);

            if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        15, 0.3, 0.3, 0.3, 0.1);
            }

            if (incomingDamage <= 0.0f) {
                event.setCanceled(true);
            }
        }
    }


    private static void handleLivingIncomingDamageMain(LivingIncomingDamageEvent event) {
        net.minecraft.world.entity.LivingEntity target = event.getEntity();
        if (target == null)
            return;

        // ФИКС БАГА / ОСОБЕННОСТЬ: Иммунитет к урону от удушения и утопления для окаменевших существ.
        // ПРИЧИНА СБОЯ: Окаменевшее (каменное) существо не должно получать урон от удушья в стене (IN_WALL) или от нехватки воздуха под водой (DROWN), так как камень не дышит.
        // РЕШЕНИЕ: Если сущность находится под эффектом PETRIFIED или в процессе спадания анимации (есть PetrifiedTicks в NBT), урон от DROWN и IN_WALL отменяется. При этом стандартный расход пузырьков воздуха под водой продолжается.
        boolean isPetrified = target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED) 
                || target.getPersistentData().contains("PetrifiedTicks");
        if (isPetrified) {
            if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.DROWN) 
                    || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
                event.setCanceled(true);
                return;
            }
        }

        if (event.getSource().getEntity() instanceof net.minecraft.world.entity.Mob mob) {
            if (!(mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
                  mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)) {
                
                if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) {
                    if (ModEvents.isBonusActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob)) {
                        event.setCanceled(true);
                        return;
                    } else {
                        ModEvents.triggerBonusAction(mob);
                    }
                }
                else if (event.getSource().getDirectEntity() == mob) {
                    if (mob.getPersistentData().getBoolean("IsPerformingLegitimateAttack")) {
                        return;
                    }
                    boolean isMeleeBonus = (mob instanceof net.minecraft.world.entity.monster.Drowned && 
                                            mob.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).is(net.minecraft.world.item.Items.TRIDENT))
                                           || mob instanceof net.minecraft.world.entity.monster.Blaze;
                    if (isMeleeBonus) {
                        if (ModEvents.isBonusActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob)) {
                            event.setCanceled(true);
                            return;
                        } else {
                            ModEvents.triggerBonusAction(mob);
                        }
                    } else {
                        if (ModEvents.isActionOnCooldown(mob) || ModEvents.hasJustActedInSameTick(mob)) {
                            event.setCanceled(true);
                            return;
                        } else {
                            ModEvents.triggerAction(mob);
                        }
                    }
                }
            }
        }

        // СБРОС СКРЫТНОСТИ ПРИ АТАКЕ: если игрок атакует, его скрытность мгновенно раскрывается
        if (event.getSource().getEntity() instanceof Player attackerPlayer) {
            attackerPlayer.getPersistentData().remove("DndStealthActiveRoll");
        }

        // СИСТЕМА СТЕЛСА: успешное попадание (в т.ч. дальним оружием) раскрывает позицию игрока мобу.
        // ФИКС БАГА: выстрел из лука по неосведомлённому мобу не делал его агрессивным.
        // ПРИЧИНА СБОЯ: дальние атаки не проходят через AttackEntityEvent, а резолвятся только здесь.
        if (!target.level().isClientSide()
                && target instanceof net.minecraft.world.entity.Mob attackedMob
                && com.dndmod.dndmod.ai.MobCategoryHelper.isHostileOrNeutral(attackedMob)
                && event.getSource().getEntity() instanceof Player attackerPlayer
                && attackedMob.getTarget() != attackerPlayer) {
            // Дальняя атака из скрытности (моб не видит игрока) даёт преимущество на бросок атаки.
            if (!com.dndmod.dndmod.ai.MobStealthManager.isInFOV(attackedMob, attackerPlayer)
                    && !com.dndmod.dndmod.ai.MobStealthManager.isForceKnowing(attackedMob, attackerPlayer)) {
                attackerPlayer.getPersistentData().putBoolean("WasUnseenBeforeAttack", true);
            }
            com.dndmod.dndmod.ai.MobStealthManager.revealToAttacker(attackedMob, attackerPlayer);
        }

        if (target instanceof net.minecraft.world.entity.monster.warden.Warden warden && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            // ФИКС БАГА: Варден застревал в блоках и медленно задыхался, не имея возможности выбраться.
            // ПРИЧИНА СБОЯ: Поведение застревания/удушья не обрабатывалось ИИ ванили для ухода под землю.
            // РЕШЕНИЕ: При получении урона от удушья стираем кулдаун на закапывание и принудительно активируем активность DIG.
            if (!warden.level().isClientSide()) {
                warden.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.DIG_COOLDOWN);
                warden.getBrain().setActiveActivityIfPossible(net.minecraft.world.entity.schedule.Activity.DIG);
            }
        }

        if (!target.level().isClientSide() && event.getAmount() > 0.0f) {
            handleArcaneWardAbsorption(target, event);
            if (event.isCanceled()) {
                return;
            }
        }

        if (target instanceof Player player && player.getPersistentData().getBoolean("IsControllingClone")) {
            event.setCanceled(true);
            return;
        }

        if (target.getPersistentData().getBoolean("IsDivineStrikeDamage")) {
            target.getPersistentData().remove("IsDivineStrikeDamage");
            // ИСПРАВЛЕНИЕ БАГА БОЖЕСТВЕННОГО УДАРА: урон Божественного удара уже рассчитан с учетом
            // сопротивлений/уязвимостей и залогирован в шедулере, поэтому здесь мы его пропускаем,
            // чтобы избежать двойного умножения (например, при уязвимости) и повторного вывода в комбат-лог.
            return;
        }

        if (!target.level().isClientSide() && event.getAmount() > 0.0f) {
            // Dampen Elements (Сдерживание стихий) Level 6 Nature Domain Cleric feature
            com.dndmod.dndmod.weapon.DamageType dampDmgType = com.dndmod.dndmod.combat.DamageRelations.resolveDamageType(event);
            if (dampDmgType == com.dndmod.dndmod.weapon.DamageType.ACID
                || dampDmgType == com.dndmod.dndmod.weapon.DamageType.COLD
                || dampDmgType == com.dndmod.dndmod.weapon.DamageType.FIRE
                || dampDmgType == com.dndmod.dndmod.weapon.DamageType.LIGHTNING
                || dampDmgType == com.dndmod.dndmod.weapon.DamageType.THUNDER) {
                
                if (target.getPersistentData().getInt("DampenElements_" + dampDmgType.name() + "_Ticks") == 0) {
                    double radius = 15.0;
                    java.util.List<Player> nearbyClerics = target.level().getEntitiesOfClass(
                            Player.class,
                            target.getBoundingBox().inflate(radius),
                            p -> {
                                CharacterData data = CharacterCapability.getCharacterData(p);
                                return data != null && data.isCharacterCreated()
                                        && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.CLERIC
                                        && com.dndmod.dndmod.character.SubclassIdentifiers.NATURE_DOMAIN.equals(data.getCharacterSubclass())
                                        && data.getLevel() >= 6
                                        && p.getPersistentData().getInt("DampenElementsCooldownTicks") == 0;
                            }
                    );
                    
                    if (!nearbyClerics.isEmpty()) {
                        Player cleric = null;
                        for (Player c : nearbyClerics) {
                            if (isFriendlyTo(target, c)) {
                                cleric = c;
                                break;
                            }
                        }
                        
                        if (cleric != null) {
                            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "DampenElements_" + dampDmgType.name() + "_Ticks", 120);
                            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(cleric, "DampenElementsCooldownTicks", 120);
                            
                            String msg = String.format("Сдерживание стихий: предоставлено сопротивление урону %s для %s.",
                                    dampDmgType.getDisplayNameRu(), target.getName().getString());
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, (ServerPlayer) cleric);
                            if (target instanceof ServerPlayer sp && sp != cleric) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(msg, sp);
                            }
                        }
                    }
                }
            }

            if (event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker && 
                (attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED) || attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED))) {
                event.setCanceled(true);
                return;
            }

            // 1. Block charmed entity from attacking their charmed source
            if (event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker) {
                if (attacker.hasEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED)) {
                    if (attacker.getPersistentData().hasUUID("CharmedSource")) {
                        java.util.UUID charmedSourceUuid = attacker.getPersistentData().getUUID("CharmedSource");
                        if (target.getUUID().equals(charmedSourceUuid)) {
                            if (attacker instanceof ServerPlayer player) {
                                player.displayClientMessage(Component.translatable("message.dndmod.charmed_friend"), true);
                            }
                            event.setCanceled(true);
                            return;
                        }
                    }
                }
            }

            // 2. Remove Charmed effect on target if the charm caster attacks them
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED)) {
                net.minecraft.world.damagesource.DamageSource damageSource = event.getSource();
                if (damageSource.getEntity() != null) {
                    if (target.getPersistentData().hasUUID("CharmedSource")) {
                        java.util.UUID charmedSourceUuid = target.getPersistentData().getUUID("CharmedSource");
                        if (damageSource.getEntity().getUUID().equals(charmedSourceUuid)) {
                            target.removeEffect(com.dndmod.dndmod.effect.ModEffects.CHARMED);
                        }
                    }
                }
            }

            if (target.getPersistentData().contains("TurnedTicks")) {
                target.getPersistentData().remove("TurnedTicks");
                target.getPersistentData().remove("TurnedCasterUuid");
            }
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED)) {
                target.removeEffect(com.dndmod.dndmod.effect.ModEffects.FRIGHTENED);
                target.getPersistentData().remove("FrightenedSource");
            }
        }

        if (!target.level().isClientSide() && target instanceof ServerPlayer sp) {
            if (sp.getPersistentData().getBoolean("CreeperDetonating")) {
                event.setCanceled(true);
                return;
            }

            String activeForm = sp.getPersistentData().getString("ActiveWildShape");
            if (!activeForm.isEmpty()) {
                if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.LAVA) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.CAMPFIRE)) {
                    if ("strider".equals(activeForm) || "blaze".equals(activeForm)) {
                        event.setCanceled(true);
                        return;
                    }
                }

                if ("wolf".equals(activeForm)) {
                    net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
                    if (attacker instanceof net.minecraft.world.entity.LivingEntity livingAttacker) {
                        double radius = 16.0;
                        java.util.List<net.minecraft.world.entity.animal.Wolf> wolves = sp.level().getEntitiesOfClass(
                                net.minecraft.world.entity.animal.Wolf.class,
                                sp.getBoundingBox().inflate(radius)
                        );
                        for (net.minecraft.world.entity.animal.Wolf wolf : wolves) {
                            if (!wolf.isTame()) {
                                wolf.setTarget(livingAttacker);
                            }
                        }
                    }
                }

                net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
                net.minecraft.world.entity.LivingEntity livingAttacker = attacker instanceof net.minecraft.world.entity.LivingEntity le ? le : null;

                if ("slime".equals(activeForm) && livingAttacker != null) {
                    java.util.List<net.minecraft.world.entity.monster.Slime> pets = sp.level().getEntitiesOfClass(
                            net.minecraft.world.entity.monster.Slime.class,
                            sp.getBoundingBox().inflate(32.0),
                            slime -> sp.getUUID().equals(slime.getPersistentData().getUUID("SummonerUuid"))
                    );
                    for (net.minecraft.world.entity.monster.Slime pet : pets) {
                        pet.setTarget(livingAttacker);
                    }
                }

            }

            if (sp.getPersistentData().getBoolean(com.dndmod.dndmod.util.NbtKeys.IS_SITTING)) {
                RestSystemHandler.standUp(sp);
            }
        }

        boolean relationsApplied = false;

        // Custom Bed/Crystal Explosion damage replacement
        boolean isCrystalExplosion = event.getSource()
                .getDirectEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal;
        boolean isBedExplosion = event.getSource().getDirectEntity() == null &&
                (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.EXPLOSION)
                        || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_EXPLOSION))
                &&
                (target.level().dimension() == net.minecraft.world.level.Level.NETHER
                        || target.level().dimension() == net.minecraft.world.level.Level.END);

        if (isCrystalExplosion || isBedExplosion) {
            // Roll 10d6 damage
            int rolledDmg = 0;
            java.util.List<Integer> rolls = new java.util.ArrayList<>();
            for (int i = 0; i < 10; i++) {
                int r = com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                rolls.add(r);
                rolledDmg += r;
            }

            float finalDmg = rolledDmg;

            // Determine damage type
            com.dndmod.dndmod.weapon.DamageType dmgType = target.level()
                    .dimension() == net.minecraft.world.level.Level.NETHER
                    || target.level().dimension() == net.minecraft.world.level.Level.END
                            ? com.dndmod.dndmod.weapon.DamageType.FIRE
                            : com.dndmod.dndmod.weapon.DamageType.BLUDGEONING;
            if (isCrystalExplosion) {
                dmgType = com.dndmod.dndmod.weapon.DamageType.FORCE;
            }

            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);

                int dc = 15;
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager
                        .rollSavingThrow(targetPlayer, AbilityType.DEXTERITY, dmgType, false, dc);
                int saveRoll = saveRollResult.getFinalRoll();
                String rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess())
                    rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure())
                    rollFormatted += " (Критический провал!)";

                int targetDexMod = 0;
                int targetProfBonus = 0;
                if (targetData != null && targetData.isCharacterCreated()) {
                    targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                }
                int saveValue = saveRoll + targetDexMod + targetProfBonus;
                boolean saveSucceeded = saveRollResult.isCritSuccess()
                        || (!saveRollResult.isCritFailure() && saveValue >= dc);

                com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                        saveSucceeded);

                if (saveSucceeded) {
                    finalDmg = 0.0F; // 0 damage on success!
                } else {
                    // Apply D&D resistance/immunity checks on full damage
                    com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                            .calculate(targetPlayer, dmgType, (int) finalDmg, event);
                    finalDmg = relResult.finalDamage;
                }

                String explosionName = isCrystalExplosion ? "Взрыв Кристалла Энда" : "Взрыв Кровати";
                String saveResultStr = saveSucceeded ? "Успех! (0 урона)"
                        : "Провал! (Получено: " + (int) finalDmg + " урона)";
                String logMsg = targetPlayer.getName().getString() + " попал под " + explosionName + "\n" +
                        "Спасбросок Ловкости: " + rollFormatted + " + " + targetDexMod + " (Лов) + " + targetProfBonus
                        + " (Бонус) = " + saveValue + " vs СЛ " + dc + "\n" +
                        "Результат: " + saveResultStr + "\n" +
                        "Бросок урона: " + rolls.toString() + " (10d6) = " + rolledDmg + " "
                        + dmgType.getDisplayNameRu();
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
            } else {
                // Non-player living entities (like mobs/dragon) just take 10d6 (possibly halved
                // or relational)
                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, dmgType, (int) finalDmg, event);
                finalDmg = relResult.finalDamage;
            }

            event.setAmount(finalDmg);
            return;
        }

        // Cancel vanilla tick-by-tick dragon breath damage, replacing with custom 6s
        // save
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.DRAGON_BREATH)) {
            if (target.getPersistentData().getBoolean("BypassDragonBreathCancel")) {
                return;
            }
            event.setCanceled(true);

            long gameTime = target.level().getGameTime();
            long lastSaveTime = target.getPersistentData().getLong("LastDragonBreathSaveTime");
            if (gameTime - lastSaveTime >= 120 || lastSaveTime == 0) {
                target.getPersistentData().putLong("LastDragonBreathSaveTime", gameTime);

                int finalDamage = 0;
                int rolledDmg = 0;
                java.util.List<Integer> rolls = new java.util.ArrayList<>();
                for (int i = 0; i < 6; i++) {
                    int r = WeaponManager.roll(8);
                    rolls.add(r);
                    rolledDmg += r;
                }

                boolean saveSucceeded = false;

                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData != null && targetData.isCharacterCreated()) {
                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        int dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE) ? targetData.getProficiencyBonus()
                                : 0;
                        int dexTotalBonus = dexMod + dexProf;

                        int wisMod = targetData.getAbilityModifier(AbilityType.WISDOM);
                        int wisProf = targetData.hasProficiency(Skill.WISDOM_SAVE) ? targetData.getProficiencyBonus()
                                : 0;
                        int wisTotalBonus = wisMod + wisProf;

                        AbilityType chosenStat = (dexTotalBonus >= wisTotalBonus) ? AbilityType.DEXTERITY
                                : AbilityType.WISDOM;

                        int dc = 17;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer,
                                chosenStat,
                                DamageType.FORCE,
                                true,
                                dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int statMod = targetData.getAbilityModifier(chosenStat);
                        boolean isProf = targetData.hasProficiency(
                                chosenStat == AbilityType.DEXTERITY ? Skill.DEXTERITY_SAVE : Skill.WISDOM_SAVE);
                        int profBonus = isProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + statMod + profBonus;
                        saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        finalDamage = saveSucceeded ? (int) Math.ceil(rolledDmg / 2.0) : rolledDmg;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, DamageType.FORCE, finalDamage);
                        float damageToDeal = relResult.finalDamage;

                        String saveResultStr = saveSucceeded ? "Success (Halved)" : "Failed (Full)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (Halved) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Full) [Critical Failure]";

                        String logEntry = targetPlayer.getName().getString() + " was hit by Ender Dragon Breath\n\n" +
                                (chosenStat == AbilityType.DEXTERITY ? "Dexterity" : "Wisdom") + " Saving Throw:\n" +
                                (chosenStat == AbilityType.DEXTERITY ? "Dex" : "Wis") + " Save: "
                                + saveRollResult.getFormattedRolls() + " + " + statMod + " (Mod) + " + profBonus
                                + " (Prof) = " + saveValue + " vs DC 17\n" +
                                "Result: " + saveResultStr + "\n\n" +
                                "Damage Roll:\n" + rolls.toString() + " (6d8) = " + rolledDmg + " " + DamageType.FORCE
                                + "\n\n" +
                                (saveSucceeded ? "Halved by Save: " + finalDamage + "\n\n" : "") +
                                (relResult.isModified ? relResult.relationText + "\n\n" : "") +
                                "Final Damage:\n" + damageToDeal;

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);

                        targetPlayer.getPersistentData().putBoolean("BypassDragonBreathCancel", true);
                        targetPlayer.hurt(event.getSource(), damageToDeal);
                        targetPlayer.getPersistentData().remove("BypassDragonBreathCancel");
                    }
                } else {
                    int dexMod = 0;
                    int wisMod = 0;
                    com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                            .getMobScores(target);
                    if (mobScores != null) {
                        dexMod = mobScores.getModifier(AbilityType.DEXTERITY);
                        wisMod = mobScores.getModifier(AbilityType.WISDOM);
                    }

                    int saveRoll = WeaponManager.roll(20);
                    int bonus = Math.max(dexMod, wisMod);
                    int saveValue = saveRoll + bonus;
                    saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= 17);

                    finalDamage = saveSucceeded ? (int) Math.ceil(rolledDmg / 2.0) : rolledDmg;
                    com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                            .calculate(target, DamageType.FORCE, finalDamage);

                    target.getPersistentData().putBoolean("BypassDragonBreathCancel", true);
                    target.hurt(event.getSource(), (float) relResult.finalDamage);
                    target.getPersistentData().remove("BypassDragonBreathCancel");
                }
            }
            return;
        }

        // Wither direct projectile hit cancellation
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.WITHER_SKULL)) {
            event.setCanceled(true);
            return;
        }

        // Wither Skull explosion check
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.EXPLOSION)
                && event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.WitherSkull) {

            float finalDmg = 0;
            int rolledDmg = 0;
            java.util.List<Integer> rolls = new java.util.ArrayList<>();
            for (int i = 0; i < 4; i++) {
                int r = WeaponManager.roll(8);
                rolls.add(r);
                rolledDmg += r;
            }

            int saveRoll;
            String rollFormatted;
            int targetDexMod = 0;
            int targetProfBonus = 0;
            int saveValue;
            boolean saveSucceeded;
            int dc = 16;

            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                        targetPlayer,
                        AbilityType.DEXTERITY,
                        DamageType.NECROTIC);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess())
                    rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure())
                    rollFormatted += " (Критический провал!)";

                if (targetData != null && targetData.isCharacterCreated()) {
                    targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                    if (targetData.hasProficiency(Skill.DEXTERITY_SAVE)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                }
                saveValue = saveRoll + targetDexMod + targetProfBonus;
                saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                        saveSucceeded);

                int dmgBeforeRelations = rolledDmg;
                if (saveSucceeded) {
                    dmgBeforeRelations = (int) Math.ceil(rolledDmg / 2.0);
                }

                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(targetPlayer, DamageType.NECROTIC, dmgBeforeRelations, event);
                finalDmg = relResult.finalDamage;

                String saveResultStr = saveSucceeded ? "Success (Halved)" : "Failed (Full)";
                if (saveRollResult.isCritSuccess())
                    saveResultStr = "Success (Halved) [Critical Success]";
                else if (saveRollResult.isCritFailure())
                    saveResultStr = "Failed (Full) [Critical Failure]";

                String logEntry = targetPlayer.getName().getString() + " was hit by Wither Skull Explosion\n\n" +
                        "Dexterity Saving Throw:\n" +
                        "Dex Save: " + rollFormatted + " + " + targetDexMod + " (Dex)"
                        + (targetProfBonus > 0 ? " + " + targetProfBonus + " (Prof)" : "") + " = " + saveValue
                        + " vs DC " + dc + "\n" +
                        "Result: " + saveResultStr + "\n\n" +
                        "Damage Roll:\n" + rolls.toString() + " (4d8) = " + rolledDmg + " " + DamageType.NECROTIC
                        + "\n\n" +
                        (saveSucceeded ? "Halved by Save: " + dmgBeforeRelations + "\n\n" : "") +
                        (relResult.isModified ? relResult.relationText + "\n\n" : "") +
                        "Final Damage:\n" + finalDmg;

                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
            } else {
                int r1 = WeaponManager.roll(20);
                saveRoll = r1;
                rollFormatted = String.valueOf(r1);
                if (r1 == 20)
                    rollFormatted += " (Критический успех!)";
                else if (r1 == 1)
                    rollFormatted += " (Критический провал!)";

                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                        .getMobScores(target);
                if (mobScores != null) {
                    targetDexMod = mobScores.getModifier(AbilityType.DEXTERITY);
                }
                saveValue = saveRoll + targetDexMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);

                int dmgBeforeRelations = rolledDmg;
                if (saveSucceeded) {
                    dmgBeforeRelations = (int) Math.ceil(rolledDmg / 2.0);
                }

                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, DamageType.NECROTIC, dmgBeforeRelations, event);
                finalDmg = relResult.finalDamage;
            }

            event.setAmount(finalDmg);
            return;
        }

        // Wither Spawn explosion check
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.EXPLOSION)
                && event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {

            float finalDmg = 0;
            int rolledDmg = 0;
            java.util.List<Integer> rolls = new java.util.ArrayList<>();
            for (int i = 0; i < 12; i++) {
                int r = WeaponManager.roll(8);
                rolls.add(r);
                rolledDmg += r;
            }

            int saveRoll;
            String rollFormatted;
            int targetWisMod = 0;
            int targetProfBonus = 0;
            int saveValue;
            boolean saveSucceeded;
            int dc = 15;

            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                        targetPlayer,
                        AbilityType.WISDOM,
                        DamageType.NECROTIC);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess())
                    rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure())
                    rollFormatted += " (Критический провал!)";

                if (targetData != null && targetData.isCharacterCreated()) {
                    targetWisMod = targetData.getAbilityModifier(AbilityType.WISDOM);
                    if (targetData.hasProficiency(Skill.WISDOM_SAVE)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                }
                saveValue = saveRoll + targetWisMod + targetProfBonus;
                saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                        saveSucceeded);

                int dmgBeforeRelations = rolledDmg;
                if (saveSucceeded) {
                    dmgBeforeRelations = (int) Math.ceil(rolledDmg / 2.0);
                }

                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(targetPlayer, DamageType.NECROTIC, dmgBeforeRelations, event);
                finalDmg = relResult.finalDamage;

                String saveResultStr = saveSucceeded ? "Success (Halved)" : "Failed (Full)";
                if (saveRollResult.isCritSuccess())
                    saveResultStr = "Success (Halved) [Critical Success]";
                else if (saveRollResult.isCritFailure())
                    saveResultStr = "Failed (Full) [Critical Failure]";

                String logEntry = targetPlayer.getName().getString() + " was hit by Wither Spawn Explosion\n\n" +
                        "Wisdom Saving Throw:\n" +
                        "Wis Save: " + rollFormatted + " + " + targetWisMod + " (Wis)"
                        + (targetProfBonus > 0 ? " + " + targetProfBonus + " (Prof)" : "") + " = " + saveValue
                        + " vs DC " + dc + "\n" +
                        "Result: " + saveResultStr + "\n\n" +
                        "Damage Roll:\n" + rolls.toString() + " (12d8) = " + rolledDmg + " " + DamageType.NECROTIC
                        + "\n\n" +
                        (saveSucceeded ? "Halved by Save: " + dmgBeforeRelations + "\n\n" : "") +
                        (relResult.isModified ? relResult.relationText + "\n\n" : "") +
                        "Final Damage:\n" + finalDmg;

                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
            } else {
                int r1 = WeaponManager.roll(20);
                saveRoll = r1;
                rollFormatted = String.valueOf(r1);
                if (r1 == 20)
                    rollFormatted += " (Критический успех!)";
                else if (r1 == 1)
                    rollFormatted += " (Критический провал!)";

                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                        .getMobScores(target);
                if (mobScores != null) {
                    targetWisMod = mobScores.getModifier(AbilityType.WISDOM);
                }
                saveValue = saveRoll + targetWisMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);

                int dmgBeforeRelations = rolledDmg;
                if (saveSucceeded) {
                    dmgBeforeRelations = (int) Math.ceil(rolledDmg / 2.0);
                }

                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, DamageType.NECROTIC, dmgBeforeRelations, event);
                finalDmg = relResult.finalDamage;
            }

            event.setAmount(finalDmg);
            return;
        }

        if (target != null && target.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)
                && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_RESISTANCE)) {
            int amp = target.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE).getAmplifier();
            float newAmt = Math.max(0.0F, event.getAmount() - (amp + 1));
            event.setAmount(newAmt);
        }

        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE) ||
                event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE)) {
            event.setAmount(2.0F);
        }

        net.minecraft.world.entity.Entity dmgAttacker = event.getSource().getEntity();
        if (dmgAttacker instanceof net.minecraft.world.entity.LivingEntity le && !le.level().isClientSide()) {
            com.dndmod.dndmod.spell.SpellRegistry.breakInvisibilityForTarget(le);
        }
        if (dmgAttacker != null) {
            if (target instanceof net.minecraft.world.entity.npc.Villager villager
                    && dmgAttacker instanceof Player player) {
                WorldInteractionHandler.applyVillagerReputationPenalty(villager, player, false);
            }
            if (target.getPersistentData().getBoolean("IsRangerCompanion")) {
                java.util.UUID ownerUuid = target.getPersistentData().getUUID("RangerOwner");
                if (dmgAttacker.getUUID().equals(ownerUuid)) {
                    event.setCanceled(true);
                    return;
                }
            }
            if (target instanceof ServerPlayer targetPlayer
                    && dmgAttacker.getPersistentData().getBoolean("IsRangerCompanion")) {
                java.util.UUID ownerUuid = dmgAttacker.getPersistentData().getUUID("RangerOwner");
                if (targetPlayer.getUUID().equals(ownerUuid)) {
                    event.setCanceled(true);
                    return;
                }
            }
        }

        if (target instanceof ServerPlayer targetPlayer) {
            var nbtData = targetPlayer.getPersistentData();
            if (nbtData.getInt("JustSavedFromDeath") > 0) {
                event.setCanceled(true);
                return;
            }
            if (nbtData.getInt("InvulnerabilityFrames") > 0) {
                if (!event.getSource().is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD) &&
                        !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
                    event.setCanceled(true);
                    return;
                }
            }
            if (nbtData.getBoolean("IsBeingKilledByDeathSaves")) {
                return;
            }

            if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)) {
                CharacterData data = CharacterCapability.getCharacterData(targetPlayer);
                if (data != null && data.isCharacterCreated()
                        && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.LANDS_STRIDE)) {
                    event.setCanceled(true);
                    return;
                }
            }

            if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.LAVA) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
                if (nbtData.getBoolean("IsInDeathSaves")) {
                    nbtData.putBoolean("IsInDeathSaves", false);
                    nbtData.remove("DeathSaveRolls");
                    nbtData.remove("DeathSaveSuccesses");
                    nbtData.remove("DeathSaveFailures");
                    nbtData.remove("DeathSaveTimer");
                    nbtData.remove("DeathSavesResolutionDelay");

                    targetPlayer.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                    targetPlayer.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
                    targetPlayer.removeEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN);
                    targetPlayer.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);

                    PacketDistributor.sendToPlayer(targetPlayer,
                            new com.dndmod.dndmod.network.packet.DeathSavePacket(false, new int[0], 0, 0));
                }
                return;
            }

            if (nbtData.getBoolean("IsInDeathSaves")) {
                event.setCanceled(true);
                return;
            }

            // ── Concentration saving throw (D&D 5e PHB p.203) ───────────────────
            // If the player is concentrating on a spell and takes damage, they must
            // make a CON saving throw (DC = max(10, floor(dmg/2))).
            // We run this AFTER the damage is applied (post-chain), so we schedule
            // it via a temporary NBT flag read at the end of this handler.
            if (!nbtData.getString("ActiveConcentrationSpell").isEmpty()
                    && event.getAmount() > 0f
                    && !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)
                    && !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
                // Store pending damage for CON save (resolved at bottom of this event handler)
                float pending = nbtData.getFloat("PendingConSaveDmg");
                // Use max damage for the save if hit multiple times in same tick
                nbtData.putFloat("PendingConSaveDmg", Math.max(pending, event.getAmount()));
            }
        }

        if (target.getPersistentData().getBoolean("IsSpellDamage")) {
            target.getPersistentData().remove("IsSpellDamage");
            relationsApplied = true;
            String primaryStr = target.getPersistentData().getString("SpellPrimaryDamageType");
            target.getPersistentData().remove("SpellPrimaryDamageType");
            DamageType primaryType = DamageType.valueOf(primaryStr);
            target.getPersistentData().putString("LastSpellDamageType", primaryType.name());

            // Переносим параметры заклинания из кастующего в цель для Grim Harvest
            net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
            if (attacker instanceof ServerPlayer player) {
                int castLevel = player.getPersistentData().getInt("ActiveCastSpellLevel");
                String school = player.getPersistentData().getString("ActiveCastSpellSchool");
                if (castLevel > 0) {
                    target.getPersistentData().putInt("LastSpellDamageLevel", castLevel);
                    target.getPersistentData().putString("LastSpellDamageSchool", school);
                    target.getPersistentData().putUUID("LastSpellDamageCaster", player.getUUID());
                }
            }

            boolean primImmune = com.dndmod.dndmod.combat.DamageRelations.isImmune(target, primaryType);

            float origAmount = event.getAmount();
            float amount = origAmount;
            java.util.List<String> logParts = new java.util.ArrayList<>();
            String modifierText = "";

            if (primImmune) {
                amount = 0.0F;
                modifierText = " (Иммунитет к " + primaryType.getDisplayNameRu() + ")";
            } else {
                boolean primRes = com.dndmod.dndmod.combat.DamageRelations.isResistant(target, primaryType);
                boolean primVul = com.dndmod.dndmod.combat.DamageRelations.isVulnerable(target, primaryType, event);

                // Primary type factor
                if (primRes && !primVul) {
                    amount = (float) Math.ceil(amount / 2.0F);
                    logParts.add("Сопротивление к " + primaryType.getDisplayNameRu());
                } else if (!primRes && primVul) {
                    amount = amount * 2.0F;
                    logParts.add("Уязвимость к " + primaryType.getDisplayNameRu());
                } else if (primRes && primVul) {
                    logParts.add(primaryType.getDisplayNameRu() + ": Сопр. и Уязв. компенсированы");
                }

                if (!logParts.isEmpty()) {
                    modifierText = " (" + String.join(", ", logParts) + ")";
                }
            }

            event.setAmount(amount);

            String spellName = target.getPersistentData().getString("SpellName");
            target.getPersistentData().remove("SpellName");
            String logMsg = "Заклинание " + spellName + " наносит " + (int) amount + " урона ("
                    + primaryType.getDisplayNameRu() + ") по " + target.getName().getString() + modifierText;
            
            // Thunderbolt Strike push for spells
            if (primaryType == DamageType.LIGHTNING && target.isAlive() && target.getBbWidth() <= 2.5F && amount > 0) {
                if (attacker instanceof ServerPlayer player) {
                    CharacterData casterData = CharacterCapability.getCharacterData(player);
                    if (casterData != null && casterData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.THUNDERBOLT_STRIKE)) {
                        pushTargetAway(player, target, 5.0);
                    }
                }
            }

            if (attacker instanceof ServerPlayer player) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
            }
            if (target instanceof ServerPlayer targetPlayer) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
            }
            return;
        }

        // Adjust poison tick damage to 2.0F, but ensure it doesn't kill the entity
        // (health stays at least 1.0F)
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MAGIC) &&
                event.getSource().getDirectEntity() == null &&
                target.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
            float currentHp = target.getHealth();
            float newDamage = Math.max(0.0F, Math.min(2.0F, currentHp - 1.0F));
            event.setAmount(newDamage);
        }

        // Adjust wither damage to 2.0F
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.WITHER) &&
                event.getSource().getDirectEntity() == null) {
            event.setAmount(2.0F);
        }

        // Check for non-d20 player damage log (attacker is null or not a LivingEntity)
        if (target instanceof ServerPlayer targetPlayer
                && !(event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity)) {
            if (event.getAmount() > 0.0F) {
                String sourceName = "Generic Damage";
                DamageType damageType = DamageType.BLUDGEONING;
                var src = event.getSource();

                if (src.is(net.minecraft.world.damagesource.DamageTypes.FALL)) {
                    sourceName = "Fall Damage";
                    damageType = DamageType.BLUDGEONING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.DROWN)) {
                    sourceName = "Drowning";
                    damageType = DamageType.NECROTIC;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
                    sourceName = "Suffocation";
                    damageType = DamageType.BLUDGEONING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)) {
                    sourceName = "Cramming";
                    damageType = DamageType.BLUDGEONING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.STARVE)) {
                    sourceName = "Starvation";
                    damageType = DamageType.BLUDGEONING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)) {
                    sourceName = "Void";
                    damageType = DamageType.FORCE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.IN_FIRE)) {
                    sourceName = "Fire";
                    damageType = DamageType.FIRE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE)) {
                    sourceName = "Burning";
                    damageType = DamageType.FIRE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) {
                    sourceName = "Lava";
                    damageType = DamageType.FIRE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.CAMPFIRE)) {
                    sourceName = "Campfire";
                    damageType = DamageType.FIRE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR)) {
                    sourceName = "Magma Block";
                    damageType = DamageType.FIRE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.WITHER)) {
                    boolean inWitherRose = targetPlayer.level().getBlockState(targetPlayer.blockPosition())
                            .is(net.minecraft.world.level.block.Blocks.WITHER_ROSE);
                    sourceName = inWitherRose ? "Wither Rose" : "Wither";
                    damageType = DamageType.NECROTIC;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)) {
                    sourceName = "Cactus";
                    damageType = DamageType.PIERCING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)) {
                    sourceName = "Sweet Berry Bush";
                    damageType = DamageType.SLASHING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.STALAGMITE)) {
                    sourceName = "Stalactite";
                    damageType = DamageType.PIERCING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.FALLING_STALACTITE)) {
                    sourceName = "Falling Stalactite";
                    damageType = DamageType.PIERCING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT)) {
                    sourceName = "Lightning";
                    damageType = DamageType.LIGHTNING;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) {
                    sourceName = "Warden Blast";
                    damageType = DamageType.FORCE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.DRAGON_BREATH)) {
                    sourceName = "Dragon Breath";
                    damageType = DamageType.FORCE;
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.EXPLOSION)
                        || src.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_EXPLOSION)) {
                    var dim = targetPlayer.level().dimension();
                    if (dim == net.minecraft.world.level.Level.NETHER || dim == net.minecraft.world.level.Level.END) {
                        sourceName = "Bed/Anchor Explosion";
                        damageType = DamageType.FIRE;
                    } else {
                        sourceName = "Explosion";
                        damageType = DamageType.BLUDGEONING;
                    }
                } else if (src.is(net.minecraft.world.damagesource.DamageTypes.MAGIC)
                        || src.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)) {
                    if (targetPlayer.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
                        sourceName = "Poison";
                        damageType = DamageType.POISON;
                    } else {
                        sourceName = "Magic";
                        damageType = DamageType.NECROTIC;
                    }
                }

                if (src.getDirectEntity() != null) {
                    var direct = src.getDirectEntity();
                    if (direct instanceof net.minecraft.world.entity.projectile.Snowball) {
                        sourceName = "Snowball";
                        damageType = DamageType.COLD;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.ThrownEnderpearl) {
                        sourceName = "Ender Pearl";
                        damageType = DamageType.FORCE;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.ShulkerBullet) {
                        sourceName = "Shulker Bullet";
                        damageType = DamageType.FORCE;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.SmallFireball ||
                            direct instanceof net.minecraft.world.entity.projectile.LargeFireball ||
                            direct instanceof net.minecraft.world.entity.projectile.DragonFireball) {
                        sourceName = "Fireball";
                        damageType = DamageType.FIRE;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.LlamaSpit) {
                        sourceName = "Llama Spit";
                        damageType = DamageType.POISON;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.WitherSkull) {
                        sourceName = "Wither Skull";
                        damageType = DamageType.NECROTIC;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.ThrownTrident) {
                        sourceName = "Trident";
                        damageType = DamageType.PIERCING;
                    } else if (direct instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                        sourceName = "Arrow";
                        damageType = DamageType.getArrowDamageType(arrow);
                    }
                }

                int originalDamage = (int) event.getAmount();
                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(targetPlayer, damageType, originalDamage, event);
                int finalDamage = relResult.finalDamage;
                event.setAmount((float) finalDamage);
                relationsApplied = true;

                String logEntry;
                if (relResult.isModified) {
                    logEntry = targetPlayer.getName().getString() + " took " + damageType + " damage\n\n" +
                            "Damage:\n" + originalDamage + " " + damageType + "\n\n" +
                            relResult.relationText + "\n\n" +
                            "Final Damage:\n" + finalDamage;
                } else {
                    logEntry = targetPlayer.getName().getString() + " took " + finalDamage + " damage\n\nSource:\n"
                            + sourceName + "\n\nDamage Type:\n" + damageType;
                }
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
            }
        }

        if (!(event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker))
            return;

        if (target instanceof net.minecraft.world.entity.raid.Raider && attacker instanceof ServerPlayer player) {
            player.getPersistentData().putLong("LastRaiderAttackTime", player.level().getGameTime());
        }

        // Gnome Bee protection & Orc death prevention
        if (target instanceof ServerPlayer targetPlayer) {
            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetPlayer.getPersistentData().getInt("RageTicks") > 0) {
                targetPlayer.getPersistentData().putInt("RageIdleTicks", 0);
            }
            if (targetData.isCharacterCreated()) {
                // Bee protection
                if (attacker instanceof net.minecraft.world.entity.animal.Bee bee) {
                    net.minecraft.nbt.CompoundTag nbt = bee.getPersistentData();
                    if (nbt.getBoolean("TamedByGnome") && targetPlayer.getUUID().equals(nbt.getUUID("GnomeOwner"))) {
                        event.setCanceled(true);
                        return;
                    }
                }
            }
        }

        if (attacker instanceof ServerPlayer player) {
            if (player.getPersistentData().getBoolean("SmiteMissDamageActive")) {
                DamageType damageType = DamageType.RADIANT;
                int rawDmg = (int) event.getAmount();
                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, damageType, rawDmg, event);
                int finalDamage = relResult.finalDamage;
                event.setAmount((float) finalDamage);

                String targetName = target.getName().getString();
                String playerName = player.getName().getString();
                String logEntry = playerName + " наносит " + finalDamage + " урона (Излучение) по " + targetName
                        + " [Кара при промахе]";
                if (relResult.isModified) {
                    logEntry += "\n\n" + relResult.relationText;
                }
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, player);
                if (target instanceof ServerPlayer targetPlayer) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                }
                return;
            }

            CharacterData attackerData = CharacterCapability.getCharacterData(player);
            if (!attackerData.isCharacterCreated())
                return;

            if (player.getPersistentData().getInt("RageTicks") > 0) {
                player.getPersistentData().putInt("RageIdleTicks", 0);
            }

            boolean isMaceAerialMiss = false;

            boolean isOffhandAttack = player.getPersistentData().getBoolean("IsOffhandAttack");
            boolean isFrenzyAttack = false;
            boolean isWarMagicAttack = false;
            long currentTime = player.level().getGameTime();
            long lastAttackTime = player.getPersistentData().getLong("LastAttackTime");
            int attackIndex = player.getPersistentData().getInt("CurrentCycleAttackIndex");
            boolean isBonusAttack = player.getPersistentData().getBoolean("IsBonusAttack") || isOffhandAttack;

            if (currentTime - lastAttackTime >= 120 || lastAttackTime == 0) {
                attackIndex = 0;
                player.getPersistentData().putInt("CurrentCycleAttackIndex", 0);
                player.getPersistentData().putBoolean("SavageAttackerUsedInCycle", false);
                player.getPersistentData().putBoolean("ColossusSlayerUsedInCycle", false);
                player.getPersistentData().putBoolean("HordeBreakerUsedInCycle", false);
                player.getPersistentData().putBoolean("SneakAttackUsedInCycle", false);
                player.getPersistentData().putBoolean("DivineStrikeWarUsedThisTurn", false);
                player.getPersistentData().putBoolean("DivineStrikeLifeUsedThisTurn", false);
                player.getPersistentData().putBoolean("DivineStrikeTrickeryUsedThisTurn", false);
                player.getPersistentData().putBoolean("DivineStrikeNatureUsedThisTurn", false);
            }

            net.minecraft.world.entity.Entity directSource = event.getSource().getDirectEntity();
            int pierceLevel = 0;
            int pierceOrder = 0;
            if (directSource instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                pierceLevel = arrow.getPierceLevel();
                if (pierceLevel > 0) {
                    pierceOrder = arrow.getPersistentData().getInt("DndPierceOrder") + 1;
                    arrow.getPersistentData().putInt("DndPierceOrder", pierceOrder);
                }
            }
            ItemStack weapon;
            if (directSource instanceof net.minecraft.world.entity.projectile.ThrownTrident thrownTrident) {
                ItemStack stack = thrownTrident.getPickupItemStackOrigin();
                weapon = (stack != null && !stack.isEmpty()) ? stack
                        : new ItemStack(net.minecraft.world.item.Items.TRIDENT);
            } else {
                weapon = isOffhandAttack ? player.getOffhandItem()
                        : getActualCombatWeapon(player, player.getMainHandItem());
            }

            if (!com.dndmod.dndmod.weapon.WeaponManager.isTwoHandedValid(player, weapon)) {
                event.setCanceled(true);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.0f);
                String logEntry = "Для использования этого оружия левая рука должна быть свободна.";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, player);
                return;
            }

            int profBonus = 0;
            if (com.dndmod.dndmod.item.WeaponRegistry.isProficient(player, attackerData.getCharacterClass(), weapon.getItem())) {
                profBonus = AbilityScores.getProficiencyBonus(attackerData.getLevel());
            }
            int attackMod = WeaponManager.getAttackModifier(player, weapon, attackerData);

            boolean hasDisadvantage = WeaponManager.hasDisadvantage(player, weapon, attackerData);
            if (!hasDisadvantage && tryApplyWardingFlare(target, player, false)) {
                hasDisadvantage = true;
            }
            if (player.getPersistentData().getInt("ViciousMockeryTicks") > 0) {
                hasDisadvantage = true;
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "ViciousMockeryTicks", 0);
            }
            if (player.getPersistentData().getInt("ExhaustionLevel") >= 3) {
                hasDisadvantage = true;
            }
            boolean isInvisible = player.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)
                    || player.getPersistentData().getBoolean("WasInvisibleBeforeAttack");
            player.getPersistentData().remove("WasInvisibleBeforeAttack");
            // Атака по мобу, который не заметил игрока (вне FOV моба), тоже даёт преимущество.
            boolean wasUnseenByTarget = player.getPersistentData().getBoolean("WasUnseenBeforeAttack");
            player.getPersistentData().remove("WasUnseenBeforeAttack");
            boolean hasAdvantage = isInvisible || wasUnseenByTarget;

            boolean isRecklessAttackActiveThisRoll = false;
            int activeLayout = HotbarLayoutManager.getActiveLayout(player);
            boolean isLayoutOnCooldown = false;
            boolean justAttacked = player.getPersistentData().getBoolean("JustAttackedSlowdown");
            if (!justAttacked) {
                if (activeLayout == 1 && player.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                    isLayoutOnCooldown = true;
                } else if (activeLayout == 2 && player.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                    isLayoutOnCooldown = true;
                }
            }

            boolean isFrenzyAttackActiveThisRoll = false;
            if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.FRENZY)) {
                ItemStack originalHeldItem = player.getInventory().getSelected();
                if (originalHeldItem.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
                    net.minecraft.world.item.component.CustomData customData = originalHeldItem
                            .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
                    if (abilityId.isEmpty() && customData != null) {
                        abilityId = customData.copyTag().getString("SpellId");
                    }
                    if ("frenzy_attack".equals(abilityId)) {
                        isFrenzyAttackActiveThisRoll = true;
                    }
                }
            }

            if (isFrenzyAttackActiveThisRoll) {
                if (!player.getPersistentData().getBoolean("FrenzyActive")) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal("§cБешенство должно быть активно!"), true);
                    event.setCanceled(true);
                    return;
                }
                if (isLayoutOnCooldown) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal("§cСпособность перезаряжается!"), true);
                    event.setCanceled(true);
                    return;
                }

                if (activeLayout == 1) {
                    player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                    int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                } else if (activeLayout == 2) {
                    player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                    int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                }

                player.getPersistentData().putBoolean("IsBonusAttack", true);
                isFrenzyAttack = true;
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Варвар совершает атаку бешенства!", player);
            }

            boolean isWarMagicAttackActiveThisRoll = false;
            if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.WAR_MAGIC)) {
                ItemStack originalHeldItem = player.getInventory().getSelected();
                if (originalHeldItem.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
                    net.minecraft.world.item.component.CustomData customData = originalHeldItem
                            .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
                    if (abilityId.isEmpty() && customData != null) {
                        abilityId = customData.copyTag().getString("SpellId");
                    }
                    if ("war_magic_attack".equals(abilityId)) {
                        isWarMagicAttackActiveThisRoll = true;
                    }
                }
            }

            if (isWarMagicAttackActiveThisRoll) {
                long lastCantripTime = player.getPersistentData().getLong("LastCantripCastTime");
                long currentTimeTick = player.level().getGameTime();
                if (lastCantripTime == 0 || (currentTimeTick - lastCantripTime) > 120) {
                    player.displayClientMessage(net.minecraft.network.chat.Component
                            .literal("§cВы должны сначала применить заговор в течение последних 6 секунд!"), true);
                    event.setCanceled(true);
                    return;
                }
                if (isLayoutOnCooldown) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal("§cСпособность перезаряжается!"), true);
                    event.setCanceled(true);
                    return;
                }

                if (activeLayout == 1) {
                    player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                    int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                } else if (activeLayout == 2) {
                    player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                    int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                }

                player.getPersistentData().putBoolean("IsBonusAttack", true);
                isWarMagicAttack = true;
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Воин совершает удар боевой магии!", player);
            }

            boolean isGuidedStrikeActiveThisRoll = false;
            if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.GUIDED_STRIKE)) {
                ItemStack originalHeldItem = player.getInventory().getSelected();
                if (originalHeldItem.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
                    net.minecraft.world.item.component.CustomData customData = originalHeldItem
                            .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
                    if (abilityId.isEmpty() && customData != null) {
                        abilityId = customData.copyTag().getString("SpellId");
                    }
                    if ("guided_strike".equals(abilityId)) {
                        isGuidedStrikeActiveThisRoll = true;
                    }
                }
            }

            if (isGuidedStrikeActiveThisRoll) {
                int cdCharges = attackerData.getClassResourceCharges();
                if (cdCharges <= 0) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("message.dndmod.no_channel_divinity"), true);
                    event.setCanceled(true);
                    return;
                }
                if (isLayoutOnCooldown) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal("§cСпособность перезаряжается!"), true);
                    event.setCanceled(true);
                    return;
                }

                // Apply layout cooldown (action)
                if (activeLayout == 1) {
                    player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                    int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                } else if (activeLayout == 2) {
                    player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                    int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                }

                player.getPersistentData().putBoolean("GuidedStrikeActive", true);
            }

            if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.RECKLESS_ATTACK)) {
                ItemStack originalHeldItem = player.getInventory().getSelected();
                if (originalHeldItem.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
                    net.minecraft.world.item.component.CustomData customData = originalHeldItem
                            .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    String abilityId = (customData != null) ? customData.copyTag().getString("AbilityId") : "";
                    if (abilityId.isEmpty() && customData != null) {
                        abilityId = customData.copyTag().getString("SpellId");
                    }
                    if ("reckless_attack".equals(abilityId)) {
                        isRecklessAttackActiveThisRoll = true;
                    }
                }
            }

            if (isRecklessAttackActiveThisRoll && !isLayoutOnCooldown) {
                if (player.getPersistentData().getInt("RecklessAttackTicks") <= 0) {
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "RecklessAttackTicks", 120); // 6
                                                                                                                // seconds
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Варвар совершает безрассудную атаку!",
                            player);
                    ModEvents.sendNotification(player, "spell.dndmod.reckless_attack", "reckless_attack");

                    if (activeLayout == 1) {
                        player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                        int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                        PacketDistributor.sendToPlayer(player,
                                new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                    } else if (activeLayout == 2) {
                        player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                        int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                        PacketDistributor.sendToPlayer(player,
                                new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                    }
                }
                hasAdvantage = true;
            } else if (player.getPersistentData().getInt("RecklessAttackTicks") > 0) {
                hasAdvantage = true;
            }

            if (target instanceof net.minecraft.world.entity.LivingEntity targetLiving
                    && targetLiving.getPersistentData().getInt("RecklessAttackTicks") > 0) {
                hasAdvantage = true;
            }

            boolean isFeintingAttackActiveThisRoll = false;
            long feintingExpiry = player.getPersistentData().getLong("FeintingAttackExpiry");
            if (feintingExpiry > player.level().getGameTime()) {
                String feintingTarget = player.getPersistentData().getString("FeintingAttackTarget");
                if (target.getStringUUID().equals(feintingTarget)) {
                    hasAdvantage = true;
                    isFeintingAttackActiveThisRoll = true;
                }
            }
            if (isFeintingAttackActiveThisRoll || feintingExpiry <= player.level().getGameTime()) {
                player.getPersistentData().remove("FeintingAttackTarget");
                player.getPersistentData().remove("FeintingAttackExpiry");
            }

            long distractingExpiry = target.getPersistentData().getLong("DistractingStrikeExpiry");
            if (distractingExpiry > player.level().getGameTime()) {
                String distractingCaster = target.getPersistentData().getString("DistractingStrikeCaster");
                if (!player.getStringUUID().equals(distractingCaster)) {
                    hasAdvantage = true;
                    target.getPersistentData().remove("DistractingStrikeExpiry");
                    target.getPersistentData().remove("DistractingStrikeCaster");
                }
            }

            if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.ASSASSINATE)) {
                String targetUuidStr = target.getStringUUID();
                net.minecraft.nbt.CompoundTag assassinateData = player.getPersistentData()
                        .getCompound("AssassinatedMobs");
                boolean isFirstAttack = !assassinateData.contains(targetUuidStr);

                if (isFirstAttack) {
                    hasAdvantage = true;
                    if (!player.getPersistentData().contains("AssassinatedMobs")) {
                        player.getPersistentData().put("AssassinatedMobs", new net.minecraft.nbt.CompoundTag());
                    }
                    player.getPersistentData().getCompound("AssassinatedMobs").putBoolean(targetUuidStr, true);
                }
            }

            // Enlarge/Reduce Advantage or Disadvantage on Strength-based attacks
            boolean usesStrength = false;
            if (weapon.isEmpty()) {
                usesStrength = true;
            } else {
                com.dndmod.dndmod.weapon.WeaponProperties props = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                        .getStats(weapon.getItem());
                boolean isRanged = weapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem;
                if (!isRanged && (props == null || !props.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.FINESSE))) {
                    usesStrength = true;
                }
            }

            if (usesStrength) {
                if (player.getPersistentData().getBoolean("EnlargedBySpell")) {
                    hasAdvantage = true;
                } else if (player.getPersistentData().getBoolean("ReducedBySpell")) {
                    hasDisadvantage = true;
                }
            }

            // 1. Wolf Totem: Melee attacks by allies against hostiles within 3 blocks of a
            // raging Wolf Totem Barbarian get advantage
            if (!(target instanceof Player)) {
                boolean isRanged = weapon.getItem() instanceof net.minecraft.world.item.BowItem ||
                        weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem ||
                        directSource instanceof net.minecraft.world.entity.projectile.Projectile;
                if (!isRanged) {
                    double radiusBlocks = 3.0;
                    net.minecraft.world.phys.AABB searchArea = target.getBoundingBox().inflate(radiusBlocks);
                    java.util.List<Player> nearbyPlayers = target.level().getEntitiesOfClass(Player.class, searchArea);
                    for (Player p : nearbyPlayers) {
                        if (p != player) { // must be an ally
                            CharacterData pData = CharacterCapability.getCharacterData(p);
                            if (pData != null && pData.hasSubclassOption("totem_wolf") &&
                                    p.getPersistentData().getInt("RageTicks") > 0 &&
                                    isWearingAccessory(p, com.dndmod.dndmod.item.ModItems.WOLF_WOOL_NECKPLACE.get())) {
                                hasAdvantage = true;
                                break;
                            }
                        }
                    }
                }
            }

            // 2. Phantom Totem: Back attacks against raging Phantom Totem Barbarian get
            // disadvantage
            if (isBackAttackWithPhantomTotem(target, player)) {
                hasDisadvantage = true;
            }

            // Entropic Ward: attacker gets disadvantage
            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null && targetData.isCharacterCreated() &&
                        targetData.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK &&
                        com.dndmod.dndmod.character.SubclassIdentifiers.GREAT_OLD_ONE_PATRON.equals(targetData.getCharacterSubclass()) &&
                        targetData.getLevel() >= 6) {

                    net.minecraft.nbt.CompoundTag targetNbt = targetPlayer.getPersistentData();
                    if (!targetNbt.getBoolean("EntropicWardUsed")) {
                        int ticks = targetPlayer.tickCount;
                        int lastTrigger = targetNbt.getInt("EntropicWardLastDisadvantageTick");
                        if (lastTrigger == 0 || (ticks - lastTrigger) >= 120) {
                            hasDisadvantage = true;
                            targetNbt.putInt("EntropicWardLastDisadvantageTick", ticks);
                            targetNbt.putUUID("EntropicWardAttackerUuid", player.getUUID());
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                    "Энтропическая опека: Нападающий получает помеху на атаку.", targetPlayer);
                        }
                    }
                }
            }
            // Warding Flare
            if (tryApplyWardingFlare(target, player, false)) {
                hasDisadvantage = true;
            }

            // Entropic Ward: warlock gets advantage on attacker
            if (player.getPersistentData().getBoolean("EntropicWardAdvantageActive")
                    && target.getUUID().equals(player.getPersistentData().getUUID("EntropicWardTargetUuid"))) {
                if (player.level().getGameTime() <= player.getPersistentData().getLong("EntropicWardAdvantageExpiry")) {
                    hasAdvantage = true;
                } else {
                    player.getPersistentData().remove("EntropicWardAdvantageActive");
                    player.getPersistentData().remove("EntropicWardTargetUuid");
                    player.getPersistentData().remove("EntropicWardAdvantageExpiry");
                }
            }

            // Vow of Enmity: advantage on attacks against marked target
            if (player.getPersistentData().getBoolean("VowOfEnmityActive")
                    && target.getUUID().equals(player.getPersistentData().getUUID("VowOfEnmityTargetUuid"))) {
                if (player.level().getGameTime() <= player.getPersistentData().getLong("VowOfEnmityExpiry")
                        && target.isAlive()) {
                    boolean targetUnconscious = false;
                    if (target instanceof Player targetPlayer
                            && targetPlayer.getPersistentData().getBoolean("IsInDeathSaves")) {
                        targetUnconscious = true;
                    }
                    if (!targetUnconscious) {
                        hasAdvantage = true;
                    } else {
                        player.getPersistentData().remove("VowOfEnmityActive");
                        player.getPersistentData().remove("VowOfEnmityTargetUuid");
                        player.getPersistentData().remove("VowOfEnmityExpiry");
                    }
                } else {
                    player.getPersistentData().remove("VowOfEnmityActive");
                    player.getPersistentData().remove("VowOfEnmityTargetUuid");
                    player.getPersistentData().remove("VowOfEnmityExpiry");
                }
            }

            // Trickery Domain Clone Advantage: if player's clone is within 4.5 blocks of target
            if (!hasAdvantage && player.getPersistentData().hasUUID("ActiveTrickeryCloneUuid")) {
                net.minecraft.world.entity.Entity cloneEnt = player.level().getEntity(player.getPersistentData().getInt("ActiveTrickeryCloneId"));
                if (cloneEnt instanceof com.dndmod.dndmod.entity.TrickeryCloneEntity && cloneEnt.isAlive()) {
                    if (cloneEnt.distanceToSqr(target) <= 20.25) { // 4.5 blocks squared = 20.25
                        hasAdvantage = true;
                    }
                }
            }

            if (target instanceof ServerPlayer targetSp) {
                com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onPlayerAttacked(
                        targetSp, player, !(event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile));
            }
            var customRollMod = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.consumeAttackRollModifiers(player, target);
            if (customRollMod.hasAdvantage()) hasAdvantage = true;
            if (customRollMod.hasDisadvantage()) hasDisadvantage = true;

            if (hasAdvantage && hasDisadvantage) {
                hasAdvantage = false;
                hasDisadvantage = false;
            }

            com.dndmod.dndmod.weapon.D20RollResult rollResult = WeaponManager.rollD20(
                    player,
                    hasDisadvantage ? com.dndmod.dndmod.weapon.RollType.DISADVANTAGE
                            : (hasAdvantage ? com.dndmod.dndmod.weapon.RollType.ADVANTAGE
                                    : com.dndmod.dndmod.weapon.RollType.NORMAL),
                    attackerData.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);

            int impalingLevel = 0;
            int powerLevel = 0;
            int sharpnessLevel = 0;
            ItemEnchantments enchants = weapon.getEnchantments();
            if (enchants != null) {
                for (Holder<Enchantment> holder : enchants.keySet()) {
                    if (holder.is(Enchantments.IMPALING)) {
                        impalingLevel = enchants.getLevel(holder);
                    }
                    if (holder.is(Enchantments.POWER)) {
                        powerLevel = enchants.getLevel(holder);
                    }
                    if (holder.is(Enchantments.SHARPNESS)) {
                        sharpnessLevel = enchants.getLevel(holder);
                    }
                }
            }
            int impalingReduction = 0;
            if (impalingLevel == 1 || impalingLevel == 2) {
                impalingReduction = 1;
            } else if (impalingLevel == 3 || impalingLevel == 4) {
                impalingReduction = 2;
            } else if (impalingLevel >= 5) {
                impalingReduction = 3;
            }

            int powerReduction = 0;
            if (powerLevel == 1 || powerLevel == 2) {
                powerReduction = 1;
            } else if (powerLevel == 3 || powerLevel == 4) {
                powerReduction = 2;
            } else if (powerLevel >= 5) {
                powerReduction = 3;
            }

            int sharpnessReduction = 0;
            if (sharpnessLevel == 1 || sharpnessLevel == 2) {
                sharpnessReduction = 1;
            } else if (sharpnessLevel == 3 || sharpnessLevel == 4) {
                sharpnessReduction = 2;
            } else if (sharpnessLevel >= 5) {
                sharpnessReduction = 3;
            }

            boolean hasChampionFeature = attackerData
                    .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.IMPROVED_CRITICAL_HITS);
            int totalReduction = (hasChampionFeature ? 1 : 0) + impalingReduction + powerReduction + sharpnessReduction;

            if (totalReduction > 0 && rollResult.checkImprovedCritical(totalReduction)) {
                rollResult = rollResult.withCritSuccess(true);
            }
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)) {
                rollResult = rollResult.withCritSuccess(true);
            }

            if (isInvisible) {
                var effect = player.getEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                if (effect == null || effect.getAmplifier() < 1) {
                    player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                }
            }

            int roll = rollResult.getFinalRoll();
            int healPotionBonus = 0;
            if (player.getPersistentData().getInt("WitchHealPotionTicks") > 0) {
                healPotionBonus = WeaponManager.roll(4);
            }

            directSource = event.getSource().getDirectEntity();
            boolean isRangedAttack = (directSource instanceof net.minecraft.world.entity.projectile.Projectile);
            boolean isArcheryActive = (attackerData.hasFightingStyle(com.dndmod.dndmod.character.FightingStyle.ARCHERY)
                    && isRangedAttack);
            int archeryBonus = isArcheryActive ? 2 : 0;

            int precisionBonus = 0;
            ItemStack heldItem = player.getInventory().getSelected();
            activeLayout = HotbarLayoutManager.getActiveLayout(player);
            if (heldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                net.minecraft.world.item.component.CustomData customData = heldItem
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                String mId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                if ("precision_attack".equals(mId)) {
                    int charges = attackerData.getClassResourceCharges();
                    if (charges <= 0) {
                        player.displayClientMessage(net.minecraft.network.chat.Component
                                .literal("§cУ вас нет доступных костей превосходства!"), true);
                    } else {
                        attackerData.setClassResourceCharges(charges - 1);
                        PacketDistributor.sendToPlayer(player,
                                com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(attackerData));

                        if (activeLayout == 1) {
                            player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                            int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                            PacketDistributor.sendToPlayer(player,
                                    new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                        } else if (activeLayout == 2) {
                            player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                            int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                            PacketDistributor.sendToPlayer(player,
                                    new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                        }

                        int dieSize = attackerData.getNextSuperiorityDieSize();
                        if (dieSize <= 0)
                            dieSize = 8;
                        precisionBonus = WeaponManager.roll(dieSize);

                        String logMsg = "Точная атака: Потрачена кость превосходства. К броску атаки добавлено "
                                + precisionBonus + " (1d" + dieSize + ").";
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                    }
                }
            }

            int sacredWeaponBonus = 0;
            if (player.getPersistentData().getBoolean("SacredWeaponActive")) {
                if (player.level().getGameTime() <= player.getPersistentData().getLong("SacredWeaponExpiry")) {
                    int chaMod = attackerData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CHARISMA);
                    sacredWeaponBonus = Math.max(1, chaMod);
                } else {
                    player.getPersistentData().remove("SacredWeaponActive");
                    player.getPersistentData().remove("SacredWeaponExpiry");
                }
            }

            boolean usedGuidedStrikeLog = false;
            boolean usedWarGodsBlessingLog = false;

            int attackValue = roll + profBonus + attackMod + healPotionBonus + archeryBonus + precisionBonus
                    + sacredWeaponBonus;

            // Sync attack roll to client for HUD rendering
            int leftValueLocal = attackValue;
            int rightValueLocal = -1;
            if (rollResult.getType() != com.dndmod.dndmod.weapon.RollType.NORMAL) {
                int r1 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll1() : rollResult.getRoll1();
                int r2 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll2() : rollResult.getRoll2();
                int chosenRoll = rollResult.getFinalRoll() - rollResult.getAuraBonus();
                int otherRoll = (chosenRoll == r1) ? r2 : r1;

                int bonuses = rollResult.getAuraBonus() + profBonus + attackMod + healPotionBonus + archeryBonus
                        + precisionBonus + sacredWeaponBonus;
                leftValueLocal = chosenRoll + bonuses;
                rightValueLocal = otherRoll + bonuses;
            }
            int leftValue = leftValueLocal;
            int rightValue = rightValueLocal;

            int targetAC = 10;
            if (target instanceof Player targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                int targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                targetAC = CombatSystem.calculateAC(targetPlayer, targetDexMod);
            } else {
                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                        .getMobScores(target);
                if (mobScores != null) {
                    targetAC = mobScores.getArmorClass();
                } else {
                    targetAC = 10 + target.getArmorValue();
                }
            }

            int breachLevel = 0;
            ItemEnchantments breachEnchants = weapon.getEnchantments();
            if (breachEnchants != null) {
                for (Holder<Enchantment> holder : breachEnchants.keySet()) {
                    if (holder.is(Enchantments.BREACH)) {
                        breachLevel = breachEnchants.getLevel(holder);
                        break;
                    }
                }
            }
            if (breachLevel > 0) {
                int acReduction = (breachLevel == 1 || breachLevel == 2) ? 1 : (breachLevel == 3 ? 2 : 3);
                targetAC -= acReduction;
            }

            String targetName = target.getName().getString();

            com.dndmod.dndmod.weapon.WeaponProperties props = null;
            if (isRangedAttack || !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                    || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem)) {
                props = com.dndmod.dndmod.weapon.WeaponStatsRegistry.getStats(weapon.getItem());
            }

            // Savage Attacks (Half-Orc critical damage)
            boolean isCritical = rollResult.isCritSuccess();
            int extraOrcDamage = 0;
            if (isCritical && attackerData
                    .getCharacterSubrace() == com.dndmod.dndmod.character.CharacterSubrace.HALF_ORC_DEFAULT) {
                com.dndmod.dndmod.weapon.DamageFormula formula = (props != null) ? props.getPrimaryDamage() : null;
                int sides = (formula != null) ? formula.getDiceSides() : 1;
                extraOrcDamage = com.dndmod.dndmod.weapon.WeaponManager.roll(sides);
                event.setAmount(event.getAmount() + extraOrcDamage);
            }

            // Brutal Critical (Barbarian critical damage)
            int extraBarbDamage = 0;
            if (isCritical && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.BRUTAL_CRITICAL)) {
                boolean isMeleeWeapon = !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem);
                if (isMeleeWeapon) {
                    com.dndmod.dndmod.weapon.DamageFormula formula = (props != null) ? props.getPrimaryDamage() : null;
                    int sides = (formula != null) ? formula.getDiceSides() : 1;
                    extraBarbDamage = com.dndmod.dndmod.weapon.WeaponManager.roll(sides);
                    event.setAmount(event.getAmount() + extraBarbDamage);
                }
            }

            // Rage extra damage
            if (player.getPersistentData().getInt("RageTicks") > 0 && usesStrength && !isRangedAttack) {
                int rageDmg = attackerData.getLevel() >= 9 ? 3 : 2;
                event.setAmount(event.getAmount() + rageDmg);
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Ярость: +" + rageDmg + " к урону.", player);
            }

            // Hunter's Mark extra damage
            int extraHuntersMarkDamage = 0;
            String targetMarkedUuid = player.getPersistentData().getString("HuntersMarkTarget");
            String activeSpell = player.getPersistentData().getString("ActiveConcentrationSpell");
            if ("hunters_mark".equals(activeSpell) && target.getStringUUID().equals(targetMarkedUuid)) {
                int hmRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                if (isCritical) {
                    hmRoll += com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                }
                extraHuntersMarkDamage = hmRoll;
                event.setAmount(event.getAmount() + extraHuntersMarkDamage);
            }

            // 1. Guided Strike (Направленный удар) check
            if (player.getPersistentData().getBoolean("GuidedStrikeActive")) {
                player.getPersistentData().remove("GuidedStrikeActive");
                if (rollResult.isCritSuccess()) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Направленный удар: критический успех, автоматическое попадание. Заряд Божественного канала сохранен.", player);
                } else if (rollResult.isCritFailure()) {
                    int cdCharges = attackerData.getClassResourceCharges();
                    if (cdCharges > 0) {
                        attackerData.setClassResourceCharges(cdCharges - 1);
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(attackerData));
                        usedGuidedStrikeLog = true;
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Направленный удар: потрачен 1 заряд Божественного канала (критический провал).", player);
                    }
                } else {
                    if (attackValue >= targetAC) {
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Направленный удар: атака попала бы и без бонуса. Заряд Божественного канала сохранен.", player);
                    } else {
                        int cdCharges = attackerData.getClassResourceCharges();
                        if (cdCharges > 0) {
                            attackerData.setClassResourceCharges(cdCharges - 1);
                            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(attackerData));
                            attackValue += 10;
                            // ФИКС БАГА GUIDED STRIKE:
                            // Баг: Финальный результат попадания с Guided Strike не показывался на HUD сверху слева (показывался без прибавки).
                            // Причина: Переменные leftValue и rightValue были объявлены как final и не изменялись при добавлении +10 к attackValue.
                            // Решение: Убрали final с leftValue/rightValue и добавляем +10 к ним при успешной активации.
                            leftValue += 10;
                            if (rightValue != -1) {
                                rightValue += 10;
                            }
                            usedGuidedStrikeLog = true;
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Направленный удар: потрачен 1 заряд Божественного канала. Получено +10 к попаданию!", player);
                        } else {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Направленный удар: нет зарядов Божественного канала!", player);
                        }
                    }
                }
            }

            // 2. War God's Blessing (Благословение бога войны) check
            if (player.getPersistentData().getBoolean("WarGodsBlessingActive")) {
                player.getPersistentData().remove("WarGodsBlessingActive");
                java.util.UUID casterUuid = player.getPersistentData().getUUID("WarGodsBlessingCaster");
                player.getPersistentData().remove("WarGodsBlessingCaster");
                
                if (rollResult.isCritSuccess()) {
                    if (casterUuid != null) {
                        ServerPlayer caster = player.level().getServer().getPlayerList().getPlayer(casterUuid);
                        if (caster != null) {
                            CharacterData casterData = CharacterCapability.getCharacterData(caster);
                            if (casterData != null) {
                                int charges = casterData.getClassResourceCharges();
                                casterData.setClassResourceCharges(charges + 1);
                                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(casterData));
                                String logMsg = "Благословение бога войны: критический успех у " + player.getName().getString() + ". Заряд Божественного канала возвращен жрецу.";
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, caster);
                            }
                        }
                    }
                } else if (rollResult.isCritFailure()) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Благословение бога войны: критический провал у " + player.getName().getString() + ".", player);
                    if (casterUuid != null) {
                        ServerPlayer caster = player.level().getServer().getPlayerList().getPlayer(casterUuid);
                        if (caster != null) {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Благословение бога войны: критический провал у " + player.getName().getString() + ".", caster);
                        }
                    }
                } else {
                    if (attackValue >= targetAC) {
                        if (casterUuid != null) {
                            ServerPlayer caster = player.level().getServer().getPlayerList().getPlayer(casterUuid);
                            if (caster != null) {
                                CharacterData casterData = CharacterCapability.getCharacterData(caster);
                                if (casterData != null) {
                                    int charges = casterData.getClassResourceCharges();
                                    casterData.setClassResourceCharges(charges + 1);
                                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(casterData));
                                    String logMsg = "Благословение бога войны: атака " + player.getName().getString() + " попала бы и без бонуса. Заряд Божественного канала возвращен жрецу.";
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, caster);
                                }
                            }
                        }
                    } else {
                        attackValue += 10;
                        leftValue += 10;
                        if (rightValue != -1) {
                            rightValue += 10;
                        }
                        usedWarGodsBlessingLog = true;
                        String logMsg = "Благословение бога войны: к броску атаки " + player.getName().getString() + " добавлено +10!";
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                        if (casterUuid != null) {
                            ServerPlayer caster = player.level().getServer().getPlayerList().getPlayer(casterUuid);
                            if (caster != null) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, caster);
                            }
                        }
                    }
                }
            }

            int finalDamage = (int) event.getAmount();
            boolean hit;
            if (rollResult.isCritSuccess()) {
                hit = true;
            } else if (rollResult.isCritFailure()) {
                hit = false;
            } else {
                if (attackValue >= targetAC) {
                    attackValue = applyCuttingWords(player, target, attackValue, targetAC, false);
                }
                if (attackValue >= targetAC && target.getPersistentData().contains("CombatInspirationDice")) {
                    long expiry = target.getPersistentData().getLong("CombatInspirationExpiry");
                    if (target.level().getGameTime() <= expiry) {
                        int combatInspDice = target.getPersistentData().getInt("CombatInspirationDice");
                        int rolledInsp = com.dndmod.dndmod.weapon.WeaponManager.roll(combatInspDice);
                        int oldAC = targetAC;
                        targetAC += rolledInsp;

                        // Spent log
                        String logMsg = target.getName().getString() + " потратил Боевое вдохновение и добавил "
                                + rolledInsp + " (1d" + combatInspDice + ") к КД (КД: " + oldAC + " -> " + targetAC
                                + ").";
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                        if (target instanceof ServerPlayer spTarget) {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, spTarget);
                        }

                        // Clean NBT and sync
                        target.getPersistentData().remove("CombatInspirationDice");
                        target.getPersistentData().remove("CombatInspirationCaster");
                        target.getPersistentData().remove("CombatInspirationExpiry");

                        if (target instanceof ServerPlayer spTarget) {
                            var targetData = CharacterCapability.getCharacterData(spTarget);
                            if (targetData != null) {
                                targetData.setCombatInspirationDice(0);
                                PacketDistributor.sendToPlayer(spTarget,
                                        com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));
                            }
                        }

                        // Clear active target on caster
                        java.util.UUID casterUuid = target.getPersistentData().getUUID("CombatInspirationCaster");
                        if (casterUuid != null) {
                            ServerPlayer casterPlayer = target.level().getServer().getPlayerList()
                                    .getPlayer(casterUuid);
                            if (casterPlayer != null) {
                                casterPlayer.getPersistentData().remove("ActiveInspirationTarget");
                            }
                        }
                    } else {
                        // Expired, clear silently
                        target.getPersistentData().remove("CombatInspirationDice");
                        target.getPersistentData().remove("CombatInspirationCaster");
                        target.getPersistentData().remove("CombatInspirationExpiry");
                        if (target instanceof ServerPlayer spTarget) {
                            var targetData = CharacterCapability.getCharacterData(spTarget);
                            if (targetData != null) {
                                targetData.setCombatInspirationDice(0);
                                PacketDistributor.sendToPlayer(spTarget,
                                        com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));
                            }
                        }
                    }
                }
                hit = (attackValue >= targetAC);
            }

            if (!hit && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PORTENT) && !attackerData.getPortentRolls().isEmpty()) {
                int attackModTotal = profBonus + attackMod + healPotionBonus + archeryBonus + precisionBonus + sacredWeaponBonus;
                int rawRoll = rollResult.getFinalRoll() - rollResult.getAuraBonus() - rollResult.getInspirationBonus();
                int newRoll = attackerData.checkAndApplyPortent(player, rawRoll, attackModTotal, targetAC, rollResult.isCritFailure());
                if (newRoll != -1) {
                    rollResult = rollResult.withPortentRoll(newRoll);
                    roll = newRoll;
                    attackValue = roll + attackModTotal;
                    hit = true;
                    leftValue = attackValue;
                    rightValue = -1;
                    isCritical = rollResult.isCritSuccess();
                }
            }

            if (!hit && target instanceof ServerPlayer targetPlayer) {
                tryTriggerWrathOfTheStorm(targetPlayer, player, event.getSource());
                net.minecraft.nbt.CompoundTag targetNbt = targetPlayer.getPersistentData();
                if (targetNbt.getInt("EntropicWardLastDisadvantageTick") == targetPlayer.tickCount &&
                        player.getUUID().equals(targetNbt.getUUID("EntropicWardAttackerUuid"))) {
                    targetNbt.putBoolean("EntropicWardAdvantageActive", true);
                    targetNbt.putUUID("EntropicWardTargetUuid", player.getUUID());
                    targetNbt.putLong("EntropicWardAdvantageExpiry", targetPlayer.level().getGameTime() + 240); // 12
                                                                                                                // seconds
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                            "Энтропическая опека: Атака промахнулась! Вы получаете преимущество на следующую атаку по "
                                    + player.getName().getString() + " на 12 секунд.",
                            targetPlayer);
                }
            }

            boolean isMaceAerialAttack = weapon.is(net.minecraft.world.item.Items.MACE) && player.fallDistance > 1.5F
                    && !player.isFallFlying();
            if (isMaceAerialAttack && !hit) {
                hit = true;
                isMaceAerialMiss = true;
                player.fallDistance = 0.0F; // Prevent fall damage
            }

            if ("lightning_arrow".equals(player.getPersistentData().getString("ActiveConcentrationSpell")) && isRangedAttack) {
                int castLevel = player.getPersistentData().getInt("LightningArrowCastLevel");
                if (castLevel <= 0) castLevel = 3;
                com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(player);

                int d8Count = 4 + (castLevel - 3);
                java.util.List<Integer> rolls = new java.util.ArrayList<>();
                int mainDmg = 0;
                for (int i = 0; i < d8Count; i++) {
                    int r = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    rolls.add(r);
                    mainDmg += r;
                }
                StringBuilder sbCalc = new StringBuilder();
                sbCalc.append(rolls.toString()).append(" (").append(d8Count).append("d8)");
                if (!hit) {
                    mainDmg = mainDmg / 2;
                    sbCalc.append(" / 2 (miss) = ").append(mainDmg);
                } else if (isCritical) {
                    java.util.List<Integer> critRolls = new java.util.ArrayList<>();
                    int critDmg = 0;
                    for (int i = 0; i < d8Count; i++) {
                        int r = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                        critRolls.add(r);
                        critDmg += r;
                    }
                    mainDmg += critDmg;
                    sbCalc.append(" + ").append(critRolls.toString()).append(" (crit) = ").append(mainDmg);
                } else {
                    sbCalc.append(" = ").append(mainDmg);
                }

                player.getPersistentData().putInt("LightningArrowDamageValue", mainDmg);
                player.getPersistentData().putString("LightningArrowDamageCalcStr", sbCalc.toString());
                player.getPersistentData().putBoolean("LightningArrowActiveAttack", true);
                
                // Force hit to be true to apply the damage
                hit = true;

                com.dndmod.dndmod.spell.LightningArrowSpell.triggerAreaDamage((ServerPlayer) player, target, castLevel);
            }

            if (!hit) {
                String concSpell = player.getPersistentData().getString("ActiveConcentrationSpell");
                if ("hail_of_thorns".equals(concSpell) && isRangedAttack) {
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(player);
                }
                int smiteLevel = 0;
                if (event.getSource()
                        .getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                    if (arrow.getPersistentData().getBoolean("FiredWithSmite")) {
                        smiteLevel = arrow.getPersistentData().getInt("SmiteLevel");
                    }
                } else {
                    ItemEnchantments smiteEnchants = weapon.getEnchantments();
                    if (smiteEnchants != null) {
                        for (Holder<Enchantment> holder : smiteEnchants.keySet()) {
                            if (holder.is(Enchantments.SMITE)) {
                                smiteLevel = smiteEnchants.getLevel(holder);
                                break;
                            }
                        }
                    }
                }
                int missDamage = 0;
                if (smiteLevel == 2 || smiteLevel == 3) {
                    missDamage = 1;
                } else if (smiteLevel == 4) {
                    missDamage = 2;
                } else if (smiteLevel >= 5) {
                    missDamage = 3;
                }
                if (missDamage > 0) {
                    player.getPersistentData().putBoolean("SmiteMissDamageActive", true);
                    target.hurt(player.damageSources().playerAttack(player), (float) missDamage);
                    player.getPersistentData().remove("SmiteMissDamageActive");
                }
            }

            if (hit) {
                String concSpell = player.getPersistentData().getString("ActiveConcentrationSpell");
                if ("hail_of_thorns".equals(concSpell) && isRangedAttack) {
                    int castLevel = player.getPersistentData().getInt("HailOfThornsCastLevel");
                    if (castLevel <= 0) castLevel = 1;
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(player);
                    com.dndmod.dndmod.spell.HailOfThornsSpell.triggerExplosion((ServerPlayer) player, target, castLevel);
                }
                int baneLevel = 0;
                int channelingLevel = 0;
                if (event.getSource()
                        .getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                    if (arrow.getPersistentData().getBoolean("FiredWithBaneOfArthropods")) {
                        baneLevel = arrow.getPersistentData().getInt("BaneOfArthropodsLevel");
                    }
                    if (arrow.getPersistentData().getBoolean("FiredWithChanneling")) {
                        channelingLevel = 1;
                    }
                } else {
                    ItemEnchantments hitEnchants = weapon.getEnchantments();
                    if (hitEnchants != null) {
                        for (Holder<Enchantment> holder : hitEnchants.keySet()) {
                            if (holder.is(Enchantments.BANE_OF_ARTHROPODS)) {
                                baneLevel = hitEnchants.getLevel(holder);
                            }
                            if (holder.is(Enchantments.CHANNELING)) {
                                channelingLevel = hitEnchants.getLevel(holder);
                            }
                        }
                    }
                }

                if (baneLevel >= 2) {
                    int durationTicks = 0;
                    int amplifier = 0;
                    if (baneLevel == 2) {
                        durationTicks = 120; // 6s
                        amplifier = 0;
                    } else if (baneLevel == 3) {
                        durationTicks = 240; // 12s
                        amplifier = 0;
                    } else if (baneLevel == 4) {
                        durationTicks = 240; // 12s
                        amplifier = 1; // Poison II
                    } else if (baneLevel >= 5) {
                        durationTicks = 360; // 18s
                        amplifier = 1; // Poison II
                    }
                    if (durationTicks > 0) {
                        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.POISON, durationTicks, amplifier));
                    }
                }

                if (channelingLevel > 0 && target.level().isRaining()) {
                    net.minecraft.world.entity.LightningBolt lightning = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT
                            .create(target.level());
                    if (lightning != null) {
                        lightning.moveTo(target.position());
                        if (player instanceof ServerPlayer serverPlayer) {
                            lightning.setCause(serverPlayer);
                        }
                        target.level().addFreshEntity(lightning);
                    }
                }
            }

            if (hit && attackerData.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.PALADIN &&
                    com.dndmod.dndmod.character.SubclassIdentifiers.OATH_OF_VENGEANCE.equals(attackerData.getCharacterSubclass()) && attackerData.getLevel() >= 7) {
                if (isBackAttack(target, player)) {
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player, "DashTicks", 120);
                    String avengerLog = "Неумолимый мститель: Попадание в спину! Вы получаете эффект Рывка на 6 секунд.";
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(avengerLog, player);
                }
            }

            if (hit && player.getPersistentData().contains("CombatInspirationDice")) {
                long expiry = player.getPersistentData().getLong("CombatInspirationExpiry");
                if (player.level().getGameTime() <= expiry) {
                    int combatInspDice = player.getPersistentData().getInt("CombatInspirationDice");
                    int rolledInsp = com.dndmod.dndmod.weapon.WeaponManager.roll(combatInspDice);
                    if (rollResult.isCritSuccess()) {
                        rolledInsp += com.dndmod.dndmod.weapon.WeaponManager.roll(combatInspDice);
                    }
                    event.setAmount(event.getAmount() + rolledInsp);

                    String logMsg = player.getName().getString() + " потратил Боевое вдохновение и добавил "
                            + rolledInsp + " (1d" + combatInspDice + ") к урону.";
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                    if (target instanceof ServerPlayer spTarget) {
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, spTarget);
                    }

                    // Clean NBT and sync
                    player.getPersistentData().remove("CombatInspirationDice");
                    player.getPersistentData().remove("CombatInspirationCaster");
                    player.getPersistentData().remove("CombatInspirationExpiry");
                    var playerData = CharacterCapability.getCharacterData(player);
                    if (playerData != null) {
                        playerData.setCombatInspirationDice(0);
                        PacketDistributor.sendToPlayer(player,
                                com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(playerData));
                    }

                    // Clear active target on caster
                    java.util.UUID casterUuid = player.getPersistentData().getUUID("CombatInspirationCaster");
                    if (casterUuid != null) {
                        ServerPlayer casterPlayer = player.serverLevel().getServer().getPlayerList()
                                .getPlayer(casterUuid);
                        if (casterPlayer != null) {
                            casterPlayer.getPersistentData().remove("ActiveInspirationTarget");
                        }
                    }
                } else {
                    // Expired, clear silently
                    player.getPersistentData().remove("CombatInspirationDice");
                    player.getPersistentData().remove("CombatInspirationCaster");
                    player.getPersistentData().remove("CombatInspirationExpiry");
                    var playerData = CharacterCapability.getCharacterData(player);
                    if (playerData != null) {
                        playerData.setCombatInspirationDice(0);
                        PacketDistributor.sendToPlayer(player,
                                com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(playerData));
                    }
                }
            }

            PacketDistributor.sendToPlayer(player,
                    new com.dndmod.dndmod.network.packet.SyncAttackRollPacket(leftValue, rightValue, hit));

            if (player.getPersistentData().getBoolean("EntropicWardAdvantageActive")
                    && target.getUUID().equals(player.getPersistentData().getUUID("EntropicWardTargetUuid"))) {
                player.getPersistentData().putBoolean("EntropicWardUsed", true);
                player.getPersistentData().remove("EntropicWardAdvantageActive");
                player.getPersistentData().remove("EntropicWardTargetUuid");
                player.getPersistentData().remove("EntropicWardAdvantageExpiry");
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                        "Энтропическая опека: Преимущество использовано, опека израсходована до следующего отдыха.",
                        player);
            }

            heldItem = player.getInventory().getSelected();
            boolean isDivinePunishmentActive = false;
            if (heldItem.is(com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get())) {
                net.minecraft.world.item.component.CustomData customData = heldItem
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                String spellId = (customData != null) ? customData.copyTag().getString("SpellId") : "";
                if ("divine_punishment".equals(spellId)) {
                    isDivinePunishmentActive = true;
                }
            }

            boolean isManeuverActive = false;
            String activeManeuverId = "";
            int extraManeuverDamage = 0;
            int maneuverDieSize = 8;
            if (heldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                net.minecraft.world.item.component.CustomData customData = heldItem
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                activeManeuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                if ("lunging_attack".equals(activeManeuverId) || "pushing_attack".equals(activeManeuverId)
                        || "goading_attack".equals(activeManeuverId) || "disarming_attack".equals(activeManeuverId)
                        || "distracting_strike".equals(activeManeuverId)
                        || "sweeping_attack".equals(activeManeuverId)) {
                    com.dndmod.dndmod.spell.Maneuver registeredM = com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(activeManeuverId);
                    if (!(registeredM instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd) || dd.hasBuiltinBehavior()) {
                        isManeuverActive = true;
                    }
                }
            }

            if (isManeuverActive && "sweeping_attack".equals(activeManeuverId)) {
                directSource = event.getSource().getDirectEntity();
                boolean isRanged = (directSource instanceof net.minecraft.world.entity.projectile.Projectile);
                boolean isMelee = !isRanged && !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem);
                if (!isMelee) {
                    isManeuverActive = false;
                }
            }

            float currentAttackScale = isOffhandAttack
                    ? (float) player.getPersistentData().getDouble("OffhandAttackScale")
                    : (player.getPersistentData().contains("MeleeAttackScale")
                            ? (float) player.getPersistentData().getDouble("MeleeAttackScale")
                            : player.getAttackStrengthScale(0.5F));
            activeLayout = HotbarLayoutManager.getActiveLayout(player);
            isLayoutOnCooldown = false;
            if (!justAttacked) {
                if (activeLayout == 1 && player.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                    isLayoutOnCooldown = true;
                } else if (activeLayout == 2 && player.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                    isLayoutOnCooldown = true;
                }
            }

            if (!isManeuverActive && hit && !activeManeuverId.isEmpty() && target.isAlive() && player.isAlive()
                    && com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(activeManeuverId) instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd
                    && dd.isWeaponStrikeManeuver()) {
                dd.executeOnDirectWeaponHit(player, target, isRangedAttack, isCritical, activeLayout, isLayoutOnCooldown);
            }

            if (isManeuverActive && hit) {
                if (!isLayoutOnCooldown) {
                    int charges = attackerData.getClassResourceCharges();
                    if (charges <= 0) {
                        player.displayClientMessage(net.minecraft.network.chat.Component
                                .literal("§cУ вас нет доступных костей превосходства!"), true);
                    } else {
                        attackerData.setClassResourceCharges(charges - 1);
                        PacketDistributor.sendToPlayer(player,
                                com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(attackerData));
                        ModEvents.sendNotification(player, "spell.dndmod." + activeManeuverId, activeManeuverId);

                        if (activeLayout == 1) {
                            player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                            int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                            PacketDistributor.sendToPlayer(player,
                                    new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                        } else if (activeLayout == 2) {
                            player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                            int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                            PacketDistributor.sendToPlayer(player,
                                    new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                        }

                        int dieSize = attackerData.getNextSuperiorityDieSize();
                        if (dieSize <= 0)
                            dieSize = 8;
                        maneuverDieSize = dieSize;
                        int rollVal = WeaponManager.roll(dieSize);
                        if (isCritical) {
                            rollVal += WeaponManager.roll(dieSize);
                        }

                        if (!"sweeping_attack".equals(activeManeuverId)) {
                            extraManeuverDamage = rollVal;
                            event.setAmount(event.getAmount() + rollVal);
                        }

                        if ("lunging_attack".equals(activeManeuverId)) {
                            String logMsg = "Атака с выпадом: Потрачена кость превосходства. Нанесено " + rollVal
                                    + " дополнительного урона по " + target.getName().getString() + ".";
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);

                            target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                    net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,
                                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

                            if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                                        target.getX(), target.getY() + 1.0, target.getZ(),
                                        10, 0.2, 0.2, 0.2, 0.2);
                            }
                        } else if ("pushing_attack".equals(activeManeuverId)) {
                            boolean isLargeOrSmaller = (target.getBbWidth() <= 2.5F);
                            int dc = 8 + profBonus + Math.max(attackerData.getAbilityModifier(AbilityType.STRENGTH),
                                    attackerData.getAbilityModifier(AbilityType.DEXTERITY));

                            boolean saveSucceeded = false;
                            String rollFormatted = "";
                            int saveValue = 0;
                            int targetStrMod = 0;

                            if (target instanceof ServerPlayer targetPlayer) {
                                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                if (targetData != null) {
                                    com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager
                                            .rollSavingThrow(targetPlayer, AbilityType.STRENGTH, DamageType.BLUDGEONING,
                                                    false, dc);
                                    int saveRoll = saveRollResult.getFinalRoll();
                                    rollFormatted = saveRollResult.getFormattedRolls();
                                    targetStrMod = targetData.getAbilityModifier(AbilityType.STRENGTH);
                                    int targetProfBonus = targetData
                                            .hasProficiency(com.dndmod.dndmod.character.Skill.STRENGTH_SAVE)
                                                    ? targetData.getProficiencyBonus()
                                                    : 0;
                                    saveValue = saveRoll + targetStrMod + targetProfBonus;
                                    saveSucceeded = saveRollResult.isCritSuccess()
                                            || (!saveRollResult.isCritFailure() && saveValue >= dc);
                                    WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                            saveSucceeded);
                                }
                            } else {
                                int saveRoll = WeaponManager.roll(20);
                                rollFormatted = String.valueOf(saveRoll);
                                if (saveRoll == 20)
                                    rollFormatted += " (Критический успех!)";
                                else if (saveRoll == 1)
                                    rollFormatted += " (Критический провал!)";

                                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                                if (mobScores != null) {
                                    targetStrMod = mobScores.getModifier(AbilityType.STRENGTH);
                                }
                                saveValue = saveRoll + targetStrMod;
                                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                            }

                            String saveBreakdown;
                            if (target instanceof ServerPlayer targetPlayer) {
                                saveBreakdown = rollFormatted + " + " + targetStrMod + " (Str) + "
                                        + (saveValue
                                                - (rollFormatted.contains("Крит") ? 20
                                                        : Integer.parseInt(
                                                                rollFormatted.split(" ")[0].replaceAll("[^0-9]", "")))
                                                - targetStrMod)
                                        + " (Prof) = " + saveValue;
                            } else {
                                saveBreakdown = rollFormatted + " + " + targetStrMod + " (Str) = " + saveValue;
                            }

                            String logMsg;
                            if (isLargeOrSmaller && !saveSucceeded) {
                                double dx = target.getX() - player.getX();
                                double dz = target.getZ() - player.getZ();
                                double dist = Math.sqrt(dx * dx + dz * dz);
                                if (dist > 0.0) {
                                    dx /= dist;
                                    dz /= dist;
                                } else {
                                    dx = player.getLookAngle().x;
                                    dz = player.getLookAngle().z;
                                }
                                target.knockback(2.0, -dx, -dz);
                                target.hurtMarked = true;

                                logMsg = "Толкающая атака: Потрачена кость превосходства. Нанесено " + rollVal
                                        + " дополнительного урона. Спасбросок Силы [" + target.getName().getString()
                                        + "]: " + saveBreakdown + " vs СЛ " + dc
                                        + " -> провален. Цель отброшена на 8 блоков!";
                                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                        net.minecraft.sounds.SoundEvents.IRON_GOLEM_ATTACK,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                            } else {
                                logMsg = "Толкающая атака: Потрачена кость превосходства. Нанесено " + rollVal
                                        + " дополнительного урона. Спасбросок Силы [" + target.getName().getString()
                                        + "]: " + saveBreakdown + " vs СЛ " + dc + " -> пройден. Цель не отброшена.";
                                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                        net.minecraft.sounds.SoundEvents.ANVIL_PLACE,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.5f);
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                            if (target instanceof ServerPlayer targetPlayer) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                            }
                        } else if ("goading_attack".equals(activeManeuverId)) {
                            int dc = 8 + profBonus + Math.max(attackerData.getAbilityModifier(AbilityType.STRENGTH),
                                    attackerData.getAbilityModifier(AbilityType.DEXTERITY));
                            boolean saveSucceeded = false;
                            String rollFormatted = "";
                            int saveValue = 0;
                            int targetWisMod = 0;

                            if (target instanceof ServerPlayer targetPlayer) {
                                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                if (targetData != null) {
                                    com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager
                                            .rollSavingThrow(targetPlayer, AbilityType.WISDOM, DamageType.PSYCHIC,
                                                    false, dc);
                                    int saveRoll = saveRollResult.getFinalRoll();
                                    rollFormatted = saveRollResult.getFormattedRolls();
                                    targetWisMod = targetData.getAbilityModifier(AbilityType.WISDOM);
                                    int targetProfBonus = targetData
                                            .hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE)
                                                    ? targetData.getProficiencyBonus()
                                                    : 0;
                                    saveValue = saveRoll + targetWisMod + targetProfBonus;
                                    saveSucceeded = saveRollResult.isCritSuccess()
                                            || (!saveRollResult.isCritFailure() && saveValue >= dc);
                                    WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                            saveSucceeded);
                                }
                            } else {
                                int saveRoll = WeaponManager.roll(20);
                                rollFormatted = String.valueOf(saveRoll);
                                if (saveRoll == 20)
                                    rollFormatted += " (Критический успех!)";
                                else if (saveRoll == 1)
                                    rollFormatted += " (Критический провал!)";

                                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                                if (mobScores != null) {
                                    targetWisMod = mobScores.getModifier(AbilityType.WISDOM);
                                }
                                saveValue = saveRoll + targetWisMod;
                                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                            }

                            String saveBreakdown;
                            if (target instanceof ServerPlayer targetPlayer) {
                                saveBreakdown = rollFormatted + " + " + targetWisMod + " (Wis) + "
                                        + (saveValue
                                                - (rollFormatted.contains("Крит") ? 20
                                                        : Integer.parseInt(
                                                                rollFormatted.split(" ")[0].replaceAll("[^0-9]", "")))
                                                - targetWisMod)
                                        + " (Prof) = " + saveValue;
                            } else {
                                saveBreakdown = rollFormatted + " + " + targetWisMod + " (Wis) = " + saveValue;
                            }

                            String logMsg;
                            if (!saveSucceeded) {
                                target.getPersistentData().putLong("GoadingAttackExpiry",
                                        target.level().getGameTime() + 240); // 12 seconds = 240 ticks
                                target.getPersistentData().putString("GoadingAttackCaster", player.getStringUUID());

                                logMsg = "Провоцирующая атака: Потрачена кость превосходства. Нанесено " + rollVal
                                        + " дополнительного урона. Спасбросок Мудрости [" + target.getName().getString()
                                        + "]: " + saveBreakdown + " vs СЛ " + dc
                                        + " -> провален. Наложена помеха на атаки по другим целям на 12 секунд!";
                                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                        net.minecraft.sounds.SoundEvents.ZOMBIE_INFECT,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                            } else {
                                logMsg = "Провоцирующая атака: Потрачена кость превосходства. Нанесено " + rollVal
                                        + " дополнительного урона. Спасбросок Мудрости [" + target.getName().getString()
                                        + "]: " + saveBreakdown + " vs СЛ " + dc + " -> пройден. Эффект не наложен.";
                                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                        net.minecraft.sounds.SoundEvents.ANVIL_PLACE,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.5f);
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                            if (target instanceof ServerPlayer targetPlayer) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                            }
                        } else if ("disarming_attack".equals(activeManeuverId)) {
                            int dc = 8 + profBonus + Math.max(attackerData.getAbilityModifier(AbilityType.STRENGTH),
                                    attackerData.getAbilityModifier(AbilityType.DEXTERITY));
                            boolean saveSucceeded = false;
                            String rollFormatted = "";
                            int saveValue = 0;
                            int targetStrMod = 0;

                            if (target instanceof ServerPlayer targetPlayer) {
                                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                if (targetData != null) {
                                    com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager
                                            .rollSavingThrow(targetPlayer, AbilityType.STRENGTH, DamageType.BLUDGEONING,
                                                    false, dc);
                                    int saveRoll = saveRollResult.getFinalRoll();
                                    rollFormatted = saveRollResult.getFormattedRolls();
                                    targetStrMod = targetData.getAbilityModifier(AbilityType.STRENGTH);
                                    int targetProfBonus = targetData
                                            .hasProficiency(com.dndmod.dndmod.character.Skill.STRENGTH_SAVE)
                                                    ? targetData.getProficiencyBonus()
                                                    : 0;
                                    saveValue = saveRoll + targetStrMod + targetProfBonus;
                                    saveSucceeded = saveRollResult.isCritSuccess()
                                            || (!saveRollResult.isCritFailure() && saveValue >= dc);
                                    WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                            saveSucceeded);
                                }
                            } else {
                                int saveRoll = WeaponManager.roll(20);
                                rollFormatted = String.valueOf(saveRoll);
                                if (saveRoll == 20)
                                    rollFormatted += " (Критический успех!)";
                                else if (saveRoll == 1)
                                    rollFormatted += " (Критический провал!)";

                                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                                if (mobScores != null) {
                                    targetStrMod = mobScores.getModifier(AbilityType.STRENGTH);
                                }
                                saveValue = saveRoll + targetStrMod;
                                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                            }

                            String saveBreakdown;
                            if (target instanceof ServerPlayer targetPlayer) {
                                saveBreakdown = rollFormatted + " + " + targetStrMod + " (Str) + "
                                        + (saveValue
                                                - (rollFormatted.contains("Крит") ? 20
                                                        : Integer.parseInt(
                                                                rollFormatted.split(" ")[0].replaceAll("[^0-9]", "")))
                                                - targetStrMod)
                                        + " (Prof) = " + saveValue;
                            } else {
                                saveBreakdown = rollFormatted + " + " + targetStrMod + " (Str) = " + saveValue;
                            }

                            String logMsg;
                            if (!saveSucceeded) {
                                ItemStack held = target.getMainHandItem();
                                if (!held.isEmpty()) {
                                    net.minecraft.world.entity.item.ItemEntity itemEntity = new net.minecraft.world.entity.item.ItemEntity(
                                            target.level(), target.getX(), target.getY(), target.getZ(), held.copy());
                                    target.level().addFreshEntity(itemEntity);

                                    int droppedDice = 6;
                                    if (held.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                                        droppedDice = 8;
                                    } else if (held.getItem() instanceof net.minecraft.world.item.AxeItem) {
                                        droppedDice = 10;
                                    }
                                    target.getPersistentData().putInt("DroppedWeaponDice", droppedDice);
                                    target.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                                            ItemStack.EMPTY);
                                }
                                target.getPersistentData().putBoolean("IsDisarmed", true);

                                logMsg = "Обезоруживающая атака: Потрачена кость превосходства. Нанесено " + rollVal
                                        + " дополнительного урона. Спасбросок Силы [" + target.getName().getString()
                                        + "]: " + saveBreakdown + " vs СЛ " + dc
                                        + " -> провален. Цель выронила оружие!";
                                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                        net.minecraft.sounds.SoundEvents.ITEM_BREAK,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                            } else {
                                logMsg = "Обезоруживающая атака: Потрачена кость превосходства. Нанесено " + rollVal
                                        + " дополнительного урона. Спасбросок Силы [" + target.getName().getString()
                                        + "]: " + saveBreakdown + " vs СЛ " + dc + " -> пройден. Оружие не выпало.";
                                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                        net.minecraft.sounds.SoundEvents.ANVIL_PLACE,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.5f);
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                            if (target instanceof ServerPlayer targetPlayer) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                            }
                        } else if ("distracting_strike".equals(activeManeuverId)) {
                            target.getPersistentData().putLong("DistractingStrikeExpiry",
                                    target.level().getGameTime() + 240);
                            target.getPersistentData().putString("DistractingStrikeCaster", player.getStringUUID());

                            String logMsg = "Отвлекающий удар: Потрачена кость превосходства. Нанесено " + rollVal
                                    + " дополнительного урона. Следующий бросок атаки по "
                                    + target.getName().getString() + " союзниками совершен с преимуществом!";
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                            if (target instanceof ServerPlayer targetPlayer) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                            }

                            target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                                    net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,
                                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.5f);
                        } else if ("sweeping_attack".equals(activeManeuverId)) {
                            double radius = 4.5;
                            net.minecraft.world.phys.AABB box = target.getBoundingBox().inflate(radius);
                            java.util.List<net.minecraft.world.entity.LivingEntity> candidates = player.level()
                                    .getEntitiesOfClass(
                                            net.minecraft.world.entity.LivingEntity.class,
                                            box,
                                            (ent) -> {
                                                if (ent == target || ent == player || !ent.isAlive())
                                                    return false;
                                                if (player.distanceTo(ent) > radius || target.distanceTo(ent) > radius)
                                                    return false;
                                                if (ent instanceof net.minecraft.world.entity.monster.Enemy)
                                                    return true;
                                                if (ent instanceof net.minecraft.world.entity.Mob mob) {
                                                    net.minecraft.world.entity.LivingEntity mobTarget = mob.getTarget();
                                                    if (mobTarget != null) {
                                                        return mobTarget == player
                                                                || mobTarget instanceof net.minecraft.world.entity.player.Player
                                                                || mobTarget instanceof net.minecraft.world.entity.npc.Villager
                                                                || mobTarget instanceof net.minecraft.world.entity.animal.Animal;
                                                    }
                                                }
                                                return false;
                                            });

                            net.minecraft.world.entity.LivingEntity secondTarget = null;
                            double minDist = Double.MAX_VALUE;
                            for (net.minecraft.world.entity.LivingEntity cand : candidates) {
                                double dist = target.distanceToSqr(cand);
                                if (dist < minDist) {
                                    minDist = dist;
                                    secondTarget = cand;
                                }
                            }

                            String logMsg = "";
                            if (secondTarget != null) {
                                int secondAC = 10;
                                if (secondTarget instanceof Player targetPlayer) {
                                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                    int targetDexMod = targetData != null
                                            ? targetData.getAbilityModifier(AbilityType.DEXTERITY)
                                            : 0;
                                    secondAC = CombatSystem.calculateAC(targetPlayer, targetDexMod);
                                } else {
                                    com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                                            .getMobScores(secondTarget);
                                    if (mobScores != null) {
                                        secondAC = mobScores.getArmorClass();
                                    } else {
                                        secondAC = 10 + secondTarget.getArmorValue();
                                    }
                                }

                                boolean secondHit = false;
                                if (rollResult.isCritSuccess()) {
                                    secondHit = true;
                                } else if (rollResult.isCritFailure()) {
                                    secondHit = false;
                                } else {
                                    secondHit = (attackValue >= secondAC);
                                }

                                String secondName = secondTarget.getName().getString();
                                if (secondHit) {
                                    com.dndmod.dndmod.weapon.DamageType secondDmgType;
                                    if (directSource instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                                        secondDmgType = com.dndmod.dndmod.weapon.DamageType.getArrowDamageType(arrow);
                                    } else {
                                        secondDmgType = com.dndmod.dndmod.weapon.DamageType.getItemDamageType(weapon);
                                    }

                                    com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                            .calculate(secondTarget, secondDmgType, rollVal);
                                    float finalSecondDmg = relResult.finalDamage;

                                    secondTarget.hurt(event.getSource(), finalSecondDmg);

                                    secondTarget.level().playSound(null, secondTarget.getX(), secondTarget.getY(),
                                            secondTarget.getZ(),
                                            net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP,
                                            net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                                    if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                        serverLevel.sendParticles(
                                                net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                                                secondTarget.getX(), secondTarget.getY() + 1.0, secondTarget.getZ(),
                                                1, 0.0, 0.0, 0.0, 0.0);
                                    }

                                    logMsg = "Широкая атака: Потрачена кость превосходства. Вы нанесли " + rollVal
                                            + " (" + secondDmgType.getDisplayNameRu() + ") урона по " + secondName
                                            + " (исходный бросок атаки: " + attackValue + " vs КД " + secondAC
                                            + " -> попадание).";
                                } else {
                                    logMsg = "Широкая атака: Потрачена кость превосходства. Вы промахнулись по "
                                            + secondName + " (исходный бросок атаки: " + attackValue + " vs КД "
                                            + secondAC + " -> промах).";
                                }
                            } else {
                                logMsg = "Широкая атака: Потрачена кость превосходства. Рядом нет подходящих целей.";
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                            if (target instanceof ServerPlayer targetPlayer) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                            }
                        }
                    }
                }
            }

            if (hit && isFeintingAttackActiveThisRoll) {
                int dieSize = attackerData.getNextSuperiorityDieSize();
                if (dieSize <= 0)
                    dieSize = 8;
                maneuverDieSize = dieSize;
                int rollVal = WeaponManager.roll(dieSize);
                if (isCritical) {
                    rollVal += WeaponManager.roll(dieSize);
                }
                extraManeuverDamage = rollVal;
                event.setAmount(event.getAmount() + rollVal);
                activeManeuverId = "feinting_attack";

                String logMsg = "Атака с финтом: Нанесено " + rollVal + " дополнительного урона по "
                        + target.getName().getString() + ".";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);

                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.0f);

                if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                            target.getX(), target.getY() + 1.0, target.getZ(),
                            10, 0.2, 0.2, 0.2, 0.2);
                }
            }

            if (isDivinePunishmentActive && hit) {
                if (!isLayoutOnCooldown) {
                    int neededLevel = player.getPersistentData().getInt("SelectedSpellSlotLevel");
                    if (neededLevel <= 0)
                        neededLevel = 1;
                    int currentSlots = attackerData.getCurrentSpellSlots(neededLevel);
                    if (currentSlots <= 0) {
                        player.displayClientMessage(net.minecraft.network.chat.Component
                                .literal("§cУ вас нет свободных ячеек заклинаний " + neededLevel + " уровня!"), true);
                    } else {
                        attackerData.setCurrentSpellSlots(neededLevel, currentSlots - 1);
                        PacketDistributor.sendToPlayer(player,
                                com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(attackerData));

                        if (activeLayout == 1) {
                            player.getPersistentData().putInt("DndLayout1Cooldown", 120);
                            int cd2 = player.getPersistentData().getInt("DndLayout2Cooldown");
                            PacketDistributor.sendToPlayer(player,
                                    new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                        } else if (activeLayout == 2) {
                            player.getPersistentData().putInt("DndLayout2Cooldown", 120);
                            int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                            PacketDistributor.sendToPlayer(player,
                                    new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                        }

                        final int levelToUse = neededLevel;
                        final net.minecraft.world.entity.LivingEntity finalTarget = (net.minecraft.world.entity.LivingEntity) target;
                        final net.minecraft.server.level.ServerPlayer sp = player;
                        com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                            if (sp.isAlive() && !sp.isRemoved() && finalTarget.isAlive() && !finalTarget.isRemoved()) {
                                int numDice = 2 + (levelToUse - 1);
                                int radiantDamage = 0;
                                java.util.Random rand = new java.util.Random();
                                StringBuilder rollStr = new StringBuilder();
                                for (int i = 0; i < numDice; i++) {
                                    int radiantRoll = rand.nextInt(8) + 1;
                                    radiantDamage += radiantRoll;
                                    if (i > 0)
                                        rollStr.append(" + ");
                                    rollStr.append(radiantRoll);
                                }

                                finalTarget.getPersistentData().putBoolean("IsSpellDamage", true);
                                finalTarget.getPersistentData().putString("SpellPrimaryDamageType", "RADIANT");
                                finalTarget.getPersistentData().putString("SpellName", "Божественная кара");
                                finalTarget.hurt(sp.damageSources().indirectMagic(sp, sp), (float) radiantDamage);

                                String logMsg = "Божественная кара (" + levelToUse + " ур. ячейки): Нанесено "
                                        + radiantDamage + " лучистого урона (" + numDice + "d8: [" + rollStr
                                        + "]) по " + finalTarget.getName().getString();
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, sp);

                                sp.level().playSound(null, finalTarget.getX(), finalTarget.getY(),
                                        finalTarget.getZ(),
                                        net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.2f);

                                if (sp.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                    serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH,
                                            finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                            3, 0.2, 0.2, 0.2, 0.0);
                                }
                            }
                        });
                    }
                }
            }

            String rollDisplay = rollResult.getFormattedRolls();
            if (rollResult.isCritSuccess()) {
                rollDisplay += " (Критический успех!)";
            } else if (rollResult.isCritFailure()) {
                rollDisplay += " (Критический провал!)";
            }

            String abilityName = (props != null && props.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.FINESSE) ||
                    weapon.getItem() instanceof net.minecraft.world.item.BowItem ||
                    weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem) ? "Dex" : "Str";

            StringBuilder sbRoll = new StringBuilder();
            if (profBonus > 0) {
                sbRoll.append(" + ").append(profBonus).append(" (Prof)");
            }
            sbRoll.append(" + ").append(attackMod).append(" (").append(abilityName).append(")");
            if (healPotionBonus > 0) {
                sbRoll.append(" + ").append(healPotionBonus).append(" (Heal Potion)");
            }
            if (isArcheryActive) {
                sbRoll.append(" + 2 (Archery)");
            }
            if (precisionBonus > 0) {
                sbRoll.append(" + ").append(precisionBonus).append(" (Точная атака)");
            }
            if (sacredWeaponBonus > 0) {
                sbRoll.append(" + ").append(sacredWeaponBonus).append(" (Священное оружие)");
            }
            if (usedGuidedStrikeLog) {
                sbRoll.append(" + 10 (Направленный удар)");
            }
            if (usedWarGodsBlessingLog) {
                sbRoll.append(" + 10 (Благословение бога войны)");
            }
            sbRoll.append(" = ").append(attackValue);
            String rollCalcStr = sbRoll.toString();

            String traitsStr = "[]";
            if (props != null && !props.getTraits().isEmpty()) {
                traitsStr = props.getTraits().toString();
            }
            com.dndmod.dndmod.character.CharacterRace race = attackerData.getCharacterRace();
            String sizeStr = (race == com.dndmod.dndmod.character.CharacterRace.GNOME
                    || race == com.dndmod.dndmod.character.CharacterRace.HALFLING) ? "SMALL" : "MEDIUM";
            String heavyPenalty = hasDisadvantage ? "YES" : "NO";

            StringBuilder debugLog = new StringBuilder();
            debugLog.append("Weapon Traits: ").append(traitsStr).append("\n");
            debugLog.append("Race Size: ").append(sizeStr).append("\n");
            debugLog.append("Heavy Penalty Applied: ").append(heavyPenalty).append("\n");
            debugLog.append("Attack Roll: ").append(rollResult.getFormattedRolls());
            if (rollResult.isCritSuccess()) {
                debugLog.append(" (Критический успех!)");
            } else if (rollResult.isCritFailure()) {
                debugLog.append(" (Критический провал!)");
            }
            debugLog.append("\n");

            boolean isHordeBreakerActive = false;
            if (attackerData.hasSubclassOption("horde_breaker") && !isBonusAttack) {
                boolean used = player.getPersistentData().getBoolean("HordeBreakerUsedInCycle");
                if (!used) {
                    isHordeBreakerActive = true;
                }
            }

            if (isHordeBreakerActive) {
                double tempReach = 4.5;
                if (weapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                    tempReach = 24.0;
                }
                final double reach = tempReach;

                double searchRadius = 2.0;
                net.minecraft.world.phys.AABB searchBox = target.getBoundingBox().inflate(searchRadius);
                java.util.List<net.minecraft.world.entity.LivingEntity> candidates = player.level().getEntitiesOfClass(
                        net.minecraft.world.entity.LivingEntity.class,
                        searchBox,
                        (ent) -> {
                            if (ent == target || !ent.isAlive())
                                return false;
                            if (player.distanceTo(ent) > reach)
                                return false;
                            if (ent instanceof net.minecraft.world.entity.Mob mob) {
                                if (mob.getTarget() == player)
                                    return true;
                            }
                            return ent instanceof net.minecraft.world.entity.monster.Enemy;
                        });

                net.minecraft.world.entity.LivingEntity closest = null;
                double minDistance = Double.MAX_VALUE;
                for (net.minecraft.world.entity.LivingEntity candidate : candidates) {
                    double distToFirst = target.distanceToSqr(candidate);
                    if (distToFirst < minDistance) {
                        minDistance = distToFirst;
                        closest = candidate;
                    }
                }

                if (closest != null) {
                    final net.minecraft.world.entity.LivingEntity secondTarget = closest;
                    player.getPersistentData().putBoolean("IsBonusAttack", true);
                    player.getPersistentData().putBoolean("HordeBreakerUsedInCycle", true);
                    String logMsg = "Сокрушитель орд: Дополнительная атака по " + secondTarget.getName().getString();
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                    secondTarget.hurt(player.damageSources().playerAttack(player), 1.0F);
                    player.getPersistentData().remove("IsBonusAttack");
                }
            }

            if (!hit) {
                event.setCanceled(true);

                if (target instanceof net.minecraft.world.entity.Mob mobTarget) {
                    mobTarget.setTarget(player);
                }
                target.setLastHurtByMob(player);
                target.lastDamageSource = event.getSource();
                target.lastDamageStamp = target.level().getGameTime();
                if (target instanceof net.minecraft.world.entity.NeutralMob neutral) {
                    neutral.setPersistentAngerTarget(player.getUUID());
                    neutral.setRemainingPersistentAngerTime(800);
                }

                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.0f);

                String logEntry = debugLog.toString() +
                        "\nPlayer attacked " + targetName + "\n" +
                        rollCalcStr + " vs AC " + targetAC + "\n" +
                        "Miss!";

                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, player);
                if (target instanceof ServerPlayer targetPlayer) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);

                    ItemStack targetHeldItem = targetPlayer.getInventory().getSelected();
                    String targetManeuverId = "";
                    if (targetHeldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                        net.minecraft.world.item.component.CustomData customData = targetHeldItem
                                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                        targetManeuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                    }

                    if ("riposte".equals(targetManeuverId) && event.getSource().getDirectEntity() == player
                            && player != null) {
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData != null && targetData.isCharacterCreated()
                                && targetData.getClassResourceCharges() > 0) {
                            int targetActiveLayout = HotbarLayoutManager.getActiveLayout(targetPlayer);
                            boolean isRiposteLayoutOnCooldown = false;
                            if (targetActiveLayout == 1
                                    && targetPlayer.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                                isRiposteLayoutOnCooldown = true;
                            } else if (targetActiveLayout == 2
                                    && targetPlayer.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                                isRiposteLayoutOnCooldown = true;
                            }

                            if (!isRiposteLayoutOnCooldown) {
                                if (targetActiveLayout == 1) {
                                    targetPlayer.getPersistentData().putInt("DndLayout1Cooldown", 120);
                                    int cd2 = targetPlayer.getPersistentData().getInt("DndLayout2Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                                } else if (targetActiveLayout == 2) {
                                    targetPlayer.getPersistentData().putInt("DndLayout2Cooldown", 120);
                                    int cd1 = targetPlayer.getPersistentData().getInt("DndLayout1Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                                }

                                ItemStack rightHandWeapon = getActualCombatWeapon(targetPlayer, targetHeldItem);
                                boolean riposteUsesStrength = true;
                                if (!rightHandWeapon.isEmpty()) {
                                    com.dndmod.dndmod.weapon.WeaponProperties riposteProps = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                                            .getStats(rightHandWeapon.getItem());
                                    if (riposteProps != null
                                            && riposteProps.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.FINESSE)) {
                                        riposteUsesStrength = false;
                                    }
                                }

                                boolean hasAdv = false;
                                boolean hasDis = false;
                                if (targetPlayer.getPersistentData().getBoolean("EnlargedBySpell")) {
                                    hasAdv = true;
                                } else if (targetPlayer.getPersistentData().getBoolean("ReducedBySpell")) {
                                    hasDis = true;
                                }
                                com.dndmod.dndmod.weapon.D20RollResult riposteRollResult = WeaponManager.rollD20(
                                        targetPlayer,
                                        hasDis ? com.dndmod.dndmod.weapon.RollType.DISADVANTAGE
                                                : (hasAdv ? com.dndmod.dndmod.weapon.RollType.ADVANTAGE
                                                        : com.dndmod.dndmod.weapon.RollType.NORMAL),
                                        targetData
                                                .getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);

                                int riposteImpalingLevel = 0;
                                int ripostePowerLevel = 0;
                                ItemEnchantments riposteEnchants = rightHandWeapon.getEnchantments();
                                if (riposteEnchants != null) {
                                    for (Holder<Enchantment> holder : riposteEnchants.keySet()) {
                                        if (holder.is(Enchantments.IMPALING)) {
                                            riposteImpalingLevel = riposteEnchants.getLevel(holder);
                                        }
                                        if (holder.is(Enchantments.POWER)) {
                                            ripostePowerLevel = riposteEnchants.getLevel(holder);
                                        }
                                    }
                                }
                                int riposteImpalingReduction = 0;
                                if (riposteImpalingLevel == 1 || riposteImpalingLevel == 2) {
                                    riposteImpalingReduction = 1;
                                } else if (riposteImpalingLevel == 3 || riposteImpalingLevel == 4) {
                                    riposteImpalingReduction = 2;
                                } else if (riposteImpalingLevel >= 5) {
                                    riposteImpalingReduction = 3;
                                }

                                int ripostePowerReduction = 0;
                                if (ripostePowerLevel == 1 || ripostePowerLevel == 2) {
                                    ripostePowerReduction = 1;
                                } else if (ripostePowerLevel == 3 || ripostePowerLevel == 4) {
                                    ripostePowerReduction = 2;
                                } else if (ripostePowerLevel >= 5) {
                                    ripostePowerReduction = 3;
                                }

                                boolean riposteHasChampionFeature = targetData.hasFeature(
                                        com.dndmod.dndmod.character.ClassFeatureType.IMPROVED_CRITICAL_HITS);
                                int riposteTotalReduction = (riposteHasChampionFeature ? 1 : 0)
                                        + riposteImpalingReduction + ripostePowerReduction;

                                if (riposteTotalReduction > 0
                                        && riposteRollResult.checkImprovedCritical(riposteTotalReduction)) {
                                    riposteRollResult = riposteRollResult.withCritSuccess(true);
                                }

                                int riposteRoll = riposteRollResult.getFinalRoll();
                                int profBonusLocal = 0;
                                if (com.dndmod.dndmod.item.WeaponRegistry.isProficient(targetPlayer, targetData.getCharacterClass(), rightHandWeapon.getItem())) {
                                    profBonusLocal = com.dndmod.dndmod.character.AbilityScores.getProficiencyBonus(targetData.getLevel());
                                }
                                int attackModLocal = com.dndmod.dndmod.weapon.WeaponManager
                                        .getAttackModifier(targetPlayer, rightHandWeapon, targetData);
                                int riposteAttackValue = riposteRoll + profBonusLocal + attackModLocal;

                                int attackerAC = 10;
                                if (player instanceof Player attackerPlayer) {
                                    CharacterData attackerDataLocal = CharacterCapability
                                            .getCharacterData(attackerPlayer);
                                    int attackerDexMod = attackerDataLocal != null
                                            ? attackerDataLocal.getAbilityModifier(AbilityType.DEXTERITY)
                                            : 0;
                                    attackerAC = CombatSystem.calculateAC(attackerPlayer, attackerDexMod);
                                } else {
                                    com.dndmod.dndmod.character.MobAbilityScores riposteMobScores = com.dndmod.dndmod.character.MobStats
                                            .getMobScores(player);
                                    if (riposteMobScores != null) {
                                        attackerAC = riposteMobScores.getArmorClass();
                                    } else {
                                        attackerAC = 10 + player.getArmorValue();
                                    }
                                }

                                boolean riposteHit = false;
                                if (riposteRollResult.isCritSuccess()) {
                                    riposteHit = true;
                                } else if (riposteRollResult.isCritFailure()) {
                                    riposteHit = false;
                                } else {
                                    riposteHit = (riposteAttackValue >= attackerAC);
                                }

                                String riposteLogMsg = "";
                                if (riposteHit) {
                                    int charges = targetData.getClassResourceCharges();
                                    targetData.setClassResourceCharges(charges - 1);
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));

                                    int dieSize = targetData.getNextSuperiorityDieSize();
                                    if (dieSize <= 0)
                                        dieSize = 8;
                                    int extraDmg = WeaponManager.roll(dieSize);
                                    if (riposteRollResult.isCritSuccess()) {
                                        extraDmg += WeaponManager.roll(dieSize);
                                    }

                                    int baseDmg = 1;
                                    com.dndmod.dndmod.weapon.WeaponProperties riposteProps = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                                            .getStats(rightHandWeapon.getItem());
                                    if (riposteProps != null) {
                                        com.dndmod.dndmod.weapon.DamageFormula riposteFormula = riposteProps
                                                .getPrimaryDamage();
                                        if (riposteFormula != null) {
                                            int count = riposteFormula.getDiceCount();
                                            int sides = riposteFormula.getDiceSides();
                                            int rolledWeaponVal = 0;
                                            for (int i = 0; i < count; i++) {
                                                rolledWeaponVal += WeaponManager.roll(sides);
                                            }
                                            if (riposteRollResult.isCritSuccess()) {
                                                for (int i = 0; i < count; i++) {
                                                    rolledWeaponVal += WeaponManager.roll(sides);
                                                }
                                            }
                                            baseDmg = rolledWeaponVal;
                                        }
                                    }
                                    int strOrDexMod = riposteUsesStrength
                                            ? targetData.getAbilityModifier(AbilityType.STRENGTH)
                                            : targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                    int rawDmg = Math.max(1, baseDmg + strOrDexMod + extraDmg);

                                    com.dndmod.dndmod.weapon.DamageType riposteDmgType = com.dndmod.dndmod.weapon.DamageType
                                            .getItemDamageType(rightHandWeapon);
                                    com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                            .calculate(player, riposteDmgType, rawDmg);
                                    float finalDmg = relResult.finalDamage;

                                    player.hurt(targetPlayer.damageSources().playerAttack(targetPlayer), finalDmg);

                                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                                            net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,
                                            net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

                                    riposteLogMsg = "Ответный удар: Вы попали по " + player.getName().getString()
                                            + " (исходный бросок атаки: " + riposteAttackValue + " vs КД " + attackerAC
                                            + " -> попадание). Потрачена кость превосходства. Нанесено " + rawDmg + " ("
                                            + riposteDmgType.getDisplayNameRu() + ") урона (включая " + extraDmg
                                            + " от кости превосходства).";
                                } else {
                                    riposteLogMsg = "Ответный удар: Вы промахнулись по " + player.getName().getString()
                                            + " (исходный бросок атаки: " + riposteAttackValue + " vs КД " + attackerAC
                                            + " -> промах). Кость превосходства не потрачена.";
                                }
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(riposteLogMsg, targetPlayer);
                            }
                        }
                    }
                }
            } else {
                target.getPersistentData().putBoolean("LastAttackWasCritical", isCritical);

                if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.ELDRITCH_STRIKE)) {
                    target.getPersistentData().putUUID("EldritchStrikeCasterUUID", player.getUUID());
                    target.getPersistentData().putLong("EldritchStrikeExpiry", player.level().getGameTime() + 240);
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                            "Мистический удар: цель [" + target.getName().getString() + "] уязвима к заклинаниям ["
                                    + player.getName().getString() + "] на 12 секунд.",
                            player);
                    ModEvents.sendNotification(player, "spell.dndmod.eldritch_strike", "eldritch_strike");
                    ModEvents.sendNotification(target, "spell.dndmod.eldritch_strike", "eldritch_strike");
                }
                String hitLabel;
                if (isMaceAerialMiss) {
                    hitLabel = "Промах! Половинный урон от воздушной атаки булавы";
                } else {
                    hitLabel = isCritical ? "Critical Hit!" : "Hit!";
                    if (extraOrcDamage > 0) {
                        hitLabel += " (Savage Attack!)";
                    }
                }

                DamageType dmgType;
                // ФИКС БАГА: Урон от попадания Молниевой стрелы отображался и наносился как колющий вместо электрического.
                // ПРИЧИНА СБОЯ: dmgType вычислялся локально по типу снаряда (стрелы), игнорируя активный эффект заклинания.
                if (player.getPersistentData().getBoolean("LightningArrowActiveAttack")) {
                    dmgType = DamageType.LIGHTNING;
                } else if (event.getSource()
                        .getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                    dmgType = DamageType.getArrowDamageType(arrow);
                } else {
                    dmgType = DamageType.getItemDamageType(weapon);
                }

                int rawDamage;
                String damageCalcStr;

                // БАГФИКС: Скрытая атака применялась с любым оружием (даже не фехтовальным/не дальнобойным),
                // не ограничивалась одним разом за раунд и полностью запрещала атаку левой рукой с фехтовальным оружием.
                // ПРИЧИНА: Проверялось только !isOffhandAttack && hasFeature(SNEAK_ATTACK) без проверки
                // WeaponTrait.FINESSE / дальнобойного снаряда и без флага расхода за раунд.
                boolean sneakWeaponValid = com.dndmod.dndmod.weapon.WeaponManager.canUseSneakAttackWeapon(weapon, isRangedAttack, directSource);
                boolean sneakAlreadyUsed = player.getPersistentData().getBoolean("SneakAttackUsedInCycle");
                boolean hasSneakAttack = !sneakAlreadyUsed
                        && sneakWeaponValid
                        && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SNEAK_ATTACK);
                boolean isSneakAttackApplied = false;
                int sneakDamage = 0;
                String sneakDamageStr = "";

                if (hasSneakAttack && !hasDisadvantage) {
                    boolean hasAllyNearby = false;
                    var adjacentMobs = target.level().getEntitiesOfClass(
                            net.minecraft.world.entity.Mob.class,
                            target.getBoundingBox().inflate(4.0),
                            mob -> mob != target && (net.minecraft.world.entity.Entity) mob != player && mob.isAlive()
                                    && mob.getTarget() == target && target.distanceTo(mob) <= 4.0);
                    if (!adjacentMobs.isEmpty()) {
                        hasAllyNearby = true;
                    }

                    if (hasAdvantage || hasAllyNearby) {
                        isSneakAttackApplied = true;
                        player.getPersistentData().putBoolean("SneakAttackUsedInCycle", true);
                        int sneakDice = 1 + (attackerData.getLevel() - 1) / 2;
                        if (isCritical) {
                            sneakDice *= 2;
                        }
                        java.util.List<Integer> sneakRolls = new java.util.ArrayList<>();
                        for (int i = 0; i < sneakDice; i++) {
                            int r = com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                            sneakRolls.add(r);
                            sneakDamage += r;
                        }
                        sneakDamageStr = sneakRolls.toString() + " (" + sneakDice + "d6) = " + sneakDamage;
                    }
                }

                boolean isColossusSlayerActive = false;
                if (!isOffhandAttack && attackerData.hasSubclassOption("colossus_slayer")) {
                    int count = player.getPersistentData().getInt("ColossusSlayerHits");
                    if (isBonusAttack) {
                        isColossusSlayerActive = (count % 2 == 0);
                    } else {
                        isColossusSlayerActive = (count % 2 == 0);
                        player.getPersistentData().putInt("ColossusSlayerHits", count + 1);
                    }
                }

                boolean isDivineStrikeActive = false;
                boolean isDivineStrikeWarActive = false;
                boolean isDivineStrikeLifeActive = false;
                boolean isDivineStrikeTrickeryActive = false;
                boolean isDivineStrikeNatureActive = false;
                boolean isMeleeForDivineStrike = (event.getSource().getDirectEntity() == player
                        || event.getSource().getDirectEntity() == null) && !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem);
                if (isMeleeForDivineStrike && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_STRIKE_TEMPEST)) {
                    isDivineStrikeActive = true;
                }
                if (isMeleeForDivineStrike && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_STRIKE_WAR)
                        && !player.getPersistentData().getBoolean("DivineStrikeWarUsedThisTurn")) {
                    isDivineStrikeWarActive = true;
                }
                if (isMeleeForDivineStrike && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_STRIKE_LIFE)
                        && !player.getPersistentData().getBoolean("DivineStrikeLifeUsedThisTurn")) {
                    isDivineStrikeLifeActive = true;
                }
                if (isMeleeForDivineStrike && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_STRIKE_TRICKERY)
                        && !player.getPersistentData().getBoolean("DivineStrikeTrickeryUsedThisTurn")) {
                    isDivineStrikeTrickeryActive = true;
                }
                if (isMeleeForDivineStrike && attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_STRIKE_NATURE)
                        && !player.getPersistentData().getBoolean("DivineStrikeNatureUsedThisTurn")) {
                    isDivineStrikeNatureActive = true;
                }

                if (isRangedAttack || !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                        || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem)) {
                    props = com.dndmod.dndmod.weapon.WeaponStatsRegistry.getStats(weapon.getItem());
                } else {
                    props = null;
                }
                boolean isTavernBrawlerUnarmed = attackerData.hasFeat("tavern_brawler")
                        && (weapon.isEmpty() || props == null);
                boolean isMelee = (event.getSource().getDirectEntity() == player
                        || event.getSource().getDirectEntity() == null);
                int strengthBonus = 0;
                if (isMelee && player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)) {
                    var strEffect = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
                    if (strEffect != null) {
                        if (strEffect.getAmplifier() >= 1) {
                            strengthBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(12);
                        } else {
                            strengthBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                        }
                    }
                }
                if (props != null || isTavernBrawlerUnarmed) {
                    com.dndmod.dndmod.weapon.DamageFormula formula;
                    if (isTavernBrawlerUnarmed) {
                        formula = new com.dndmod.dndmod.weapon.DamageFormula(1, 4, 0);
                    } else {
                        formula = com.dndmod.dndmod.weapon.WeaponManager.getVersatileDamageFormula(player, weapon);
                    }
                    int diceCount = formula.getDiceCount();
                    if (isCritical) {
                        diceCount *= 2;
                    }

                    // Duelist Fighting Style
                    boolean isDuelistActive = false;
                    if (attackerData.hasFightingStyle(com.dndmod.dndmod.character.FightingStyle.DUELIST)
                            && props != null) {
                        boolean isMeleeWeapon = !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                                || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem);
                        boolean isTwoHanded = props.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.TWO_HANDED);
                        if (isMeleeWeapon && !isTwoHanded) {
                            ItemStack offhand = player.getOffhandItem();
                            boolean offhandIsWeapon = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                                    .isWeapon(offhand.getItem());
                            if (!offhandIsWeapon) {
                                boolean isVersatile = props.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.VERSATILE);
                                if (!isVersatile || !offhand.isEmpty()) {
                                    isDuelistActive = true;
                                }
                            }
                        }
                    }

                    // Great Weapon Fighting
                    boolean isGwfActive = false;
                    if (attackerData.hasFightingStyle(com.dndmod.dndmod.character.FightingStyle.GREAT_WEAPON_FIGHTING)
                            && props != null) {
                        boolean isMeleeWeapon = !(weapon.getItem() instanceof net.minecraft.world.item.BowItem
                                || weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem);
                        if (isMeleeWeapon) {
                            boolean isTwoHanded = props.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.TWO_HANDED);
                            boolean isVersatile = props.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.VERSATILE);
                            if (isTwoHanded || (isVersatile && player.getOffhandItem().isEmpty())) {
                                isGwfActive = true;
                            }
                        }
                    }

                    boolean hasSavageAttacker = attackerData.hasFeat("savage_attacker");
                    boolean isSavageAttackerActive = false;
                    if (!isOffhandAttack && hasSavageAttacker && !isFrenzyAttack) {
                        int count = player.getPersistentData().getInt("SavageAttackerHits");
                        if (isBonusAttack) {
                            isSavageAttackerActive = (count % 2 == 0);
                        } else {
                            isSavageAttackerActive = (count % 2 == 0);
                            player.getPersistentData().putInt("SavageAttackerHits", count + 1);
                        }
                    }

                    boolean isDwActive = checkAndConsumeDestructiveWrath(player, attackerData, dmgType);

                    java.util.List<Integer> rolls1 = new java.util.ArrayList<>();
                    int weaponDamage1 = 0;
                    for (int i = 0; i < diceCount; i++) {
                        int r = isDwActive ? formula.getDiceSides() : com.dndmod.dndmod.weapon.WeaponManager.roll(formula.getDiceSides());
                        if (!isDwActive && isGwfActive && (r == 1 || r == 2)) {
                            int newR = com.dndmod.dndmod.weapon.WeaponManager.roll(formula.getDiceSides());
                            rolls1.add(newR);
                            weaponDamage1 += newR;
                        } else {
                            rolls1.add(r);
                            weaponDamage1 += r;
                        }
                    }

                    java.util.List<Integer> rolls2 = new java.util.ArrayList<>();
                    int weaponDamage2 = 0;
                    if (isSavageAttackerActive) {
                        for (int i = 0; i < diceCount; i++) {
                            int r = isDwActive ? formula.getDiceSides() : com.dndmod.dndmod.weapon.WeaponManager.roll(formula.getDiceSides());
                            if (!isDwActive && isGwfActive && (r == 1 || r == 2)) {
                                int newR = com.dndmod.dndmod.weapon.WeaponManager.roll(formula.getDiceSides());
                                rolls2.add(newR);
                                weaponDamage2 += newR;
                            } else {
                                rolls2.add(r);
                                weaponDamage2 += r;
                            }
                        }
                    }

                    java.util.List<Integer> rolls;
                    int weaponDamage;
                    boolean savageAttackerTriggered = false;

                    if (isSavageAttackerActive) {
                        if (weaponDamage1 >= weaponDamage2) {
                            rolls = rolls1;
                            weaponDamage = weaponDamage1;
                        } else {
                            rolls = rolls2;
                            weaponDamage = weaponDamage2;
                        }
                        savageAttackerTriggered = true;
                    } else {
                        rolls = rolls1;
                        weaponDamage = weaponDamage1;
                    }

                    int formulaMod = formula.getModifier();
                    int dmgAbilityMod = com.dndmod.dndmod.weapon.WeaponManager.getAttackModifier(player, weapon,
                            attackerData);
                    if (isOffhandAttack && dmgAbilityMod > 0 && !attackerData
                            .hasFightingStyle(com.dndmod.dndmod.character.FightingStyle.TWO_WEAPON_FIGHTING)) {
                        dmgAbilityMod = 0;
                    }
                    isMelee = (event.getSource().getDirectEntity() == player
                            || event.getSource().getDirectEntity() == null);
                    int weaknessReduction = 0;
                    if (isMelee && player.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)) {
                        weaknessReduction = WeaponManager.roll(6);
                    }
                    int duelistBonus = isDuelistActive ? 2 : 0;
                    int colossusSlayerDamage = 0;
                    if (isColossusSlayerActive && target.getHealth() < target.getMaxHealth()) {
                        colossusSlayerDamage = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    }

                    int enlargeReduceBonus = 0;
                    if (player.getPersistentData().getBoolean("EnlargedBySpell")) {
                        enlargeReduceBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                    } else if (player.getPersistentData().getBoolean("ReducedBySpell")) {
                        enlargeReduceBonus = -com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                    }

                    int densityLevel = 0;
                    ItemEnchantments densityEnchants = weapon.getEnchantments();
                    if (densityEnchants != null) {
                        for (Holder<Enchantment> holder : densityEnchants.keySet()) {
                            if (holder.is(Enchantments.DENSITY)) {
                                densityLevel = densityEnchants.getLevel(holder);
                                break;
                            }
                        }
                    }
                    int densityBonus = 0;
                    if (densityLevel > 0 && player.fallDistance > 0.0F && !player.onGround()) {
                        densityBonus = densityLevel;
                    }

                    int baseRaw = weaponDamage + formulaMod + dmgAbilityMod + extraOrcDamage + extraBarbDamage
                            + duelistBonus - weaknessReduction + colossusSlayerDamage + extraHuntersMarkDamage
                            + strengthBonus + extraManeuverDamage + densityBonus;
                    rawDamage = Math.max(0, baseRaw + enlargeReduceBonus);
                    if (player.getPersistentData().getBoolean("ReducedBySpell") && baseRaw > 0 && rawDamage < 1) {
                        rawDamage = 1;
                    }

                    if (isSneakAttackApplied) {
                        rawDamage += sneakDamage;
                    }
                    int displayedRaw = rawDamage;
                    if (isMaceAerialMiss) {
                        rawDamage = Math.max(1, rawDamage / 2);
                    }

                    StringBuilder sbDmg = new StringBuilder();
                    if (savageAttackerTriggered) {
                        sbDmg.append(rolls.toString()).append(" (Дикий атакующий: лучший из ").append(rolls1.toString())
                                .append(" и ").append(rolls2.toString()).append(")");
                    } else {
                        sbDmg.append(rolls.toString()).append(" (").append(diceCount).append("d")
                                .append(formula.getDiceSides()).append(")");
                    }
                    if (isGwfActive) {
                        sbDmg.append(" (GWF)");
                    }
                    if (formulaMod != 0) {
                        sbDmg.append(" + ").append(formulaMod).append(" (Weapon Mod)");
                    }
                    String modSign = (dmgAbilityMod >= 0) ? " + " : " - ";
                    sbDmg.append(modSign).append(Math.abs(dmgAbilityMod));
                    sbDmg.append(" (").append(abilityName).append(")");
                    if (isDuelistActive) {
                        sbDmg.append(" + 2 (Duelist)");
                    }
                    if (densityBonus > 0) {
                        sbDmg.append(" + ").append(densityBonus).append(" (Density)");
                    }
                    if (extraOrcDamage > 0) {
                        sbDmg.append(" + ").append(extraOrcDamage).append(" (Savage Attack)");
                    }
                    if (extraBarbDamage > 0) {
                        sbDmg.append(" + ").append(extraBarbDamage).append(" (Brutal Critical)");
                    }
                    if (extraHuntersMarkDamage > 0) {
                        sbDmg.append(" + ").append(extraHuntersMarkDamage).append(" (Hunter's Mark: ")
                                .append(isCritical ? "2d6" : "1d6").append(")");
                    }
                    if (extraManeuverDamage > 0) {
                        String maneuverName = "lunging_attack".equals(activeManeuverId) ? "Атака с выпадом"
                                : "pushing_attack".equals(activeManeuverId) ? "Толкающая атака"
                                        : "goading_attack".equals(activeManeuverId) ? "Провоцирующая атака"
                                                : "disarming_attack".equals(activeManeuverId) ? "Обезоруживающая атака"
                                                        : "feinting_attack".equals(activeManeuverId) ? "Атака с финтом"
                                                                : "distracting_strike".equals(activeManeuverId)
                                                                        ? "Отвлекающий удар"
                                                                        : "Боевой прием";
                        sbDmg.append(" + ").append(extraManeuverDamage).append(" (").append(maneuverName).append(": ")
                                .append(isCritical ? "2d" : "1d").append(maneuverDieSize).append(")");
                    }
                    if (weaknessReduction > 0) {
                        sbDmg.append(" - ").append(weaknessReduction).append(" (Weakness)");
                    }
                    if (strengthBonus > 0) {
                        var strEffect = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
                        int sides = (strEffect != null && strEffect.getAmplifier() >= 1) ? 12 : 6;
                        sbDmg.append(" + ").append(strengthBonus).append(" (Strength Potion: 1d").append(sides)
                                .append(")");
                    }
                    if (colossusSlayerDamage > 0) {
                        sbDmg.append(" + ").append(colossusSlayerDamage).append(" (Colossus Slayer: 1d8)");
                    }
                    if (isSneakAttackApplied) {
                        sbDmg.append(" + ").append(sneakDamage).append(" (Sneak Attack: ").append(sneakDamageStr)
                                .append(")");
                    }
                    if (enlargeReduceBonus > 0) {
                        sbDmg.append(" + ").append(enlargeReduceBonus).append(" (Enlarge: 1d4)");
                    } else if (enlargeReduceBonus < 0) {
                        sbDmg.append(" - ").append(Math.abs(enlargeReduceBonus)).append(" (Reduce: 1d4)");
                    }
                    if (isMaceAerialMiss) {
                        sbDmg.append(" = ").append(displayedRaw).append(" (промах: половинный урон = ")
                                .append(rawDamage).append(")");
                    } else {
                        sbDmg.append(" = ").append(rawDamage);
                    }
                    damageCalcStr = sbDmg.toString();
                } else {
                    int rolledVal = (int) event.getAmount();
                    isMelee = (event.getSource().getDirectEntity() == player
                            || event.getSource().getDirectEntity() == null);
                    int weaknessReduction = 0;
                    if (isMelee && player.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)) {
                        weaknessReduction = WeaponManager.roll(6);
                    }
                    int colossusSlayerDamage = 0;
                    if (isColossusSlayerActive && target.getHealth() < target.getMaxHealth()) {
                        colossusSlayerDamage = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    }

                    int enlargeReduceBonus = 0;
                    if (player.getPersistentData().getBoolean("EnlargedBySpell")) {
                        enlargeReduceBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                    } else if (player.getPersistentData().getBoolean("ReducedBySpell")) {
                        enlargeReduceBonus = -com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                    }

                    int densityLevel = 0;
                    ItemEnchantments densityEnchants = weapon.getEnchantments();
                    if (densityEnchants != null) {
                        for (Holder<Enchantment> holder : densityEnchants.keySet()) {
                            if (holder.is(Enchantments.DENSITY)) {
                                densityLevel = densityEnchants.getLevel(holder);
                                break;
                            }
                        }
                    }
                    int densityBonus = 0;
                    if (densityLevel > 0 && player.fallDistance > 0.0F && !player.onGround()) {
                        densityBonus = densityLevel;
                    }

                    int baseRaw = rolledVal - weaknessReduction + colossusSlayerDamage + extraHuntersMarkDamage
                            + strengthBonus + extraManeuverDamage + densityBonus;
                    rawDamage = Math.max(0, baseRaw + enlargeReduceBonus);
                    if (player.getPersistentData().getBoolean("ReducedBySpell") && baseRaw > 0 && rawDamage < 1) {
                        rawDamage = 1;
                    }

                    if (isSneakAttackApplied) {
                        rawDamage += sneakDamage;
                    }
                    int displayedRaw = rawDamage;
                    if (isMaceAerialMiss) {
                        rawDamage = Math.max(1, rawDamage / 2);
                    }

                    StringBuilder sbElse = new StringBuilder();
                    sbElse.append(rolledVal);
                    if (weaknessReduction > 0) {
                        sbElse.append(" - ").append(weaknessReduction).append(" (Weakness)");
                    }
                    if (strengthBonus > 0) {
                        var strEffect = player.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
                        int sides = (strEffect != null && strEffect.getAmplifier() >= 1) ? 12 : 6;
                        sbElse.append(" + ").append(strengthBonus).append(" (Strength Potion: 1d").append(sides)
                                .append(")");
                    }
                    if (colossusSlayerDamage > 0) {
                        sbElse.append(" + ").append(colossusSlayerDamage).append(" (Colossus Slayer: 1d8)");
                    }
                    if (extraHuntersMarkDamage > 0) {
                        sbElse.append(" + ").append(extraHuntersMarkDamage).append(" (Hunter's Mark: ")
                                .append(isCritical ? "2d6" : "1d6").append(")");
                    }
                    if (extraManeuverDamage > 0) {
                        String maneuverName = "lunging_attack".equals(activeManeuverId) ? "Атака с выпадом"
                                : "pushing_attack".equals(activeManeuverId) ? "Толкающая атака"
                                        : "goading_attack".equals(activeManeuverId) ? "Провоцирующая атака"
                                                : "disarming_attack".equals(activeManeuverId) ? "Обезоруживающая атака"
                                                        : "feinting_attack".equals(activeManeuverId) ? "Атака с финтом"
                                                                : "distracting_strike".equals(activeManeuverId)
                                                                        ? "Отвлекающий удар"
                                                                        : "Боевой прием";
                        sbElse.append(" + ").append(extraManeuverDamage).append(" (").append(maneuverName).append(": ")
                                .append(isCritical ? "2d" : "1d").append(maneuverDieSize).append(")");
                    }
                    if (densityBonus > 0) {
                        sbElse.append(" + ").append(densityBonus).append(" (Density)");
                    }
                    if (isSneakAttackApplied) {
                        sbElse.append(" + ").append(sneakDamage).append(" (Sneak Attack: ").append(sneakDamageStr)
                                .append(")");
                    }
                    if (enlargeReduceBonus > 0) {
                        sbElse.append(" + ").append(enlargeReduceBonus).append(" (Enlarge: 1d4)");
                    } else if (enlargeReduceBonus < 0) {
                        sbElse.append(" - ").append(Math.abs(enlargeReduceBonus)).append(" (Reduce: 1d4)");
                    }
                    if (isMaceAerialMiss) {
                        sbElse.append(" = ").append(displayedRaw).append(" (промах: половинный урон = ")
                                .append(rawDamage).append(")");
                    } else if (weaknessReduction > 0 || colossusSlayerDamage > 0 || isSneakAttackApplied
                            || strengthBonus > 0 || enlargeReduceBonus != 0 || densityBonus > 0) {
                        sbElse.append(" = ").append(rawDamage);
                    }
                    damageCalcStr = sbElse.toString();
                }

                if (pierceOrder > 1) {
                    int pierceDamage = pierceOrder * pierceLevel;
                    rawDamage += pierceDamage;
                    damageCalcStr = damageCalcStr + " + " + pierceOrder + " * " + pierceLevel + " (Piercing) = "
                            + rawDamage;
                }

                // ФИКС БАГА: Молниевая стрела наносила урон оружия (лука/арбалета) вместо своего собственного.
                // ПРИЧИНА СБОЯ: После первичного перехвата урона и вызова event.setAmount(mainDmg),
                // метод onLivingIncomingDamage продолжал работу, рассчитывая базовый урон оружия,
                // критический урон оружия, силу натяжения тетивы и другие модификаторы,
                // полностью перезаписывая finalDamage в конце.
                // Теперь мы перехватываем rawDamage перед финальным расчетом резистов и логом боя.
                //
                // ФИКС БАГА: Цифра вылетающего урона отображалась цветом колющего урона вместо электрического.
                // ПРИЧИНА СБОЯ: Индикатор урона (DamageIndicatorEvents) считывал тип урона заклинания из тега "LastSpellDamageType" цели.
                // Если этот тег отсутствовал, происходил fallback к типу урона стрелы/оружия (колющий).
                if (player.getPersistentData().contains("LightningArrowDamageValue")) {
                    rawDamage = player.getPersistentData().getInt("LightningArrowDamageValue");
                    damageCalcStr = player.getPersistentData().getString("LightningArrowDamageCalcStr");
                    player.getPersistentData().remove("LightningArrowDamageValue");
                    player.getPersistentData().remove("LightningArrowDamageCalcStr");
                    target.getPersistentData().putString("LastSpellDamageType", com.dndmod.dndmod.weapon.DamageType.LIGHTNING.name());
                }

                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, dmgType, rawDamage, event);
                finalDamage = relResult.finalDamage;

                float tension = 1.0f;
                if (event.getSource()
                        .getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                    if (arrow.getPersistentData().contains("BowTension")) {
                        tension = arrow.getPersistentData().getFloat("BowTension");
                    }
                }
                if (weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                    tension = 1.0f;
                }

                int appliedDamage = finalDamage;
                if (tension < 1.0f) {
                    if (finalDamage > 0) {
                        appliedDamage = (int) Math.ceil(finalDamage * tension);
                        if (appliedDamage < 1) {
                            appliedDamage = 1;
                        }
                    } else {
                        appliedDamage = 0;
                    }
                }

                if (target instanceof ServerPlayer targetPlayer && player != targetPlayer) {
                    ItemStack targetHeldItem = targetPlayer.getInventory().getSelected();
                    String targetManeuverId = "";
                    if (targetHeldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                        net.minecraft.world.item.component.CustomData customData = targetHeldItem
                                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                        targetManeuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                    }

                    if ("parry".equals(targetManeuverId) && event.getSource().getDirectEntity() == player) {
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData != null && targetData.isCharacterCreated()
                                && targetData.getClassResourceCharges() > 0) {
                            int targetActiveLayout = HotbarLayoutManager.getActiveLayout(targetPlayer);
                            boolean isParryLayoutOnCooldown = false;
                            if (targetActiveLayout == 1
                                    && targetPlayer.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                                isParryLayoutOnCooldown = true;
                            } else if (targetActiveLayout == 2
                                    && targetPlayer.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                                isParryLayoutOnCooldown = true;
                            }

                            if (!isParryLayoutOnCooldown) {
                                if (targetActiveLayout == 1) {
                                    targetPlayer.getPersistentData().putInt("DndLayout1Cooldown", 120);
                                    int cd2 = targetPlayer.getPersistentData().getInt("DndLayout2Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                                } else if (targetActiveLayout == 2) {
                                    targetPlayer.getPersistentData().putInt("DndLayout2Cooldown", 120);
                                    int cd1 = targetPlayer.getPersistentData().getInt("DndLayout1Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                                }

                                int charges = targetData.getClassResourceCharges();
                                targetData.setClassResourceCharges(charges - 1);
                                PacketDistributor.sendToPlayer(targetPlayer,
                                        com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));

                                int dieSize = targetData.getNextSuperiorityDieSize();
                                if (dieSize <= 0)
                                    dieSize = 8;
                                int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                int parryRoll = WeaponManager.roll(dieSize);
                                int reduction = parryRoll + dexMod;

                                int originalDamage = appliedDamage;
                                appliedDamage = Math.max(0, appliedDamage - reduction);

                                String parryLogMsg = "Парирование: Потрачена кость превосходства. Урон уменьшен на "
                                        + reduction + " (1d" + dieSize + ": " + parryRoll + " + Ловкость: " + dexMod
                                        + "). Исходный урон: " + originalDamage + " -> Получено: " + appliedDamage
                                        + ".";
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(parryLogMsg, targetPlayer);

                                targetPlayer.level().playSound(null, targetPlayer.getX(), targetPlayer.getY(),
                                        targetPlayer.getZ(),
                                        net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                            }
                        }
                    }
                }

                event.setAmount((float) appliedDamage);
                relationsApplied = true;

                String damageSection;
                if (props != null) {
                    if (relResult.isModified) {
                        damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                relResult.relationText + "\n\n" +
                                "Final Damage:\n" + finalDamage;
                    } else {
                        damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                "Damage Type:\n" + dmgType;
                    }
                } else {
                    if (relResult.isModified) {
                        damageSection = "Damage:\n" + rawDamage + " " + dmgType + "\n\n" +
                                relResult.relationText + "\n\n" +
                                "Final Damage:\n" + finalDamage;
                    } else {
                        damageSection = "Damage: " + finalDamage + "\n\n" +
                                "Damage Type:\n" + dmgType;
                    }
                }

                if (tension < 1.0f) {
                    damageSection += "\n\nBow Tension: " + Math.round(tension * 100) + "%\n" +
                            "Applied Damage: " + appliedDamage;
                }

                String logEntry = debugLog.toString() +
                        "\nPlayer attacked " + targetName + "\n" +
                        rollCalcStr + " vs AC " + targetAC + "\n" +
                        hitLabel + "\n" +
                        damageSection;

                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, player);
                if (target instanceof ServerPlayer targetPlayer) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                }

                if (target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onPlayerWeaponHit(player, target, isRangedAttack, isCritical);
                }

                // Thunderous Smite execution
                if (!isRangedAttack && player.getPersistentData().contains("ThunderousSmiteActive") && target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    player.getPersistentData().remove("ThunderousSmiteActive");
                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(player);

                    int smiteDmgVal1 = com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                    int smiteDmgVal2 = com.dndmod.dndmod.weapon.WeaponManager.roll(6);
                    final int smiteDmg = smiteDmgVal1 + smiteDmgVal2;
                    final net.minecraft.world.entity.LivingEntity finalTarget = target;
                    final ServerPlayer finalPlayer = player;

                    com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                        if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalPlayer.isAlive() && !finalPlayer.isRemoved()) {
                            com.dndmod.dndmod.combat.DamageRelations.Result smiteRel = com.dndmod.dndmod.combat.DamageRelations
                                    .calculate(finalTarget, DamageType.THUNDER, smiteDmg);
                            float finalSmiteDmg = smiteRel.finalDamage;

                            finalTarget.getPersistentData().putString("LastSpellDamageType", DamageType.THUNDER.name());
                            finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true); // Bypasses double logging/calculations
                            finalTarget.hurt(finalPlayer.damageSources().indirectMagic(finalPlayer, finalPlayer), finalSmiteDmg);

                            finalTarget.level().playSound(null, finalTarget.getX(), finalTarget.getY(), finalTarget.getZ(),
                                    net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                                    0.8f, 1.2f);

                            if (finalTarget.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                                        finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                        6, 0.3, 0.3, 0.3, 0.1);
                            }

                            String smiteLog = String.format("Громовая кара: Нанесено %d дополнительного урона (%s) по %s.", (int) finalSmiteDmg, DamageType.THUNDER.getDisplayNameRu(), finalTarget.getName().getString());
                            if (smiteRel.isModified) {
                                smiteLog += "\n\n" + smiteRel.relationText;
                            }

                            // Strength saving throw vs Caster DC
                            com.dndmod.dndmod.character.CharacterData casterData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(finalPlayer);
                            int dc = 8;
                            if (casterData != null) {
                                int chaMod = casterData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CHARISMA);
                                int prof = com.dndmod.dndmod.character.AbilityScores.getProficiencyBonus(casterData.getLevel());
                                dc = 8 + chaMod + prof;
                            }

                            boolean saveSucceeded;
                            int saveRoll;
                            int saveValue;
                            int targetStrMod = 0;
                            int targetProfBonus = 0;
                            String rollFormatted;

                            if (finalTarget instanceof Player targetPlayer) {
                                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager.rollSavingThrow(targetPlayer, com.dndmod.dndmod.character.AbilityType.STRENGTH, null, true, dc);
                                saveRoll = saveRollResult.getFinalRoll();
                                rollFormatted = saveRollResult.getFormattedRolls();
                                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                                if (targetData != null) {
                                    targetStrMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.STRENGTH);
                                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.STRENGTH_SAVE)) {
                                        targetProfBonus = targetData.getProficiencyBonus();
                                    }
                                }
                                saveValue = saveRoll + targetStrMod + targetProfBonus;
                                saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                            } else {
                                saveRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                                rollFormatted = String.valueOf(saveRoll);
                                if (saveRoll == 20) rollFormatted += " (Критический успех!)";
                                else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

                                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(finalTarget);
                                if (mobScores != null) {
                                    targetStrMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.STRENGTH);
                                }
                                saveValue = saveRoll + targetStrMod;
                                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                            }
                            if (saveSucceeded) {
                                smiteLog += String.format("\nСпасбросок Силы: %s преуспел (Сила: %s + %d + %d = %d vs СЛ %d). Эффект отталкивания и замедления проигнорирован.",
                                        finalTarget.getName().getString(), rollFormatted, targetStrMod, targetProfBonus, saveValue, dc);
                            } else {
                                smiteLog += String.format("\nСпасбросок Силы: %s провалил (Сила: %s + %d + %d = %d vs СЛ %d). Цель отброшена на 5 блоков и её скорость уменьшена вдвое.",
                                        finalTarget.getName().getString(), rollFormatted, targetStrMod, targetProfBonus, saveValue, dc);

                                pushTargetAway(finalPlayer, finalTarget, 5.0);
                                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(finalTarget, "ThunderousSmiteSlowTicks", 600);
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(smiteLog, finalPlayer);
                            if (finalTarget instanceof ServerPlayer targetSp) {
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(smiteLog, targetSp);
                            }
                        }
                    });
                }

                // Thunderbolt Strike push for weapon attacks
                if (dmgType == DamageType.LIGHTNING && target.isAlive() && target.getBbWidth() <= 2.5F && appliedDamage > 0) {
                    if (attackerData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.THUNDERBOLT_STRIKE)) {
                        pushTargetAway(player, target, 5.0);
                    }
                }

                // Divine Strike execution
                if (isDivineStrikeActive && target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    boolean isStrikeDwActive = checkAndConsumeDestructiveWrath(player, attackerData, DamageType.THUNDER);
                    int strikeDmgVal = isStrikeDwActive ? 8 : com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    final int strikeDmg = strikeDmgVal;
                    final net.minecraft.world.entity.LivingEntity finalTarget = target;
                    final ServerPlayer finalPlayer = player;
                    com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                        if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalPlayer.isAlive() && !finalPlayer.isRemoved()) {
                            // ФИКС БАГА БОЖЕСТВЕННОГО УДАРА:
                            // Баг: Урон удваивался при уязвимости (наносилось до 32 ед. урона с 1d8) и дублировался комбат-лог.
                            // Причина: target.hurt() вызывал новое событие LivingIncomingDamageEvent, где урон повторно
                            // проходил расчет сопротивлений/уязвимостей и повторно логировался.
                            // Решение: Считаем урон с помощью DamageRelations один раз здесь, помечаем флаг "IsDivineStrikeDamage"
                            // для обхода повторного расчета в onLivingIncomingDamage.
                            com.dndmod.dndmod.combat.DamageRelations.Result strikeRel = com.dndmod.dndmod.combat.DamageRelations
                                    .calculate(finalTarget, DamageType.THUNDER, strikeDmg);
                            float finalStrikeDmg = strikeRel.finalDamage;

                            finalTarget.getPersistentData().putString("LastSpellDamageType", DamageType.THUNDER.name());
                            finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
                            finalTarget.hurt(finalPlayer.damageSources().indirectMagic(finalPlayer, finalPlayer), finalStrikeDmg);
                            
                            finalTarget.level().playSound(null, finalTarget.getX(), finalTarget.getY(), finalTarget.getZ(),
                                    net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                                    0.5f, 1.8f);
                            if (finalTarget.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.GUST,
                                        finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                        5, 0.1, 0.1, 0.1, 0.05);
                            }
                            
                            String strikeLog = String.format("Божественный удар (Домен бури): Нанесено %d дополнительного урона звуком по %s.", (int) finalStrikeDmg, finalTarget.getName().getString());
                            if (strikeRel.isModified) {
                                strikeLog += "\n\n" + strikeRel.relationText;
                            }
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(strikeLog, finalPlayer);
                        }
                    });
                }

                // Divine Strike War Domain execution
                if (isDivineStrikeWarActive && target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    player.getPersistentData().putBoolean("DivineStrikeWarUsedThisTurn", true);
                    final com.dndmod.dndmod.weapon.DamageType strikeDmgType = dmgType;
                    int strikeDmgVal = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    final int strikeDmg = strikeDmgVal;
                    final net.minecraft.world.entity.LivingEntity finalTarget = target;
                    final ServerPlayer finalPlayer = player;
                    com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                        if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalPlayer.isAlive() && !finalPlayer.isRemoved()) {
                            // ФИКС БАГА БОЖЕСТВЕННОГО УДАРА:
                            // Баг: Урон удваивался при уязвимости (наносилось до 32 ед. урона с 1d8) и дублировался комбат-лог.
                            // Причина: target.hurt() вызывал новое событие LivingIncomingDamageEvent, где урон повторно
                            // проходил расчет сопротивлений/уязвимостей и повторно логировался.
                            // Решение: Считаем урон с помощью DamageRelations один раз здесь, помечаем флаг "IsDivineStrikeDamage"
                            // для обхода повторного расчета в onLivingIncomingDamage.
                            com.dndmod.dndmod.combat.DamageRelations.Result strikeRel = com.dndmod.dndmod.combat.DamageRelations
                                    .calculate(finalTarget, strikeDmgType, strikeDmg);
                            float finalStrikeDmg = strikeRel.finalDamage;
                            
                            finalTarget.getPersistentData().putString("LastSpellDamageType", strikeDmgType.name());
                            finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
                            finalTarget.hurt(finalPlayer.damageSources().indirectMagic(finalPlayer, finalPlayer), finalStrikeDmg);
                            
                            finalTarget.level().playSound(null, finalTarget.getX(), finalTarget.getY(), finalTarget.getZ(),
                                    net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT, net.minecraft.sounds.SoundSource.PLAYERS,
                                    1.0f, 1.0f);
                            if (finalTarget.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                                        finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                        8, 0.2, 0.2, 0.2, 0.1);
                            }
                            
                            String strikeLog = String.format("Божественный удар (Домен войны): Нанесено %d дополнительного урона (%s) по %s.", (int) finalStrikeDmg, strikeDmgType.getDisplayNameRu(), finalTarget.getName().getString());
                            if (strikeRel.isModified) {
                                strikeLog += "\n\n" + strikeRel.relationText;
                            }
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(strikeLog, finalPlayer);
                        }
                    });
                }

                // Divine Strike Life Domain execution
                if (isDivineStrikeLifeActive && target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    player.getPersistentData().putBoolean("DivineStrikeLifeUsedThisTurn", true);
                    int strikeDmgVal = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    final int strikeDmg = strikeDmgVal;
                    final net.minecraft.world.entity.LivingEntity finalTarget = target;
                    final ServerPlayer finalPlayer = player;
                    com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                        if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalPlayer.isAlive() && !finalPlayer.isRemoved()) {
                            // Блокируем повторный расчет урона в onLivingIncomingDamage
                            com.dndmod.dndmod.combat.DamageRelations.Result strikeRel = com.dndmod.dndmod.combat.DamageRelations
                                    .calculate(finalTarget, DamageType.RADIANT, strikeDmg);
                            float finalStrikeDmg = strikeRel.finalDamage;
                            
                            finalTarget.getPersistentData().putString("LastSpellDamageType", DamageType.RADIANT.name());
                            finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
                            finalTarget.hurt(finalPlayer.damageSources().indirectMagic(finalPlayer, finalPlayer), finalStrikeDmg);
                            
                            finalTarget.level().playSound(null, finalTarget.getX(), finalTarget.getY(), finalTarget.getZ(),
                                    net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                                    1.0f, 1.2f);
                            if (finalTarget.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                        finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                        8, 0.2, 0.2, 0.2, 0.1);
                            }
                            
                            String strikeLog = String.format("Божественный удар (Домен жизни): Нанесено %d дополнительного урона (%s) по %s.", (int) finalStrikeDmg, DamageType.RADIANT.getDisplayNameRu(), finalTarget.getName().getString());
                            if (strikeRel.isModified) {
                                strikeLog += "\n\n" + strikeRel.relationText;
                            }
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(strikeLog, finalPlayer);
                        }
                    });
                }

                // Divine Strike Trickery Domain execution
                if (isDivineStrikeTrickeryActive && target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    player.getPersistentData().putBoolean("DivineStrikeTrickeryUsedThisTurn", true);
                    int strikeDmgVal = com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    final int strikeDmg = strikeDmgVal;
                    final net.minecraft.world.entity.LivingEntity finalTarget = target;
                    final ServerPlayer finalPlayer = player;
                    com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                        if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalPlayer.isAlive() && !finalPlayer.isRemoved()) {
                            // Блокируем повторный расчет урона в onLivingIncomingDamage
                            com.dndmod.dndmod.combat.DamageRelations.Result strikeRel = com.dndmod.dndmod.combat.DamageRelations
                                    .calculate(finalTarget, DamageType.POISON, strikeDmg);
                            float finalStrikeDmg = strikeRel.finalDamage;
                            
                            finalTarget.getPersistentData().putString("LastSpellDamageType", DamageType.POISON.name());
                            finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
                            finalTarget.hurt(finalPlayer.damageSources().indirectMagic(finalPlayer, finalPlayer), finalStrikeDmg);
                            
                            finalTarget.level().playSound(null, finalTarget.getX(), finalTarget.getY(), finalTarget.getZ(),
                                    net.minecraft.sounds.SoundEvents.SPIDER_HURT, net.minecraft.sounds.SoundSource.PLAYERS,
                                    1.0f, 1.2f);
                            if (finalTarget.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                        finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                        8, 0.2, 0.2, 0.2, 0.1);
                            }
                            
                            String strikeLog = String.format("Божественный удар (Домен обмана): Нанесено %d дополнительного урона (%s) по %s.", (int) finalStrikeDmg, DamageType.POISON.getDisplayNameRu(), finalTarget.getName().getString());
                            if (strikeRel.isModified) {
                                strikeLog += "\n\n" + strikeRel.relationText;
                            }
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(strikeLog, finalPlayer);
                        }
                    });
                }

                // Divine Strike Nature Domain execution
                if (isDivineStrikeNatureActive && target.isAlive() && player.isAlive() && appliedDamage > 0) {
                    player.getPersistentData().putBoolean("DivineStrikeNatureUsedThisTurn", true);
                    
                    String elementStr = player.getPersistentData().getString("DivineStrikeNatureElement").toUpperCase();
                    if (!elementStr.equals("FIRE") && !elementStr.equals("ACID") && !elementStr.equals("COLD")) {
                        elementStr = "COLD";
                    }
                    
                    final String element = elementStr;
                    final com.dndmod.dndmod.weapon.DamageType strikeDmgType = 
                        element.equals("FIRE") ? DamageType.FIRE :
                        element.equals("ACID") ? DamageType.ACID : DamageType.COLD;
                    
                    int diceCountStrike = (attackerData.getLevel() >= 14) ? 2 : 1;
                    int strikeDmgVal = 0;
                    for (int i = 0; i < diceCountStrike; i++) {
                        strikeDmgVal += com.dndmod.dndmod.weapon.WeaponManager.roll(8);
                    }
                    
                    final int strikeDmg = strikeDmgVal;
                    final int diceCountFinal = diceCountStrike;
                    final net.minecraft.world.entity.LivingEntity finalTarget = target;
                    final ServerPlayer finalPlayer = player;
                    
                    com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                        if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalPlayer.isAlive() && !finalPlayer.isRemoved()) {
                            com.dndmod.dndmod.combat.DamageRelations.Result strikeRel = com.dndmod.dndmod.combat.DamageRelations
                                    .calculate(finalTarget, strikeDmgType, strikeDmg);
                            float finalStrikeDmg = strikeRel.finalDamage;
                            
                            finalTarget.getPersistentData().putString("LastSpellDamageType", strikeDmgType.name());
                            finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
                            finalTarget.hurt(finalPlayer.damageSources().indirectMagic(finalPlayer, finalPlayer), finalStrikeDmg);
                            
                            // Play element-specific sound & particles
                            net.minecraft.sounds.SoundEvent sound;
                            net.minecraft.core.particles.ParticleOptions particle;
                            if (element.equals("FIRE")) {
                                sound = net.minecraft.sounds.SoundEvents.FIRECHARGE_USE;
                                particle = net.minecraft.core.particles.ParticleTypes.FLAME;
                            } else if (element.equals("ACID")) {
                                sound = net.minecraft.sounds.SoundEvents.SLIME_SQUISH;
                                particle = net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER;
                            } else {
                                sound = net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
                                particle = net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL;
                            }
                            
                            finalTarget.level().playSound(null, finalTarget.getX(), finalTarget.getY(), finalTarget.getZ(),
                                    sound, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.2f);
                            
                            if (finalTarget.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(particle,
                                        finalTarget.getX(), finalTarget.getY() + 1.0, finalTarget.getZ(),
                                        12, 0.2, 0.2, 0.2, 0.1);
                            }
                            
                            String strikeLog = String.format("Божественный удар (Домен природы): Нанесено %d (%dd8) дополнительного урона (%s) по %s.", 
                                    (int) finalStrikeDmg, diceCountFinal, strikeDmgType.getDisplayNameRu(), finalTarget.getName().getString());
                            if (strikeRel.isModified) {
                                strikeLog += "\n\n" + strikeRel.relationText;
                            }
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(strikeLog, finalPlayer);
                        }
                    });
                }
            }

            if (!isBonusAttack) {
                player.getPersistentData().putLong("LastAttackTime", currentTime);
                boolean hasExtraAttack = attackerData
                        .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
                if (hasExtraAttack) {
                    if (attackIndex == 0) {
                        player.getPersistentData().putInt("CurrentCycleAttackIndex", 1);
                    } else {
                        player.getPersistentData().putInt("CurrentCycleAttackIndex", 0);
                        player.getPersistentData().putBoolean("SavageAttackerUsedInCycle", false);
                        player.getPersistentData().putBoolean("ColossusSlayerUsedInCycle", false);
                        player.getPersistentData().putBoolean("HordeBreakerUsedInCycle", false);
                        player.getPersistentData().putBoolean("DivineStrikeWarUsedThisTurn", false);
                        player.getPersistentData().putBoolean("DivineStrikeLifeUsedThisTurn", false);
                        player.getPersistentData().putBoolean("DivineStrikeTrickeryUsedThisTurn", false);
                        player.getPersistentData().putBoolean("DivineStrikeNatureUsedThisTurn", false);
                    }
                } else {
                    player.getPersistentData().putInt("CurrentCycleAttackIndex", 0);
                    player.getPersistentData().putBoolean("SavageAttackerUsedInCycle", false);
                    player.getPersistentData().putBoolean("ColossusSlayerUsedInCycle", false);
                    player.getPersistentData().putBoolean("HordeBreakerUsedInCycle", false);
                    player.getPersistentData().putBoolean("DivineStrikeWarUsedThisTurn", false);
                    player.getPersistentData().putBoolean("DivineStrikeLifeUsedThisTurn", false);
                    player.getPersistentData().putBoolean("DivineStrikeTrickeryUsedThisTurn", false);
                    player.getPersistentData().putBoolean("DivineStrikeNatureUsedThisTurn", false);
                }
            }
        } else {
            // Attacker is a mob
            if (event.getSource()
                    .getDirectEntity() instanceof net.minecraft.world.entity.projectile.ShulkerBullet bullet) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {

                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.INTELLIGENCE, DamageType.FORCE, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int intMod = targetData.getAbilityModifier(AbilityType.INTELLIGENCE);
                        boolean intProf = targetData.hasProficiency(Skill.INTELLIGENCE_SAVE);
                        int saveProfBonus = intProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + intMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Damage & No Vulnerability)"
                                : "Failed (Took 1d12 Force & Vulnerability)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Damage & No Vulnerability) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Took 1d12 Force & Vulnerability) [Critical Failure]";

                        int rolled = 0;
                        String damageCalcStr = "";
                        if (!saveSucceeded) {
                            rolled = WeaponManager.roll(12);
                            damageCalcStr = "[" + rolled + "] (1d12) = " + rolled;
                            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(targetPlayer,
                                    "ShulkerBulletVulnerabilityTicks", 200);
                        } else {
                            rolled = 0;
                            damageCalcStr = "0 (Save Success)";
                        }

                        DamageType dmgType = DamageType.FORCE;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, dmgType, rolled, event);
                        int finalDamage = relResult.finalDamage;
                        event.setAmount((float) finalDamage);
                        relationsApplied = true;

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Shulker Bullet\n");
                        sbSave.append("Intelligence Saving Throw: ").append(saveRollDisplay).append(" + ")
                                .append(intMod).append(" (Int)");
                        if (intProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr).append("\n");

                        String damageSection;
                        if (relResult.isModified) {
                            damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                    relResult.relationText + "\n\n" +
                                    "Final Damage:\n" + finalDamage;
                        } else {
                            damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                    "Damage Type:\n" + dmgType;
                        }
                        sbSave.append(damageSection);

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), targetPlayer);
                        return;
                    }
                }

                int rolled = WeaponManager.roll(12);
                event.setAmount((float) rolled);
                return;
            }

            if (event.getSource()
                    .getDirectEntity() instanceof net.minecraft.world.entity.projectile.ThrownPotion potion) {
                if (attacker instanceof net.minecraft.world.entity.monster.Witch) {
                    net.minecraft.world.item.alchemy.PotionContents contents = potion.getItem().getOrDefault(
                            net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                            net.minecraft.world.item.alchemy.PotionContents.EMPTY);
                    boolean isHarming = false;
                    for (net.minecraft.world.effect.MobEffectInstance effect : contents.customEffects()) {
                        if (effect.getEffect().is(net.minecraft.world.effect.MobEffects.HARM)) {
                            isHarming = true;
                            break;
                        }
                    }
                    if (!isHarming && contents.potion().isPresent()) {
                        for (net.minecraft.world.effect.MobEffectInstance effect : contents.potion().get().value()
                                .getEffects()) {
                            if (effect.getEffect().is(net.minecraft.world.effect.MobEffects.HARM)) {
                                isHarming = true;
                                break;
                            }
                        }
                    }

                    if (isHarming) {
                        if (target instanceof ServerPlayer targetPlayer) {
                            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                            if (targetData.isCharacterCreated()) {
                                int dc = 14;
                                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                        targetPlayer, AbilityType.DEXTERITY, DamageType.NECROTIC, false, dc);
                                int saveRoll = saveRollResult.getFinalRoll();
                                int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                                int saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                                int saveValue = saveRoll + dexMod + saveProfBonus;
                                boolean saveSucceeded = saveRollResult.isCritSuccess()
                                        || (!saveRollResult.isCritFailure() && saveValue >= dc);
                                com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult,
                                        saveValue, saveSucceeded);

                                String saveRollDisplay = saveRollResult.getFormattedRolls();
                                if (saveRollResult.isCritSuccess())
                                    saveRollDisplay += " (Критический успех!)";
                                else if (saveRollResult.isCritFailure())
                                    saveRollDisplay += " (Критический провал!)";

                                String saveResultStr = saveSucceeded ? "Success (Half Damage)" : "Failed (Full Damage)";
                                if (saveRollResult.isCritSuccess())
                                    saveResultStr = "Success (Half Damage) [Critical Success]";
                                else if (saveRollResult.isCritFailure())
                                    saveResultStr = "Failed (Full Damage) [Critical Failure]";

                                int rolled = 0;
                                java.util.List<Integer> potionRolls = new java.util.ArrayList<>();
                                for (int i = 0; i < 6; i++) {
                                    int r = WeaponManager.roll(6);
                                    potionRolls.add(r);
                                    rolled += r;
                                }
                                int damage = rolled + 4;
                                boolean hasEvasion = targetData
                                        .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION);
                                int finalDmg;
                                if (hasEvasion) {
                                    finalDmg = saveSucceeded ? 0 : (int) Math.ceil(damage / 2.0);
                                    saveResultStr = saveSucceeded ? "Success (No Damage due to Evasion)"
                                            : "Failed (Half Damage due to Evasion)";
                                } else {
                                    finalDmg = saveSucceeded ? (int) Math.ceil(damage / 2.0) : damage;
                                }

                                String damageCalcStr = potionRolls.toString() + " (6d6) + 4 = " + damage;
                                if (hasEvasion) {
                                    damageCalcStr += saveSucceeded ? " -> 0 (Evasion Success)"
                                            : " / 2 (Evasion Failure, rounded up) = " + finalDmg;
                                } else if (saveSucceeded) {
                                    damageCalcStr += " / 2 (Save Success, rounded up) = " + finalDmg;
                                }

                                DamageType dmgType = DamageType.NECROTIC;
                                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                        .calculate(targetPlayer, dmgType, finalDmg, event);
                                int finalApplied = relResult.finalDamage;
                                event.setAmount((float) finalApplied);
                                relationsApplied = true;

                                StringBuilder sbSave = new StringBuilder();
                                sbSave.append("Witch Splash Potion of Harming\n");
                                sbSave.append("Dexterity Saving Throw: ").append(saveRollDisplay).append(" + ")
                                        .append(dexMod).append(" (Dex)");
                                if (dexProf) {
                                    sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                                }
                                sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                                sbSave.append("Result: ").append(saveResultStr).append("\n");

                                String damageSection;
                                if (relResult.isModified) {
                                    damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                            relResult.relationText + "\n\n" +
                                            "Final Damage:\n" + finalApplied;
                                } else {
                                    damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                            "Damage Type:\n" + dmgType;
                                }
                                sbSave.append(damageSection);

                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), targetPlayer);
                                return;
                            }
                        }

                        int rolled = 0;
                        for (int i = 0; i < 6; i++) {
                            rolled += WeaponManager.roll(6);
                        }
                        event.setAmount((float) (rolled + 4));
                        return;
                    }
                }
            }

            // Attacker is a mob or Breeze shape projectile
            if (attacker instanceof net.minecraft.world.entity.monster.breeze.Breeze ||
                    event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge ||
                    (attacker instanceof Player && "breeze".equals(attacker.getPersistentData().getString("ActiveWildShape")))) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.DEXTERITY, DamageType.BLUDGEONING, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                        int saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + dexMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No effect)"
                                : "Failed (Knockup & Vulnerability)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No effect) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Knockup & Vulnerability) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Breeze Wind Charge\n");
                        sbSave.append("Dexterity Saving Throw: ").append(saveRollDisplay).append(" + ").append(dexMod)
                                .append(" (Dex)");
                        if (dexProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (!saveSucceeded) {
                            targetPlayer.setDeltaMovement(targetPlayer.getDeltaMovement().add(0, 0.7, 0));
                            targetPlayer.hurtMarked = true;
                            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(targetPlayer,
                                    "BreezeVulnerabilityTicks", 300); // 15 seconds
                        }

                        event.setAmount(0.0F);
                        relationsApplied = true;

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), targetPlayer);
                        return;
                    }
                } else {
                    int roll = WeaponManager.roll(20);
                    if (roll < 12) {
                        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.7, 0));
                        target.hurtMarked = true;
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "BreezeVulnerabilityTicks", 300);
                    }
                    event.setAmount(0.0F);
                    relationsApplied = true;
                    return;
                }
                event.setAmount(0.0F);
                return;
            }

            if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.LargeFireball) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 13;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.DEXTERITY, DamageType.FIRE, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                        int saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + dexMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        boolean hasEvasion = targetData
                                .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION);
                        String saveResultStr;
                        if (hasEvasion) {
                            saveResultStr = saveSucceeded ? "Success (No Damage due to Evasion)"
                                    : "Failed (Half Damage due to Evasion)";
                        } else {
                            saveResultStr = saveSucceeded ? "Success (Half Damage)" : "Failed (Full Damage)";
                            if (saveRollResult.isCritSuccess())
                                saveResultStr = "Success (Half Damage) [Critical Success]";
                            else if (saveRollResult.isCritFailure())
                                saveResultStr = "Failed (Full Damage) [Critical Failure]";
                        }

                        int r1 = WeaponManager.roll(6);
                        int r2 = WeaponManager.roll(6);
                        int r3 = WeaponManager.roll(6);
                        int r4 = WeaponManager.roll(6);
                        int rolled = r1 + r2 + r3 + r4;
                        int damage;
                        if (hasEvasion) {
                            damage = saveSucceeded ? 0 : (int) Math.ceil(rolled / 2.0);
                        } else {
                            damage = saveSucceeded ? (int) Math.floor(rolled / 2.0) : rolled;
                        }

                        String damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + "] (4d6) = " + rolled;
                        if (hasEvasion) {
                            damageCalcStr += saveSucceeded ? " -> 0 (Evasion Success)"
                                    : " / 2 (Evasion Failure, rounded up) = " + damage;
                        } else if (saveSucceeded) {
                            damageCalcStr += " / 2 (Save Success, rounded down) = " + damage;
                        }

                        DamageType dmgType = DamageType.FIRE;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, dmgType, damage, event);
                        int finalDamage = relResult.finalDamage;
                        event.setAmount((float) finalDamage);
                        relationsApplied = true;

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Ghast Fireball Explosion\n");
                        sbSave.append("Dexterity Saving Throw: ").append(saveRollDisplay).append(" + ").append(dexMod)
                                .append(" (Dex)");
                        if (dexProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr).append("\n");

                        String damageSection;
                        if (relResult.isModified) {
                            damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                    relResult.relationText + "\n\n" +
                                    "Final Damage:\n" + finalDamage;
                        } else {
                            damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                    "Damage Type:\n" + dmgType;
                        }
                        sbSave.append(damageSection);

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), targetPlayer);
                        return;
                    }
                }
            }

            if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.THORNS)
                    && attacker instanceof net.minecraft.world.entity.monster.Guardian guardian) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        boolean isElder = guardian instanceof net.minecraft.world.entity.monster.ElderGuardian;
                        com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                                .getMobScores(guardian);
                        int cr = isElder ? 8 : 4;
                        int profBonus = AbilityScores.getProficiencyBonus(cr);
                        AbilityType ability = isElder ? AbilityType.INTELLIGENCE : AbilityType.CONSTITUTION;
                        int attackMod = mobScores != null ? mobScores.getModifier(ability) : 0;
                        String modName = isElder ? " (Int)" : " (Con)";

                        com.dndmod.dndmod.weapon.D20RollResult rollResult = WeaponManager
                                .rollD20(com.dndmod.dndmod.weapon.RollType.NORMAL, false);
                        int roll = rollResult.getFinalRoll();
                        int attackValue = roll + profBonus + attackMod;

                        int targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        int targetAC = CombatSystem.calculateAC(targetPlayer, targetDexMod);

                        boolean hit = rollResult.isCritSuccess()
                                || (!rollResult.isCritFailure() && attackValue >= targetAC);
                        String rollDisplay = rollResult.getFormattedRolls();
                        if (rollResult.isCritSuccess())
                            rollDisplay += " (Критический успех!)";
                        else if (rollResult.isCritFailure())
                            rollDisplay += " (Критический провал!)";

                        String targetName = targetPlayer.getName().getString();
                        String attackerName = guardian.getName().getString();

                        if (!hit) {
                            event.setCanceled(true);
                            String logEntry = attackerName + " Thorns Counter-Attack vs " + targetName + "\n" +
                                    "Roll: " + rollDisplay + " + " + profBonus + " (Prof) + " + attackMod + modName
                                    + " = " + attackValue + " vs AC " + targetAC + "\n" +
                                    "Miss!";
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                            return;
                        }

                        int damage;
                        String damageFormulaStr;
                        String damageCalcStr;
                        DamageType dmgType;

                        if (isElder) {
                            int r1 = WeaponManager.roll(8);
                            int r2 = WeaponManager.roll(8);
                            damage = r1 + r2 + 2;
                            damageFormulaStr = "2d8 + 2";
                            damageCalcStr = "[" + r1 + ", " + r2 + "] (2d8) + 2 = " + damage;
                            dmgType = DamageType.FORCE;
                        } else {
                            int r1 = WeaponManager.roll(4);
                            int r2 = WeaponManager.roll(4);
                            damage = r1 + r2;
                            damageFormulaStr = "2d4";
                            damageCalcStr = "[" + r1 + ", " + r2 + "] (2d4) = " + damage;
                            dmgType = DamageType.PIERCING;
                        }

                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, dmgType, damage, event);
                        int finalDamage = relResult.finalDamage;
                        event.setAmount((float) finalDamage);
                        relationsApplied = true;

                        String damageSection;
                        if (relResult.isModified) {
                            damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                    relResult.relationText + "\n\n" +
                                    "Final Damage:\n" + finalDamage;
                        } else {
                            damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                    "Damage Type:\n" + dmgType;
                        }

                        String hitLabel = rollResult.isCritSuccess() ? "Critical Hit!" : "Hit!";
                        String logEntry = attackerName + " Thorns Counter-Attack vs " + targetName + "\n" +
                                "Roll: " + rollDisplay + " + " + profBonus + " (Prof) + " + attackMod + modName + " = "
                                + attackValue + " vs AC " + targetAC + "\n" +
                                hitLabel + "\n" +
                                damageSection;

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                        return;
                    }
                }
            }

            if (attacker instanceof net.minecraft.world.entity.monster.Guardian guardian) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        boolean isElder = guardian instanceof net.minecraft.world.entity.monster.ElderGuardian;
                        AbilityType ability = isElder ? AbilityType.WISDOM : AbilityType.INTELLIGENCE;
                        Skill skill = isElder ? Skill.WISDOM_SAVE : Skill.INTELLIGENCE_SAVE;
                        int dc = isElder ? 17 : 11;

                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer,
                                ability,
                                DamageType.LIGHTNING);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int abilityMod = targetData.getAbilityModifier(ability);
                        boolean isProficient = targetData.hasProficiency(skill);
                        int saveProfBonus = isProficient ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + abilityMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Damage)" : "Failed (Full Damage)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Damage) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Full Damage) [Critical Failure]";

                        int damage = 0;
                        String damageCalcStr = "";
                        if (!saveSucceeded) {
                            if (isElder) {
                                int r1 = WeaponManager.roll(12);
                                int r2 = WeaponManager.roll(12);
                                int r3 = WeaponManager.roll(12);
                                int r4 = WeaponManager.roll(12);
                                damage = r1 + r2 + r3 + r4 + 10;
                                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + "] (4d12) + 10 = "
                                        + damage;
                            } else {
                                int r1 = WeaponManager.roll(8);
                                int r2 = WeaponManager.roll(8);
                                damage = r1 + r2 + 2;
                                damageCalcStr = "[" + r1 + ", " + r2 + "] (2d8) + 2 = " + damage;
                            }
                        } else {
                            damage = 0;
                            damageCalcStr = "0 (Save Success)";
                        }

                        DamageType dmgType = DamageType.LIGHTNING;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, dmgType, damage, event);
                        int finalDamage = relResult.finalDamage;
                        event.setAmount((float) finalDamage);
                        relationsApplied = true;

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append(isElder ? "Elder Guardian Laser\n" : "Guardian Laser\n");
                        sbSave.append(ability.name() + " Saving Throw: ").append(saveRollDisplay).append(" + ")
                                .append(abilityMod).append(" (").append(ability.name()).append(")");
                        if (isProficient) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr).append("\n");

                        String damageSection;
                        if (relResult.isModified) {
                            damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                    relResult.relationText + "\n\n" +
                                    "Final Damage:\n" + finalDamage;
                        } else {
                            damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                    "Damage Type:\n" + dmgType;
                        }
                        sbSave.append(damageSection);

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), targetPlayer);
                        return;
                    }
                }
            }

            if (event.getSource()
                    .getDirectEntity() instanceof net.minecraft.world.entity.projectile.EvokerFangs fangs) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int profBonus = 0;
                        int attackMod = 0;
                        String modName = " (Int)";
                        if (attacker instanceof net.minecraft.world.entity.monster.Evoker evoker) {
                            com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                                    .getMobScores(evoker);
                            if (mobScores != null) {
                                int cr = MobDangerRating.getCR(evoker.getType());
                                profBonus = AbilityScores.getProficiencyBonus(cr);
                                attackMod = mobScores.getModifier(AbilityType.INTELLIGENCE);
                            }
                        } else {
                            profBonus = 3;
                            attackMod = 4;
                        }

                        com.dndmod.dndmod.weapon.D20RollResult rollResult = WeaponManager
                                .rollD20(com.dndmod.dndmod.weapon.RollType.NORMAL, false);
                        int roll = rollResult.getFinalRoll();
                        int attackValue = roll + profBonus + attackMod;

                        int targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        int targetAC = CombatSystem.calculateAC(targetPlayer, targetDexMod);

                        boolean hit = rollResult.isCritSuccess()
                                || (!rollResult.isCritFailure() && attackValue >= targetAC);

                        String rollDisplay = rollResult.getFormattedRolls();
                        if (rollResult.isCritSuccess())
                            rollDisplay += " (Критический успех!)";
                        else if (rollResult.isCritFailure())
                            rollDisplay += " (Критический провал!)";

                        String attackerName = attacker.getName().getString();
                        String targetName = targetPlayer.getName().getString();

                        if (!hit) {
                            event.setCanceled(true);
                            String logEntry = attackerName + " attacked " + targetName + "\n" +
                                    "Roll: " + rollDisplay + " + " + profBonus + " (Prof) + " + attackMod + modName
                                    + " = " + attackValue + " vs AC " + targetAC + "\n" +
                                    "Miss!";
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                            return;
                        }

                        int r1 = WeaponManager.roll(8);
                        int r2 = WeaponManager.roll(8);
                        int r3 = WeaponManager.roll(8);
                        int r4 = WeaponManager.roll(8);
                        int r5 = WeaponManager.roll(8);
                        int damage = r1 + r2 + r3 + r4 + r5;
                        String damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + ", " + r5 + "] (5d8) = "
                                + damage;

                        DamageType dmgType = DamageType.SLASHING;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, dmgType, damage, event);
                        int finalDamage = relResult.finalDamage;
                        event.setAmount((float) finalDamage);
                        relationsApplied = true;

                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(targetPlayer,
                                "EvokerJawsVulnerabilityTicks", 600);

                        boolean isCircular = fangs.getPersistentData().getBoolean("CircularAttack");
                        double knockbackStrength = isCircular ? 1.5D : 1.0D;
                        double dx = fangs.getX() - targetPlayer.getX();
                        double dz = fangs.getZ() - targetPlayer.getZ();
                        while (dx * dx + dz * dz < 1.0E-4D) {
                            dx = (Math.random() - Math.random()) * 0.01D;
                            dz = (Math.random() - Math.random()) * 0.01D;
                        }
                        double length = Math.sqrt(dx * dx + dz * dz);
                        dx /= length;
                        dz /= length;
                        targetPlayer.knockback(knockbackStrength, dx, dz);
                        targetPlayer.hurtMarked = true;

                        String hitLabel = rollResult.isCritSuccess() ? "Critical Hit!" : "Hit!";
                        String damageSection;
                        if (relResult.isModified) {
                            damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                                    relResult.relationText + "\n\n" +
                                    "Final Damage:\n" + finalDamage;
                        } else {
                            damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                    "Damage Type:\n" + dmgType;
                        }

                        String logEntry = (isCircular ? "Evoker Circular Jaws\n" : "Evoker Jaws\n") +
                                "Roll: " + rollDisplay + " + " + profBonus + " (Prof) + " + attackMod + modName + " = "
                                + attackValue + " vs AC " + targetAC + "\n" +
                                hitLabel + "\n" +
                                damageSection;

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                        return;
                    }
                }

                int rolled = WeaponManager.roll(8) + WeaponManager.roll(8) + WeaponManager.roll(8)
                        + WeaponManager.roll(8);
                event.setAmount((float) rolled);
                return;
            }

            if (attacker instanceof net.minecraft.world.entity.monster.Creeper creeper) {
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        com.dndmod.dndmod.weapon.D20RollResult rollResult = WeaponManager.rollSavingThrow(
                                targetPlayer,
                                AbilityType.DEXTERITY,
                                creeper.isPowered() ? DamageType.LIGHTNING : DamageType.BLUDGEONING);
                        int roll = rollResult.getFinalRoll();
                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        boolean isProficient = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                        int profBonus = isProficient ? targetData.getProficiencyBonus() : 0;
                        int saveValue = roll + dexMod + profBonus;
                        int creeperDC = 8;
                        com.dndmod.dndmod.character.MobAbilityScores creeperScores = com.dndmod.dndmod.character.MobStats
                                .getMobScores(creeper);
                        if (creeperScores != null) {
                            int creeperCr = MobDangerRating.getCR(creeper.getType());
                            int creeperProf = AbilityScores.getProficiencyBonus(creeperCr);
                            creeperDC = 8 + creeperProf + creeperScores.getModifier(AbilityType.DEXTERITY);
                        }

                        boolean saveSucceeded;
                        if (rollResult.isCritSuccess()) {
                            saveSucceeded = true;
                        } else if (rollResult.isCritFailure()) {
                            saveSucceeded = false;
                        } else {
                            saveSucceeded = (saveValue >= creeperDC);
                        }

                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, rollResult, saveValue,
                                saveSucceeded);

                        boolean hasEvasion = targetData
                                .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION);
                        int rolled = 0;
                        java.util.List<Integer> creeperRolls = new java.util.ArrayList<>();
                        for (int i = 0; i < 8; i++) {
                            int r = WeaponManager.roll(6);
                            creeperRolls.add(r);
                            rolled += r;
                        }
                        int damage;
                        if (hasEvasion) {
                            damage = saveSucceeded ? 0 : (int) Math.ceil(rolled / 2.0);
                        } else {
                            damage = saveSucceeded ? (int) Math.ceil(rolled / 2.0) : rolled;
                        }

                        String damageCalcStr = creeperRolls.toString() + " (8d6) = " + rolled;
                        if (hasEvasion) {
                            damageCalcStr += saveSucceeded ? " -> 0 (Evasion Success)"
                                    : " / 2 (Evasion Failure, rounded up) = " + damage;
                        } else if (saveSucceeded) {
                            damageCalcStr += " / 2 (Save Success) = " + damage;
                        }

                        DamageType creeperDmgType = creeper.isPowered() ? DamageType.LIGHTNING : DamageType.BLUDGEONING;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                .calculate(targetPlayer, creeperDmgType, damage);
                        int finalDamage = relResult.finalDamage;
                        event.setAmount((float) finalDamage);
                        relationsApplied = true;

                        String rollDisplay = rollResult.getFormattedRolls();
                        if (rollResult.isCritSuccess()) {
                            rollDisplay += " (Критический успех!)";
                        } else if (rollResult.isCritFailure()) {
                            rollDisplay += " (Критический провал!)";
                        }

                        String saveResultStr;
                        if (hasEvasion) {
                            saveResultStr = saveSucceeded ? "Success (No Damage due to Evasion)"
                                    : "Failed (Half Damage due to Evasion)";
                        } else {
                            saveResultStr = saveSucceeded ? "Success (Half Damage)" : "Failed (Full Damage)";
                            if (rollResult.isCritSuccess()) {
                                saveResultStr = "Success (Half Damage) [Critical Success]";
                            } else if (rollResult.isCritFailure()) {
                                saveResultStr = "Failed (Full Damage) [Critical Failure]";
                            }
                        }

                        String damageSection;
                        if (relResult.isModified) {
                            damageSection = "Damage Roll:\n" + damageCalcStr + " " + creeperDmgType + "\n\n" +
                                    relResult.relationText + "\n\n" +
                                    "Final Damage:\n" + finalDamage;
                        } else {
                            damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                                    "Damage Type:\n" + creeperDmgType;
                        }

                        String saveRollBonusStr = " + " + dexMod + " (Dex)";
                        if (isProficient) {
                            saveRollBonusStr += " + " + profBonus + " (Prof)";
                        }
                        String logEntry = "Creeper explosion\n" +
                                "Dexterity Saving Throw: " + rollDisplay + saveRollBonusStr + " = " + saveValue
                                + " vs DC " + creeperDC + "\n" +
                                saveResultStr + "\n" +
                                damageSection;

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                        return;
                    }
                }

                // Fallback for non-player targets
                int rolled = 0;
                for (int i = 0; i < 8; i++) {
                    rolled += WeaponManager.roll(6);
                }
                event.setAmount((float) rolled);
                return;
            }

            int profBonus = 0;
            int attackMod = 0;
            String modName = "";

            com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats
                    .getMobScores(attacker);
            if (mobScores != null) {
                int cr = MobDangerRating.getCR(attacker);
                profBonus = AbilityScores.getProficiencyBonus(cr);

                if (attacker instanceof net.minecraft.world.entity.monster.MagmaCube) {
                    attackMod = mobScores.getModifier(AbilityType.CONSTITUTION);
                    modName = " (Con)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Zoglin
                        || (attacker instanceof net.minecraft.world.entity.monster.Slime
                                && !(attacker instanceof net.minecraft.world.entity.monster.MagmaCube))) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Silverfish
                        || attacker instanceof net.minecraft.world.entity.monster.Endermite) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Zombie) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Bogged) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Blaze) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.animal.IronGolem) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Ravager) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Pillager) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Vindicator) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Vex) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Evoker) {
                    attackMod = mobScores.getModifier(AbilityType.INTELLIGENCE);
                    modName = " (Int)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.CaveSpider) {

                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Spider) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Skeleton
                        && !(attacker instanceof net.minecraft.world.entity.monster.WitherSkeleton)) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.EnderMan) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Stray) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.hoglin.Hoglin) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Shulker) {
                    attackMod = mobScores.getModifier(AbilityType.INTELLIGENCE);
                    modName = " (Int)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin
                        && !(attacker instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute)) {
                    ItemStack hand = piglin.getMainHandItem();
                    if (hand.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                        attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                        modName = " (Dex)";
                    } else {
                        attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                        modName = " (Str)";
                    }
                } else if (attacker instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.WitherSkeleton) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.animal.Wolf) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.animal.Bee) {
                    attackMod = mobScores.getModifier(AbilityType.WISDOM);
                    modName = " (Wis)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Phantom) {
                    attackMod = mobScores.getModifier(AbilityType.INTELLIGENCE);
                    modName = " (Int)";
                } else if (attacker instanceof net.minecraft.world.entity.animal.PolarBear ||
                        attacker instanceof net.minecraft.world.entity.animal.Panda ||
                        attacker instanceof net.minecraft.world.entity.monster.Drowned ||
                        attacker instanceof net.minecraft.world.entity.animal.goat.Goat ||
                        attacker instanceof net.minecraft.world.entity.monster.ZombifiedPiglin) {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.animal.Dolphin ||
                        attacker instanceof net.minecraft.world.entity.animal.Pufferfish ||
                        attacker instanceof net.minecraft.world.entity.animal.horse.Llama ||
                        attacker instanceof net.minecraft.world.entity.animal.Fox) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
                    attackMod = mobScores.getModifier(AbilityType.DEXTERITY);
                    modName = " (Dex)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.warden.Warden && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) {
                    attackMod = mobScores.getModifier(AbilityType.INTELLIGENCE);
                    modName = " (Int)";
                } else {
                    attackMod = mobScores.getModifier(AbilityType.STRENGTH);
                    modName = " (Str)";
                }
            } else {
                if (attacker instanceof net.minecraft.world.entity.monster.Zombie) {
                    attackMod = -1;
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Spider) {
                    attackMod = -2;
                    modName = " (Str)";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Skeleton) {
                    attackMod = 1;
                    modName = " (Dex)";
                }
            }

            boolean isProtectionApplied = false;
            ServerPlayer activeProtector = null;
            ServerPlayer petOwner = null;
            boolean isPet = false;

            if (target instanceof net.minecraft.world.entity.TamableAnimal tamed && tamed.isTame()
                    && tamed.getOwner() instanceof ServerPlayer spOwner) {
                isPet = true;
                petOwner = spOwner;
            } else if (target instanceof net.minecraft.world.entity.animal.Bee bee
                    && bee.getPersistentData().getBoolean("TamedByGnome")) {
                isPet = true;
                java.util.UUID ownerUuid = bee.getPersistentData().getUUID("GnomeOwner");
                if (ownerUuid != null) {
                    var ownerEnt = bee.level().getPlayerByUUID(ownerUuid);
                    if (ownerEnt instanceof ServerPlayer spOwner) {
                        petOwner = spOwner;
                    }
                }
            } else if (target.getPersistentData().getBoolean("IsRangerCompanion")) {
                isPet = true;
                java.util.UUID ownerUuid = target.getPersistentData().getUUID("RangerOwner");
                if (ownerUuid != null) {
                    var ownerEnt = target.level().getPlayerByUUID(ownerUuid);
                    if (ownerEnt instanceof ServerPlayer spOwner) {
                        petOwner = spOwner;
                    }
                }
            }

            boolean isValidTarget = (target instanceof ServerPlayer) || isPet;
            if (isValidTarget) {
                double radius = 5.0;
                net.minecraft.world.phys.AABB aabb = target.getBoundingBox().inflate(radius);
                java.util.List<ServerPlayer> nearbyPlayers = target.level().getEntitiesOfClass(ServerPlayer.class,
                        aabb);

                long currentTime = target.level().getGameTime();
                for (ServerPlayer protector : nearbyPlayers) {
                    if (protector == target)
                        continue; // Cannot protect yourself

                    CharacterData protData = CharacterCapability.getCharacterData(protector);
                    if (protData.isCharacterCreated()
                            && protData.hasFightingStyle(com.dndmod.dndmod.character.FightingStyle.PROTECTION)) {
                        boolean hasShield = protector
                                .isHolding(stack -> stack.is(net.minecraft.world.item.Items.SHIELD));
                        if (hasShield) {
                            long lastUse = protector.getPersistentData().getLong("LastProtectionTime");
                            if (currentTime - lastUse >= 120) { // 6 seconds = 120 ticks
                                activeProtector = protector;
                                isProtectionApplied = true;
                                protector.getPersistentData().putLong("LastProtectionTime", currentTime);
                                break;
                            }
                        }
                    }
                }
            }

            com.dndmod.dndmod.weapon.RollType rollType = com.dndmod.dndmod.weapon.RollType.NORMAL;
            long distractedExpiry = target.getPersistentData().getLong("DistractingStrikeExpiry");
            if (distractedExpiry > target.level().getGameTime()) {
                String distractedCaster = target.getPersistentData().getString("DistractingStrikeCaster");
                if (!attacker.getStringUUID().equals(distractedCaster)) {
                    rollType = com.dndmod.dndmod.weapon.RollType.ADVANTAGE;
                    target.getPersistentData().remove("DistractingStrikeExpiry");
                    target.getPersistentData().remove("DistractingStrikeCaster");
                }
            }

            boolean hasDisadvThisMobRoll = false;
            // Check for back attacks
            boolean isHordeBackAttack = false;
            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null && targetData.isCharacterCreated()
                        && targetData.hasSubclassOption("escape_the_horde")) {
                    if (isBackAttack(targetPlayer, attacker)) {
                        isHordeBackAttack = true;
                    }
                }
            }
            boolean isPhantomBackAttack = isBackAttackWithPhantomTotem(target, attacker);
            if (isHordeBackAttack || isPhantomBackAttack) {
                hasDisadvThisMobRoll = true;
            }

            if (rollType == com.dndmod.dndmod.weapon.RollType.ADVANTAGE) {
                boolean hasDisadv = hasDisadvThisMobRoll;
                if (attacker.getPersistentData().getInt("ViciousMockeryTicks") > 0) {
                    hasDisadv = true;
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(attacker, "ViciousMockeryTicks", 0);
                } else if (isProtectionApplied) {
                    hasDisadv = true;
                }
                long goadingExpiryLocal = attacker.getPersistentData().getLong("GoadingAttackExpiry");
                if (goadingExpiryLocal > target.level().getGameTime()) {
                    java.util.UUID casterUuid = null;
                    try {
                        casterUuid = java.util.UUID
                                .fromString(attacker.getPersistentData().getString("GoadingAttackCaster"));
                    } catch (Exception e) {
                    }
                    if (casterUuid != null && !target.getUUID().equals(casterUuid)) {
                        hasDisadv = true;
                    }
                }
                if (hasDisadv) {
                    rollType = com.dndmod.dndmod.weapon.RollType.NORMAL;
                }
            } else {
                long goadingExpiry = attacker.getPersistentData().getLong("GoadingAttackExpiry");
                if (goadingExpiry > target.level().getGameTime()) {
                    java.util.UUID casterUuid = null;
                    try {
                        casterUuid = java.util.UUID
                                .fromString(attacker.getPersistentData().getString("GoadingAttackCaster"));
                    } catch (Exception e) {
                    }
                    if (casterUuid != null && !target.getUUID().equals(casterUuid)) {
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                    }
                }
                if (rollType == com.dndmod.dndmod.weapon.RollType.NORMAL) {
                    if (attacker.getPersistentData().getInt("ViciousMockeryTicks") > 0) {
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(attacker, "ViciousMockeryTicks", 0);
                    } else if (isProtectionApplied) {
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                    } else if (hasDisadvThisMobRoll) {
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                    } else if (tryApplyWardingFlare(target, attacker, true)) {
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                    } else if (attacker.getPersistentData().getInt("ChillTouchDisadv_" + target.getUUID().toString()) > 0) {
                        // ФИКС БАГА: Эффект Леденящего прикосновения должен накладывать помеху на атаки нежити по кастеру.
                        // ПРИЧИНА БАГА: Старая логика расчета броска атаки мобов не знала об эффекте ChillTouchDisadv_.
                        // РЕШЕНИЕ: Если у атакующего моба есть тег ChillTouchDisadv_[UUID_защитника] > 0, устанавливаем помеху (DISADVANTAGE).
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                    } else if (target instanceof ServerPlayer targetPlayer) {
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData != null && targetData.isCharacterCreated() &&
                                targetData.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK &&
                                com.dndmod.dndmod.character.SubclassIdentifiers.GREAT_OLD_ONE_PATRON.equals(targetData.getCharacterSubclass()) &&
                                targetData.getLevel() >= 6) {

                            net.minecraft.nbt.CompoundTag targetNbt = targetPlayer.getPersistentData();
                            if (!targetNbt.getBoolean("EntropicWardUsed")) {
                                int ticks = targetPlayer.tickCount;
                                int lastTrigger = targetNbt.getInt("EntropicWardLastDisadvantageTick");
                                if (lastTrigger == 0 || (ticks - lastTrigger) >= 120) {
                                    rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                                    targetNbt.putInt("EntropicWardLastDisadvantageTick", ticks);
                                    targetNbt.putUUID("EntropicWardAttackerUuid", attacker.getUUID());
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                            "Энтропическая опека: Нападающий получает помеху на атаку.", targetPlayer);
                                }
                            }
                        }
                    }
                }
            }

            // Apply Enlarge/Reduce advantage/disadvantage to Mob strength attacks
            if (" (Str)".equals(modName)) {
                if (attacker.getPersistentData().getBoolean("EnlargedBySpell")) {
                    if (rollType == com.dndmod.dndmod.weapon.RollType.DISADVANTAGE) {
                        rollType = com.dndmod.dndmod.weapon.RollType.NORMAL; // cancel out
                    } else {
                        rollType = com.dndmod.dndmod.weapon.RollType.ADVANTAGE;
                    }
                } else if (attacker.getPersistentData().getBoolean("ReducedBySpell")) {
                    if (rollType == com.dndmod.dndmod.weapon.RollType.ADVANTAGE) {
                        rollType = com.dndmod.dndmod.weapon.RollType.NORMAL; // cancel out
                    } else {
                        rollType = com.dndmod.dndmod.weapon.RollType.DISADVANTAGE;
                    }
                }
            }

            if (target instanceof ServerPlayer targetSp) {
                com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onPlayerAttacked(
                        targetSp, attacker, event.getSource().getDirectEntity() == attacker);
            }
            rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomAttackRollModifiers(attacker, target, rollType);

            com.dndmod.dndmod.weapon.D20RollResult rollResult = WeaponManager.rollD20(rollType, false);
            int roll = rollResult.getFinalRoll();
            int healPotionBonus = 0;
            if (attacker.getPersistentData().getInt("WitchHealPotionTicks") > 0) {
                healPotionBonus = WeaponManager.roll(4);
            }
            int attackValue = roll + profBonus + attackMod + healPotionBonus;

            int targetAC = 10;
            if (target instanceof Player targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                int targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                targetAC = CombatSystem.calculateAC(targetPlayer, targetDexMod);

                if (targetData.hasSubclassOption("multiattack_defense")) {
                    String lastAttackerUuid = targetPlayer.getPersistentData().getString("MultiattackDefenseAttacker");
                    long hitTime = targetPlayer.getPersistentData().getLong("MultiattackDefenseTime");
                    long currTime = targetPlayer.level().getGameTime();
                    if (attacker.getStringUUID().equals(lastAttackerUuid) && (currTime - hitTime <= 120)) {
                        targetAC += 4;
                    }
                }
            } else {
                com.dndmod.dndmod.character.MobAbilityScores targetMobScores = com.dndmod.dndmod.character.MobStats
                        .getMobScores(target);
                if (targetMobScores != null) {
                    targetAC = targetMobScores.getArmorClass();
                } else {
                    targetAC = 10 + target.getArmorValue();
                }
            }

            boolean hit;
            if (rollResult.isCritSuccess()) {
                hit = true;
            } else if (rollResult.isCritFailure()) {
                hit = false;
            } else {
                if (attackValue >= targetAC) {
                    attackValue = applyCuttingWords(attacker, target, attackValue, targetAC, false);
                }
                if (attackValue >= targetAC && target.getPersistentData().contains("CombatInspirationDice")) {
                    long expiry = target.getPersistentData().getLong("CombatInspirationExpiry");
                    if (target.level().getGameTime() <= expiry) {
                        int combatInspDice = target.getPersistentData().getInt("CombatInspirationDice");
                        int rolledInsp = com.dndmod.dndmod.weapon.WeaponManager.roll(combatInspDice);
                        int oldAC = targetAC;
                        targetAC += rolledInsp;

                        // Spent log
                        String logMsg = target.getName().getString() + " потратил Боевое вдохновение и добавил "
                                + rolledInsp + " (1d" + combatInspDice + ") к КД (КД: " + oldAC + " -> " + targetAC
                                + ").";
                        if (target instanceof ServerPlayer spTarget) {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, spTarget);
                        }

                        // Clean NBT and sync
                        target.getPersistentData().remove("CombatInspirationDice");
                        target.getPersistentData().remove("CombatInspirationCaster");
                        target.getPersistentData().remove("CombatInspirationExpiry");

                        if (target instanceof ServerPlayer spTarget) {
                            var targetData = CharacterCapability.getCharacterData(spTarget);
                            if (targetData != null) {
                                targetData.setCombatInspirationDice(0);
                                PacketDistributor.sendToPlayer(spTarget,
                                        com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));
                            }
                        }

                        // Clear active target on caster
                        java.util.UUID casterUuid = target.getPersistentData().getUUID("CombatInspirationCaster");
                        if (casterUuid != null) {
                            ServerPlayer casterPlayer = target.level().getServer().getPlayerList()
                                    .getPlayer(casterUuid);
                            if (casterPlayer != null) {
                                casterPlayer.getPersistentData().remove("ActiveInspirationTarget");
                            }
                        }
                    } else {
                        // Expired, clear silently
                        target.getPersistentData().remove("CombatInspirationDice");
                        target.getPersistentData().remove("CombatInspirationCaster");
                        target.getPersistentData().remove("CombatInspirationExpiry");
                        if (target instanceof ServerPlayer spTarget) {
                            var targetData = CharacterCapability.getCharacterData(spTarget);
                            if (targetData != null) {
                                targetData.setCombatInspirationDice(0);
                                PacketDistributor.sendToPlayer(spTarget,
                                        com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));
                            }
                        }
                    }
                }
                hit = (attackValue >= targetAC);
            }

            if (!hit && target instanceof ServerPlayer targetPlayer) {
                net.minecraft.nbt.CompoundTag targetNbt = targetPlayer.getPersistentData();
                if (targetNbt.getInt("EntropicWardLastDisadvantageTick") == targetPlayer.tickCount &&
                        attacker.getUUID().equals(targetNbt.getUUID("EntropicWardAttackerUuid"))) {
                    targetNbt.putBoolean("EntropicWardAdvantageActive", true);
                    targetNbt.putUUID("EntropicWardTargetUuid", attacker.getUUID());
                    targetNbt.putLong("EntropicWardAdvantageExpiry", targetPlayer.level().getGameTime() + 240); // 12
                                                                                                                // seconds
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                            "Энтропическая опека: Атака промахнулась! Вы получаете преимущество на следующую атаку по "
                                    + attacker.getName().getString() + " на 12 секунд.",
                            targetPlayer);
                }
            }

            String attackerName = attacker.getName().getString();
            String targetName = target.getName().getString();

            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData.isCharacterCreated() && targetData.hasSubclassOption("giant_slayer") && com.dndmod.dndmod.effect.ModEffects.canSee(targetPlayer)) {
                    com.dndmod.dndmod.character.CreatureSize size = com.dndmod.dndmod.character.CreatureSize
                            .get(attacker);
                    if (size == com.dndmod.dndmod.character.CreatureSize.LARGE ||
                            size == com.dndmod.dndmod.character.CreatureSize.HUGE ||
                            size == com.dndmod.dndmod.character.CreatureSize.GARGANTUAN) {

                        double dist = targetPlayer.distanceTo(attacker);
                        if (dist <= 4.0) {
                            long currTime = targetPlayer.level().getGameTime();
                            long lastUse = targetPlayer.getPersistentData().getLong("LastGiantSlayerTime");
                            if (currTime - lastUse >= 120) { // 6 seconds cooldown
                                targetPlayer.getPersistentData().putLong("LastGiantSlayerTime", currTime);
                                String logMsg = "Реакция: Убийца великанов активирован против "
                                        + attacker.getName().getString();
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                                targetPlayer.getPersistentData().putBoolean("IsBonusAttack", true);
                                attacker.hurt(targetPlayer.damageSources().playerAttack(targetPlayer), 1.0F);
                                targetPlayer.getPersistentData().remove("IsBonusAttack");
                            }
                        }
                    }
                }
            }

            int damage = 1;
            String damageFormulaStr = "1d1";
            String damageCalcStr = "[1] (1d1) = 1";

            if (attacker instanceof net.minecraft.world.entity.monster.Zombie) {
                int r = WeaponManager.roll(4);
                damage = r;
                damageFormulaStr = "1d4";
                damageCalcStr = "[" + r + "] (1d4) = " + r;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Blaze) {
                boolean isRanged = event.getSource()
                        .getDirectEntity() instanceof net.minecraft.world.entity.projectile.SmallFireball;
                if (isRanged) {
                    int r1 = WeaponManager.roll(6);
                    int r2 = WeaponManager.roll(6);
                    int r3 = WeaponManager.roll(6);
                    damage = r1 + r2 + r3;
                    damageFormulaStr = "3d6";
                    damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + "] (3d6) = " + damage;
                } else {
                    int r1 = WeaponManager.roll(6);
                    int r2 = WeaponManager.roll(6);
                    damage = r1 + r2;
                    damageFormulaStr = "2d6";
                    damageCalcStr = "[" + r1 + ", " + r2 + "] (2d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.Bogged) {
                int r = WeaponManager.roll(6);
                damage = r;
                damageFormulaStr = "1d6";
                damageCalcStr = "[" + r + "] (1d6) = " + r;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(6);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "1d6 - 1d6";
                    damageCalcStr = "(" + prev + " [1d6]) - [" + sub + "] (1d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.animal.IronGolem) {
                int r1 = WeaponManager.roll(8);
                int r2 = WeaponManager.roll(8);
                int r3 = WeaponManager.roll(8);
                int r4 = WeaponManager.roll(8);
                int r5 = WeaponManager.roll(8);
                int r6 = WeaponManager.roll(8);
                damage = r1 + r2 + r3 + r4 + r5 + r6;
                damageFormulaStr = "6d8";
                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + ", " + r5 + ", " + r6 + "] (6d8) = "
                        + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Ravager) {
                int r1 = WeaponManager.roll(10);
                int r2 = WeaponManager.roll(10);
                int r3 = WeaponManager.roll(10);
                int r4 = WeaponManager.roll(10);
                int r5 = WeaponManager.roll(10);
                int r6 = WeaponManager.roll(10);
                int r7 = WeaponManager.roll(10);
                damage = r1 + r2 + r3 + r4 + r5 + r6 + r7;
                damageFormulaStr = "7d10";
                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + ", " + r5 + ", " + r6 + ", " + r7
                        + "] (7d10) = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Skeleton
                    && !(attacker instanceof net.minecraft.world.entity.monster.WitherSkeleton)) {
                int r = WeaponManager.roll(6);
                damage = r;
                damageFormulaStr = "1d6";
                damageCalcStr = "[" + r + "] (1d6) = " + r;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(6);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "1d6 - 1d6";
                    damageCalcStr = "(" + prev + " [1d6]) - [" + sub + "] (1d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.Spider) {
                int r = WeaponManager.roll(4);
                damage = r + 1;
                damageFormulaStr = "1d4 + 1";
                damageCalcStr = "[" + r + "] (1d4) + 1 = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
                int r1 = WeaponManager.roll(6);
                int r2 = WeaponManager.roll(6);
                int r3 = WeaponManager.roll(6);
                int r4 = WeaponManager.roll(6);
                int r5 = WeaponManager.roll(6);
                damage = r1 + r2 + r3 + r4 + r5;
                damageFormulaStr = "5d6";
                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + ", " + r5 + "] (5d6) = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.warden.Warden) {
                // ФИКС БАГА: Урон Вардена рассчитывался по стандартным правилам Minecraft, игнорируя механики мода D&D.
                // ПРИЧИНА СБОЯ: Для Вардена не были прописаны формулы броска урона.
                // РЕШЕНИЕ: Задаем 6d6+Str для ближнего боя и 4d6+Int для дальней атаки звуковым бумом.
                if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) {
                    int r1 = WeaponManager.roll(6);
                    int r2 = WeaponManager.roll(6);
                    int r3 = WeaponManager.roll(6);
                    int r4 = WeaponManager.roll(6);
                    int intMod = mobScores != null ? mobScores.getModifier(AbilityType.INTELLIGENCE) : 2;
                    damage = r1 + r2 + r3 + r4 + intMod;
                    damageFormulaStr = "4d6 + " + intMod + " (Int)";
                    damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + "] (4d6) + " + intMod + " = " + damage;
                } else {
                    int r1 = WeaponManager.roll(6);
                    int r2 = WeaponManager.roll(6);
                    int r3 = WeaponManager.roll(6);
                    int r4 = WeaponManager.roll(6);
                    int r5 = WeaponManager.roll(6);
                    int r6 = WeaponManager.roll(6);
                    int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 5;
                    damage = r1 + r2 + r3 + r4 + r5 + r6 + strMod;
                    damageFormulaStr = "6d6 + " + strMod + " (Str)";
                    damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + ", " + r5 + ", " + r6 + "] (6d6) + " + strMod + " = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.EnderMan) {
                int r = WeaponManager.roll(12);
                damage = r + 4;
                damageFormulaStr = "1d12 + 4";
                damageCalcStr = "[" + r + "] (1d12) + 4 = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Stray) {
                int r = WeaponManager.roll(6);
                int dexMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                damage = r + dexMod;
                damageFormulaStr = "1d6 + " + dexMod + " (Dex)";
                damageCalcStr = "[" + r + "] (1d6) + " + dexMod + " = " + damage;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(6);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "(1d6 + " + dexMod + ") - 1d6";
                    damageCalcStr = "(" + prev + ") - [" + sub + "] (1d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.hoglin.Hoglin) {
                int r = WeaponManager.roll(10);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = r + strMod;
                damageFormulaStr = "1d10 + " + strMod + " (Str)";
                damageCalcStr = "[" + r + "] (1d10) + " + strMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Zoglin) {
                int r1 = WeaponManager.roll(10);
                int r2 = WeaponManager.roll(10);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = Math.max(0, r1 + r2 + strMod);
                damageFormulaStr = "2d10 + " + strMod + " (Str)";
                damageCalcStr = "[" + r1 + ", " + r2 + "] (2d10) + " + strMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Silverfish) {
                int r = WeaponManager.roll(6);
                int dexMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                damage = Math.max(0, r + dexMod);
                damageFormulaStr = "1d6 + " + dexMod + " (Dex)";
                damageCalcStr = "[" + r + "] (1d6) + " + dexMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Endermite) {
                int r = WeaponManager.roll(6);
                int dexMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                damage = Math.max(0, r + dexMod);
                damageFormulaStr = "1d6 + " + dexMod + " (Dex)";
                damageCalcStr = "[" + r + "] (1d6) + " + dexMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.MagmaCube) {
                int magmaSize = ((net.minecraft.world.entity.monster.MagmaCube) attacker).getSize();
                int magmaSides = 4;
                String magmaDiceStr = "1d4";
                if (magmaSize == 2) {
                    magmaSides = 8;
                    magmaDiceStr = "1d8";
                } else if (magmaSize >= 4) {
                    magmaSides = 12;
                    magmaDiceStr = "1d12";
                }
                int r = WeaponManager.roll(magmaSides);
                int conMod = mobScores != null ? mobScores.getModifier(AbilityType.CONSTITUTION) : 0;
                damage = Math.max(0, r + conMod);
                damageFormulaStr = magmaDiceStr + " + " + conMod + " (Con)";
                damageCalcStr = "[" + r + "] (" + magmaDiceStr + ") + " + conMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Slime) {
                net.minecraft.world.entity.monster.Slime slime = (net.minecraft.world.entity.monster.Slime) attacker;
                int slimeSize = slime.getSize();
                if (slimeSize <= 1) {
                    damage = 0;
                    damageFormulaStr = "0";
                    damageCalcStr = "0 (Small Slime)";
                } else {
                    int slimeSides = 4;
                    String slimeDiceStr = "1d4";
                    if (slimeSize >= 4) {
                        slimeSides = 8;
                        slimeDiceStr = "1d8";
                    }

                    int conMod = mobScores != null ? mobScores.getModifier(AbilityType.CONSTITUTION) : 0;
                    int dc = 10 + conMod;

                    if (target instanceof ServerPlayer targetPlayer) {
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData.isCharacterCreated()) {
                            com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                    targetPlayer,
                                    AbilityType.CONSTITUTION,
                                    DamageType.ACID);
                            int saveRoll = saveRollResult.getFinalRoll();
                            int targetConMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                            boolean conProf = targetData.hasProficiency(Skill.CONSTITUTION_SAVE);
                            int saveProfBonus = conProf ? targetData.getProficiencyBonus() : 0;
                            int saveValue = saveRoll + targetConMod + saveProfBonus;
                            boolean saveSucceeded = saveRollResult.isCritSuccess()
                                    || (!saveRollResult.isCritFailure() && saveValue >= dc);
                            com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult,
                                    saveValue, saveSucceeded);

                            String saveRollDisplay = saveRollResult.getFormattedRolls();
                            if (saveRollResult.isCritSuccess())
                                saveRollDisplay += " (Критический успех!)";
                            else if (saveRollResult.isCritFailure())
                                saveRollDisplay += " (Критический провал!)";

                            String saveResultStr = saveSucceeded ? "Success (Avoided)" : "Failed (Damaged)";
                            if (saveRollResult.isCritSuccess())
                                saveResultStr = "Success (Avoided) [Critical Success]";
                            else if (saveRollResult.isCritFailure())
                                saveResultStr = "Failed (Damaged) [Critical Failure]";

                            StringBuilder sbSave = new StringBuilder();
                            sbSave.append("\n\nConstitution Saving Throw:\n");
                            sbSave.append("Con Save: ").append(saveRollDisplay).append(" + ").append(targetConMod)
                                    .append(" (Con)");
                            if (conProf) {
                                sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                            }
                            sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                            sbSave.append("Result: ").append(saveResultStr);

                            targetPlayer.getPersistentData().putString("SlimeSaveResultStr", sbSave.toString());

                            if (saveSucceeded) {
                                damage = 0;
                                damageFormulaStr = slimeDiceStr;
                                damageCalcStr = "0 (Avoided by Save)";
                                targetPlayer.getPersistentData().putInt("SlimeSaveSucceededTicks", 10);
                            } else {
                                int r = WeaponManager.roll(slimeSides);
                                damage = r;
                                damageFormulaStr = slimeDiceStr;
                                damageCalcStr = "[" + r + "] (" + slimeDiceStr + ") = " + damage;
                            }
                        } else {
                            int r = WeaponManager.roll(slimeSides);
                            damage = r;
                            damageFormulaStr = slimeDiceStr;
                            damageCalcStr = "[" + r + "] (" + slimeDiceStr + ") = " + damage;
                        }
                    } else {
                        int r = WeaponManager.roll(slimeSides);
                        damage = r;
                        damageFormulaStr = slimeDiceStr;
                        damageCalcStr = "[" + r + "] (" + slimeDiceStr + ") = " + damage;
                    }
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.Husk) {
                int r = WeaponManager.roll(4);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = Math.max(0, r + strMod);
                damageFormulaStr = "1d4 + (" + strMod + ") (Str)";
                damageCalcStr = "[" + r + "] (1d4) + (" + strMod + ") = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Pillager ||
                    (attacker instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin
                            && !(attacker instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute))) {
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int abilityMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                    int r = WeaponManager.roll(6);
                    int base = r + abilityMod;
                    int subDice = attacker.getPersistentData().getInt("DroppedWeaponDice");
                    if (subDice <= 0)
                        subDice = (attacker instanceof net.minecraft.world.entity.monster.Pillager) ? 8 : 6;
                    int sub = WeaponManager.roll(subDice);
                    damage = Math.max(1, base - sub);
                    damageFormulaStr = "(1d6 + " + abilityMod + " (Dex)) - 1d" + subDice;
                    damageCalcStr = "(" + base + ") - [" + sub + "] (1d" + subDice + ") = " + damage;
                } else {
                    ItemStack hand = attacker.getMainHandItem();
                    if (hand.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                        com.dndmod.dndmod.weapon.WeaponProperties wps = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                                .getStats(hand.getItem());
                        if (wps != null && wps.getPrimaryDamage() != null) {
                            com.dndmod.dndmod.weapon.DamageFormula formula = wps.getPrimaryDamage();
                            int diceCount = formula.getDiceCount();
                            int weaponDamage = 0;
                            java.util.List<Integer> rolls = new java.util.ArrayList<>();
                            for (int i = 0; i < diceCount; i++) {
                                int rollVal = WeaponManager.roll(formula.getDiceSides());
                                rolls.add(rollVal);
                                weaponDamage += rollVal;
                            }
                            int abilityMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                            damage = weaponDamage + formula.getModifier() + abilityMod;
                            damageFormulaStr = diceCount + "d" + formula.getDiceSides();
                            if (formula.getModifier() != 0)
                                damageFormulaStr += " + " + formula.getModifier();
                            damageFormulaStr += " + " + abilityMod + " (Dex)";
                            damageCalcStr = rolls.toString() + " (" + diceCount + "d" + formula.getDiceSides() + ") + "
                                    + (formula.getModifier() + abilityMod) + " = " + damage;
                        }
                    } else {
                        int r1 = WeaponManager.roll(6);
                        int r2 = WeaponManager.roll(6);
                        damage = r1 + r2;
                        damageFormulaStr = "2d6";
                        damageCalcStr = "[" + r1 + ", " + r2 + "] (2d6) = " + damage;
                    }
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.Vindicator) {
                int r1 = WeaponManager.roll(8);
                int r2 = WeaponManager.roll(8);
                int r3 = WeaponManager.roll(8);
                damage = r1 + r2 + r3 + 5;
                damageFormulaStr = "3d8 + 5";
                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + "] (3d8) + 5 = " + damage;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(10);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "(3d8 + 5) - 1d10";
                    damageCalcStr = "(" + prev + " [3d8+5]) - [" + sub + "] (1d10) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.Vex) {
                int r1 = WeaponManager.roll(4);
                int r2 = WeaponManager.roll(4);
                int r3 = WeaponManager.roll(4);
                int r4 = WeaponManager.roll(4);
                int r5 = WeaponManager.roll(4);
                damage = r1 + r2 + r3 + r4 + r5;
                damageFormulaStr = "5d4";
                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + ", " + r4 + ", " + r5 + "] (5d4) = " + damage;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(6);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "5d4 - 1d6";
                    damageCalcStr = "(" + prev + " [5d4]) - [" + sub + "] (1d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute) {
                int r1 = WeaponManager.roll(8);
                int r2 = WeaponManager.roll(8);
                int r3 = WeaponManager.roll(8);
                damage = r1 + r2 + r3 + 5;
                damageFormulaStr = "3d8 + 5";
                damageCalcStr = "[" + r1 + ", " + r2 + ", " + r3 + "] (3d8) + 5 = " + damage;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(8);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "(3d8 + 5) - 1d8";
                    damageCalcStr = "(" + prev + ") - [" + sub + "] (1d8) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
                int r1 = WeaponManager.roll(6);
                int r2 = WeaponManager.roll(6);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 3;
                damage = Math.max(0, r1 + r2 + strMod);
                damageFormulaStr = "2d6 + " + strMod + " (Str)";
                damageCalcStr = "[" + r1 + ", " + r2 + "] (2d6) + " + strMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.WitherSkeleton) {
                int r = WeaponManager.roll(12);
                damage = r;
                damageFormulaStr = "1d12";
                damageCalcStr = "[" + r + "] (1d12) = " + r;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(6);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "1d12 - 1d6";
                    damageCalcStr = "(" + prev + " [1d12]) - [" + sub + "] (1d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.animal.Wolf) {
                int r = WeaponManager.roll(6);
                damage = r;
                damageFormulaStr = "1d6";
                damageCalcStr = "[" + r + "] (1d6) = " + r;
            } else if (attacker instanceof net.minecraft.world.entity.animal.Bee) {
                int r = WeaponManager.roll(10);
                int wisMod = mobScores != null ? mobScores.getModifier(AbilityType.WISDOM) : 0;
                damage = Math.max(0, r + wisMod);
                damageFormulaStr = "1d10 + " + wisMod + " (Wis)";
                damageCalcStr = "[" + r + "] (1d10) + " + wisMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Phantom) {
                int r = WeaponManager.roll(8);
                int intMod = mobScores != null ? mobScores.getModifier(AbilityType.INTELLIGENCE) : 0;
                damage = Math.max(0, r + intMod);
                damageFormulaStr = "1d8 + " + intMod + " (Int)";
                damageCalcStr = "[" + r + "] (1d8) + " + intMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.animal.PolarBear) {
                int r1 = WeaponManager.roll(8);
                int r2 = WeaponManager.roll(8);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = Math.max(0, r1 + r2 + strMod);
                damageFormulaStr = "2d8 + " + strMod + " (Str)";
                damageCalcStr = "[" + r1 + ", " + r2 + "] (2d8) + " + strMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.Drowned drowned) {
                boolean hasTrident = drowned.getMainHandItem().is(net.minecraft.world.item.Items.TRIDENT);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                if (hasTrident) {
                    int r1 = WeaponManager.roll(8);
                    int r2 = WeaponManager.roll(8);
                    damage = Math.max(0, r1 + r2 + strMod);
                    damageFormulaStr = "2d8 + " + strMod + " (Str)";
                    damageCalcStr = "[" + r1 + ", " + r2 + "] (2d8) + " + strMod + " = " + damage;
                } else {
                    int r = WeaponManager.roll(8);
                    damage = Math.max(0, r + strMod);
                    damageFormulaStr = "1d8 + " + strMod + " (Str)";
                    damageCalcStr = "[" + r + "] (1d8) + " + strMod + " = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.animal.Panda) {
                int r = WeaponManager.roll(10);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = Math.max(0, r + strMod);
                damageFormulaStr = "1d10 + " + strMod + " (Str)";
                damageCalcStr = "[" + r + "] (1d10) + " + strMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.animal.goat.Goat) {
                int r = WeaponManager.roll(6);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = Math.max(0, r + strMod);
                damageFormulaStr = "1d6 + " + strMod + " (Str)";
                damageCalcStr = "[" + r + "] (1d6) + " + strMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.animal.Dolphin) {
                int r = WeaponManager.roll(4);
                int dexMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                damage = Math.max(0, r + dexMod);
                damageFormulaStr = "1d4 + " + dexMod + " (Dex)";
                damageCalcStr = "[" + r + "] (1d4) + " + dexMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.animal.Fox) {
                int r = WeaponManager.roll(6);
                int dexMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                damage = Math.max(0, r + dexMod);
                damageFormulaStr = "1d6 + " + dexMod + " (Dex)";
                damageCalcStr = "[" + r + "] (1d6) + " + dexMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.animal.horse.Llama) {
                int r = WeaponManager.roll(4);
                int dexMod = mobScores != null ? mobScores.getModifier(AbilityType.DEXTERITY) : 0;
                damage = Math.max(0, r + dexMod);
                damageFormulaStr = "1d4 + " + dexMod + " (Dex)";
                damageCalcStr = "[" + r + "] (1d4) + " + dexMod + " = " + damage;
            } else if (attacker instanceof net.minecraft.world.entity.monster.ZombifiedPiglin) {
                int r = WeaponManager.roll(8);
                int strMod = mobScores != null ? mobScores.getModifier(AbilityType.STRENGTH) : 0;
                damage = Math.max(0, r + strMod);
                damageFormulaStr = "1d8 + " + strMod + " (Str)";
                damageCalcStr = "[" + r + "] (1d8) + " + strMod + " = " + damage;
                if (attacker.getPersistentData().getBoolean("IsDisarmed")) {
                    int sub = WeaponManager.roll(6);
                    int prev = damage;
                    damage = Math.max(1, prev - sub);
                    damageFormulaStr = "(1d8 + " + strMod + " (Str)) - 1d6";
                    damageCalcStr = "(" + prev + ") - [" + sub + "] (1d6) = " + damage;
                }
            } else if (attacker instanceof net.minecraft.world.entity.animal.Pufferfish pufferfish) {
                damage = 0;
                damageFormulaStr = "1d4";
                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.CONSTITUTION, DamageType.POISON, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = targetData.hasProficiency(Skill.CONSTITUTION_SAVE);
                        int saveProfBonus = conProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + conMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (Avoided)" : "Failed (Damaged)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (Avoided) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Damaged) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("\n\nConstitution Saving Throw:\n");
                        sbSave.append("Con Save: ").append(saveRollDisplay).append(" + ").append(conMod)
                                .append(" (Con)");
                        if (conProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        targetPlayer.getPersistentData().putString("PufferfishSaveResultStr", sbSave.toString());

                        if (saveSucceeded) {
                            damage = 0;
                            damageCalcStr = "0 (Avoided by Save)";
                            targetPlayer.getPersistentData().putInt("PufferfishSaveSucceededTicks", 10);
                        } else {
                            int r = WeaponManager.roll(4);
                            damage = r;
                            damageCalcStr = "[" + r + "] (1d4) = " + damage;
                        }
                    } else {
                        int r = WeaponManager.roll(4);
                        damage = r;
                        damageCalcStr = "[" + r + "] (1d4) = " + damage;
                    }
                } else {
                    int r = WeaponManager.roll(4);
                    damage = r;
                    damageCalcStr = "[" + r + "] (1d4) = " + damage;
                }
            }

            String rollDisplay = rollResult.getFormattedRolls();
            if (rollResult.isCritSuccess()) {
                rollDisplay += " (Критический успех!)";
            } else if (rollResult.isCritFailure()) {
                rollDisplay += " (Критический провал!)";
            }

            if (!hit) {
                event.setCanceled(true);

                String logEntry = attackerName + " attacked " + targetName + "\n" +
                        "Roll: " + rollDisplay + " + " + profBonus + " (Prof) + " + attackMod + modName
                        + (healPotionBonus > 0 ? " + " + healPotionBonus + " (Heal Potion)" : "") + " = " + attackValue
                        + " vs AC "
                        + targetAC + "\n" +
                        "Miss!";

                if (isProtectionApplied && activeProtector != null) {
                    logEntry += "\n\n(Помеха от боевого стиля \"Защита\" игрока "
                            + activeProtector.getName().getString() + ")";
                }

                if (target instanceof ServerPlayer targetPlayer) {
                    tryTriggerWrathOfTheStorm(targetPlayer, attacker, event.getSource());
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);

                    ItemStack targetHeldItem = targetPlayer.getInventory().getSelected();
                    String targetManeuverId = "";
                    if (targetHeldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                        net.minecraft.world.item.component.CustomData customData = targetHeldItem
                                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                        targetManeuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                    }

                    if ("riposte".equals(targetManeuverId) && event.getSource().getDirectEntity() == attacker
                            && attacker != null) {
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData != null && targetData.isCharacterCreated()
                                && targetData.getClassResourceCharges() > 0) {
                            int targetActiveLayout = HotbarLayoutManager.getActiveLayout(targetPlayer);
                            boolean isRiposteLayoutOnCooldown = false;
                            if (targetActiveLayout == 1
                                    && targetPlayer.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                                isRiposteLayoutOnCooldown = true;
                            } else if (targetActiveLayout == 2
                                    && targetPlayer.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                                isRiposteLayoutOnCooldown = true;
                            }

                            if (!isRiposteLayoutOnCooldown) {
                                if (targetActiveLayout == 1) {
                                    targetPlayer.getPersistentData().putInt("DndLayout1Cooldown", 120);
                                    int cd2 = targetPlayer.getPersistentData().getInt("DndLayout2Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                                } else if (targetActiveLayout == 2) {
                                    targetPlayer.getPersistentData().putInt("DndLayout2Cooldown", 120);
                                    int cd1 = targetPlayer.getPersistentData().getInt("DndLayout1Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                                }

                                ItemStack rightHandWeapon = getActualCombatWeapon(targetPlayer, targetHeldItem);
                                boolean riposteUsesStrength = true;
                                if (!rightHandWeapon.isEmpty()) {
                                    com.dndmod.dndmod.weapon.WeaponProperties riposteProps = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                                            .getStats(rightHandWeapon.getItem());
                                    if (riposteProps != null
                                            && riposteProps.hasTrait(com.dndmod.dndmod.weapon.WeaponTrait.FINESSE)) {
                                        riposteUsesStrength = false;
                                    }
                                }

                                boolean hasAdv = false;
                                boolean hasDis = false;
                                if (targetPlayer.getPersistentData().getBoolean("EnlargedBySpell")) {
                                    hasAdv = true;
                                } else if (targetPlayer.getPersistentData().getBoolean("ReducedBySpell")) {
                                    hasDis = true;
                                }
                                com.dndmod.dndmod.weapon.D20RollResult riposteRollResult = WeaponManager.rollD20(
                                        hasDis ? com.dndmod.dndmod.weapon.RollType.DISADVANTAGE
                                                : (hasAdv ? com.dndmod.dndmod.weapon.RollType.ADVANTAGE
                                                        : com.dndmod.dndmod.weapon.RollType.NORMAL),
                                        targetData
                                                .getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);

                                int riposteImpalingLevel = 0;
                                int ripostePowerLevel = 0;
                                int riposteSharpnessLevel = 0;
                                ItemEnchantments riposteEnchants = rightHandWeapon.getEnchantments();
                                if (riposteEnchants != null) {
                                    for (Holder<Enchantment> holder : riposteEnchants.keySet()) {
                                        if (holder.is(Enchantments.IMPALING)) {
                                            riposteImpalingLevel = riposteEnchants.getLevel(holder);
                                        }
                                        if (holder.is(Enchantments.POWER)) {
                                            ripostePowerLevel = riposteEnchants.getLevel(holder);
                                        }
                                        if (holder.is(Enchantments.SHARPNESS)) {
                                            riposteSharpnessLevel = riposteEnchants.getLevel(holder);
                                        }
                                    }
                                }
                                int riposteImpalingReduction = 0;
                                if (riposteImpalingLevel == 1 || riposteImpalingLevel == 2) {
                                    riposteImpalingReduction = 1;
                                } else if (riposteImpalingLevel == 3 || riposteImpalingLevel == 4) {
                                    riposteImpalingReduction = 2;
                                } else if (riposteImpalingLevel >= 5) {
                                    riposteImpalingReduction = 3;
                                }

                                int ripostePowerReduction = 0;
                                if (ripostePowerLevel == 1 || ripostePowerLevel == 2) {
                                    ripostePowerReduction = 1;
                                } else if (ripostePowerLevel == 3 || ripostePowerLevel == 4) {
                                    ripostePowerReduction = 2;
                                } else if (ripostePowerLevel >= 5) {
                                    ripostePowerReduction = 3;
                                }

                                int riposteSharpnessReduction = 0;
                                if (riposteSharpnessLevel == 1 || riposteSharpnessLevel == 2) {
                                    riposteSharpnessReduction = 1;
                                } else if (riposteSharpnessLevel == 3 || riposteSharpnessLevel == 4) {
                                    riposteSharpnessReduction = 2;
                                } else if (riposteSharpnessLevel >= 5) {
                                    riposteSharpnessReduction = 3;
                                }

                                boolean riposteHasChampionFeature = targetData.hasFeature(
                                        com.dndmod.dndmod.character.ClassFeatureType.IMPROVED_CRITICAL_HITS);
                                int riposteTotalReduction = (riposteHasChampionFeature ? 1 : 0)
                                        + riposteImpalingReduction + ripostePowerReduction + riposteSharpnessReduction;

                                if (riposteTotalReduction > 0
                                        && riposteRollResult.checkImprovedCritical(riposteTotalReduction)) {
                                    riposteRollResult = riposteRollResult.withCritSuccess(true);
                                }

                                int riposteRoll = riposteRollResult.getFinalRoll();
                                int profBonusLocal = 0;
                                if (com.dndmod.dndmod.item.WeaponRegistry.isProficient(targetPlayer, targetData.getCharacterClass(), rightHandWeapon.getItem())) {
                                    profBonusLocal = com.dndmod.dndmod.character.AbilityScores.getProficiencyBonus(targetData.getLevel());
                                }
                                int attackModLocal = com.dndmod.dndmod.weapon.WeaponManager
                                        .getAttackModifier(targetPlayer, rightHandWeapon, targetData);
                                int riposteAttackValue = riposteRoll + profBonusLocal + attackModLocal;

                                int attackerAC = 10;
                                com.dndmod.dndmod.character.MobAbilityScores riposteMobScores = com.dndmod.dndmod.character.MobStats
                                        .getMobScores(attacker);
                                if (riposteMobScores != null) {
                                    attackerAC = riposteMobScores.getArmorClass();
                                } else {
                                    attackerAC = 10 + attacker.getArmorValue();
                                }

                                boolean riposteHit = false;
                                if (riposteRollResult.isCritSuccess()) {
                                    riposteHit = true;
                                } else if (riposteRollResult.isCritFailure()) {
                                    riposteHit = false;
                                } else {
                                    riposteHit = (riposteAttackValue >= attackerAC);
                                }

                                String riposteLogMsg = "";
                                if (riposteHit) {
                                    int charges = targetData.getClassResourceCharges();
                                    targetData.setClassResourceCharges(charges - 1);
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));

                                    int dieSize = targetData.getNextSuperiorityDieSize();
                                    if (dieSize <= 0)
                                        dieSize = 8;
                                    int extraDmg = WeaponManager.roll(dieSize);
                                    if (riposteRollResult.isCritSuccess()) {
                                        extraDmg += WeaponManager.roll(dieSize);
                                    }

                                    int baseDmg = 1;
                                    com.dndmod.dndmod.weapon.WeaponProperties riposteProps = com.dndmod.dndmod.weapon.WeaponStatsRegistry
                                            .getStats(rightHandWeapon.getItem());
                                    if (riposteProps != null) {
                                        com.dndmod.dndmod.weapon.DamageFormula riposteFormula = riposteProps
                                                .getPrimaryDamage();
                                        if (riposteFormula != null) {
                                            int count = riposteFormula.getDiceCount();
                                            int sides = riposteFormula.getDiceSides();
                                            int rolledWeaponVal = 0;
                                            for (int i = 0; i < count; i++) {
                                                rolledWeaponVal += WeaponManager.roll(sides);
                                            }
                                            if (riposteRollResult.isCritSuccess()) {
                                                for (int i = 0; i < count; i++) {
                                                    rolledWeaponVal += WeaponManager.roll(sides);
                                                }
                                            }
                                            baseDmg = rolledWeaponVal;
                                        }
                                    }
                                    int strOrDexMod = riposteUsesStrength
                                            ? targetData.getAbilityModifier(AbilityType.STRENGTH)
                                            : targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                    int rawDmg = Math.max(1, baseDmg + strOrDexMod + extraDmg);

                                    com.dndmod.dndmod.weapon.DamageType riposteDmgType = com.dndmod.dndmod.weapon.DamageType
                                            .getItemDamageType(rightHandWeapon);
                                    com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                                            .calculate(attacker, riposteDmgType, rawDmg);
                                    float finalDmg = relResult.finalDamage;

                                    attacker.hurt(targetPlayer.damageSources().playerAttack(targetPlayer), finalDmg);

                                    attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                                            net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,
                                            net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

                                    riposteLogMsg = "Ответный удар: Вы попали по " + attackerName
                                            + " (исходный бросок атаки: " + riposteAttackValue + " vs КД " + attackerAC
                                            + " -> попадание). Потрачена кость превосходства. Нанесено " + rawDmg + " ("
                                            + riposteDmgType.getDisplayNameRu() + ") урона (включая " + extraDmg
                                            + " от кости превосходства).";
                                } else {
                                    riposteLogMsg = "Ответный удар: Вы промахнулись по " + attackerName
                                            + " (исходный бросок атаки: " + riposteAttackValue + " vs КД " + attackerAC
                                            + " -> промах). Кость превосходства не потрачена.";
                                }
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(riposteLogMsg, targetPlayer);
                            }
                        }
                    }
                } else if (isPet && petOwner != null) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, petOwner);
                }

                if (activeProtector != null) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, activeProtector);
                }
            } else {
                DamageType dmgType;
                if (event.getSource()
                        .getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
                    if (attacker instanceof net.minecraft.world.entity.monster.Bogged) {
                        dmgType = DamageType.POISON;
                    } else {
                        dmgType = DamageType.getArrowDamageType(arrow);
                    }
                } else {
                    dmgType = DamageType.getMobAttackDamageType(attacker);
                }

                if (attacker.getPersistentData().getBoolean("IsDisarmed") && isDefaultWeaponMob(attacker)) {
                    if (dmgType == DamageType.SLASHING || dmgType == DamageType.BLUDGEONING
                            || dmgType == DamageType.PIERCING) {
                        dmgType = DamageType.BLUDGEONING;
                    }
                }

                if (attacker.getPersistentData().getBoolean("IsRangerCompanion")) {
                    java.util.UUID ownerUuid = attacker.getPersistentData().getUUID("RangerOwner");
                    if (ownerUuid != null) {
                        net.minecraft.world.entity.player.Player owner = attacker.level().getPlayerByUUID(ownerUuid);
                        if (owner instanceof ServerPlayer spOwner) {
                            CharacterData ownerData = CharacterCapability.getCharacterData(spOwner);
                            if (ownerData != null && ownerData.isCharacterCreated() && ownerData
                                    .hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXCEPTIONAL_TRAINING)) {
                                if (com.dndmod.dndmod.combat.DamageRelations.isResistant(target, dmgType)) {
                                    dmgType = DamageType.FORCE;
                                    damageCalcStr += " (Исключительная дрессировка: Магический урон)";
                                }
                            }
                        }
                    }
                }

                int mobEnlargeReduceBonus = 0;
                if (attacker.getPersistentData().getBoolean("EnlargedBySpell")) {
                    mobEnlargeReduceBonus = com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                } else if (attacker.getPersistentData().getBoolean("ReducedBySpell")) {
                    mobEnlargeReduceBonus = -com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                }

                if (mobEnlargeReduceBonus != 0) {
                    int baseDmg = damage;
                    damage = Math.max(0, baseDmg + mobEnlargeReduceBonus);
                    if (attacker.getPersistentData().getBoolean("ReducedBySpell") && baseDmg > 0 && damage < 1) {
                        damage = 1;
                    }
                    if (mobEnlargeReduceBonus > 0) {
                        damageCalcStr += " + " + mobEnlargeReduceBonus + " (Enlarge: 1d4)";
                    } else {
                        damageCalcStr += " - " + Math.abs(mobEnlargeReduceBonus) + " (Reduce: 1d4)";
                    }
                }

                com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, dmgType, damage, event);
                int finalDamage = relResult.finalDamage;

                if (target instanceof ServerPlayer targetPlayer) {
                    ItemStack targetHeldItem = targetPlayer.getInventory().getSelected();
                    String targetManeuverId = "";
                    if (targetHeldItem.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                        net.minecraft.world.item.component.CustomData customData = targetHeldItem
                                .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                        targetManeuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
                    }

                    if ("parry".equals(targetManeuverId) && event.getSource().getDirectEntity() == attacker
                            && attacker != null) {
                        CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                        if (targetData != null && targetData.isCharacterCreated()
                                && targetData.getClassResourceCharges() > 0) {
                            int targetActiveLayout = HotbarLayoutManager.getActiveLayout(targetPlayer);
                            boolean isLayoutOnCooldown = false;
                            if (targetActiveLayout == 1
                                    && targetPlayer.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                                isLayoutOnCooldown = true;
                            } else if (targetActiveLayout == 2
                                    && targetPlayer.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                                isLayoutOnCooldown = true;
                            }

                            if (!isLayoutOnCooldown) {
                                if (targetActiveLayout == 1) {
                                    targetPlayer.getPersistentData().putInt("DndLayout1Cooldown", 120);
                                    int cd2 = targetPlayer.getPersistentData().getInt("DndLayout2Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
                                } else if (targetActiveLayout == 2) {
                                    targetPlayer.getPersistentData().putInt("DndLayout2Cooldown", 120);
                                    int cd1 = targetPlayer.getPersistentData().getInt("DndLayout1Cooldown");
                                    PacketDistributor.sendToPlayer(targetPlayer,
                                            new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
                                }

                                int charges = targetData.getClassResourceCharges();
                                targetData.setClassResourceCharges(charges - 1);
                                PacketDistributor.sendToPlayer(targetPlayer,
                                        com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(targetData));

                                int dieSize = targetData.getNextSuperiorityDieSize();
                                if (dieSize <= 0)
                                    dieSize = 8;
                                int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                                int parryRoll = WeaponManager.roll(dieSize);
                                int reduction = parryRoll + dexMod;

                                int originalDamage = finalDamage;
                                finalDamage = Math.max(0, finalDamage - reduction);

                                String parryLogMsg = "Парирование: Потрачена кость превосходства. Урон уменьшен на "
                                        + reduction + " (1d" + dieSize + ": " + parryRoll + " + Ловкость: " + dexMod
                                        + "). Исходный урон: " + originalDamage + " -> Получено: " + finalDamage + ".";
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(parryLogMsg, targetPlayer);

                                targetPlayer.level().playSound(null, targetPlayer.getX(), targetPlayer.getY(),
                                        targetPlayer.getZ(),
                                        net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,
                                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                            }
                        }
                    }
                }

                event.setAmount((float) finalDamage);
                relationsApplied = true;
                if (attacker instanceof net.minecraft.world.entity.animal.Pufferfish && finalDamage == 0) {
                    event.setCanceled(true);
                }

                if (target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated() && targetData.hasSubclassOption("multiattack_defense")) {
                        targetPlayer.getPersistentData().putString("MultiattackDefenseAttacker",
                                attacker.getStringUUID());
                        targetPlayer.getPersistentData().putLong("MultiattackDefenseTime",
                                targetPlayer.level().getGameTime());
                    }
                }

                int huskHeal = 0;
                if (attacker instanceof net.minecraft.world.entity.monster.Husk) {
                    huskHeal = WeaponManager.roll(12);
                    attacker.heal((float) huskHeal);
                }

                String damageSection;
                if (relResult.isModified) {
                    damageSection = "Damage Roll:\n" + damageCalcStr + " " + dmgType + "\n\n" +
                            relResult.relationText + "\n\n" +
                            "Final Damage:\n" + finalDamage;
                } else {
                    damageSection = "Damage Roll:\n" + damageCalcStr + "\n\n" +
                            "Damage Type:\n" + dmgType;
                }

                String vulnMsg = "";
                if (attacker instanceof net.minecraft.world.entity.monster.Phantom) {
                    int randVuln = attacker.getRandom().nextInt(3);
                    if (randVuln == 0) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "BludgeoningVulnerabilityTicks",
                                120);
                        vulnMsg = "\n\nНаложена уязвимость к дробящему урону на 6 секунд!";
                    } else if (randVuln == 1) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "PiercingVulnerabilityTicks",
                                120);
                        vulnMsg = "\n\nНаложена уязвимость к колющему урону на 6 секунд!";
                    } else {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "SlashingVulnerabilityTicks",
                                120);
                        vulnMsg = "\n\nНаложена уязвимость к режущему урону на 6 секунд!";
                    }
                } else if (attacker instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "BludgeoningVulnerabilityTicks",
                            600);
                    vulnMsg = "\n\nНаложена уязвимость к дробящему урону на 30 секунд!";
                } else if (attacker instanceof net.minecraft.world.entity.monster.Vex) {
                    target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.BLINDNESS,
                            120,
                            0));
                    vulnMsg = "\n\nНаложена слепота на 6 секунд!";
                } else if (attacker instanceof net.minecraft.world.entity.monster.warden.Warden && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) {
                    // ФИКС БАГА: При дальней атаке звуковым бумом на цель не накладывался эффект паралича.
                    // ПРИЧИНА СБОЯ: Наложение эффекта отсутствовало в обработчике попаданий.
                    // РЕШЕНИЕ: При попадании звуковым бумом накладываем эффект PARALYZED на 24 секунды (480 тиков).
                    target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            com.dndmod.dndmod.effect.ModEffects.PARALYZED,
                            480,
                            0
                    ));
                    vulnMsg = "\n\nНаложен паралич на 24 секунды!";
                }

                String hitLabel = rollResult.isCritSuccess() ? "Critical Hit!" : "Hit!";
                String logEntry = attackerName + " attacked " + targetName + "\n" +
                        "Roll: " + rollDisplay + " + " + profBonus + " (Prof) + " + attackMod + modName
                        + (healPotionBonus > 0 ? " + " + healPotionBonus + " (Heal Potion)" : "") + " = " + attackValue
                        + " vs AC "
                        + targetAC + "\n" +
                        hitLabel + "\n" +
                        damageSection + vulnMsg;
                if (huskHeal > 0) {
                    logEntry += "\n\nHusk Hunger Lifesteal: healed for [" + huskHeal + "] (1d12) HP.";
                }

                // Wither Skeleton Constitution Saving Throw
                if (attacker instanceof net.minecraft.world.entity.monster.WitherSkeleton
                        && target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 14;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.CONSTITUTION, DamageType.NECROTIC, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = targetData.hasProficiency(Skill.CONSTITUTION_SAVE);
                        int saveProfBonus = conProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + conMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success" : "Failed";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("\n\nWither Saving Throw:\n");
                        sbSave.append("Con Save: ").append(saveRollDisplay).append(" + ").append(conMod)
                                .append(" (Con)");
                        if (conProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (!saveSucceeded) {
                            targetPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.WITHER,
                                    200,
                                    0));
                        }
                        logEntry += sbSave.toString();
                    }
                }

                // Blaze touch Dexterity Saving Throw
                if (attacker instanceof net.minecraft.world.entity.monster.Blaze
                        && !(event.getSource()
                                .getDirectEntity() instanceof net.minecraft.world.entity.projectile.SmallFireball)
                        && target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.DEXTERITY, DamageType.FIRE, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                        int saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + dexMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Ignition)" : "Failed (Ignited)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Ignition) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Ignited) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("\n\nIgnition Saving Throw:\n");
                        sbSave.append("Dex Save: ").append(saveRollDisplay).append(" + ").append(dexMod)
                                .append(" (Dex)");
                        if (dexProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (!saveSucceeded) {
                            targetPlayer.setRemainingFireTicks(100); // 5 seconds
                        }
                        logEntry += sbSave.toString();
                    }
                }

                // Bogged Bow poison Saving Throw
                if (attacker instanceof net.minecraft.world.entity.monster.Bogged
                        && target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.CONSTITUTION, DamageType.POISON, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = targetData.hasProficiency(Skill.CONSTITUTION_SAVE);
                        int saveProfBonus = conProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + conMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Poison)" : "Failed (Poisoned)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Poison) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Poisoned) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("\n\nPoison Saving Throw:\n");
                        sbSave.append("Con Save: ").append(saveRollDisplay).append(" + ").append(conMod)
                                .append(" (Con)");
                        if (conProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (!saveSucceeded) {
                            targetPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.POISON,
                                    80, // 4 seconds
                                    0));
                        }
                        logEntry += sbSave.toString();
                    }
                }

                // Cave Spider Constitution Saving Throw
                if (attacker instanceof net.minecraft.world.entity.monster.CaveSpider
                        && target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 13;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.CONSTITUTION, DamageType.POISON, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = targetData.hasProficiency(Skill.CONSTITUTION_SAVE);
                        int saveProfBonus = conProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + conMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success" : "Failed";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("\n\nPoison Saving Throw:\n");
                        sbSave.append("Con Save: ").append(saveRollDisplay).append(" + ").append(conMod)
                                .append(" (Con)");
                        if (conProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (!saveSucceeded) {
                            targetPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.POISON,
                                    140,
                                    0));
                        }
                        logEntry += sbSave.toString();
                    }
                }

                // Pufferfish Saving Throw log injection
                if (attacker instanceof net.minecraft.world.entity.animal.Pufferfish
                        && target instanceof ServerPlayer targetPlayer) {
                    if (targetPlayer.getPersistentData().contains("PufferfishSaveResultStr")) {
                        logEntry += targetPlayer.getPersistentData().getString("PufferfishSaveResultStr");
                        targetPlayer.getPersistentData().remove("PufferfishSaveResultStr");
                    }
                }

                // Goat Saving Throw for Knockback
                if (attacker instanceof net.minecraft.world.entity.animal.goat.Goat
                        && target instanceof ServerPlayer targetPlayer) {
                    CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                    if (targetData.isCharacterCreated()) {
                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.DEXTERITY, DamageType.BLUDGEONING, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int dexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                        boolean dexProf = targetData.hasProficiency(Skill.DEXTERITY_SAVE);
                        int saveProfBonus = dexProf ? targetData.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + dexMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Knockback)" : "Failed (Knocked Back)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Knockback) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Knocked Back) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("\n\nKnockback Saving Throw:\n");
                        sbSave.append("Dex Save: ").append(saveRollDisplay).append(" + ").append(dexMod)
                                .append(" (Dex)");
                        if (dexProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (!saveSucceeded) {
                            double yaw = Math.toRadians(attacker.getYRot());
                            double knockbackStrength = 1.5;
                            targetPlayer.push(-Math.sin(yaw) * knockbackStrength, 0.5,
                                    Math.cos(yaw) * knockbackStrength);
                            targetPlayer.hurtMarked = true;
                        }
                        logEntry += sbSave.toString();
                    }
                }

                if (isProtectionApplied && activeProtector != null) {
                    logEntry += "\n\n(Помеха от боевого стиля \"Защита\" игрока "
                            + activeProtector.getName().getString() + ")";
                }

                if (target instanceof ServerPlayer targetPlayer) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, targetPlayer);
                } else if (isPet && petOwner != null) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, petOwner);
                }

                if (activeProtector != null) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, activeProtector);
                }
            }
        }

        if (!relationsApplied && !event.isCanceled()) {
            DamageType resolvedType = com.dndmod.dndmod.combat.DamageRelations.resolveDamageType(event);
            int currentAmount = (int) event.getAmount();
            com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations
                    .calculate(target, resolvedType, currentAmount);
            event.setAmount((float) relResult.finalDamage);
        }

        if (target instanceof ServerPlayer targetPlayer && !event.isCanceled()) {
            int finalDmg = (int) event.getAmount();
            int dodgedDmg = applyUncannyDodgeIfNeeded(targetPlayer, finalDmg, event.getSource().getEntity());
            if (dodgedDmg != finalDmg) {
                event.setAmount((float) dodgedDmg);
                finalDmg = dodgedDmg;
            }

            if (finalDmg > 0) {
                String activeSpell = targetPlayer.getPersistentData().getString("ActiveConcentrationSpell");
                if (!activeSpell.isEmpty()) {
                    com.dndmod.dndmod.character.CharacterData targetData = CharacterCapability
                            .getCharacterData(targetPlayer);
                    if (targetData != null) {
                        int dc = Math.max(10, finalDmg / 2);
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.CONSTITUTION, DamageType.BLUDGEONING, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = targetData
                                .hasProficiency(com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE);
                        int profBonus = conProf ? targetData.getProficiencyBonus() : 0;
                        int saveVal = saveRoll + conMod + profBonus;

                        boolean success = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveVal >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveVal,
                                success);

                        String spellName = com.dndmod.dndmod.spell.SpellRegistry.getSpell(activeSpell) != null
                                ? com.dndmod.dndmod.spell.SpellRegistry.getSpell(activeSpell).getName()
                                : activeSpell;

                        String logMsg = "Спасбросок концентрации [" + targetPlayer.getName().getString() + "]: " +
                                saveRollResult.getFormattedRolls() + " + " + conMod + " (Con) + " + profBonus
                                + " (Prof) = " +
                                saveVal + " vs СЛ " + dc + " -> "
                                + (success ? "Успех (концентрация сохранена на " + spellName + ")"
                                        : "Провал (концентрация потеряна!)");

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);

                        if (!success) {
                            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(targetPlayer);
                            targetPlayer.displayClientMessage(
                                    net.minecraft.network.chat.Component.literal("Концентрация нарушена!"), true);
                        }
                    }
                }
            }
        }

        // Реакция заклинаний Огненный щит и Ледяной щит на входящие атаки ближнего боя
        if (!target.level().isClientSide() && event.getAmount() > 0.0f && !event.isCanceled()) {
            // Снимаем эффекты со свойством breakOnDamage (Sleep, Hypnotic Pattern, Turn Undead) для любых существ.
            com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onEntityDamaged(target);
            net.minecraft.world.entity.Entity directSource = event.getSource().getDirectEntity();
            net.minecraft.world.entity.Entity trueSource = event.getSource().getEntity();
            if (target instanceof ServerPlayer customReactDefender && trueSource instanceof net.minecraft.world.entity.LivingEntity customReactAttacker && customReactAttacker != customReactDefender) {
                com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onPlayerDamaged(
                        customReactDefender, customReactAttacker, directSource != null && directSource == trueSource);
            }
            if (directSource != null && directSource == trueSource && trueSource instanceof net.minecraft.world.entity.LivingEntity shieldAttacker) {
                // Проверяем наличие активного Огненного щита
                if (target.getPersistentData().contains("FireShieldExpiry")) {
                    long expiry = target.getPersistentData().getLong("FireShieldExpiry");
                    if (target.level().getGameTime() < expiry) {
                        int r1 = WeaponManager.roll(8);
                        int r2 = WeaponManager.roll(8);
                        int dmg = r1 + r2;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations.calculate(shieldAttacker, DamageType.FIRE, dmg);
                        float finalDmg = relResult.finalDamage;
                        
                        // Наносим урон магическим источником, чтобы избежать бесконечной рекурсии
                        shieldAttacker.hurt(target.damageSources().magic(), finalDmg);
                        
                        target.level().playSound(null, shieldAttacker.getX(), shieldAttacker.getY(), shieldAttacker.getZ(),
                                net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                        if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                                    shieldAttacker.getX(), shieldAttacker.getY() + 1.0, shieldAttacker.getZ(),
                                    15, 0.2, 0.2, 0.2, 0.1);
                        }
                        
                        if (target instanceof ServerPlayer sp) {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Огненный щит: Атакующий " + shieldAttacker.getName().getString() + " получил " + (int)finalDmg + " урона огнём (2d8).", sp);
                        }
                    } else {
                        target.getPersistentData().remove("FireShieldExpiry");
                        target.getPersistentData().remove("dndmod_emits_light");
                        target.getPersistentData().remove("dndmod_light_level");
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                                target, new com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket(target.getId(), false, target.getPersistentData().contains("IceShieldExpiry"))
                        );
                    }
                }
                
                // Проверяем наличие активного Ледяного щита
                if (target.getPersistentData().contains("IceShieldExpiry")) {
                    long expiry = target.getPersistentData().getLong("IceShieldExpiry");
                    if (target.level().getGameTime() < expiry) {
                        int r1 = WeaponManager.roll(8);
                        int r2 = WeaponManager.roll(8);
                        int dmg = r1 + r2;
                        com.dndmod.dndmod.combat.DamageRelations.Result relResult = com.dndmod.dndmod.combat.DamageRelations.calculate(shieldAttacker, DamageType.COLD, dmg);
                        float finalDmg = relResult.finalDamage;
                        
                        // Наносим урон магическим источником, чтобы избежать бесконечной рекурсии
                        shieldAttacker.hurt(target.damageSources().magic(), finalDmg);
                        
                        target.level().playSound(null, shieldAttacker.getX(), shieldAttacker.getY(), shieldAttacker.getZ(),
                                net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
                        if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                                    shieldAttacker.getX(), shieldAttacker.getY() + 1.0, shieldAttacker.getZ(),
                                    15, 0.2, 0.2, 0.2, 0.1);
                        }
                        
                        if (target instanceof ServerPlayer sp) {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Ледяной щит: Атакующий " + shieldAttacker.getName().getString() + " получил " + (int)finalDmg + " урона холодом (2d8).", sp);
                        }
                    } else {
                        target.getPersistentData().remove("IceShieldExpiry");
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                                target, new com.dndmod.dndmod.network.packet.SyncPlayerShieldPacket(target.getId(), target.getPersistentData().contains("FireShieldExpiry"), false)
                        );
                    }
                }
            }
        }
    }


    public static int applyUncannyDodgeIfNeeded(ServerPlayer player, int damage,
            net.minecraft.world.entity.Entity attacker) {
        if (damage <= 0)
            return damage;
        if (attacker instanceof net.minecraft.world.entity.LivingEntity) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data.isCharacterCreated()
                    && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.UNCANNY_DODGE)
                    && com.dndmod.dndmod.effect.ModEffects.canSee(player)) {
                // Calculate if the attacker is not behind using 2D horizontal dot product
                double yawRad = player.getYRot() * Math.PI / 180.0;
                double lookX = -Math.sin(yawRad);
                double lookZ = Math.cos(yawRad);

                double dx = attacker.getX() - player.getX();
                double dz = attacker.getZ() - player.getZ();
                double dist2d = Math.sqrt(dx * dx + dz * dz);
                if (dist2d > 0) {
                    dx /= dist2d;
                    dz /= dist2d;
                } else {
                    dx = lookX;
                    dz = lookZ;
                }

                double dot = lookX * dx + lookZ * dz;
                if (dot >= 0) { // Not behind (front or sides)
                    long lastDodgeTime = player.getPersistentData().getLong("LastUncannyDodgeTime");
                    long currentTime = player.level().getGameTime();
                    if (currentTime - lastDodgeTime >= 120) { // 120 ticks = 6 seconds
                        player.getPersistentData().putLong("LastUncannyDodgeTime", currentTime);
                        int halved = (int) Math.max(1, damage / 2);
                        String logMsg = "Невероятное уклонение: урон от " + attacker.getName().getString()
                                + " уменьшен в два раза (с " + damage + " до " + halved + ")!";
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
                        ModEvents.sendNotification(player, "spell.dndmod.uncanny_dodge", "uncanny_dodge");
                        return halved;
                    }
                }
            }
        }
        return damage;
    }


    private static void handleLivingIncomingDamageDeathSaves(LivingIncomingDamageEvent event) {
        if (event.isCanceled()) {
            return;
        }

        net.minecraft.world.entity.LivingEntity target = event.getEntity();

        // ФИКС БАГА: При гибели овцы-моба (цели Polymorph) взрыв или реверсия не происходили, моб просто умирал как обычная овца.
        // ПРИЧИНА СБОЯ: В onLivingIncomingDamageDeathSaves отсутствовал перехват урона для овец-мобов, несущих NBT polymorph.
        // РЕШЕНИЕ: Если овца-моб с тегом PolymorphedMobNbt получает фатальный урон, отменяем событие, сбрасываем концентрацию заклинателя и спавним оригинального моба с переносом остаточного урона.
        if (target instanceof net.minecraft.world.entity.animal.Sheep sheep && !sheep.level().isClientSide()) {
            var nbtData = sheep.getPersistentData();
            if (nbtData.contains("PolymorphedMobNbt")) {
                float incomingDmg = event.getAmount();
                float currentHp = sheep.getHealth();
                if (incomingDmg >= currentHp) {
                    event.setAmount(0.0f);
                    event.setCanceled(true);
                    float excessDmg = incomingDmg - currentHp;
                    if (nbtData.contains("PolymorphedCasterUuid")) {
                        try {
                            java.util.UUID casterUuid = nbtData.getUUID("PolymorphedCasterUuid");
                            ServerPlayer casterPlayer = sheep.level().getServer().getPlayerList().getPlayer(casterUuid);
                            if (casterPlayer != null) {
                                casterPlayer.getPersistentData().remove("PolymorphTarget");
                                com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(casterPlayer);
                            }
                        } catch (Exception e) {}
                    }
                    com.dndmod.dndmod.spell.PolymorphSpell.revertSheepMob(sheep, excessDmg, event.getSource());
                    return;
                }
            }
        }

        if (target instanceof ServerPlayer targetPlayer) {
            var nbtData = targetPlayer.getPersistentData();

            // ── Concentration saving throw resolution ────────────────────────────
            // PendingConSaveDmg is set by the main damage handler when a concentrating
            // player takes damage. We resolve it here at LOWEST priority so the damage
            // amount is final.
            if (nbtData.contains("PendingConSaveDmg")) {
                float dmg = nbtData.getFloat("PendingConSaveDmg");
                nbtData.remove("PendingConSaveDmg");
                if (dmg > 0f) {
                    com.dndmod.dndmod.spell.SpellRegistry.rollConcentrationSave(targetPlayer, dmg);
                }
            }

            // Фикс: Проверка и уменьшение ХП Дикого облика на приоритете LOWEST.
            // Это предотвращает баг спасбросков от смерти (сбои из-за модификации урона уязвимостями/резистами D&D)
            String activeForm = nbtData.getString("ActiveWildShape");
            if (!activeForm.isEmpty()) {
                float incomingDmg = event.getAmount();
                float currentHp = targetPlayer.getHealth();
                net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
                net.minecraft.world.entity.LivingEntity livingAttacker = attacker instanceof net.minecraft.world.entity.LivingEntity le ? le : null;

                if (incomingDmg >= currentHp) {
                    event.setAmount(0.0f);
                    event.setCanceled(true);
                    CharacterData data = CharacterCapability.getCharacterData(targetPlayer);

                    if ("slime".equals(activeForm)) {
                        int slimeStage = nbtData.getInt("SlimeStage");
                        if (slimeStage == 0) { // Big -> Medium
                            nbtData.putInt("SlimeStage", 1);
                            var maxHpAttr = targetPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                            if (maxHpAttr != null) maxHpAttr.setBaseValue(4.0);
                            targetPlayer.setHealth(4.0f);
                            nbtData.putInt("WildShapeHp", 4);
                            nbtData.putInt("WildShapeMaxHp", 4);
                            nbtData.putInt("InvulnerabilityFrames", 20); // Кадры неуязвимости при разделении

                            if (data != null) {
                                data.getAbilityScores().setBase(com.dndmod.dndmod.character.AbilityType.STRENGTH, 10);
                                data.getAbilityScores().setBase(com.dndmod.dndmod.character.AbilityType.DEXTERITY, 5);
                                data.getAbilityScores().setBase(com.dndmod.dndmod.character.AbilityType.CONSTITUTION, 12);
                                var speedAttr = targetPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                                if (speedAttr != null) speedAttr.setBaseValue(0.1 * 0.4);
                            }

                            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(targetPlayer, new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                                    targetPlayer.getId(), "slime", 4, 4, 1, 0
                            ));
                            targetPlayer.refreshDimensions();

                            for (int i = 0; i < 2; i++) {
                                net.minecraft.world.entity.monster.Slime pet = net.minecraft.world.entity.EntityType.SLIME.create(targetPlayer.level());
                                if (pet != null) {
                                    pet.setSize(2, true);
                                    pet.setPos(targetPlayer.getX() + (targetPlayer.getRandom().nextDouble() - 0.5) * 2.0, targetPlayer.getY(), targetPlayer.getZ() + (targetPlayer.getRandom().nextDouble() - 0.5) * 2.0);
                                    pet.getPersistentData().putUUID("SummonerUuid", targetPlayer.getUUID());
                                    pet.getPersistentData().putBoolean("SlimePet", true);

                                    // Очищаем стандартные цели, чтобы не атаковали хозяина, и вешаем приоритетные цели
                                    pet.targetSelector.getAvailableGoals().removeIf(g -> true);
                                    pet.targetSelector.addGoal(1, new CompanionGoals.SlimePetOwnerHurtByTargetGoal(pet));
                                    pet.targetSelector.addGoal(2, new CompanionGoals.SlimePetOwnerHurtTargetGoal(pet));
                                    pet.targetSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(pet, net.minecraft.world.entity.Mob.class, 10, true, false, targetEnt -> targetEnt instanceof net.minecraft.world.entity.monster.Enemy));

                                    if (livingAttacker != null) {
                                        pet.setTarget(livingAttacker);
                                    }
                                    targetPlayer.level().addFreshEntity(pet);
                                }
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("ХП большого слизня исчерпано! Друид разделяется на среднего слизня и призывает 2 средних слизней-питомцев.", targetPlayer);
                            return;
                        } else if (slimeStage == 1) { // Medium -> Small
                            nbtData.putInt("SlimeStage", 2);
                            var maxHpAttr = targetPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                            if (maxHpAttr != null) maxHpAttr.setBaseValue(1.0);
                            targetPlayer.setHealth(1.0f);
                            nbtData.putInt("WildShapeHp", 1);
                            nbtData.putInt("WildShapeMaxHp", 1);
                            nbtData.putInt("InvulnerabilityFrames", 20); // Кадры неуязвимости при разделении

                            if (data != null) {
                                data.getAbilityScores().setBase(com.dndmod.dndmod.character.AbilityType.STRENGTH, 6);
                                data.getAbilityScores().setBase(com.dndmod.dndmod.character.AbilityType.DEXTERITY, 8);
                                data.getAbilityScores().setBase(com.dndmod.dndmod.character.AbilityType.CONSTITUTION, 8);
                                var speedAttr = targetPlayer.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                                if (speedAttr != null) speedAttr.setBaseValue(0.1 * 0.4);
                            }

                            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(targetPlayer, new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                                    targetPlayer.getId(), "slime", 1, 1, 2, 0
                            ));
                            targetPlayer.refreshDimensions();

                            for (int i = 0; i < 3; i++) {
                                net.minecraft.world.entity.monster.Slime pet = net.minecraft.world.entity.EntityType.SLIME.create(targetPlayer.level());
                                if (pet != null) {
                                    pet.setSize(1, true);
                                    pet.setPos(targetPlayer.getX() + (targetPlayer.getRandom().nextDouble() - 0.5) * 2.0, targetPlayer.getY(), targetPlayer.getZ() + (targetPlayer.getRandom().nextDouble() - 0.5) * 2.0);
                                    pet.getPersistentData().putUUID("SummonerUuid", targetPlayer.getUUID());
                                    pet.getPersistentData().putBoolean("SlimePet", true);

                                    // Очищаем стандартные цели, чтобы не атаковали хозяина, и вешаем приоритетные цели
                                    pet.targetSelector.getAvailableGoals().removeIf(g -> true);
                                    pet.targetSelector.addGoal(1, new CompanionGoals.SlimePetOwnerHurtByTargetGoal(pet));
                                    pet.targetSelector.addGoal(2, new CompanionGoals.SlimePetOwnerHurtTargetGoal(pet));
                                    pet.targetSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(pet, net.minecraft.world.entity.Mob.class, 10, true, false, targetEnt -> targetEnt instanceof net.minecraft.world.entity.monster.Enemy));

                                    if (livingAttacker != null) {
                                        pet.setTarget(livingAttacker);
                                    }
                                    targetPlayer.level().addFreshEntity(pet);
                                }
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync("ХП среднего слизня исчерпано! Друид разделяется на маленького слизня и призывает 3 маленьких слизней-питомцев.", targetPlayer);
                            return;
                        }
                    }

                    float excessDmg = incomingDmg - currentHp;
                    // ФИКС БАГА: При гибели овцы-игрока концентрация заклинателя не сбрасывалась.
                    // ПРИЧИНА СБОЯ: В коде урона Дикого облика овца обрабатывалась как обычный облик друида, без прекращения концентрации на Превращении.
                    // РЕШЕНИЕ: Если активная форма — "sheep", находим заклинателя по PolymorphCaster, прекращаем его концентрацию (что возвращает игрока в человеческий облик) и наносим остаточный урон.
                    if ("sheep".equals(activeForm)) {
                        event.setAmount(0.0f);
                        event.setCanceled(true);
                        if (nbtData.contains("PolymorphCaster")) {
                            try {
                                java.util.UUID casterUuid = nbtData.getUUID("PolymorphCaster");
                                ServerPlayer casterPlayer = targetPlayer.serverLevel().getServer().getPlayerList().getPlayer(casterUuid);
                                if (casterPlayer != null) {
                                    com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(casterPlayer);
                                } else {
                                    WildShapeManager.revertWildShape(targetPlayer, data);
                                    nbtData.remove("PolymorphCaster");
                                }
                            } catch (Exception e) {
                                WildShapeManager.revertWildShape(targetPlayer, data);
                            }
                        } else {
                            WildShapeManager.revertWildShape(targetPlayer, data);
                        }
                        if (excessDmg > 0.0f) {
                            targetPlayer.hurt(event.getSource(), excessDmg);
                        }
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync("ХП формы овцы исчерпано! Заклинание Превращение завершено, остаточный урон (" + (int)excessDmg + ") нанесён игроку.", targetPlayer);
                        return;
                    }

                    WildShapeManager.revertWildShape(targetPlayer, data);
                    if (excessDmg > 0.0f) {
                        targetPlayer.hurt(event.getSource(), excessDmg);
                    }
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("ХП дикого облика исчерпано! Остаточный урон (" + (int)excessDmg + ") нанесён Друиду.", targetPlayer);
                    return;
                } else {
                    int breezeJumpStatus = nbtData.getInt("BreezeJumpStatus");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(targetPlayer, new com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket(
                            targetPlayer.getId(),
                            activeForm,
                            (int)(currentHp - incomingDmg),
                            nbtData.getInt("WildShapeMaxHp"),
                            nbtData.getInt("SlimeStage"),
                            breezeJumpStatus
                    ));
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Урон (" + (int)incomingDmg + ") поглощён диким обликом. Остаток ХП облика: " + (int)(currentHp - incomingDmg), targetPlayer);
                }
            }

            if (nbtData.getBoolean("IsBeingKilledByDeathSaves")) {
                return;
            }

            if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.LAVA) ||
                    event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
                return;
            }

            if (nbtData.getBoolean("IsInDeathSaves")) {
                event.setCanceled(true);
                return;
            }

            if (nbtData.getInt("JustSavedFromDeath") > 0) {
                event.setCanceled(true);
                return;
            }

            if (event.getAmount() >= targetPlayer.getHealth() + targetPlayer.getAbsorptionAmount()) {
                long dwExpiry = nbtData.getLong("DeathWardExpiry");
                if (dwExpiry > targetPlayer.level().getGameTime()) {
                    nbtData.remove("DeathWardExpiry");
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(targetPlayer, "DeathWardTicks", 0);
                    targetPlayer.setHealth(1.0F);
                    targetPlayer.getPersistentData().putInt("InvulnerabilityFrames", 20);
                    targetPlayer.getPersistentData().putInt("JustSavedFromDeath", 20);

                    targetPlayer.level().playSound(null, targetPlayer.getX(), targetPlayer.getY(),
                            targetPlayer.getZ(),
                            net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            1.0F, 1.2F);
                    targetPlayer.level().playSound(null, targetPlayer.getX(), targetPlayer.getY(),
                            targetPlayer.getZ(),
                            net.minecraft.sounds.SoundEvents.TOTEM_USE,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            0.8F, 1.0F);

                    com.dndmod.dndmod.combat.CombatLogManager
                            .logAndSync("Spell [Death Ward]: Заклинание спасло от смерти "
                                    + targetPlayer.getName().getString() + "!", targetPlayer);
                    event.setCanceled(true);
                    return;
                }

                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                boolean willTriggerRelentless = false;
                if (targetData != null && targetData.isCharacterCreated() && targetData
                        .getCharacterSubrace() == com.dndmod.dndmod.character.CharacterSubrace.HALF_ORC_DEFAULT) {
                    if (!targetData.isRelentlessEnduranceUsed()) {
                        willTriggerRelentless = true;
                    }
                }

                if (willTriggerRelentless) {
                    targetData.setRelentlessEnduranceUsed(true);
                    targetPlayer.setHealth(1.0F);
                    targetPlayer.getPersistentData().putInt("InvulnerabilityFrames", 20);
                    targetPlayer.getPersistentData().putInt("JustSavedFromDeath", 20);

                    targetPlayer.level().playSound(null, targetPlayer.getX(), targetPlayer.getY(),
                            targetPlayer.getZ(),
                            net.minecraft.sounds.SoundEvents.TOTEM_USE,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            0.8F, 1.0F);

                    PacketDistributor.sendToPlayer(targetPlayer, SyncCharacterPacket.from(targetData));
                    event.setCanceled(true);
                } else {
                    targetPlayer.setHealth(1.0F);
                    var data = targetPlayer.getPersistentData();
                    data.putBoolean("IsInDeathSaves", true);
                    data.putIntArray("DeathSaveRolls", new int[0]);
                    data.putInt("DeathSaveSuccesses", 0);
                    data.putInt("DeathSaveFailures", 0);
                    data.putInt("DeathSaveTimer", 0);
                    data.putInt("DeathSavesResolutionDelay", -1);

                    var mobs = targetPlayer.level().getEntitiesOfClass(
                            net.minecraft.world.entity.Mob.class,
                            targetPlayer.getBoundingBox().inflate(48.0));
                    for (net.minecraft.world.entity.Mob mob : mobs) {
                        if (mob.getTarget() == targetPlayer || mob.getLastHurtByMob() == targetPlayer) {
                            EntityAiEventHandler.resetMobAggression(mob);
                        } else {
                            try {
                                if (mob.getBrain().hasMemoryValue(
                                        net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET)) {
                                    var targetEntity = mob.getBrain()
                                            .getMemory(
                                                    net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET)
                                            .orElse(null);
                                    if (targetEntity == targetPlayer) {
                                        EntityAiEventHandler.resetMobAggression(mob);
                                    }
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    }

                    targetPlayer.removeEffect(net.minecraft.world.effect.MobEffects.REGENERATION);

                    targetPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 72000, 255, false, false, false));
                    targetPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN, 72000, 255, false, false, false));

                    PacketDistributor.sendToPlayer(targetPlayer,
                            new com.dndmod.dndmod.network.packet.DeathSavePacket(true, new int[0], 0, 0));

                    event.setCanceled(true);
                }
            }
        }
    }


    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer deadPlayer) {
            int activeLayout = HotbarLayoutManager.getActiveLayout(deadPlayer);
            if (activeLayout == 1 || activeLayout == 2) {
                HotbarLayoutManager.saveLayoutSelectedSlot(deadPlayer, activeLayout);
                HotbarLayoutManager.saveLayout(deadPlayer, activeLayout);

                for (int i = 0; i < 9; i++) {
                    deadPlayer.getInventory().items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
                }

                net.minecraft.nbt.CompoundTag tag = HotbarLayoutManager.getPersistedData(deadPlayer);
                String key = HotbarLayoutManager.getLayoutKey(0);
                if (tag.contains(key, 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                    for (int i = 0; i < list.size(); i++) {
                        net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack
                                .parseOptional(deadPlayer.registryAccess(), cTag);
                        if (!stack.isEmpty()) {
                            deadPlayer.drop(stack, true, false);
                        }
                    }
                }
            }

            net.minecraft.nbt.CompoundTag tag = HotbarLayoutManager.getPersistedData(deadPlayer);
            tag.remove(HotbarLayoutManager.getLayoutKey(0));
            tag.remove(HotbarLayoutManager.getSelectedSlotKey(0));
            HotbarLayoutManager.setActiveLayout(deadPlayer, 0);

            // ── Player death breaks concentration ────────────────────────────────
            // D&D 5e rule: concentration ends immediately when the caster dies.
            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(deadPlayer);
            MinigameEventHandler.ACTIVE_LOCKPICKS.remove(deadPlayer.getUUID());
            MinigameEventHandler.ACTIVE_FORTUNE_ROLLS.remove(deadPlayer.getUUID());
        }

        // ── Hunter's Mark: marked target died → grant free recast ────────────────
        // If the dead entity's UUID matches someone's HuntersMarkTarget, that player
        // keeps concentration but can re-mark for free.
        com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onEntityDeath(event.getEntity());
        if (event.getSource().getEntity() instanceof ServerPlayer customKiller) {
            com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.onEntityKilled(customKiller, event.getEntity());
        }

        String deadUuid = event.getEntity().getStringUUID();
        if (event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            for (net.minecraft.world.entity.player.Player nearby : serverLevel.players()) {
                if (nearby instanceof ServerPlayer sp) {
                    String marked = sp.getPersistentData().getString("HuntersMarkTarget");
                    if (deadUuid.equals(marked)) {
                        com.dndmod.dndmod.spell.SpellRegistry.huntersMarkTargetDied(sp);
                    }
                }
            }
        }
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.warden.Warden) {
            // ФИКС БАГА: Уровни предупреждения (warningLevel) от крикунов сохранялись даже после убийства Вардена.
            // ПРИЧИНА СБОЯ: В ванили уровни предупреждения спадают только по таймауту времени, даже если Варден побежден.
            // РЕШЕНИЕ: Принудительно сбрасываем WardenSpawnTracker для всех игроков на сервере при смерти Вардена.
            if (event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                for (net.minecraft.world.entity.player.Player p : serverLevel.players()) {
                    if (p instanceof ServerPlayer sp) {
                        sp.getWardenSpawnTracker().ifPresent(net.minecraft.world.entity.monster.warden.WardenSpawnTracker::reset);
                    }
                }
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.monster.Evoker evoker) {
            if (!evoker.level().isClientSide()) {
                var vexes = evoker.level().getEntitiesOfClass(
                        net.minecraft.world.entity.monster.Vex.class,
                        evoker.getBoundingBox().inflate(128.0),
                        vex -> vex.getOwner() == evoker);
                for (net.minecraft.world.entity.monster.Vex vex : vexes) {
                    vex.discard();
                }
            }
        }

        if (!(event.getSource().getEntity() instanceof ServerPlayer player))
            return;

        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data != null && data.isCharacterCreated()) {
            if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DARK_ONES_BLESSING)) {
                if (event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy
                        || event.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                        || event.getEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
                    int chaMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CHARISMA);
                    int warlockLevel = data.getLevel();
                    int tempHp = Math.max(1, chaMod + warlockLevel);

                    player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.ABSORPTION,
                            net.minecraft.world.effect.MobEffectInstance.INFINITE_DURATION,
                            0,
                            false,
                            false,
                            true));
                    com.dndmod.dndmod.character.TempHpManager.addTempHp(player, (float) tempHp);
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                            "Благословение Темнейшего: Получено " + tempHp + " временных ОЗ за убийство врага.",
                            player);
                }
            }

            // ── Grim Harvest (Мрачная жатва) ────────────────────────────────────
            if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.GRIM_HARVEST)) {
                net.minecraft.world.entity.LivingEntity deadEntity = event.getEntity();
                
                boolean isConstruct = deadEntity instanceof net.minecraft.world.entity.animal.IronGolem 
                                   || deadEntity instanceof net.minecraft.world.entity.animal.SnowGolem;
                boolean isUndead = deadEntity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD);
                
                if (!isConstruct && !isUndead) {
                    var nbt = deadEntity.getPersistentData();
                    if (nbt.hasUUID("LastSpellDamageCaster") && nbt.getUUID("LastSpellDamageCaster").equals(player.getUUID())) {
                        int spellLevel = nbt.getInt("LastSpellDamageLevel");
                        String school = nbt.getString("LastSpellDamageSchool");
                        
                        if (spellLevel >= 1) {
                            int multiplier = "NECROMANCY".equalsIgnoreCase(school) ? 3 : 2;
                            int healAmount = spellLevel * multiplier;
                            
                            player.heal((float) healAmount);
                            
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                                    "Мрачная жатва: Восстановлено " + healAmount + " ОЗ за убийство заклинанием " + spellLevel + "-го уровня (" + school + ").",
                                    player);
                            
                            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                                    net.minecraft.sounds.SoundEvents.PHANTOM_BITE, net.minecraft.sounds.SoundSource.PLAYERS,
                                    0.8f, 1.5f);
                            if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SCULK_SOUL,
                                        deadEntity.getX(), deadEntity.getY() + 0.5, deadEntity.getZ(),
                                        10, 0.3, 0.3, 0.3, 0.05);
                            }
                        }
                    }
                }
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.npc.Villager villager) {
            WorldInteractionHandler.applyVillagerReputationPenalty(villager, player, true);
        }

        int xpReward = MobDangerRating.calculateXpReward(event.getEntity());
        if (xpReward <= 0)
            return;

        int cr = MobDangerRating.getCR(event.getEntity());
        double multiplier = 1.0;

        String mobTypeId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(event.getEntity().getType()).toString();
        net.minecraft.nbt.CompoundTag tag = HotbarLayoutManager.getPersistedData(player);
        net.minecraft.nbt.CompoundTag killsTag = tag.getCompound("DndMobKills");
        if (!tag.contains("DndMobKills", 10)) {
            tag.put("DndMobKills", killsTag);
        }
        int kills = killsTag.getInt(mobTypeId);
        killsTag.putInt(mobTypeId, kills + 1);

        if (kills == 0) {
            // First kill!
            if (cr >= 1 && cr <= 5) {
                multiplier = 2.0;
            } else if (cr > 5) {
                multiplier = 1.5;
            }
        } else if (kills >= 9) { // 10th kill or more
            multiplier = 0.5;
        }

        int finalXp = (int) Math.round(xpReward * multiplier);
        if (finalXp <= 0)
            return;

        data.addXp(finalXp);

        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
    }


    private static void handleAttackEntity(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player != null && player.getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (player != null && player.getPersistentData().getBoolean("IsControllingClone")) {
            event.setCanceled(true);
            return;
        }
        if (!player.level().isClientSide()) {
            // ФИКС: Сохраняем состояние невидимости перед тем, как она спадет от атаки,
            // чтобы расчет броска атаки в onLivingIncomingDamage дал преимущество.
            if (player.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)) {
                player.getPersistentData().putBoolean("WasInvisibleBeforeAttack", true);
            }
            com.dndmod.dndmod.spell.SpellRegistry.breakInvisibilityForTarget(player);
        }
        net.minecraft.world.entity.Entity target = event.getTarget();

        // СИСТЕМА СТЕЛСА: попытка атаки раскрывает позицию игрока мобу, даже если тот вне FOV/LoS.
        // ФИКС БАГА: удар в спину не осведомлённого моба не делал его агрессивным.
        // ПРИЧИНА СБОЯ: FOV-фильтр в onLivingChangeTarget не учитывал сам факт атаки как раскрытие.
        if (!player.level().isClientSide()
                && target instanceof net.minecraft.world.entity.Mob attackedMob
                && com.dndmod.dndmod.ai.MobCategoryHelper.isHostileOrNeutral(attackedMob)
                && attackedMob.getTarget() != player) {
            // Атака из скрытности (моб не видит игрока) даёт преимущество на бросок атаки.
            if (!com.dndmod.dndmod.ai.MobStealthManager.isInFOV(attackedMob, player)
                    && !com.dndmod.dndmod.ai.MobStealthManager.isForceKnowing(attackedMob, player)) {
                player.getPersistentData().putBoolean("WasUnseenBeforeAttack", true);
            }
            com.dndmod.dndmod.ai.MobStealthManager.revealToAttacker(attackedMob, player);
        }

        if (target instanceof net.minecraft.world.entity.projectile.LargeFireball
                && player instanceof ServerPlayer serverPlayer) {
            if (player.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY)) {
                var effect = player.getEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                if (effect == null || effect.getAmplifier() < 1) {
                    player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
                }
            }
            CharacterData data = CharacterCapability.getCharacterData(serverPlayer);
            if (data.isCharacterCreated()) {
                com.dndmod.dndmod.weapon.D20RollResult rollResult = WeaponManager.rollD20(
                        serverPlayer,
                        com.dndmod.dndmod.weapon.RollType.NORMAL,
                        data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);
                int roll = rollResult.getFinalRoll();
                int strMod = data.getAbilityModifier(AbilityType.STRENGTH);
                int total = roll + strMod;
                int dc = 18;
                boolean success = rollResult.isCritSuccess() || (!rollResult.isCritFailure() && total >= dc);

                String rollDisplay = rollResult.getFormattedRolls();
                if (rollResult.isCritSuccess())
                    rollDisplay += " (Критический успех!)";
                else if (rollResult.isCritFailure())
                    rollDisplay += " (Критический провал!)";

                String resultStr = success ? "Success (Fireball Reflected)" : "Failed (Fireball NOT Reflected)";
                if (rollResult.isCritSuccess())
                    resultStr = "Success (Fireball Reflected) [Critical Success]";
                else if (rollResult.isCritFailure())
                    resultStr = "Failed (Fireball NOT Reflected) [Critical Failure]";

                StringBuilder sb = new StringBuilder();
                sb.append("Ghast Fireball Reflection Attempt\n");
                sb.append("Strength Check: ").append(rollDisplay).append(" + ").append(strMod).append(" (Str) = ")
                        .append(total).append(" vs DC ").append(dc)
                        .append("\n");
                sb.append("Result: ").append(resultStr);

                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sb.toString(), serverPlayer);

                if (!success) {
                    event.setCanceled(true);
                }
            }
        }
    }


    private static void handleEffectApplicable(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        var targetEntity = event.getEntity();
        if (targetEntity != null && targetEntity.getPersistentData().contains("FreedomOfMovementExpiry")) {
            long expiry = targetEntity.getPersistentData().getLong("FreedomOfMovementExpiry");
            if (targetEntity.level().getGameTime() < expiry) {
                var effect = event.getEffectInstance().getEffect();
                if (effect.value() == com.dndmod.dndmod.effect.ModEffects.PARALYZED.get()
                        || effect.is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)) {
                    event.setResult(
                            net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                    return;
                }
            }
        }
        net.minecraft.world.entity.Entity effectSource = event.getEffectSource();
        net.minecraft.world.entity.Entity attacker = null;
        if (effectSource instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) {
            attacker = arrow.getOwner();
        } else if (effectSource instanceof net.minecraft.world.entity.projectile.ThrownPotion potion) {
            attacker = potion.getOwner();
        } else {
            attacker = effectSource;
        }

        if (targetEntity instanceof net.minecraft.world.entity.monster.Drowned) {
            var effect = event.getEffectInstance().getEffect();
            if (effect.is(net.minecraft.world.effect.MobEffects.WITHER)
                    || effect.is(net.minecraft.world.effect.MobEffects.POISON)) {
                event.setResult(
                        net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                return;
            }
        }

        if (targetEntity instanceof ServerPlayer player) {
            CharacterData paladinData = CharacterCapability.getCharacterData(player);
            if (paladinData != null && paladinData.isCharacterCreated()
                    && paladinData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DIVINE_HEALTH)) {
                var effect = event.getEffectInstance().getEffect();
                if (effect.is(net.minecraft.world.effect.MobEffects.WITHER)) {
                    event.setResult(
                            net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                    return;
                }
            }

            if (player.getPersistentData().contains("PufferfishSaveSucceededTicks")) {
                var effect = event.getEffectInstance().getEffect();
                if (effect.is(net.minecraft.world.effect.MobEffects.POISON)) {
                    event.setResult(
                            net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                    player.getPersistentData().remove("PufferfishSaveSucceededTicks");
                    return;
                }
            }
        }

        // Handle Witch Healing Potion (applies to any LivingEntity)
        if (attacker instanceof net.minecraft.world.entity.monster.Witch
                || targetEntity instanceof net.minecraft.world.entity.monster.Witch) {
            var effect = event.getEffectInstance().getEffect();
            if (effect.is(net.minecraft.world.effect.MobEffects.REGENERATION)
                    || effect.is(net.minecraft.world.effect.MobEffects.HEAL)) {
                targetEntity.getPersistentData().putInt("WitchHealPotionTicks", 600);
            }
        }

        if (targetEntity instanceof ServerPlayer player) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data.isCharacterCreated()) {
                boolean isSlowness = event.getEffectInstance().getEffect()
                        .is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                if (isSlowness) {
                    player.getPersistentData().putBoolean("CheckingSlownessSavingThrow", true);
                }
                try {
                    // Elder Guardian fatigue
                    if (event.getEffectInstance().getEffect().is(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN)) {
                        if (player.getPersistentData().getBoolean("CheckingElderGuardianFatigue")
                                || player.getPersistentData().getBoolean("IsInDeathSaves")) {
                            return;
                        }
                        player.getPersistentData().putBoolean("CheckingElderGuardianFatigue", true);
                        try {
                            int dc = 19;
                            com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                    player, AbilityType.WISDOM, DamageType.FORCE, false, dc);
                            int saveRoll = saveRollResult.getFinalRoll();
                            int wisMod = data.getAbilityModifier(AbilityType.WISDOM);
                            boolean wisProf = data.hasProficiency(Skill.WISDOM_SAVE);
                            int saveProfBonus = wisProf ? data.getProficiencyBonus() : 0;
                            int saveValue = saveRoll + wisMod + saveProfBonus;
                            boolean saveSucceeded = saveRollResult.isCritSuccess()
                                    || (!saveRollResult.isCritFailure() && saveValue >= dc);
                            com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue,
                                    saveSucceeded);

                            String saveRollDisplay = saveRollResult.getFormattedRolls();
                            if (saveRollResult.isCritSuccess())
                                saveRollDisplay += " (Критический успех!)";
                            else if (saveRollResult.isCritFailure())
                                saveRollDisplay += " (Критический провал!)";

                            String saveResultStr = saveSucceeded ? "Success (No effect)"
                                    : "Failed (Fatigue & Piercing Vulnerability)";
                            if (saveRollResult.isCritSuccess())
                                saveResultStr = "Success (No effect) [Critical Success]";
                            else if (saveRollResult.isCritFailure())
                                saveResultStr = "Failed (Fatigue & Piercing Vulnerability) [Critical Failure]";

                            StringBuilder sbSave = new StringBuilder();
                            sbSave.append("Elder Guardian Ghost Screamer\n");
                            sbSave.append("Wisdom Saving Throw: ").append(saveRollDisplay).append(" + ").append(wisMod)
                                    .append(" (Wis)");
                            if (wisProf) {
                                sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                            }
                            sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                            sbSave.append("Result: ").append(saveResultStr);

                            if (saveSucceeded) {
                                event.setResult(
                                        net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                            }

                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                            if (!saveSucceeded) {
                                // ФИКС БАГА: Уязвимость к колющему урону (ElderGuardianFatigueTicks) накладывалась при успешном спасброске, а при провале — нет. Также отсутствовал эффект испуга.
                                // ПРИЧИНА СБОЯ: В старой логике вызов setStatusTick был ошибочно помещен в блок if (saveSucceeded).
                                // РЕШЕНИЕ: Переносим установку ElderGuardianFatigueTicks в блок провала спасброска (!saveSucceeded) и добавляем наложение эффекта CONFUSION (испуга) на 6 секунд.
                                int duration = event.getEffectInstance().getDuration();
                                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(player,
                                        "ElderGuardianFatigueTicks", duration);
                                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                        net.minecraft.world.effect.MobEffects.CONFUSION,
                                        120, // 6 секунд
                                        0
                                ));

                                ModEvents.sendNotification(player, "notification.dndmod.elder_guardian_ghost_screamer", "");
                            }
                        } finally {
                            player.getPersistentData().remove("CheckingElderGuardianFatigue");
                        }
                    }

                    // Stray Slowness Arrow
                    if (attacker instanceof net.minecraft.world.entity.monster.Stray && event.getEffectInstance()
                            .getEffect().is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)) {
                        int dc = 12;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                player, AbilityType.CONSTITUTION, DamageType.COLD, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = data.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = data.hasProficiency(Skill.CONSTITUTION_SAVE);
                        int saveProfBonus = conProf ? data.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + conMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Slowness)" : "Failed (Slowness Applied)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Slowness) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Slowness Applied) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Stray Slowness Arrow\n");
                        sbSave.append("Constitution Saving Throw: ").append(saveRollDisplay).append(" + ")
                                .append(conMod).append(" (Con)");
                        if (conProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (saveSucceeded) {
                            event.setResult(
                                    net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                        }

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                        if (!saveSucceeded) {
                            ModEvents.sendNotification(player, "notification.dndmod.stray_slowness_arrow", "");
                        }
                    }

                    // Husk Hunger Touch
                    if (attacker instanceof net.minecraft.world.entity.monster.Husk
                            && event.getEffectInstance().getEffect().is(net.minecraft.world.effect.MobEffects.HUNGER)) {
                        int dc = 10;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                player, AbilityType.WISDOM, DamageType.NECROTIC, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int wisMod = data.getAbilityModifier(AbilityType.WISDOM);
                        boolean wisProf = data.hasProficiency(Skill.WISDOM_SAVE);
                        int saveProfBonus = wisProf ? data.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + wisMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Hunger)" : "Failed (Hunger Applied)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Hunger) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Hunger Applied) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Husk Hunger Touch\n");
                        sbSave.append("Wisdom Saving Throw: ").append(saveRollDisplay).append(" + ").append(wisMod)
                                .append(" (Wis)");
                        if (wisProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (saveSucceeded) {
                            event.setResult(
                                    net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                        }

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                        if (!saveSucceeded) {
                            ModEvents.sendNotification(player, "notification.dndmod.husk_hunger_touch", "");
                        }
                    }

                    // Witch Poison Potion
                    if (attacker instanceof net.minecraft.world.entity.monster.Witch
                            && event.getEffectInstance().getEffect().is(net.minecraft.world.effect.MobEffects.POISON)) {
                        int dc = 14;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                player, AbilityType.CONSTITUTION, DamageType.POISON, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int conMod = data.getAbilityModifier(AbilityType.CONSTITUTION);
                        boolean conProf = data.hasProficiency(Skill.CONSTITUTION_SAVE);
                        int saveProfBonus = conProf ? data.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + conMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Poison)" : "Failed (Poison Applied)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Poison) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Poison Applied) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Witch Splash Potion of Poison\n");
                        sbSave.append("Constitution Saving Throw: ").append(saveRollDisplay).append(" + ")
                                .append(conMod).append(" (Con)");
                        if (conProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (saveSucceeded) {
                            event.setResult(
                                    net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                        }

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                        if (!saveSucceeded) {
                            ModEvents.sendNotification(player, "notification.dndmod.witch_splash_potion_of_poison", "");
                        }
                    }

                    // Witch Slowness Potion
                    if (attacker instanceof net.minecraft.world.entity.monster.Witch && event.getEffectInstance()
                            .getEffect().is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)) {
                        int dc = 14;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                player, AbilityType.DEXTERITY, DamageType.COLD, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int dexMod = data.getAbilityModifier(AbilityType.DEXTERITY);
                        boolean dexProf = data.hasProficiency(Skill.DEXTERITY_SAVE);
                        int saveProfBonus = dexProf ? data.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + dexMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Slowness)" : "Failed (Slowness Applied)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Slowness) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Slowness Applied) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Witch Splash Potion of Slowness\n");
                        sbSave.append("Dexterity Saving Throw: ").append(saveRollDisplay).append(" + ").append(dexMod)
                                .append(" (Dex)");
                        if (dexProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (saveSucceeded) {
                            event.setResult(
                                    net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                        }

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                        if (!saveSucceeded) {
                            ModEvents.sendNotification(player, "notification.dndmod.witch_splash_potion_of_slowness", "");
                        }
                    }

                    // Witch Weakness Potion
                    if (attacker instanceof net.minecraft.world.entity.monster.Witch && event.getEffectInstance()
                            .getEffect().is(net.minecraft.world.effect.MobEffects.WEAKNESS)) {
                        int dc = 14;
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                player, AbilityType.WISDOM, DamageType.NECROTIC, false, dc);
                        int saveRoll = saveRollResult.getFinalRoll();
                        int wisMod = data.getAbilityModifier(AbilityType.WISDOM);
                        boolean wisProf = data.hasProficiency(Skill.WISDOM_SAVE);
                        int saveProfBonus = wisProf ? data.getProficiencyBonus() : 0;
                        int saveValue = saveRoll + wisMod + saveProfBonus;
                        boolean saveSucceeded = saveRollResult.isCritSuccess()
                                || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        com.dndmod.dndmod.weapon.WeaponManager.syncSavingThrow(player, saveRollResult, saveValue,
                                saveSucceeded);

                        String saveRollDisplay = saveRollResult.getFormattedRolls();
                        if (saveRollResult.isCritSuccess())
                            saveRollDisplay += " (Критический успех!)";
                        else if (saveRollResult.isCritFailure())
                            saveRollDisplay += " (Критический провал!)";

                        String saveResultStr = saveSucceeded ? "Success (No Weakness)" : "Failed (Weakness Applied)";
                        if (saveRollResult.isCritSuccess())
                            saveResultStr = "Success (No Weakness) [Critical Success]";
                        else if (saveRollResult.isCritFailure())
                            saveResultStr = "Failed (Weakness Applied) [Critical Failure]";

                        StringBuilder sbSave = new StringBuilder();
                        sbSave.append("Witch Splash Potion of Weakness\n");
                        sbSave.append("Wisdom Saving Throw: ").append(saveRollDisplay).append(" + ").append(wisMod)
                                .append(" (Wis)");
                        if (wisProf) {
                            sbSave.append(" + ").append(saveProfBonus).append(" (Prof)");
                        }
                        sbSave.append(" = ").append(saveValue).append(" vs DC ").append(dc).append("\n");
                        sbSave.append("Result: ").append(saveResultStr);

                        if (saveSucceeded) {
                            event.setResult(
                                    net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                        }

                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(sbSave.toString(), player);
                        if (!saveSucceeded) {
                            ModEvents.sendNotification(player, "notification.dndmod.witch_splash_potion_of_weakness", "");
                        }
                    }
                } finally {
                    if (isSlowness) {
                        player.getPersistentData().remove("CheckingSlownessSavingThrow");
                    }
                }
            }
        }
    }


    private static void handlePlayerAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player != null && player.getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (player.getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
            return;
        }

        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        if (!activeShape.isEmpty()) {
            ItemStack main = player.getMainHandItem();
            if (!main.isEmpty() && !main.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get()) && !main.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
                event.setCanceled(true);
                return;
            }
            if (player instanceof ServerPlayer sp) {
                EntityAiEventHandler.handleWildShapeLmbAttack(sp, event.getTarget());
                event.setCanceled(true);
                return;
            }
        }

        if (event.getTarget() instanceof net.minecraft.world.entity.raid.Raider) {
            player.getPersistentData().putLong("LastRaiderAttackTime", player.level().getGameTime());
        }

        ItemStack weapon = getActualCombatWeapon(player, player.getMainHandItem());
        if (!weapon.is(net.minecraft.world.item.Items.BOW) && !weapon.is(net.minecraft.world.item.Items.CROSSBOW)) {
            int layout1Cd = player.getPersistentData().getInt("DndLayout1Cooldown");
            if (layout1Cd > 0 && !player.getPersistentData().getBoolean("JustAttackedSlowdown") && !player.getPersistentData().getBoolean("BypassAttackCooldown")) {
                event.setCanceled(true);
                return;
            }
        }
        if (!com.dndmod.dndmod.weapon.WeaponManager.isTwoHandedValid(player, weapon)) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer sp) {
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.0f);
                String logEntry = "Для использования этого оружия левая рука должна быть свободна.";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, sp);
            }
        }
    }


    @SubscribeEvent
    public static void onMobEffectAdded(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Added event) {
        if (!event.getEntity().level().isClientSide() && event.getEffectInstance() != null) {
            if (event.getEntity() instanceof ServerPlayer sp) {
                var val = event.getEffectInstance().getEffect().value();
                if (val == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE.value()
                        || val == net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE.value()) {
                    ModEvents.unlockResistsTutorial(sp, true, false, false);
                }
            }
            if (event.getEffectInstance().getEffect().value() == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE
                    .value()) {
                net.minecraft.nbt.CompoundTag data = event.getEntity().getPersistentData();
                String type = "";
                if (!data.contains("ResistanceEffectType")) {
                    int roll = event.getEntity().getRandom().nextInt(3);
                    type = roll == 0 ? "slashing" : (roll == 1 ? "bludgeoning" : "piercing");
                    data.putString("ResistanceEffectType", type);
                } else {
                    type = data.getString("ResistanceEffectType");
                }
                if (event.getEntity() instanceof ServerPlayer sp) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                            new com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket(type));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectRemove(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Remove event) {
        if (!event.getEntity().level().isClientSide() && event.getEffect() != null
                && event.getEffect().value() == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE.value()) {
            event.getEntity().getPersistentData().remove("ResistanceEffectType");
            if (event.getEntity() instanceof ServerPlayer sp) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket(""));
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectExpired(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Expired event) {
        if (!event.getEntity().level().isClientSide() && event.getEffectInstance() != null && event.getEffectInstance()
                .getEffect().value() == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE.value()) {
            event.getEntity().getPersistentData().remove("ResistanceEffectType");
            if (event.getEntity() instanceof ServerPlayer sp) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncResistanceEffectTypePacket(""));
            }
        }
    }


    @SubscribeEvent
    public static void onLivingFall(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        if (event.getEntity().getPersistentData().contains("JumpSpellTicks")) {
            event.setDistance(Math.max(0.0f, event.getDistance() - 9.0f));
        }
        if (event.getEntity() instanceof Player player) {
            String activeShape = player.getPersistentData().getString("ActiveWildShape");
            if (!activeShape.isEmpty()) {
                com.dndmod.dndmod.spell.WildShapeFormRegistry.FormInfo form = com.dndmod.dndmod.spell.WildShapeFormRegistry.getForm(activeShape);
                if (form != null && form.hasFallImmunity()) {
                    event.setCanceled(true);
                }
                if ("slime".equals(activeShape)) {
                    // Фикс: увеличиваем безопасную зону падения до 5 блоков (стандартная 3 блока + 2)
                    event.setDistance(Math.max(0.0f, event.getDistance() - 2.0f));
                }
            }
        }

        // СИСТЕМА ШУМА: приземление раскрывает позицию игрока мобам вне FOV в радиусе слышимости.
        if (event.getEntity() instanceof ServerPlayer landingPlayer && !landingPlayer.level().isClientSide()) {
            NoiseManager.onPlayerLanding(landingPlayer, event.getDistance(), event.isCanceled());
        }
    }


    @SubscribeEvent
    public static void onLivingHeal(net.neoforged.neoforge.event.entity.living.LivingHealEvent event) {
        // ФИКС БАГА: Эффект Леденящего прикосновения должен блокировать любое лечение цели.
        // ПРИЧИНА БАГА: Без отмены события LivingHealEvent цель могла восстанавливать здоровье обычным образом.
        // РЕШЕНИЕ: Если на цель наложен тег ChillTouchNoHealTicks > 0, отменяем событие восстановления здоровья.
        if (event.getEntity() != null && event.getEntity().getPersistentData().getInt("ChillTouchNoHealTicks") > 0) {
            event.setCanceled(true);
            event.setAmount(0.0F);
            return;
        }

        if (event.getEntity() instanceof ServerPlayer player) {
            var nbt = player.getPersistentData();
            if (nbt.getBoolean("IsInDeathSaves")) {
                boolean isPotionOrRegen = player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)
                        || event.getAmount() > 1.0F;
                if (isPotionOrRegen) {
                    nbt.putBoolean("IsInDeathSaves", false);
                    nbt.remove("DeathSaveRolls");
                    nbt.remove("DeathSaveSuccesses");
                    nbt.remove("DeathSaveFailures");
                    nbt.remove("DeathSaveTimer");
                    nbt.remove("DeathSavesResolutionDelay");

                    player.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
                    player.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
                    player.removeEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN);
                    player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);

                    PacketDistributor.sendToPlayer(player,
                            new com.dndmod.dndmod.network.packet.DeathSavePacket(false, new int[0], 0, 0));

                    player.getPersistentData().putInt("InvulnerabilityFrames", 20);
                    ModEvents.sendNotification(player, "message.dndmod.healed_recovered", "");
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(
                            Component.translatable("message.dndmod.healed_recovered").getString(), player);
                } else {
                    event.setCanceled(true);
                    event.setAmount(0.0F);
                }
            }
        }
    }


    public static boolean hasCuttingWordsEquipped(ServerPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
                net.minecraft.world.item.component.CustomData cd = stack
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (cd != null) {
                    String abilityId = cd.copyTag().getString("AbilityId");
                    if ("cutting_words".equals(abilityId)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static int applyCuttingWords(net.minecraft.world.entity.LivingEntity attacker,
            net.minecraft.world.entity.LivingEntity target, int attackValue, int targetAC, boolean isCritical) {
        if (isCritical) {
            return attackValue;
        }

        if (attacker.level().isClientSide()) {
            return attackValue;
        }

        net.minecraft.server.level.ServerLevel serverLevel = (net.minecraft.server.level.ServerLevel) attacker.level();
        ServerPlayer bestBard = null;
        double bestDist = 30.0;

        for (ServerPlayer other : serverLevel.players()) {
            com.dndmod.dndmod.character.CharacterData otherData = CharacterCapability.getCharacterData(other);
            if (otherData != null && otherData.isCharacterCreated()
                    && otherData.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.BARD
                    && com.dndmod.dndmod.character.SubclassIdentifiers.COLLEGE_OF_LORE.equals(otherData.getCharacterSubclass()) && otherData.getLevel() >= 3) {
                // Check layout cooldown
                int otherLayout = HotbarLayoutManager.getActiveLayout(other);
                boolean isLayoutOnCd = false;
                if (otherLayout == 1 && other.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
                    isLayoutOnCd = true;
                } else if (otherLayout == 2 && other.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
                    isLayoutOnCd = true;
                }

                if (!isLayoutOnCd && otherData.getClassResourceCharges() > 0 && hasCuttingWordsEquipped(other)
                        && com.dndmod.dndmod.effect.ModEffects.canSee(other)
                        && com.dndmod.dndmod.effect.ModEffects.canHear(attacker)) {
                    double dist = other.distanceTo(attacker);
                    if (dist <= 30.0) {
                        boolean validTrigger = false;
                        if (target == other) {
                            validTrigger = true;
                        } else if (attacker instanceof net.minecraft.world.entity.NeutralMob) {
                            if (target instanceof Player || target instanceof net.minecraft.world.entity.animal.Animal
                                    || target instanceof net.minecraft.world.entity.npc.Villager) {
                                validTrigger = true;
                            }
                        } else if (attacker instanceof net.minecraft.world.entity.monster.Monster) {
                            if (!(target instanceof net.minecraft.world.entity.monster.Monster)) {
                                validTrigger = true;
                            }
                        }

                        if (validTrigger && dist < bestDist) {
                            bestDist = dist;
                            bestBard = other;
                        }
                    }
                }
            }
        }

        if (bestBard != null) {
            com.dndmod.dndmod.character.CharacterData bardData = CharacterCapability.getCharacterData(bestBard);
            int bardLevel = bardData.getLevel();
            int dieSize = 6;
            if (bardLevel >= 10) {
                dieSize = 10;
            } else if (bardLevel >= 5) {
                dieSize = 8;
            }

            int rolledVal = com.dndmod.dndmod.weapon.WeaponManager.roll(dieSize);
            int newAttackValue = attackValue - rolledVal;

            bardData.setClassResourceCharges(bardData.getClassResourceCharges() - 1);
            PacketDistributor.sendToPlayer(bestBard,
                    com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(bardData));

            // Apply layout cooldown
            int activeLayout = HotbarLayoutManager.getActiveLayout(bestBard);
            if (activeLayout == 1) {
                bestBard.getPersistentData().putInt("DndLayout1Cooldown", 120);
                int cd2 = bestBard.getPersistentData().getInt("DndLayout2Cooldown");
                PacketDistributor.sendToPlayer(bestBard,
                        new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(120, cd2));
            } else if (activeLayout == 2) {
                bestBard.getPersistentData().putInt("DndLayout2Cooldown", 120);
                int cd1 = bestBard.getPersistentData().getInt("DndLayout1Cooldown");
                PacketDistributor.sendToPlayer(bestBard,
                        new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120));
            }

            String logMsg = bestBard.getName().getString() + " применил Острое словцо. Бросок атаки "
                    + attacker.getName().getString() + " уменьшен на " + rolledVal + " (1d" + dieSize + "). Бросок: "
                    + attackValue + " -> " + newAttackValue + " vs КД " + targetAC + ".";
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, bestBard);
            if (target instanceof ServerPlayer spTarget) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, spTarget);
            }
            if (attacker instanceof ServerPlayer spAttacker) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, spAttacker);
            }

            return newAttackValue;
        }

        return attackValue;
    }

    public static boolean isWearingAccessory(net.minecraft.world.entity.player.Player player,
            net.minecraft.world.item.Item item) {
        return player != null && item != null
                && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(item);
    }

    public static boolean isBackAttack(net.minecraft.world.entity.LivingEntity target,
            net.minecraft.world.entity.LivingEntity attacker) {
        if (target == null || attacker == null)
            return false;
        net.minecraft.world.phys.Vec3 targetLook = target.getLookAngle();
        net.minecraft.world.phys.Vec3 toAttacker = attacker.position().subtract(target.position());
        double dx = toAttacker.x;
        double dz = toAttacker.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 0) {
            dx /= len;
            dz /= len;
            double lookX = targetLook.x;
            double lookZ = targetLook.z;
            double lookLen = Math.sqrt(lookX * lookX + lookZ * lookZ);
            if (lookLen > 0) {
                lookX /= lookLen;
                lookZ /= lookLen;
                double dot = dx * lookX + dz * lookZ;
                return dot < 0;
            }
        }
        return false;
    }

    public static boolean isBackAttackWithPhantomTotem(net.minecraft.world.entity.LivingEntity target,
            net.minecraft.world.entity.LivingEntity attacker) {
        if (target instanceof net.minecraft.world.entity.player.Player player) {
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasSubclassOption("totem_phantom")) {
                if (player.getPersistentData().getInt("RageTicks") > 0 &&
                        isWearingAccessory(player, com.dndmod.dndmod.item.ModItems.MEMBRANE_NECKLESS.get()) &&
                        !PlayerTickEventHandler.isWearingHeavyArmor(player)) {
                    return isBackAttack(target, attacker);
                }
            }
        }
        return false;
    }


    private static void handleLivingIncomingDamagePost(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            player.getPersistentData().remove("LightningArrowActiveAttack");
        }
        if (event.isCanceled())
            return;
        net.minecraft.world.entity.LivingEntity target = event.getEntity();

        if (!target.level().isClientSide() && event.getAmount() > 0) {
            net.minecraft.world.entity.Entity attackerEnt = event.getSource().getEntity();
            if (attackerEnt instanceof net.minecraft.world.entity.LivingEntity attacker) {
                ServerPlayer mantleCaster = com.dndmod.dndmod.spell.CrusadersMantleSpell.getCrusadersMantleCasterNearby(attacker);
                if (mantleCaster != null && com.dndmod.dndmod.spell.CrusadersMantleSpell.isNonHostile(attacker, mantleCaster)) {
                    boolean isSpell = event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MAGIC)
                            || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
                            || target.getPersistentData().getBoolean("IsSpellDamage");
                    if (!isSpell) {
                        boolean isCrit = target.getPersistentData().getBoolean("LastAttackWasCritical");
                        int mantleDmgVal = com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                        if (isCrit) {
                            mantleDmgVal += com.dndmod.dndmod.weapon.WeaponManager.roll(4);
                        }
                        final int mantleDmg = mantleDmgVal;
                        final boolean finalCrit = isCrit;
                        final net.minecraft.world.entity.LivingEntity finalTarget = target;
                        final net.minecraft.world.entity.LivingEntity finalAttacker = attacker;
                        final ServerPlayer finalMantleCaster = mantleCaster;

                        // БАГФИКС: Урон от Мантии крестоносца наносился одновременно с основной атакой, что конфликтовало с ванильной неуязвимостью (invulnerableTime) и другими пассивными способностями.
                        // ПРИЧИНА: Ванильная механика Minecraft игнорирует последующий урон, нанесенный в течение короткого промежутка времени после первого удара.
                        // РЕШЕНИЕ: Урон перенесен в отложенную задачу (500 мс / 10 тиков), перед нанесением урона сбрасывается invulnerableTime цели.
                        com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
                            if (finalTarget.isAlive() && !finalTarget.isRemoved() && finalAttacker.isAlive() && !finalAttacker.isRemoved() && finalMantleCaster.isAlive() && !finalMantleCaster.isRemoved()) {
                                com.dndmod.dndmod.combat.DamageRelations.Result mantleRel = com.dndmod.dndmod.combat.DamageRelations
                                        .calculate(finalTarget, com.dndmod.dndmod.weapon.DamageType.RADIANT, mantleDmg);
                                float finalMantleDmg = mantleRel.finalDamage;

                                finalTarget.invulnerableTime = 0;
                                finalTarget.getPersistentData().putBoolean("IsDivineStrikeDamage", true); // Bypasses double logging/calculations
                                finalTarget.getPersistentData().putString("LastSpellDamageType", com.dndmod.dndmod.weapon.DamageType.RADIANT.name());
                                finalTarget.hurt(finalMantleCaster.damageSources().indirectMagic(finalMantleCaster, finalMantleCaster), finalMantleDmg);

                                String logMsg = "Мантия крестоносца: " + finalAttacker.getName().getString() + " наносит +" + (int)finalMantleDmg + " (" + (finalCrit ? "2d4" : "1d4") + ") урона излучением по " + finalTarget.getName().getString() + ".";
                                if (mantleRel.isModified) {
                                    logMsg += "\n\n" + mantleRel.relationText;
                                }
                                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, finalMantleCaster);
                                if (finalTarget instanceof ServerPlayer targetPlayer) {
                                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, targetPlayer);
                                }
                            }
                        });
                    }
                }
            }
        }

        if (target instanceof ServerPlayer sp && !sp.level().isClientSide()) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data != null && data.isCharacterCreated()) {
                float amt = event.getAmount();
                if (amt > 0) {
                    // 1. Misty Escape (Туманное исчезновение)
                    if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                            && com.dndmod.dndmod.character.SubclassIdentifiers.ARCHFEY_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
                        if (!sp.getPersistentData().getBoolean("MistyEscapeUsed")) {
                            sp.getPersistentData().putBoolean("MistyEscapeUsed", true);
                            sp.getPersistentData().putBoolean("InvisibleBySpell", true);
                            sp.getPersistentData().putBoolean("MistyEscapeInvisActive", true);
                            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                    net.minecraft.world.effect.MobEffects.INVISIBILITY,
                                    240, // 12 seconds
                                    0,
                                    false,
                                    false,
                                    true));
                            com.dndmod.dndmod.combat.CombatLogManager
                                    .logAndSync("Туманное исчезновение: Вы стали невидимым на 12 секунд.", sp);
                        }
                    }

                    // 2. Fiendish Resilience (Устойчивость исчадия) - active resistance selection
                    if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                            && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 10) {
                        String activeRes = data.getFiendishResilienceType();
                        if (activeRes == null || activeRes.isEmpty()) {
                            net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
                            if (attacker != null && attacker != sp) {
                                com.dndmod.dndmod.weapon.DamageType dmgType = com.dndmod.dndmod.combat.DamageRelations
                                        .resolveDamageType(event);
                                if (dmgType != null) {
                                    data.setFiendishResilienceType(dmgType.name());
                                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                                            com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
                                    com.dndmod.dndmod.combat.CombatLogManager
                                            .logAndSync(
                                                    "Устойчивость исчадия: Вы получили сопротивление к типу урона "
                                                            + dmgType.getDisplayNameRu() + " до следующего отдыха.",
                                                    sp);

                                    // Apply resistance immediately to this incoming damage!
                                    float reducedAmt = (float) Math.ceil(amt / 2.0f);
                                    event.setAmount(reducedAmt);
                                    amt = reducedAmt;
                                }
                            }
                        }
                    }

                    // 3. Thought Shield (Ментальный щит) - psychic feedback
                    if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK
                            && com.dndmod.dndmod.character.SubclassIdentifiers.GREAT_OLD_ONE_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 10) {
                        com.dndmod.dndmod.weapon.DamageType dmgType = com.dndmod.dndmod.combat.DamageRelations
                                .resolveDamageType(event);
                        if (dmgType == com.dndmod.dndmod.weapon.DamageType.PSYCHIC) {
                            net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
                            if (attacker instanceof net.minecraft.world.entity.LivingEntity livingAttacker
                                    && livingAttacker.isAlive()) {
                                if (!event.getSource()
                                        .is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)) {
                                    livingAttacker.hurt(sp.damageSources().indirectMagic(sp, sp), amt);
                                    com.dndmod.dndmod.combat.CombatLogManager
                                            .logAndSync("Ментальный щит: Вы отразили обратно " + (int) amt
                                                    + " психического урона по " + livingAttacker.getName().getString()
                                                    + ".", sp);
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    private static void handleEnderDragonHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon
                && !dragon.level().isClientSide()) {
            long gameTime = dragon.level().getGameTime();
            long lastTeleportTime = dragon.getPersistentData().getLong("LastDragonHurtTeleport");
            if (gameTime - lastTeleportTime >= 200 && dragon.getRandom().nextFloat() < 0.15F) {
                dragon.getPersistentData().putLong("LastDragonHurtTeleport", gameTime);
                EntityAiEventHandler.teleportDragonToRandomSpot(dragon);
            }
        }
    }


}

package com.dndmod.dndmod.weapon;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.Random;

public class WeaponManager {

    public enum RollContext {
        ATTACK,
        SAVING_THROW,
        SKILL_CHECK,
        STEALTH,
        INITIATIVE
    }

    private static final Random RANDOM = new Random();

    /**
     * ID черты «Мастер парного оружия» (Dual Wielder).
     * При добавлении черты достаточно регистрировать её под этим идентификатором —
     * проверка атаки левой рукой автоматически разрешит любое одноручное оружие ближнего боя.
     */
    public static final String DUAL_WIELDER_FEAT_ID = "dual_wielder";

    private static boolean isOneHandedMeleeWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        net.minecraft.world.item.Item item = stack.getItem();
        if (item instanceof net.minecraft.world.item.BowItem
                || item instanceof net.minecraft.world.item.CrossbowItem) {
            return false;
        }
        WeaponProperties props = WeaponStatsRegistry.getStats(item);
        return props != null && !props.hasTrait(WeaponTrait.TWO_HANDED);
    }

    public static boolean isTwoWeaponFightingWeapon(ItemStack stack, boolean hasDualWielder) {
        if (!isOneHandedMeleeWeapon(stack)) return false;
        if (hasDualWielder) return true;
        WeaponProperties props = WeaponStatsRegistry.getStats(stack.getItem());
        return props != null && props.hasTrait(WeaponTrait.LIGHT);
    }

    // ФИКС БАГА: Атака левой рукой работала с любым оружием (включая тяжёлое и двуручное).
    // ПРИЧИНА СБОЯ: В OffhandAttackPacket, ClientInputHandler и ClientHudRenderer проверялось только
    // WeaponStatsRegistry.isWeapon(offhand) без проверки свойства LIGHT и совместимости с основным оружием.
    // РЕШЕНИЕ: Единая проверка по правилам D&D 5e с заделом под черту dual_wielder.
    public static boolean canAttackWithOffhand(ItemStack mainhand, ItemStack offhand, boolean hasDualWielder) {
        if (!isTwoWeaponFightingWeapon(offhand, hasDualWielder)) {
            return false;
        }
        if (mainhand != null && !mainhand.isEmpty() && WeaponStatsRegistry.isWeapon(mainhand.getItem())) {
            return isTwoWeaponFightingWeapon(mainhand, hasDualWielder);
        }
        return true;
    }

    public static boolean canAttackWithOffhand(Player player) {
        if (player == null) return false;
        CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
        boolean hasDualWielder = data != null && data.hasFeat(DUAL_WIELDER_FEAT_ID);
        return canAttackWithOffhand(player.getMainHandItem(), player.getOffhandItem(), hasDualWielder);
    }

    // ФИКС БАГА: Прочность оружия в левой руке не тратилась при атаке левой рукой.
    // ПРИЧИНА СБОЯ: OffhandAttackPacket вызывал livingTarget.hurt(...) напрямую в обход Player.attack(),
    // из-за чего ванильные postHurtEnemy/hurtAndBreak никогда не вызывались для слота OFFHAND.
    public static void damageOffhandWeapon(ServerPlayer player, ItemStack offhand) {
        if (player == null || offhand == null || offhand.isEmpty() || !offhand.isDamageableItem()) return;
        int durabilityCost = (offhand.getItem() instanceof net.minecraft.world.item.AxeItem) ? 2 : 1;
        offhand.hurtAndBreak(durabilityCost, player, net.minecraft.world.entity.EquipmentSlot.OFFHAND);
    }

    // БАГФИКС: Скрытая атака Плута срабатывала с любым оружием (включая тяжёлые двуручные мечи,
    // булавы, топоры и голые руки) и даже при ударе луком в ближнем бою.
    // ПРИЧИНА: В CombatEventHandler не проверялись свойства оружия (FINESSE / дальнобойное).
    // РЕШЕНИЕ: Единая проверка по правилам D&D 5e — разрешено только фехтовальное оружие (FINESSE)
    // или дальнобойная атака снарядом из лука/арбалета (исключая метательный трезубец).
    public static boolean canUseSneakAttackWeapon(ItemStack weapon, boolean isRangedAttack, net.minecraft.world.entity.Entity directSource) {
        if (isRangedAttack) {
            if (directSource instanceof net.minecraft.world.entity.projectile.ThrownTrident) {
                return false;
            }
            if (directSource instanceof net.minecraft.world.entity.projectile.AbstractArrow) {
                return true;
            }
        }
        if (weapon == null || weapon.isEmpty()) {
            return false;
        }
        net.minecraft.world.item.Item item = weapon.getItem();
        if (item instanceof net.minecraft.world.item.BowItem || item instanceof net.minecraft.world.item.CrossbowItem) {
            return isRangedAttack;
        }
        WeaponProperties props = WeaponStatsRegistry.getStats(item);
        return props != null && props.hasTrait(WeaponTrait.FINESSE);
    }

    /**
     * Проверяет условие двуручного оружия: урон наносится только если левая рука пуста.
     */
    public static boolean isTwoHandedValid(Player player, ItemStack weaponStack) {
        WeaponProperties properties = WeaponStatsRegistry.getStats(weaponStack.getItem());
        if (properties == null || !properties.hasTrait(WeaponTrait.TWO_HANDED)) {
            return true; // Не двуручное — всегда валидно
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.isEmpty()) {
            return true;
        }

        net.minecraft.world.item.Item mainHandItem = weaponStack.getItem();
        net.minecraft.world.item.Item offHandItem = offhand.getItem();

        if (mainHandItem instanceof net.minecraft.world.item.BowItem) {
            if (offHandItem instanceof net.minecraft.world.item.ArrowItem) {
                return true;
            }
        }
        if (mainHandItem instanceof net.minecraft.world.item.CrossbowItem) {
            if (offHandItem instanceof net.minecraft.world.item.ArrowItem || offHandItem instanceof net.minecraft.world.item.FireworkRocketItem) {
                return true;
            }
        }

        return false;
    }

    /**
     * Возвращает формулу урона для полуторного (Versatile) оружия.
     * Если левая рука пуста — основной урон.
     * Если в левой руке что-то есть — альтернативный урон.
     */
    public static DamageFormula getVersatileDamageFormula(Player player, ItemStack weaponStack) {
        WeaponProperties properties = WeaponStatsRegistry.getStats(weaponStack.getItem());
        if (properties == null) {
            return null;
        }
        if (properties.hasTrait(WeaponTrait.VERSATILE) && properties.getAlternativeDamage() != null) {
            // Если левая рука занята (не пуста), то наносим альтернативный урон
            if (!player.getOffhandItem().isEmpty()) {
                return properties.getAlternativeDamage();
            }
        }
        return properties.getPrimaryDamage();
    }

    /**
     * Возвращает модификатор характеристики для броска атаки/урона.
     * ФИКС БАГА: Фехтовальное оружие (Finesse) ранее жёстко брало только Ловкость.
     * По PHB (с. 147) оно даёт выбор между Силой и Ловкостью — выбирается максимальный модификатор.
     */
    public static int getAttackModifier(Player player, ItemStack weaponStack, CharacterData characterData) {
        WeaponProperties properties = WeaponStatsRegistry.getStats(weaponStack.getItem());
        boolean isRanged = weaponStack.getItem() instanceof net.minecraft.world.item.BowItem || weaponStack.getItem() instanceof net.minecraft.world.item.CrossbowItem;
        if (isRanged) {
            return characterData.getAbilityModifier(AbilityType.DEXTERITY);
        }
        int strMod = characterData.getAbilityModifier(AbilityType.STRENGTH);
        if (properties != null && properties.hasTrait(WeaponTrait.FINESSE)) {
            int dexMod = characterData.getAbilityModifier(AbilityType.DEXTERITY);
            return Math.max(strMod, dexMod);
        }
        return strMod;
    }

    /**
     * Проверяет, должен ли бросок атаки выполняться с помехой (Disadvantage).
     * Помеха накладывается на гномов (GNOME) и полуросликов (HALFLING) при использовании тяжёлого (HEAVY) оружия.
     */
    public static boolean hasDisadvantage(Player player, ItemStack weaponStack, CharacterData characterData) {
        if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, characterData.getCharacterClass())) {
            return true;
        }
        WeaponProperties properties = WeaponStatsRegistry.getStats(weaponStack.getItem());
        if (properties == null || !properties.hasTrait(WeaponTrait.HEAVY)) {
            return false;
        }
        CharacterRace race = characterData.getCharacterRace();
        return race == CharacterRace.GNOME || race == CharacterRace.HALFLING;
    }

    /**
     * Правило D&D 5e (PHB): дальнобойный бросок атаки (оружием или заклинанием) совершается с помехой,
     * если рядом с атакующим (в пределах 3 блоков) находится враждебное дееспособное существо, видящее атакующего.
     */
    public static boolean hasCloseRangeRangedDisadvantage(net.minecraft.world.entity.LivingEntity attacker,
                                                          net.minecraft.world.entity.LivingEntity target) {
        if (attacker == null || attacker.level() == null || attacker.isInvisible()) {
            return false;
        }
        net.minecraft.world.phys.AABB area = attacker.getBoundingBox().inflate(3.0);
        for (net.minecraft.world.entity.LivingEntity nearby : attacker.level().getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, area, net.minecraft.world.entity.LivingEntity::isAlive)) {
            if (nearby == attacker) continue;
            if (attacker.distanceTo(nearby) > 3.0f) continue;
            if (nearby.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)
                    || nearby.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                    || nearby.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS)
                    || nearby.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED)
                    || nearby.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) {
                continue;
            }
            if (nearby instanceof Player nearbyPlayer && (nearbyPlayer.isCreative() || nearbyPlayer.isSpectator()
                    || nearbyPlayer.getPersistentData().getBoolean("IsInDeathSaves"))) {
                continue;
            }
            if (nearby == target) {
                return true;
            }
            if (attacker instanceof Player) {
                boolean isHostile = nearby instanceof net.minecraft.world.entity.monster.Enemy
                        || (nearby instanceof net.minecraft.world.entity.Mob m && m.getTarget() == attacker);
                if (isHostile && !attacker.isAlliedTo(nearby)) {
                    return true;
                }
            } else if (attacker instanceof net.minecraft.world.entity.Mob mob) {
                if (nearby instanceof Player || nearby == mob.getTarget()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Стандартная функция броска кости.
     */
    public static int roll(int sides) {
        return RANDOM.nextInt(sides) + 1;
    }

    public static int rollEmpoweredDamage(int dieSize, int count, int chaMod) {
        int[] rolls = new int[count];
        for (int i = 0; i < count; i++) {
            rolls[i] = roll(dieSize);
        }
        int rerollsAllowed = Math.max(1, chaMod);

        for (int r = 0; r < rerollsAllowed; r++) {
            int minIdx = -1;
            int minVal = Integer.MAX_VALUE;
            for (int i = 0; i < count; i++) {
                if (rolls[i] < minVal && rolls[i] < dieSize) {
                    minVal = rolls[i];
                    minIdx = i;
                }
            }
            if (minIdx != -1) {
                int newRoll = roll(dieSize);
                if (newRoll > rolls[minIdx]) {
                    rolls[minIdx] = newRoll;
                }
            }
        }
        int total = 0;
        for (int val : rolls) {
            total += val;
        }
        return total;
    }

    /**
     * Бросок кости с помехой (Disadvantage):
     * Бросает кость дважды (используя roll) и возвращает худший (наименьший) результат.
     */
    public static int rollWithDisadvantage(int sides) {
        int roll1 = roll(sides);
        int roll2 = roll(sides);
        return Math.min(roll1, roll2);
    }

    /**
     * Выполняет спасбросок (Saving Throw) для игрока с учетом расовых особенностей (преимуществ).
     */
    public static D20RollResult rollSavingThrow(Player player, com.dndmod.dndmod.character.AbilityType ability, DamageType damageType) {
        return rollSavingThrow(player, ability, damageType, false);
    }

    public static boolean hasAuraOfWarding(Player player) {
        if (player == null || player.level() == null) return false;
        net.minecraft.world.phys.AABB area = player.getBoundingBox().inflate(5.0);
        for (Player p : player.level().getEntitiesOfClass(Player.class, area)) {
            com.dndmod.dndmod.character.CharacterData paladinData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(p);
            if (paladinData != null && paladinData.isCharacterCreated() && paladinData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.AURA_OF_WARDING)) {
                if (player == p || player.isAlliedTo(p)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static com.dndmod.dndmod.character.Skill getSavingThrowSkill(com.dndmod.dndmod.character.AbilityType ability) {
        return switch (ability) {
            case STRENGTH -> com.dndmod.dndmod.character.Skill.STRENGTH_SAVE;
            case DEXTERITY -> com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE;
            case CONSTITUTION -> com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE;
            case INTELLIGENCE -> com.dndmod.dndmod.character.Skill.INTELLIGENCE_SAVE;
            case WISDOM -> com.dndmod.dndmod.character.Skill.WISDOM_SAVE;
            case CHARISMA -> com.dndmod.dndmod.character.Skill.CHARISMA_SAVE;
        };
    }

    public static int getSavingThrowModifier(Player player, com.dndmod.dndmod.character.AbilityType ability) {
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) return 0;
        int mod = data.getAbilityModifier(ability);
        com.dndmod.dndmod.character.Skill saveSkill = getSavingThrowSkill(ability);
        boolean stoneConProf = ability == com.dndmod.dndmod.character.AbilityType.CONSTITUTION
                && com.dndmod.dndmod.character.WizardSchoolMechanicsManager.hasTransmutersStoneBenefit(player, "CON_SAVE");
        if ((saveSkill != null && data.hasProficiency(saveSkill)) || stoneConProf) {
            mod += data.getProficiencyBonus();
        }
        return mod;
    }

    public static D20RollResult rollSavingThrow(Player player, com.dndmod.dndmod.character.AbilityType ability, DamageType damageType, boolean isSpell) {
        return rollSavingThrow(player, ability, damageType, isSpell, -1);
    }

    public static boolean checkMobSave(net.minecraft.world.entity.LivingEntity target, com.dndmod.dndmod.character.AbilityType ability, boolean defaultResult) {
        if (target != null && (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)
                || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                || target.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS))) {
            if (ability == com.dndmod.dndmod.character.AbilityType.STRENGTH || ability == com.dndmod.dndmod.character.AbilityType.DEXTERITY) {
                return false;
            }
        }
        return defaultResult;
    }

    public static D20RollResult rollSavingThrow(Player player, com.dndmod.dndmod.character.AbilityType ability, DamageType damageType, boolean isSpell, int dc) {
        if (player != null && (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)
                || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.STUNNED)
                || player.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS))) {
            if (ability == com.dndmod.dndmod.character.AbilityType.STRENGTH || ability == com.dndmod.dndmod.character.AbilityType.DEXTERITY) {
                return new D20RollResult(-100, false, true, RollType.NORMAL, 1, 0, false, 0, 0, 0);
            }
        }
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
        D20RollResult firstRoll = rollSavingThrowInternal(player, ability, damageType, isSpell);

        if (data != null && data.isCharacterCreated() && dc != -1) {
            int saveRoll = firstRoll.getFinalRoll();
            int mod = getSavingThrowModifier(player, ability);
            int total = saveRoll + mod;
            // ФИКС БАГА: Натуральные 20 и 1 ошибочно давали авто-успех/авто-провал на обычных спасбросках.
            // По PHB 5e авто-исход от nat 20/1 действует только на атаки и спасброски от смерти.
            boolean succeeded = total >= dc;

            if (!succeeded && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PORTENT) && !data.getPortentRolls().isEmpty()) {
                int modifier = mod + firstRoll.getAuraBonus() + firstRoll.getInspirationBonus();
                int rawRoll = firstRoll.getFinalRoll() - firstRoll.getAuraBonus() - firstRoll.getInspirationBonus();
                int newRoll = data.checkAndApplyPortent(player, rawRoll, modifier, dc, firstRoll.isCritFailure(), false);
                if (newRoll != -1) {
                    firstRoll = firstRoll.withPortentRoll(newRoll);
                    saveRoll = firstRoll.getFinalRoll();
                    total = saveRoll + mod;
                    succeeded = true;
                }
            }

            if (!succeeded && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.INDOMITABLE) && !com.dndmod.dndmod.event.ModEvents.getPersistedData(player).getBoolean("IndomitableUsed")) {
                D20RollResult secondRoll = rollSavingThrowInternal(player, ability, damageType, isSpell);
                com.dndmod.dndmod.event.ModEvents.getPersistedData(player).putBoolean("IndomitableUsed", true);

                int secondTotal = secondRoll.getFinalRoll() + mod;
                boolean secondSucceeded = secondTotal >= dc;

                String logMsg = "Упорный: Спасбросок " + ability.getDisplayName() + " провален (Итог: " + total + " против СЛ " + dc + "). Вы перебрасываете! Первый бросок: " + saveRoll + ", Новый бросок: " + secondRoll.getFinalRoll() + " (Итог: " + secondTotal + ").";
                if (player instanceof ServerPlayer serverPlayer) {
                    com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, serverPlayer);
                    com.dndmod.dndmod.event.ModEvents.sendNotification(serverPlayer, "spell.dndmod.indomitable", "indomitable");
                }

                // If the second roll also fails, can we apply Dark One's Own Luck?
                if (!secondSucceeded && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
                    if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                        player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                        int bonusLuck = roll(10);
                        // ФИКС БАГА: Ранее bonusLuck прибавлялся к полю finalRoll, из-за чего d20 выходил за 1..20.
                        // Теперь бонус хранится отдельно в darkLuckBonus и отображается отдельным 3D-кубом d10.
                        D20RollResult newRoll = secondRoll.withDarkLuckBonus(bonusLuck);
                        int newTotal = newRoll.getFinalRoll() + mod;
                        boolean newSucceeded = newTotal >= dc;
                        String luckLogMsg = "Удача Темнейшего: Спасбросок после переброса все еще провален (Итог: " + secondTotal + " против СЛ " + dc + "). Вы добавляете 1d10 к броску! Бросок: " + secondRoll.getFinalRoll() + " + " + bonusLuck + " = " + newRoll.getFinalRoll() + " (Итог: " + newTotal + "). Результат: " + (newSucceeded ? "Успех" : "Провал") + ".";
                        if (player instanceof ServerPlayer serverPlayer) {
                            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(luckLogMsg, serverPlayer);
                        }
                        return newRoll;
                    }
                }

                return secondRoll;
            }

            // If we didn't use Indomitable, but still failed:
            if (!succeeded && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.WARLOCK && com.dndmod.dndmod.character.SubclassIdentifiers.FIEND_PATRON.equals(data.getCharacterSubclass()) && data.getLevel() >= 6) {
                if (!player.getPersistentData().getBoolean("DarkOnesOwnLuckUsed")) {
                    player.getPersistentData().putBoolean("DarkOnesOwnLuckUsed", true);
                    int bonusLuck = roll(10);
                    D20RollResult newRoll = firstRoll.withDarkLuckBonus(bonusLuck);
                    int newTotal = newRoll.getFinalRoll() + mod;
                    boolean newSucceeded = newTotal >= dc;
                    String luckLogMsg = "Удача Темнейшего: Спасбросок " + ability.getDisplayName() + " провален (Итог: " + total + " против СЛ " + dc + "). Вы добавляете 1d10 к броску! Бросок: " + firstRoll.getFinalRoll() + " + " + bonusLuck + " = " + newRoll.getFinalRoll() + " (Итог: " + newTotal + "). Результат: " + (newSucceeded ? "Успех" : "Провал") + ".";
                    if (player instanceof ServerPlayer serverPlayer) {
                        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(luckLogMsg, serverPlayer);
                    }
                    return newRoll;
                }
            }
        }

        return firstRoll;
    }

    public static boolean checkAndConsumeEldritchStrike(net.minecraft.world.entity.LivingEntity target, Player caster) {
        if (target.getPersistentData().contains("EldritchStrikeCasterUUID")) {
            java.util.UUID casterUuid = target.getPersistentData().getUUID("EldritchStrikeCasterUUID");
            long expiry = target.getPersistentData().getLong("EldritchStrikeExpiry");
            if (caster.getUUID().equals(casterUuid) && caster.level().getGameTime() <= expiry) {
                target.getPersistentData().remove("EldritchStrikeCasterUUID");
                target.getPersistentData().remove("EldritchStrikeExpiry");
                return true;
            }
        }
        return false;
    }

    public static double getPaladinAuraRadius(CharacterData data) {
        return (data != null && data.getLevel() >= 18) ? 30.0 : 10.0;
    }

    public static boolean hasAuraOfDevotion(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null || entity.level() == null) return false;
        net.minecraft.world.phys.AABB area = entity.getBoundingBox().inflate(30.0);
        for (Player p : entity.level().getEntitiesOfClass(Player.class, area)) {
            CharacterData paladinData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(p);
            if (paladinData == null || !paladinData.isCharacterCreated()
                    || !paladinData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.AURA_OF_DEVOTION)) {
                continue;
            }
            if (!p.isAlive()
                    || p.getPersistentData().getBoolean("IsInDeathSaves")
                    || p.hasEffect(com.dndmod.dndmod.effect.ModEffects.UNCONSCIOUS)
                    || p.hasEffect(com.dndmod.dndmod.effect.ModEffects.SLEEP)) {
                continue;
            }
            double radius = getPaladinAuraRadius(paladinData);
            if (entity.distanceToSqr(p) > radius * radius) {
                continue;
            }
            boolean isFriendly = entity == p
                    || entity.isAlliedTo(p)
                    || (entity instanceof net.minecraft.world.entity.TamableAnimal ta
                        && ta.isTame() && p.getUUID().equals(ta.getOwnerUUID()))
                    || (entity instanceof net.minecraft.world.entity.npc.AbstractVillager)
                    || (entity instanceof Player && p.getTeam() == null && entity.getTeam() == null);
            if (isFriendly) {
                return true;
            }
        }
        return false;
    }

    public static boolean isImmuneToCharmed(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return false;
        if (hasAuraOfDevotion(entity)) return true;
        if (com.dndmod.dndmod.character.ClassFeatureMechanicsManager.isImmuneWhileRaging(
                entity, com.dndmod.dndmod.effect.ModEffects.CHARMED)) {
            return true;
        }
        if (entity instanceof Player p) {
            CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(p);
            if (data != null && data.isCharacterCreated()
                    && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURES_WARD)) {
                return true;
            }
        }
        return false;
    }

    private static D20RollResult rollSavingThrowInternal(Player player, com.dndmod.dndmod.character.AbilityType ability, DamageType damageType, boolean isSpell) {
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
        // БАГФИКС: Ранее EldritchStrikeDisadvantageActive отменял проверку всех преимуществ через ветку else if,
        // из-за чего преимущество (например, Стальная воля, Храбрый, Наследие фей) и помеха не компенсировали друг друга.
        // ПРИЧИНА: Использование одного переменного rollType и взаимоисключающей цепочки if / else if вместо раздельных флагов hasAdv/hasDisadv.
        boolean hasAdv = false;
        boolean hasDisadv = false;

        if (ability == com.dndmod.dndmod.character.AbilityType.WISDOM && player.getPersistentData().getBoolean("BeaconOfHopeActive")) {
            hasAdv = true;
        }
        if (player.getPersistentData().getBoolean("TidesOfChaosActive")) {
            hasAdv = true;
            player.getPersistentData().remove("TidesOfChaosActive");
            player.getPersistentData().putBoolean("TidesOfChaosUsed", true);
            if (player instanceof ServerPlayer serverPlayer) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Поток хаоса дает преимущество на спасбросок " + ability.getDisplayName() + "!", serverPlayer);
                int surgeCheck = roll(20);
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Проверка Волны дикой магии от Потока хаоса: d20 = " + surgeCheck, serverPlayer);
                if (surgeCheck == 1) {
                    int effectRoll = roll(20);
                    com.dndmod.dndmod.magic.WildMagicManager.applySurgeEffect(serverPlayer, effectRoll, data);
                }
            }
        }

        if (player.getPersistentData().contains("GaseousFormExpiry")) {
            if (ability == com.dndmod.dndmod.character.AbilityType.STRENGTH
                    || ability == com.dndmod.dndmod.character.AbilityType.DEXTERITY
                    || ability == com.dndmod.dndmod.character.AbilityType.CONSTITUTION) {
                hasAdv = true;
            }
        }

        if (player.getPersistentData().getBoolean("EldritchStrikeDisadvantageActive")) {
            hasDisadv = true;
            player.getPersistentData().remove("EldritchStrikeDisadvantageActive");
        }

        if (data != null && data.isCharacterCreated()) {
            if (ability == com.dndmod.dndmod.character.AbilityType.STRENGTH) {
                if (player.getPersistentData().getInt("RageTicks") > 0) {
                    hasAdv = true;
                } else if (player.getPersistentData().getBoolean("EnlargedBySpell")) {
                    hasAdv = true;
                } else if (player.getPersistentData().getBoolean("ReducedBySpell")) {
                    hasDisadv = true;
                }
            }

            if (player.getPersistentData().getBoolean("CheckingSlownessSavingThrow") && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.LANDS_STRIDE)) {
                hasAdv = true;
            }
            if (ability == com.dndmod.dndmod.character.AbilityType.DEXTERITY && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DANGER_SENSE) && com.dndmod.dndmod.effect.ModEffects.canSee(player) && com.dndmod.dndmod.effect.ModEffects.canHear(player)) {
                hasAdv = true;
            }

            com.dndmod.dndmod.character.CharacterRace race = data.getCharacterRace();
            com.dndmod.dndmod.character.CharacterSubrace subrace = data.getCharacterSubrace();

            // Дварфы (Горный и Холмовой) и Коренастый полурослик имеют преимущество при спасбросках от яда (POISON)
            if (damageType == DamageType.POISON) {
                if (race == com.dndmod.dndmod.character.CharacterRace.DWARF ||
                    subrace == com.dndmod.dndmod.character.CharacterSubrace.STOUT_HALFLING) {
                    hasAdv = true;
                }
            }

            // Гномья хитрость (Gnome Cunning): преимущество на спасброски Интеллекта, Мудрости, Харизмы против магии
            if (isSpell && race == com.dndmod.dndmod.character.CharacterRace.GNOME &&
                (ability == com.dndmod.dndmod.character.AbilityType.INTELLIGENCE ||
                 ability == com.dndmod.dndmod.character.AbilityType.WISDOM ||
                 ability == com.dndmod.dndmod.character.AbilityType.CHARISMA)) {
                hasAdv = true;
            }

            // Храбрый (полурослик) / Стальная воля (охотник, 7 ур.): преимущество на спасброски от состояния «Испуган».
            if (player.getPersistentData().getBoolean("DndSaveVsFrightened")
                    && (com.dndmod.dndmod.character.RacialTraitsHelper.hasBrave(player)
                        || data.hasSubclassOption("steel_will"))) {
                hasAdv = true;
            }

            // Наследие фей (эльф / полуэльф): преимущество на спасброски от состояния «Очарован».
            if (player.getPersistentData().getBoolean("DndSaveVsCharmed")
                    && com.dndmod.dndmod.character.RacialTraitsHelper.hasFeyAncestry(player)) {
                hasAdv = true;
            }

            // Аспект Медведя (Тотемный воин, 6 ур.): преимущество на проверки Силы при освобождении от пут.
            if (ability == com.dndmod.dndmod.character.AbilityType.STRENGTH
                    && player.getPersistentData().getBoolean("DndAspectBearBreakout")
                    && data.hasSubclassOption("aspect_bear")) {
                hasAdv = true;
            }

            if (isSpell && hasAuraOfWarding(player)) {
                hasAdv = true;
            }

            // Apply non-proficient armor disadvantage on Strength or Dexterity saving throws
            if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, data.getCharacterClass()) &&
                (ability == com.dndmod.dndmod.character.AbilityType.STRENGTH || ability == com.dndmod.dndmod.character.AbilityType.DEXTERITY)) {
                hasDisadv = true;
            }
        }

        if (player.getPersistentData().getInt("ExhaustionLevel") >= 3) {
            hasDisadv = true;
        }

        if (player.hasEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED)
                && ability == com.dndmod.dndmod.character.AbilityType.DEXTERITY) {
            hasDisadv = true;
        }

        RollType rollType = (hasAdv && hasDisadv)
                ? RollType.NORMAL
                : (hasAdv ? RollType.ADVANTAGE : (hasDisadv ? RollType.DISADVANTAGE : RollType.NORMAL));

        rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomSaveModifiers(player, rollType);

        boolean hasLucky = (data != null && data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);
        int auraBonus = getAuraOfProtectionBonus(player);
        return rollD20(player, rollType, hasLucky, auraBonus, RollContext.SAVING_THROW, false, ability, getSavingThrowSkill(ability));
    }

    public static int getAuraOfProtectionBonus(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null || entity.level() == null) return 0;

        double radius = 10.0;
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                entity.getX() - radius, entity.getY() - radius, entity.getZ() - radius,
                entity.getX() + radius, entity.getY() + radius, entity.getZ() + radius
        );

        java.util.List<Player> nearbyPlayers = entity.level().getEntitiesOfClass(Player.class, area);
        int maxBonus = 0;
        for (Player p : nearbyPlayers) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(p);
            if (data != null && data.isCharacterCreated() && data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.PALADIN && data.getLevel() >= 6) {
                if (!p.isAlive() || p.getPersistentData().getBoolean("IsInDeathSaves")) {
                    continue;
                }
                if (entity == p || entity.isAlliedTo(p) || (entity instanceof Player targetPlayer && targetPlayer.isAlliedTo(p))) {
                    int chaMod = data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CHARISMA);
                    int bonus = Math.max(1, chaMod); // минимальный бонус +1
                    if (bonus > maxBonus) {
                        maxBonus = bonus;
                    }
                }
            }
        }
        return maxBonus;
    }

    public static D20RollResult rollD20(Player player, RollType type, boolean hasLucky) {
        return rollD20(player, type, hasLucky, 0, RollContext.ATTACK, false);
    }

    public static D20RollResult rollD20(Player player, RollType type, boolean hasLucky, RollContext context) {
        return rollD20(player, type, hasLucky, 0, context, false);
    }

    public static D20RollResult rollD20(Player player, RollType type, boolean hasLucky, RollContext context, boolean isSpellAttack) {
        return rollD20(player, type, hasLucky, 0, context, isSpellAttack);
    }

    public static D20RollResult rollD20(Player player, RollType type, boolean hasLucky, int auraBonus) {
        return rollD20(player, type, hasLucky, auraBonus, RollContext.ATTACK, false);
    }

    public static D20RollResult rollD20(Player player, RollType type, boolean hasLucky, int auraBonus,
                                        RollContext context, boolean isSpellAttack) {
        return rollD20(player, type, hasLucky, auraBonus, context, isSpellAttack, null, null);
    }

    public static D20RollResult rollD20(Player player, RollType type, boolean hasLucky, int auraBonus,
                                        RollContext context, boolean isSpellAttack,
                                        AbilityType stat, com.dndmod.dndmod.character.Skill skill) {
        // ФИКС КОСТЫЛЯ: Убран разбор Thread.currentThread().getStackTrace() на каждый бросок d20;
        // признак атаки заклинанием и контекст броска теперь передаются явными параметрами.
        if (player != null && player.getPersistentData().getBoolean("IsControllingClone")) {
            if (!isSpellAttack) {
                return new D20RollResult(
                        1, false, true, type,
                        1, 0, false, 0, 0, auraBonus
                );
            }
        }
        if (player == null) {
            return rollD20(type, hasLucky, auraBonus);
        }

        if (player.getPersistentData().getBoolean("TidesOfChaosActive")) {
            type = RollType.ADVANTAGE;
            player.getPersistentData().remove("TidesOfChaosActive");
            player.getPersistentData().putBoolean("TidesOfChaosUsed", true);
            if (player instanceof ServerPlayer serverPlayer) {
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Поток хаоса дает преимущество на бросок d20!", serverPlayer);
                int surgeCheck = roll(20);
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync("Проверка Волны дикой магии от Потока хаоса: d20 = " + surgeCheck, serverPlayer);
                if (surgeCheck == 1) {
                    int effectRoll = roll(20);
                    CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(serverPlayer);
                    com.dndmod.dndmod.magic.WildMagicManager.applySurgeEffect(serverPlayer, effectRoll, data);
                }
            }
        }

        int inspirationBonus = 0;
        int inspirationDieSize = 0;
        if (player.getPersistentData().contains("BardicInspirationDice")) {
            long expiry = player.getPersistentData().getLong("BardicInspirationExpiry");
            if (player.level().getGameTime() > expiry) {
                player.getPersistentData().remove("BardicInspirationDice");
                player.getPersistentData().remove("BardicInspirationCaster");
                player.getPersistentData().remove("BardicInspirationExpiry");
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                    if (data != null) {
                        data.setBardicInspirationDice(0);
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
                    }
                }
            } else {
                int dieSize = player.getPersistentData().getInt("BardicInspirationDice");
                inspirationDieSize = dieSize;
                inspirationBonus = roll(dieSize);

                player.getPersistentData().remove("BardicInspirationDice");
                player.getPersistentData().remove("BardicInspirationExpiry");
                if (player.getPersistentData().hasUUID("BardicInspirationCaster")) {
                    java.util.UUID casterUuid = player.getPersistentData().getUUID("BardicInspirationCaster");
                    player.getPersistentData().remove("BardicInspirationCaster");
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                        net.minecraft.world.entity.Entity casterEnt = sp.serverLevel().getEntity(casterUuid);
                        if (casterEnt instanceof ServerPlayer casterPlayer) {
                            casterPlayer.getPersistentData().remove("ActiveInspirationTarget");
                        }
                    }
                }

                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                    if (data != null) {
                        data.setBardicInspirationDice(0);
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
                    }
                }
            }
        }

        int blessBonus = 0;
        if (player != null && player.getPersistentData().getInt("BlessSpellTicks") > 0) {
            blessBonus = roll(4);
        }

        int customBonus = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.consumeRollBonuses(player, context, stat, skill);

        D20RollResult base = rollD20(type, hasLucky, auraBonus);
        if (inspirationBonus != 0 || blessBonus != 0 || customBonus != 0) {
            D20RollResult res = new D20RollResult(
                    base.getFinalRoll() - base.getAuraBonus(),
                    base.isCritSuccess(),
                    base.isCritFailure(),
                    base.getType(),
                    base.getRoll1(),
                    base.getRoll2(),
                    base.wasLuckyRerolled(),
                    base.getLuckyRoll1(),
                    base.getLuckyRoll2(),
                    base.getAuraBonus(),
                    inspirationBonus,
                    blessBonus,
                    customBonus,
                    inspirationDieSize,
                    0
            );
            checkD20Tutorial(player, res, context);
            return res;
        }
        checkD20Tutorial(player, base, context);
        return base;
    }

    private static void checkD20Tutorial(Player player, D20RollResult res, RollContext context) {
        if (player instanceof ServerPlayer sp) {
            boolean isAttack = (context == RollContext.ATTACK);
            int rollValue = res.isCritSuccess() ? 20 : (res.isCritFailure() ? 1 : res.getRawD20Roll());
            com.dndmod.dndmod.event.ModEvents.handleD20RollTutorial(sp, rollValue, isAttack);
        }
    }

    /**
     * Единая система бросков d20.
     * Автоматически рассчитывает критический успех и критический провал с учетом преимущества/помехи и удачи полурослика.
     */
    public static D20RollResult rollD20(RollType type, boolean hasLucky) {
        return rollD20(type, hasLucky, 0);
    }

    public static D20RollResult rollD20(RollType type, boolean hasLucky, int auraBonus) {
        int r1 = roll(20);
        int r2 = (type == RollType.NORMAL) ? 0 : roll(20);

        int firstResult = determineResult(type, r1, r2);

        boolean wasLucky = false;
        int luckyR1 = 0;
        int luckyR2 = 0;
        int finalResult = firstResult;

        if (firstResult == 1 && hasLucky) {
            wasLucky = true;
            luckyR1 = roll(20);
            luckyR2 = (type == RollType.NORMAL) ? 0 : roll(20);
            finalResult = determineResult(type, luckyR1, luckyR2);
        }

        boolean critSuccess;
        boolean critFailure;

        int checkR1 = wasLucky ? luckyR1 : r1;
        int checkR2 = wasLucky ? luckyR2 : r2;

        if (type == RollType.ADVANTAGE) {
            critSuccess = (checkR1 == 20 || checkR2 == 20);
            critFailure = (checkR1 == 1 && checkR2 == 1);
        } else if (type == RollType.DISADVANTAGE) {
            critSuccess = (checkR1 == 20 && checkR2 == 20);
            critFailure = (checkR1 == 1 || checkR2 == 1);
        } else {
            critSuccess = (checkR1 == 20);
            critFailure = (checkR1 == 1);
        }

        return new D20RollResult(
                finalResult, critSuccess, critFailure, type,
                r1, r2, wasLucky, luckyR1, luckyR2, auraBonus
        );
    }

    private static int determineResult(RollType type, int r1, int r2) {
        if (type == RollType.ADVANTAGE) {
            return Math.max(r1, r2);
        } else if (type == RollType.DISADVANTAGE) {
            return Math.min(r1, r2);
        } else {
            return r1;
        }
    }

    /**
     * Единая отправка 3D-визуала броска атаки (включая отброшенный куб преимущества/помехи
     * и дополнительные кубы Благословения d4, Вдохновения барда, Боевого вдохновения и Удачи Темнейшего).
     */
    public static void sendAttackRollVisual(
            Player player,
            D20RollResult rollResult,
            boolean hit,
            java.util.List<DiceRollVisual.DieEntry> extraDice) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) return;
        java.util.List<DiceRollVisual.DieEntry> dice = new java.util.ArrayList<>(rollResult.toVisualDice());
        if (extraDice != null && !extraDice.isEmpty()) {
            dice.addAll(extraDice);
        }
        int outcome;
        if (rollResult.isCritSuccess()) {
            outcome = DiceRollVisual.OUTCOME_CRIT_SUCCESS;
        } else if (rollResult.isCritFailure()) {
            outcome = DiceRollVisual.OUTCOME_CRIT_FAIL;
        } else {
            outcome = hit ? DiceRollVisual.OUTCOME_SUCCESS : DiceRollVisual.OUTCOME_FAIL;
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer,
                new com.dndmod.dndmod.network.packet.SyncDiceRollPacket(
                        DiceRollVisual.SLOT_HUD_PRIMARY, outcome, false, dice));
    }

    public static void syncSavingThrow(Player player, D20RollResult rollResult, int totalValue, boolean success) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) return;
        // ФИКС БАГА: Ранее на клиент отправлялся суммарный totalValue (с модификаторами и бонусами),
        // а otherRoll вычислялся через (getFinalRoll() - getAuraBonus()), что ломалось при активном
        // Благословении/Вдохновении. Теперь передаются чистые 3D-кубы через D20RollResult.toVisualDice().
        // Также убрана крит-подсветка nat 20/1 на обычных спасбросках (исход зависит только от итог >= СЛ).
        int outcome = success ? DiceRollVisual.OUTCOME_SUCCESS : DiceRollVisual.OUTCOME_FAIL;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer,
                new com.dndmod.dndmod.network.packet.SyncDiceRollPacket(
                        DiceRollVisual.SLOT_HUD_SAVING_THROW, outcome, false, rollResult.toVisualDice()));
    }
}

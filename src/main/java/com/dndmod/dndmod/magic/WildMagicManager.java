package com.dndmod.dndmod.magic;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket;
import com.dndmod.dndmod.spell.FeatureSpell;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class WildMagicManager {

    public static void checkAndTriggerSurge(ServerPlayer player, Spell spell) {
        if (player == null || spell == null) return;
        if (spell.getLevel() < 1 || spell instanceof FeatureSpell) return;

        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) return;
        if (data.getCharacterClass() != CharacterClass.SORCERER) return;
        if (!com.dndmod.dndmod.character.SubclassIdentifiers.WILD_MAGIC.equals(data.getCharacterSubclass())) return;

        int firstRoll = WeaponManager.roll(20);
        CombatLogManager.logAndSync("Проверка Волны дикой магии: d20 = " + firstRoll, player);

        if (firstRoll == 1) {
            int effectRoll = WeaponManager.roll(20);
            CombatLogManager.logAndSync("Срабатывает ВОЛНА ДИКОЙ МАГИИ! Бросок эффекта (d20) = " + effectRoll, player);
            applySurgeEffect(player, effectRoll, data);
        }
    }

    public static void applySurgeEffect(ServerPlayer player, int effect, CharacterData data) {
        switch (effect) {
            case 1 -> {
                // 1 Вы накладываете огненный шар [fireball] как заклинание 3-го уровня с центром на себе.
                Spell fireball = SpellRegistry.getSpell("fireball");
                if (fireball != null) {
                    fireball.cast(player, Collections.emptyList(), player.blockPosition(), 3);
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [1]: Огненный шар 3-го уровня с центром на себе!", player);
            }
            case 2 -> {
                // 2 Вы накладываете волшебную стрелу [magic missile] как заклинание 5-го уровня на случайные цели в пределах досягаемости заклинания.
                Spell mm = SpellRegistry.getSpell("magic_missile");
                if (mm != null) {
                    double range = Spell.getSpellRange(player, mm);
                    AABB box = player.getBoundingBox().inflate(range);
                    List<LivingEntity> potential = player.level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive());
                    List<LivingEntity> selected = new ArrayList<>();
                    if (!potential.isEmpty()) {
                        for (int i = 0; i < 7; i++) {
                            selected.add(potential.get(player.getRandom().nextInt(potential.size())));
                        }
                    }
                    mm.cast(player, selected, null, 5);
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [2]: Волшебная стрела 5-го уровня по случайным целям!", player);
            }
            case 3 -> {
                // 3 В течение следующей минуты вы имеете эффект регенерации.
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1200, 0));
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [3]: Эффект регенерации на 1 минуту!", player);
            }
            case 4 -> {
                // 4 Существа получают помеху к спасброскам от следующего заклинания в течение 1 минуты.
                DamageRelations.setStatusTick(player, "WildMagicSaveDisadvantageTicks", 1200);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [4]: Помеха к спасброскам от следующего заклинания!", player);
            }
            case 5 -> {
                // 5 Урон от следующего заклинания в течение 1 минуты будет максимальным.
                DamageRelations.setStatusTick(player, "WildMagicMaxDamageTicks", 1200);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [5]: Максимальный урон от следующего заклинания!", player);
            }
            case 6 -> {
                // 6 На вас накладывается заклинание увеличение
                Spell enlarge = SpellRegistry.getSpell("enlarge");
                if (enlarge != null) {
                    enlarge.cast(player, List.of(player), player.blockPosition(), 2);
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [6]: Заклинание Увеличение на себя!", player);
            }
            case 7 -> {
                // 7 На вас накладывается уменьшение
                Spell reduce = SpellRegistry.getSpell("reduce");
                if (reduce != null) {
                    reduce.cast(player, List.of(player), player.blockPosition(), 2);
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [7]: Заклинание Уменьшение на себя!", player);
            }
            case 8 -> {
                // 8 Вы восстанавливаете 2к10 хитов.
                int heal = WeaponManager.roll(10) + WeaponManager.roll(10);
                player.heal((float) heal);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [8]: Восстановлено " + heal + " ОЗ (2d10)!", player);
            }
            case 9 -> {
                // 9 Вы получаете на 1 минуту сопротивление всем видам урона.
                DamageRelations.setStatusTick(player, "WildMagicAllResistanceTicks", 1200);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [9]: Сопротивление всем видам урона на 1 минуту!", player);
            }
            case 10 -> {
                // 10 Вы становитесь невидимым на 1 минуту (оканчивается при атаке или сотворении заклинания).
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 1200, 0));
                player.getPersistentData().putBoolean("InvisibleBySpell", true);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [10]: Невидимость на 1 минуту!", player);
            }
            case 11 -> {
                // 11 Вы получаете +2 к КД
                DamageRelations.setStatusTick(player, "WildMagicAcBonusTicks", 1200);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [11]: +2 к КД на 1 минуту!", player);
            }
            case 12 -> {
                // 12 Вы восстанавливаете все потраченные единицы чародейства.
                data.setClassResourceCharges(data.getLevel());
                PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [12]: Восстановлены все единицы чародейства!", player);
            }
            case 13 -> {
                // 13 Вы используете заклинание туманный шаг в сторону в которую смотрите
                // ФИКС БАГА: Телепорт без проверки проходимости мог засунуть игрока в твёрдые блоки или лаву.
                // ПРИЧИНА СБОЯ: Координата бралась слепо на +6 блоков вдоль вектора взгляда.
                Vec3 look = player.getLookAngle().normalize();
                Vec3 origin = player.position();
                Vec3 safePos = origin;
                for (double step = 0.5; step <= 6.0; step += 0.5) {
                    Vec3 candidate = origin.add(look.scale(step));
                    BlockPos feetPos = BlockPos.containing(candidate);
                    BlockPos headPos = feetPos.above();
                    var feetState = player.level().getBlockState(feetPos);
                    var headState = player.level().getBlockState(headPos);
                    if (!feetState.getCollisionShape(player.level(), feetPos).isEmpty()
                            || !headState.getCollisionShape(player.level(), headPos).isEmpty()
                            || !feetState.getFluidState().isEmpty()) {
                        break;
                    }
                    safePos = new Vec3(feetPos.getX() + 0.5, feetPos.getY() + 0.1, feetPos.getZ() + 0.5);
                }
                player.teleportTo(safePos.x, safePos.y, safePos.z);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.0f);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [13]: Туманный шаг в направлении взгляда!", player);
            }
            case 14 -> {
                // 14 У вас ограничен вербальный компонент на минуту
                DamageRelations.setStatusTick(player, "WildMagicVerbalRestrictedTicks", 1200);
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [14]: Вербальный компонент ограничен на 1 минуту!", player);
            }
            case 15 -> {
                // 15 Вы восстанавливаете самую низкоуровневую ячейку заклинания, потраченную вами.
                // ФИКС БАГА: Off-by-one ошибка maxSlots[i - 1] вместо maxSlots[i].
                // ПРИЧИНА СБОЯ: Массив maxSlots имеет 1-based индексацию (индекс 0 всегда равен 0), из-за чего ячейки 1 уровня никогда не восстанавливались, а 2..5 сравнивались с неверным уровнем.
                int[] maxSlots = CharacterData.getMaxSpellSlots(data.getCharacterClass(), data.getCharacterSubclass(), data.getLevel());
                int restoredLevel = -1;
                for (int i = 1; i <= 5; i++) {
                    if (data.getCurrentSpellSlots(i) < maxSlots[i]) {
                        data.setCurrentSpellSlots(i, data.getCurrentSpellSlots(i) + 1);
                        restoredLevel = i;
                        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                        break;
                    }
                }
                if (restoredLevel != -1) {
                    CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [15]: Восстановлена ячейка заклинаний " + restoredLevel + "-го уровня!", player);
                } else {
                    CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [15]: Все ячейки заклинаний уже полны!", player);
                }
            }
            case 16 -> {
                // 16 Вы сразу восстанавливаете кулдаун C хотбара а так же атаку ближним оружием
                player.resetAttackStrengthTicker();
                player.getPersistentData().putInt("DndLayout2Cooldown", 0);
                int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
                PacketDistributor.sendToPlayer(player, new SyncLayoutCooldownsPacket(cd1, 0));
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [16]: Сброшен кулдаун атаки и хотбара C!", player);
            }
            case 17 -> {
                // 17 Вы и все существа в пределах 15 блоков от вас получаете на 1 минуту уязвимость колющему урону.
                AABB box = player.getBoundingBox().inflate(15.0);
                List<LivingEntity> list = player.level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive());
                for (LivingEntity entity : list) {
                    DamageRelations.setStatusTick(entity, "PiercingVulnerabilityTicks", 1200);
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [17]: Уязвимость к колющему урону всем в радиусе 15 блоков на 1 минуту!", player);
            }
            case 18 -> {
                // 18 вокруг вас призываются d4 вексов на 1 минуту
                int count = WeaponManager.roll(4);
                for (int i = 0; i < count; i++) {
                    Vex vex = EntityType.VEX.create(player.level());
                    if (vex != null) {
                        vex.moveTo(player.getX() + (player.getRandom().nextDouble() - 0.5) * 3, player.getY() + 0.5, player.getZ() + (player.getRandom().nextDouble() - 0.5) * 3, player.getYRot(), player.getXRot());
                        vex.getPersistentData().putInt("WildMagicSummonTicks", 1200);
                        player.level().addFreshEntity(vex);
                    }
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [18]: Призвано " + count + " вексов на 1 минуту!", player);
            }
            case 19 -> {
                // 19 вокруг вас призываются d4 эллеев на 1 минуту
                int count = WeaponManager.roll(4);
                for (int i = 0; i < count; i++) {
                    Allay allay = EntityType.ALLAY.create(player.level());
                    if (allay != null) {
                        allay.moveTo(player.getX() + (player.getRandom().nextDouble() - 0.5) * 3, player.getY() + 0.5, player.getZ() + (player.getRandom().nextDouble() - 0.5) * 3, player.getYRot(), player.getXRot());
                        allay.getPersistentData().putInt("WildMagicSummonTicks", 1200);
                        player.level().addFreshEntity(allay);
                    }
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [19]: Призвано " + count + " эллея на 1 минуту!", player);
            }
            case 20 -> {
                // 20 вокруг вас в радиусе 20 блоков на всех накладывается слепота.
                AABB box = player.getBoundingBox().inflate(20.0);
                List<LivingEntity> list = player.level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive());
                for (LivingEntity entity : list) {
                    entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 1200, 0));
                }
                CombatLogManager.logAndSync(player.getName().getString() + " вызывает Волну дикой магии [20]: Слепота на всех существ в радиусе 20 блоков на 1 минуту!", player);
            }
        }
    }
}

package com.dndmod.dndmod.ai;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Менеджер группового оповещения D&D мода.
 *
 * Когда моб из отслеживаемой группы (пиглины, злодеяне) САМ визуально обнаруживает
 * игрока (проходит FOV-проверку MobStealthManager, без форс-знания/раскрытия атакой)
 * и удерживает эту осведомлённость 6 секунд подряд, он "созывает" сородичей своей
 * группы, находящихся в пределах ИХ СОБСТВЕННОЙ максимальной дистанции обнаружения
 * (атрибут FOLLOW_RANGE) от призывающего моба. Созванные союзники бегут к точке
 * обнаружения игрока (если она в пределах их дистанции обнаружения) либо к самому
 * призывающему мобу (если нет) — с небольшим случайным разбросом, чтобы не сходиться
 * в одну точку.
 */
public class MobGroupAlertManager {

    private MobGroupAlertManager() {}

    /** Отслеживаемые группы сородичей. */
    public enum Group { PIGLIN, ILLAGER }

    /** Сколько тиков непрерывной осведомлённости должно пройти до созыва (6 секунд). */
    private static final int ALERT_DELAY_TICKS = 120;
    /** Радиус поиска потенциальных союзников вокруг призывающего моба. */
    private static final double ALLY_SEARCH_RADIUS = 64.0;
    /** Резервная дистанция обнаружения, если у моба нет атрибута FOLLOW_RANGE. */
    private static final double FALLBACK_DETECTION_RANGE = 16.0;
    /** Случайный разброс точки назначения, чтобы союзники не сходились в один блок. */
    private static final double DESTINATION_JITTER = 3.0;

    private static final String SEEN_TICK = "DndGroupSeenTick";
    private static final String ALERTED = "DndGroupAlerted";

    /** Определяет группу моба, или null если моб не входит ни в одну отслеживаемую группу. */
    public static Group groupOf(Mob mob) {
        if (mob instanceof Piglin || mob instanceof PiglinBrute) return Group.PIGLIN;
        if (mob instanceof Evoker || mob instanceof Pillager || mob instanceof Vindicator
                || mob instanceof Ravager || mob instanceof Vex || mob instanceof Witch) return Group.ILLAGER;
        return null;
    }

    /** Вызывается из onLivingChangeTarget, когда моб САМ (не через reveal/force-know) впервые видит игрока. */
    public static void onMobSpottedPlayer(Mob mob, Player player) {
        if (groupOf(mob) == null) return;
        CompoundTag tag = mob.getPersistentData();
        if (!tag.contains(SEEN_TICK)) {
            tag.putLong(SEEN_TICK, mob.level().getGameTime());
        }
    }

    /** Вызывается при потере мобом цели-игрока — сбрасывает таймер осведомлённости. */
    public static void onMobLostTarget(Mob mob) {
        if (groupOf(mob) == null) return;
        CompoundTag tag = mob.getPersistentData();
        tag.remove(SEEN_TICK);
        tag.remove(ALERTED);
    }

    /** Вызывается каждый тик моба: проверяет истечение 6 секунд осведомлённости и созывает союзников. */
    public static void tick(Mob mob) {
        Group group = groupOf(mob);
        if (group == null) return;

        CompoundTag tag = mob.getPersistentData();
        if (!(mob.getTarget() instanceof Player player)) return;
        if (!tag.contains(SEEN_TICK) || tag.getBoolean(ALERTED)) return;

        long elapsed = mob.level().getGameTime() - tag.getLong(SEEN_TICK);
        if (elapsed < ALERT_DELAY_TICKS) return;

        tag.putBoolean(ALERTED, true);
        alertNearbyAllies(mob, group, player);
    }

    private static void alertNearbyAllies(Mob caller, Group group, Player player) {
        Level level = caller.level();
        List<Mob> allies = level.getEntitiesOfClass(
                Mob.class,
                caller.getBoundingBox().inflate(ALLY_SEARCH_RADIUS),
                candidate -> candidate != caller && candidate.isAlive()
                        && candidate.getTarget() == null
                        && groupOf(candidate) == group
        );

        Vec3 playerPos = player.position();
        for (Mob ally : allies) {
            double detectionRange = ally.getAttribute(Attributes.FOLLOW_RANGE) != null
                    ? ally.getAttributeValue(Attributes.FOLLOW_RANGE)
                    : FALLBACK_DETECTION_RANGE;

            if (ally.distanceTo(caller) > detectionRange) continue;

            Vec3 destination = ally.position().distanceTo(playerPos) <= detectionRange
                    ? playerPos
                    : caller.position();
            destination = jitter(destination);

            MobStealthManager.updateLastKnownPosition(ally, destination);
            MobStealthManager.activateLKPPursuit(ally);
        }
    }

    /** Случайное горизонтальное смещение точки назначения, чтобы союзники не сходились в один блок. */
    private static Vec3 jitter(Vec3 point) {
        double dx = (Math.random() * 2.0 - 1.0) * DESTINATION_JITTER;
        double dz = (Math.random() * 2.0 - 1.0) * DESTINATION_JITTER;
        return point.add(dx, 0.0, dz);
    }
}

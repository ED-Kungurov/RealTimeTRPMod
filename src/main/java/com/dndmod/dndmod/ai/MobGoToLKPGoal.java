package com.dndmod.dndmod.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Goal: двигаться к последней известной позиции (LKP) игрока когда цель потеряна из виду.
 *
 * Аналог поведения скелета (который идёт к месту где видел игрока),
 * но применяется ко ВСЕМ агрессивным и нейтральным (спровоцированным) мобам.
 *
 * Приоритет 4 — ниже атаки (1-3), но выше случайного патруля (5+).
 * Прерывается как только моб снова находит цель (canContinueToUse() вернёт false).
 *
 * Таймаут: если до LKP дошли (навигация завершена) или прошло слишком много времени —
 * LKP очищается и моб возвращается к патрулю.
 */
public class MobGoToLKPGoal extends Goal {

    private static final int MAX_STUCK_TICKS = 100;   // 5 сек стояния на месте = отказ
    private final Mob mob;
    private int ticksAttempting = 0;
    private Vec3 lastPos       = null;
    private int stuckTicks      = 0;

    private Vec3 currentLkp = null;
    private Vec3 rawLkp = null;

    public MobGoToLKPGoal(Mob mob) {
        this.mob = mob;
        // Занимаем только флаг MOVE чтобы не мешать LOOK и JUMP
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // Запускаем только если: LKP активен, нет активной цели, LKP данные свежие
        return MobStealthManager.getLKPActive(mob)
                && mob.getTarget() == null
                && MobStealthManager.hasRecentLKP(mob);
    }

    @Override
    public boolean canContinueToUse() {
        // Прекращаем если моб снова нашёл цель
        if (mob.getTarget() != null) return false;
        // Прекращаем если LKP протух или деактивирован
        if (!MobStealthManager.getLKPActive(mob)) return false;
        // Прекращаем если навигация завершила маршрут (дошли до точки)
        if (mob.getNavigation().isDone()) return false;
        return true;
    }

    @Override
    public void start() {
        Vec3 lkp = MobStealthManager.getLKP(mob);
        if (lkp != null) {
            this.rawLkp = lkp;
            this.currentLkp = getRandomLkpNear(lkp);
            mob.getNavigation().moveTo(currentLkp.x, currentLkp.y, currentLkp.z, 1.0);
            ticksAttempting = 0;
            lastPos = mob.position();
            stuckTicks = 0;
        } else {
            // LKP нет — немедленно деактивируем
            MobStealthManager.clearLKP(mob);
        }
    }

    @Override
    public void tick() {
        ticksAttempting++;
        Vec3 cur = mob.position();

        // ФИКС БАГА: Моб продолжал двигаться к старой LKP-позиции и игнорировал новые групповые оповещения или обновление положения цели.
        // ПРИЧИНА СБОЯ: Путь рассчитывался только один раз при запуске Goal в методе start(). Если LKP обновлялся, запущенный Goal не перестраивал маршрут.
        // РЕШЕНИЕ: Каждые несколько тиков проверяем, изменились ли координаты LKP, и если да — обновляем навигационный путь моба.
        Vec3 freshLkp = MobStealthManager.getLKP(mob);
        if (freshLkp != null && (rawLkp == null || freshLkp.distanceToSqr(rawLkp) > 0.01)) {
            this.rawLkp = freshLkp;
            this.currentLkp = getRandomLkpNear(freshLkp);
            mob.getNavigation().moveTo(currentLkp.x, currentLkp.y, currentLkp.z, 1.0);
            stuckTicks = 0;
        }

        // Проверка на "застрял"
        if (lastPos != null && cur.distanceToSqr(lastPos) < 0.04) {
            stuckTicks++;
        } else {
            stuckTicks = 0;
        }
        lastPos = cur;

        // Если застрял слишком долго или истёк таймер — сдаёмся
        if (stuckTicks > MAX_STUCK_TICKS) {
            MobStealthManager.clearLKP(mob);
            mob.getNavigation().stop();
        }
    }

    @Override
    public void stop() {
        MobStealthManager.clearLKP(mob);
        mob.getNavigation().stop();
    }

    @Override
    public boolean isInterruptable() {
        // Может быть прервана более приоритетными целями (атака, убегание)
        return true;
    }

    private Vec3 getRandomLkpNear(Vec3 lkp) {
        // ФИКС ИЗЛИШНЕ ТОЧНОЙ ПОГОНИ: Мобы шли строем ровно в одну координату LKP, что делало их поведение предсказуемым и неестественным.
        // ПРИЧИНА: Ранее использовалась точная позиция игрока (LKP) без какого-либо разброса.
        // РЕШЕНИЕ: Моб выбирает случайную безопасную точку (на суше, без лавы/опасности падения) в радиусе 4 блоков по горизонтали и 2 блоков по вертикали от LKP.
        if (mob instanceof net.minecraft.world.entity.PathfinderMob pmob) {
            Vec3 randomPos = net.minecraft.world.entity.ai.util.LandRandomPos.getPosTowards(pmob, 4, 2, lkp);
            if (randomPos != null) {
                return randomPos;
            }
        }
        return lkp;
    }
}

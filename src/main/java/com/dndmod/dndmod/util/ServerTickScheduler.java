package com.dndmod.dndmod.util;

import com.dndmod.dndmod.DnDMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Единый серверный планировщик отложенных задач на тиках Minecraft.
 * Заменяет настенные потоковые планировщики, чтобы задачи уважали паузу одиночной игры,
 * не выполнялись вне серверного тика и не утекали при остановке сервера.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class ServerTickScheduler {

    private record ScheduledTask(long runTick, Runnable action) {}

    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static long currentTick = 0L;

    private ServerTickScheduler() {
    }

    public static synchronized void schedule(int delayTicks, Runnable action) {
        if (action == null) {
            return;
        }
        long targetTick = currentTick + Math.max(1, delayTicks);
        TASKS.add(new ScheduledTask(targetTick, action));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        List<Runnable> due = null;
        synchronized (ServerTickScheduler.class) {
            currentTick++;
            if (!TASKS.isEmpty()) {
                Iterator<ScheduledTask> it = TASKS.iterator();
                while (it.hasNext()) {
                    ScheduledTask task = it.next();
                    if (task.runTick <= currentTick) {
                        if (due == null) {
                            due = new ArrayList<>();
                        }
                        due.add(task.action);
                        it.remove();
                    }
                }
            }
        }
        if (due != null) {
            for (Runnable action : due) {
                try {
                    action.run();
                } catch (Exception e) {
                    DnDMod.LOGGER.error("Error executing scheduled server tick task", e);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        synchronized (ServerTickScheduler.class) {
            TASKS.clear();
            currentTick = 0L;
        }
    }
}

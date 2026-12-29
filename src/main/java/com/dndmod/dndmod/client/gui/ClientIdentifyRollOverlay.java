package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.dice.HudDiceTrayManager;
import com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket;
import com.dndmod.dndmod.weapon.DiceRollVisual;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Отрисовывает 3D-кубы проверок ремесла/опознавания поверх открытых контейнеров
 * (наковальня, стол зачарования, зельеварка, инвентарь) без текстовых плашек на экране.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientIdentifyRollOverlay {

    private ClientIdentifyRollOverlay() {
    }

    /**
     * Совместимость со старым пакетом SyncIdentifyRollResultPacket: конвертирует в 3D-бросок HudDiceTrayManager.
     */
    public static void show(SyncIdentifyRollResultPacket packet) {
        if (packet == null) {
            return;
        }
        List<DiceRollVisual.DieEntry> dice = new ArrayList<>(4);
        int chosen = Math.max(1, Math.min(20, packet.chosenDie()));
        dice.add(new DiceRollVisual.DieEntry(20, chosen, DiceRollVisual.ROLE_PRIMARY));
        if (packet.die2() != -1 && packet.die1() > 0 && packet.die2() > 0) {
            int other = (packet.die1() == packet.chosenDie()) ? packet.die2() : packet.die1();
            dice.add(new DiceRollVisual.DieEntry(20, Math.max(1, Math.min(20, other)), DiceRollVisual.ROLE_DISCARDED));
        }
        if (packet.bonusD6() > 0) {
            dice.add(new DiceRollVisual.DieEntry(6, Math.max(1, Math.min(6, packet.bonusD6())), DiceRollVisual.ROLE_BONUS));
        }
        boolean isOk = (packet.newlyRevealed() >= 0) ? (packet.newlyRevealed() > 0) : packet.success();
        int outcome = packet.isCritSuccess()
                ? DiceRollVisual.OUTCOME_CRIT_SUCCESS
                : (isOk ? DiceRollVisual.OUTCOME_SUCCESS : DiceRollVisual.OUTCOME_FAIL);
        HudDiceTrayManager.pushRoll(DiceRollVisual.SLOT_INTERFACE_OVERLAY, outcome, true, dice);
    }

    public static void tick() {
        // Таймер жизни 3D-кубов управляется напрямую через Util.getMillis() в HudDiceTrayManager
    }

    public static void reset() {
        HudDiceTrayManager.reset();
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);
        HudDiceTrayManager.renderOverScreen(g, event.getScreen());
        g.pose().popPose();
    }
}

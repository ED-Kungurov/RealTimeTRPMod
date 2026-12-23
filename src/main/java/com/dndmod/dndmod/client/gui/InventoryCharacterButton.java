package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.ClientCharacterData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.ref.WeakReference;

/**
 * Добавляет кнопку "D&D" в экран инвентаря и "Combat Log" в меню паузы.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class InventoryCharacterButton {

    private static WeakReference<Screen> cachedScreenRef = new WeakReference<>(null);
    private static WeakReference<Button> cachedDndButtonRef = new WeakReference<>(null);

    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof PauseScreen pauseScreen) {
            Button combatLogButton = Button.builder(
                    Component.translatable("gui.dndmod.combat_log"),
                    btn -> Minecraft.getInstance().setScreen(new CombatLogScreen(pauseScreen))
            ).pos(pauseScreen.width - 110, 10).size(100, 20).build();
            event.addListener(combatLogButton);

            if (com.dndmod.dndmod.client.ClientEditorState.isEditorEnabled()) {
                Button editorButton = Button.builder(
                        Component.translatable("gui.dndmod.ability_editor"),
                        btn -> Minecraft.getInstance().setScreen(new SpellEditorScreen(pauseScreen))
                ).pos(pauseScreen.width - 110, 34).size(100, 20).build();
                event.addListener(editorButton);
            }
            return;
        }

        boolean isSurvival = screen instanceof InventoryScreen;
        boolean isCreative = screen instanceof CreativeModeInventoryScreen;
        if ((!isSurvival && !isCreative) || !ClientCharacterData.characterCreated) {
            return;
        }

        AbstractContainerScreen<?> containerScreen = (AbstractContainerScreen<?>) screen;
        int guiLeft = containerScreen.getGuiLeft();
        int guiTop = containerScreen.getGuiTop();
        int btnX = isSurvival ? (guiLeft + 5) : (guiLeft - 35);
        int btnY = isSurvival ? (guiTop - 20) : (guiTop + 10);

        Button dndButton = Button.builder(
                Component.literal("D&D"),
                btn -> Minecraft.getInstance().setScreen(new CharacterSheetScreen(screen))
        ).pos(btnX, btnY).size(30, 20).build();

        cachedScreenRef = new WeakReference<>(screen);
        cachedDndButtonRef = new WeakReference<>(dndButton);
        event.addListener(dndButton);
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        Screen screen = event.getScreen();
        boolean isSurvival = screen instanceof InventoryScreen;
        boolean isCreative = screen instanceof CreativeModeInventoryScreen;
        if (!isSurvival && !isCreative) return;

        Button btn = (cachedScreenRef.get() == screen) ? cachedDndButtonRef.get() : null;
        if (btn == null) return;

        AbstractContainerScreen<?> containerScreen = (AbstractContainerScreen<?>) screen;
        int guiLeft = containerScreen.getGuiLeft();
        int guiTop = containerScreen.getGuiTop();
        btn.setX(isSurvival ? (guiLeft + 5) : (guiLeft - 35));
        btn.setY(isSurvival ? (guiTop - 20) : (guiTop + 10));
    }
}

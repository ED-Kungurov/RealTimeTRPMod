package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.gui.studio.StudioTheme;
import com.dndmod.dndmod.client.gui.vector.StudioFont;
import com.dndmod.dndmod.client.gui.vector.VectorRenderer;
import com.dndmod.dndmod.network.packet.CastSpellPacket;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Компактное модальное окно выбора подварианта при касте способности
 * (например, Chromatic Orb — стихия, Fire Shield — тепло/холод, Enhance Ability — характеристика).
 */
public class CastOptionSelectionScreen extends Screen {

    private final DataDrivenSpell spell;
    private final List<Integer> targetEntityIds;
    private final BlockPos targetBlockPos;
    private final int castLevel;
    private final List<SpellDefinition.CastOptionSpec> options;
    private int hoveredIndex = -1;

    public CastOptionSelectionScreen(DataDrivenSpell spell, List<Integer> targetEntityIds,
                                     BlockPos targetBlockPos, int castLevel) {
        super(Component.literal(spell.getName()));
        this.spell = spell;
        this.targetEntityIds = targetEntityIds;
        this.targetBlockPos = targetBlockPos;
        this.castLevel = castLevel;
        this.options = spell.getCastOptions();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private float[] panelBounds() {
        float pw = VectorRenderer.physWidth();
        float ph = VectorRenderer.physHeight();
        float w = Math.min(460.0f, Math.max(300.0f, pw * 0.42f));
        float rowH = 38.0f;
        float gap = 6.0f;
        float headerH = 54.0f;
        float footerH = 34.0f;
        int visible = Math.min(options.size(), 9);
        float h = headerH + visible * rowH + Math.max(0, visible - 1) * gap + footerH;
        float x = Math.round((pw - w) * 0.5f);
        float y = Math.round((ph - h) * 0.5f);
        return new float[]{x, y, w, h, headerH, rowH, gap};
    }

    private void choose(int index) {
        if (index < 0 || index >= options.size()) return;
        SpellDefinition.CastOptionSpec opt = options.get(index);
        this.onClose();
        com.dndmod.dndmod.client.fp.FpSpellCastController.get().triggerCast(spell);
        com.dndmod.dndmod.client.fp.FpClassAbilityController.get().triggerAbility(spell);
        PacketDistributor.sendToServer(new CastSpellPacket(
                spell.getId(), targetEntityIds, targetBlockPos, castLevel, opt.optionId
        ));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float mx = VectorRenderer.toPhys(mouseX);
        float my = VectorRenderer.toPhys(mouseY);
        float[] b = panelBounds();
        float px = b[0], py = b[1], pw = b[2], ph = b[3];
        float headerH = b[4], rowH = b[5], gap = b[6];

        VectorRenderer.beginPhysical(g);
        try {
            VectorRenderer.fillRect(g, 0, 0, VectorRenderer.physWidth(), VectorRenderer.physHeight(), 0x70000000);
            VectorRenderer.fillRect(g, px, py, pw, ph, StudioTheme.BG_PANEL);
            VectorRenderer.drawRoundedBorder(g, px, py, pw, ph, 0.0f, 1.0f, StudioTheme.BORDER_DEFAULT);

            // Header
            VectorRenderer.fillRect(g, px, py, pw, 3.0f, StudioTheme.BTN_PRIMARY);
            StudioFont.drawCentered(g, StudioFont.trimToWidth(spell.getName(), pw - 24.0f, 17.0f, true),
                    px + pw * 0.5f, py + 12.0f, 17.0f, StudioTheme.TEXT_PRIMARY, true);
            String hint = Component.translatable("gui.dndmod.cast_option.hint").getString();
            StudioFont.drawCentered(g, StudioFont.trimToWidth(hint, pw - 24.0f, 12.0f, false),
                    px + pw * 0.5f, py + 32.0f, 12.0f, StudioTheme.TEXT_MUTED, false);

            hoveredIndex = -1;
            int count = Math.min(options.size(), 9);
            float ry = py + headerH;
            for (int i = 0; i < count; i++) {
                SpellDefinition.CastOptionSpec opt = options.get(i);
                float rx = px + 14.0f;
                float rw = pw - 28.0f;
                boolean hover = mx >= rx && mx <= rx + rw && my >= ry && my <= ry + rowH;
                if (hover) hoveredIndex = i;

                int bg = hover ? StudioTheme.BTN_PRIMARY : StudioTheme.BG_SURFACE;
                int border = hover ? StudioTheme.BTN_PRIMARY_HOVER : StudioTheme.BORDER_DEFAULT;
                VectorRenderer.fillRect(g, rx, ry, rw, rowH, bg);
                VectorRenderer.drawRoundedBorder(g, rx, ry, rw, rowH, 0.0f, 1.0f, border);

                // Hotkey badge
                VectorRenderer.fillRect(g, rx + 8.0f, ry + 8.0f, 22.0f, 22.0f, hover ? 0x40FFFFFF : StudioTheme.BG_TOOLBAR);
                StudioFont.drawCentered(g, String.valueOf(i + 1), rx + 19.0f, ry + 12.0f, 13.0f, StudioTheme.TEXT_PRIMARY, true);

                String label = (opt.label != null && !opt.label.isBlank()) ? opt.label : opt.optionId;
                StudioFont.draw(g, StudioFont.trimToWidth(label, rw - 48.0f, 14.0f, hover),
                        rx + 38.0f, ry + 12.0f, 14.0f, StudioTheme.TEXT_PRIMARY, hover);
                ry += rowH + gap;
            }

            String cancel = Component.translatable("gui.dndmod.cast_option.cancel").getString();
            StudioFont.drawCentered(g, cancel, px + pw * 0.5f, py + ph - 22.0f, 12.0f, StudioTheme.TEXT_MUTED, false);
        } finally {
            VectorRenderer.endPhysical(g);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        float mx = VectorRenderer.toPhys(mouseX);
        float my = VectorRenderer.toPhys(mouseY);
        float[] b = panelBounds();
        float px = b[0], py = b[1], pw = b[2];
        float headerH = b[4], rowH = b[5], gap = b[6];
        int count = Math.min(options.size(), 9);
        float ry = py + headerH;
        for (int i = 0; i < count; i++) {
            float rx = px + 14.0f;
            float rw = pw - 28.0f;
            if (mx >= rx && mx <= rx + rw && my >= ry && my <= ry + rowH) {
                choose(i);
                return true;
            }
            ry += rowH + gap;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int idx = keyCode - GLFW.GLFW_KEY_1;
            if (idx < options.size()) {
                choose(idx);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}

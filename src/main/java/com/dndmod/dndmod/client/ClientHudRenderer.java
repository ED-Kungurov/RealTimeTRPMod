package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.character.CreatureSize;
import com.dndmod.dndmod.character.DragonAncestry;
import com.dndmod.dndmod.character.MobAbilityScores;
import com.dndmod.dndmod.character.MobDangerRating;
import com.dndmod.dndmod.character.MobStats;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ClientHudRenderer {

    private static final ResourceLocation D6_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d6_active.png");
    private static final ResourceLocation D6_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d6_spent.png");
    private static final ResourceLocation D8_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d8_active.png");
    private static final ResourceLocation D8_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d8_spent.png");
    private static final ResourceLocation D10_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d10_active.png");
    private static final ResourceLocation D10_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d10_spent.png");

    private static final ResourceLocation RAGE_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/rage_active.png");
    private static final ResourceLocation RAGE_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/rage_spent.png");

    private static final ResourceLocation BARD_D6_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d6_active.png");
    private static final ResourceLocation BARD_D6_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d6_spent.png");
    private static final ResourceLocation BARD_D8_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d8_active.png");
    private static final ResourceLocation BARD_D8_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d8_spent.png");
    private static final ResourceLocation BARD_D10_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d10_active.png");
    private static final ResourceLocation BARD_D10_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d10_spent.png");

    private static final ResourceLocation METAMAGIC_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/metamagic_active.png");
    private static final ResourceLocation METAMAGIC_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/metamagic_spent.png");

    private static final ResourceLocation DIVINITY_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/divinity_active.png");
    private static final ResourceLocation DIVINITY_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/divinity_spent.png");

    private static final ResourceLocation WILD_SHAPE_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/wild_shape_active.png");
    private static final ResourceLocation WILD_SHAPE_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/wild_shape_spent.png");

    private static final ResourceLocation WIZARD_RECOVERY_ACTIVE = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/wizard_recovery_active.png");
    private static final ResourceLocation WIZARD_RECOVERY_SPENT = ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/wizard_recovery_spent.png");

    private static final ResourceLocation HOTBAR_OFFHAND_LEFT_SPRITE = ResourceLocation.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final ResourceLocation HOTBAR_SELECTION_SPRITE = ResourceLocation.withDefaultNamespace("hud/hotbar_selection");

    private static final int[] DIE_ROLL_THRESHOLDS = {0, 1, 2, 3, 5, 7, 9, 12, 15, 19, 24, 30, 40};

    @SubscribeEvent
    public static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof ArmorStand chair && chair.isInvisible()) {
            String path = event.getName().getPath();
            if ("mount_health".equals(path) || "mount_jump".equals(path) || "vehicle_health".equals(path)) {
                event.setCanceled(true);
                return;
            }
        }

        if (ClientDeathSaveData.active) {
            var name = event.getName();
            if (name.equals(VanillaGuiLayers.PLAYER_HEALTH)
                    || name.equals(VanillaGuiLayers.FOOD_LEVEL)
                    || name.equals(VanillaGuiLayers.ARMOR_LEVEL)
                    || name.equals(VanillaGuiLayers.EXPERIENCE_BAR)
                    || name.equals(VanillaGuiLayers.HOTBAR)
                    || name.equals(VanillaGuiLayers.AIR_LEVEL)
                    || name.equals(VanillaGuiLayers.CROSSHAIR)) {
                event.setCanceled(true);
                return;
            }
        }

        if (ClientMageHandController.isActive()) {
            var name = event.getName();
            if (name.equals(VanillaGuiLayers.HOTBAR)
                    || name.equals(VanillaGuiLayers.FOOD_LEVEL)
                    || name.equals(VanillaGuiLayers.EXPERIENCE_BAR)
                    || name.equals(VanillaGuiLayers.ARMOR_LEVEL)
                    || name.equals(VanillaGuiLayers.AIR_LEVEL)) {
                event.setCanceled(true);
                return;
            }
            if (name.equals(VanillaGuiLayers.PLAYER_HEALTH)) {
                event.setCanceled(true);
                renderCustomHealthBar(event.getGuiGraphics());
                return;
            }
        }

        if (mc.player != null && event.getName().equals(VanillaGuiLayers.HOTBAR) && !ClientDeathSaveData.active) {
            ClientDarknessRenderer.renderFullscreenVeil(event.getGuiGraphics(), mc);
        }
        if (mc.player != null && event.getName().equals(VanillaGuiLayers.CROSSHAIR)
                && ClientDarknessRenderer.getDarknessAlpha() > 0.35F) {
            event.setCanceled(true);
            return;
        }

        if (ClientCharacterData.characterCreated) {
            if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH)) {
                event.setCanceled(true);
                // ФИКС БАГА: Кастомная полоса ХП отображалась в режимах Креатива и Наблюдателя (Spectator).
                // ПРИЧИНА СБОЯ: В NeoForge 1.21.1 событие RenderGuiLayerEvent.Pre для VanillaGuiLayers.PLAYER_HEALTH
                // вызывается до внутренней ванильной проверки mc.gameMode.canHurtPlayer(), а здесь не проверялся игровой режим.
                if (shouldRenderHealthBar(mc)) {
                    renderCustomHealthBar(event.getGuiGraphics());
                }
            } else if (event.getName().equals(VanillaGuiLayers.ARMOR_LEVEL)
                    || event.getName().equals(VanillaGuiLayers.AIR_LEVEL)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderGuiLayerPost(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.HOTBAR)) return;

        GuiGraphics g = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        HudResourceAnimator.beginFrame(mc);
        renderSpellSlots(g);
        renderClassResources(g, mc);
        renderInspiredIcon(g);
        renderOffhandIndicator(g);
        renderConcentrationSlot(g);
        HudResourceAnimator.renderParticles(g);

        RenderSystem.depthMask(false);
        renderAllEdgeOverlays(g, mc);
        RenderSystem.depthMask(true);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        if (ClientDeathSaveData.active) {
            renderDeathSavesOverlay(event.getGuiGraphics());
            return;
        }

        renderDamageRelationsOverlay(event.getGuiGraphics());
        com.dndmod.dndmod.client.dice.HudDiceTrayManager.renderHud(event.getGuiGraphics());
        if (ClientMageHandController.isActive()) {
            renderMageHandHotbar(event.getGuiGraphics(), mc);
        } else {
            renderActiveMetamagicHotbarBorder(event.getGuiGraphics());
            ClientDarknessRenderer.renderHotbarSmokeOverlay(event.getGuiGraphics(), mc);
        }
        XpNotificationManager.render(event.getGuiGraphics());

        boolean usingSpyglass = (mc.player.isUsingItem() && mc.player.getUseItem().is(Items.SPYGLASS)) || ClientModEvents.isPhantomEyesActive;
        if (!usingSpyglass) return;

        double lookRange = ClientCharacterData.hasSubclassOption("aspect_eagle") ? 128.0D : 64.0D;
        Entity target = getEntityLookTarget(mc, lookRange);
        if (target == null) return;

        UUID uuid = target.getUUID();
        if (ClientCharacterData.successfulAnalyses.contains(uuid) || ClientCharacterData.failedAnalyses.contains(uuid)) {
            renderAnalysisTooltip(event.getGuiGraphics(), target);
        }
    }

    public static void drawRoman(GuiGraphics guiGraphics, int level, int x, int y, int color) {
        boolean[][] glyph = switch (level) {
            case 1 -> new boolean[][]{
                {true, true, true},
                {false, true, false},
                {false, true, false},
                {false, true, false},
                {true, true, true}
            };
            case 2 -> new boolean[][]{
                {true, true, true, true, true},
                {false, true, false, true, false},
                {false, true, false, true, false},
                {false, true, false, true, false},
                {true, true, true, true, true}
            };
            case 3 -> new boolean[][]{
                {true, true, true, true, true, true, true},
                {false, true, false, true, false, true, false},
                {false, true, false, true, false, true, false},
                {false, true, false, true, false, true, false},
                {true, true, true, true, true, true, true}
            };
            case 4 -> new boolean[][]{
                {true, true, true, false, true, false, true},
                {false, true, false, false, true, false, true},
                {false, true, false, false, true, false, true},
                {false, true, false, false, false, true, false},
                {true, true, true, false, false, true, false}
            };
            case 5 -> new boolean[][]{
                {true, false, true},
                {true, false, true},
                {true, false, true},
                {false, true, false},
                {false, true, false}
            };
            case 6 -> new boolean[][]{
                {true, false, true, false, true},
                {true, false, true, false, true},
                {true, false, true, false, true},
                {false, true, false, false, true},
                {false, true, false, false, true}
            };
            case 7 -> new boolean[][]{
                {true, false, true, false, true, false, true},
                {true, false, true, false, true, false, true},
                {true, false, true, false, true, false, true},
                {false, true, false, false, true, false, true},
                {false, true, false, false, true, false, true}
            };
            case 8 -> new boolean[][]{
                {true, false, true, false, true, true, true},
                {true, false, true, false, true, true, true},
                {true, false, true, false, true, true, true},
                {false, true, false, false, true, true, true},
                {false, true, false, false, true, true, true}
            };
            case 9 -> new boolean[][]{
                {true, false, true, false, true},
                {true, false, true, false, true},
                {true, false, false, true, false},
                {true, false, true, false, true},
                {true, false, true, false, true}
            };
            case 10 -> new boolean[][]{
                {true, false, true},
                {true, false, true},
                {false, true, false},
                {true, false, true},
                {true, false, true}
            };
            default -> null;
        };
        if (glyph == null) return;

        for (int r = 0; r < glyph.length; r++) {
            for (int c = 0; c < glyph[r].length; c++) {
                if (glyph[r][c]) {
                    guiGraphics.fill(x + c, y + r, x + c + 1, y + r + 1, color);
                }
            }
        }
    }

    private static int getRomanWidth(int level) {
        return switch (level) {
            case 1, 5, 10 -> 3;
            case 2, 6, 9 -> 5;
            case 3, 4, 7, 8 -> 7;
            default -> 0;
        };
    }

    public static void drawSlot(GuiGraphics guiGraphics, int x, int y, boolean isActive, boolean isDimmed) {
        int highlight;
        int base;
        int shadow;
        if (isActive) {
            highlight = isDimmed ? 0xFF22245C : 0xFF525CE0;
            base      = isDimmed ? 0xFF181B42 : 0xFF3B44B7;
            shadow    = isDimmed ? 0xFF0D0F2E : 0xFF242B8C;
        } else {
            shadow    = isDimmed ? 0xFF0A0A0A : 0xFF1A1A1A;
            base      = isDimmed ? 0xFF141414 : 0xFF2E2E2E;
            highlight = isDimmed ? 0xFF202020 : 0xFF404040;
            int tmp = highlight;
            highlight = shadow;
            shadow = tmp;
        }
        guiGraphics.fill(x, y, x + 1, y + 1, highlight);
        guiGraphics.fill(x + 1, y, x + 2, y + 1, highlight);
        guiGraphics.fill(x + 2, y, x + 3, y + 1, base);
        guiGraphics.fill(x, y + 1, x + 1, y + 2, highlight);
        guiGraphics.fill(x + 1, y + 1, x + 2, y + 2, base);
        guiGraphics.fill(x + 2, y + 1, x + 3, y + 2, shadow);
        guiGraphics.fill(x, y + 2, x + 1, y + 3, base);
        guiGraphics.fill(x + 1, y + 2, x + 2, y + 3, shadow);
        guiGraphics.fill(x + 2, y + 2, x + 3, y + 3, shadow);
    }

    private static boolean isCreativeOrSpectator(Minecraft mc) {
        return mc == null || mc.player == null || mc.player.isCreative() || mc.player.isSpectator();
    }

    private static void renderSpellSlots(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        if (isCreativeOrSpectator(mc) || !ClientCharacterData.characterCreated) return;

        boolean hasSlots = false;
        for (int i = 1; i <= 5; i++) {
            if (ClientCharacterData.getMaxSpellSlots(i) > 0 || ClientCharacterData.getCurrentSpellSlots(i) > 0) {
                hasSlots = true;
                break;
            }
        }
        if (!hasSlots) return;

        boolean isHoldingLeveledSpell = false;
        int spellBaseLevel = 0;
        String heldSpellId = "";
        boolean isHoldingSlotRestoreSelector = false;
        ItemStack stack = mc.player.getInventory().getSelected();
        String spellId = ClientInputHandler.extractHeldAbilityOrSpellId(stack);
        if (!spellId.isEmpty()) {
            Spell spell = SpellRegistry.getSpell(spellId);
            if (spell != null && spell.getLevel() >= 1) {
                isHoldingLeveledSpell = true;
                spellBaseLevel = spell.getLevel();
                heldSpellId = spellId;
            }
            if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && dd.isSpellSlotRestoreSelector()) {
                isHoldingSlotRestoreSelector = true;
            }
        }

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int currentX = width / 2 + 10;
        int y = height - 49;

        for (int level = 1; level <= 5; level++) {
            int maxSlots = ClientCharacterData.getMaxSpellSlots(level);
            int activeSlots = ClientCharacterData.getCurrentSpellSlots(level);
            // БАГФИКС: При создании дополнительных ячеек (например, через Источник магии чародея)
            // ячейки сверх 4 штук не отображались.
            // ПРИЧИНА: Ширина блока и число колонок считались только от maxSlots, игнорируя переполнение activeSlots.
            int displaySlots = Math.max(maxSlots, activeSlots);
            if (displaySlots <= 0) continue;

            int cols = Math.max(2, (displaySlots + 1) / 2);
            int blockWidth = cols * 4 + 1;
            boolean isSelected = (level == ClientModEvents.selectedSpellSlotLevel);

            boolean isDimmed = false;
            if (isHoldingLeveledSpell
                    && !isHoldingSlotRestoreSelector
                    && !"arcane_recovery".equals(heldSpellId)
                    && !"slot_to_sorcery_points".equals(heldSpellId)
                    && !"sorcery_points_to_slot".equals(heldSpellId)) {
                if (level < spellBaseLevel || activeSlots <= 0) {
                    isDimmed = true;
                }
            }

            guiGraphics.fill(currentX, y, currentX + blockWidth, y + 9, isSelected ? 0xFF17193F : 0xFF000000);
            int nextToSpendIndex = activeSlots - 1;
            for (int row = 0; row < 2; row++) {
                for (int col = 0; col < cols; col++) {
                    if (col < 2) {
                        int index = row * 2 + col;
                        int gx = currentX + 1 + col * 4;
                        int gy = y + 1 + row * 4;
                        boolean active = index < activeSlots;
                        drawSlot(guiGraphics, gx, gy, active, isDimmed);
                        HudResourceAnimator.renderSpellGemOverlay(guiGraphics, level, index, gx, gy,
                                active, index == nextToSpendIndex, isHoldingLeveledSpell && !isDimmed, isSelected);
                    } else {
                        int index = 4 + (col - 2) * 2 + row;
                        if (index < displaySlots) {
                            int gx = currentX + 1 + col * 4;
                            int gy = y + 1 + row * 4;
                            boolean active = index < activeSlots;
                            drawSlot(guiGraphics, gx, gy, active, isDimmed);
                            HudResourceAnimator.renderSpellGemOverlay(guiGraphics, level, index, gx, gy,
                                    active, index == nextToSpendIndex, isHoldingLeveledSpell && !isDimmed, isSelected);
                        }
                    }
                }
            }

            if (isSelected) {
                guiGraphics.renderOutline(currentX, y, blockWidth, 9, 0xFF7A80DF);
            }
            HudResourceAnimator.renderSpellBlockOverlay(guiGraphics, level, currentX, y, blockWidth,
                    isSelected, isDimmed, isHoldingLeveledSpell, activeSlots);

            int romanWidth = getRomanWidth(level);
            int textX = currentX + (blockWidth - romanWidth) / 2;
            int textY = y + 2;
            int textCol = isSelected ? 0xFFA5AAFF
                    : (isDimmed ? (activeSlots > 0 ? 0xFF3D406E : 0xFF282828) : 0xFF7A80DF);
            drawRoman(guiGraphics, level, textX, textY, textCol);

            currentX += blockWidth;
        }
    }

    private static void renderClassResources(GuiGraphics guiGraphics, Minecraft mc) {
        if (isCreativeOrSpectator(mc) || !ClientCharacterData.characterCreated) return;

        renderSuperiorityDice(guiGraphics, mc);

        CharacterClass cls = ClientCharacterData.characterClass;
        int max = ClientCharacterData.getMaxClassResource();
        if (max <= 0 || cls == null) return;

        int current = ClientCharacterData.getClassResourceCharges();
        int startX = mc.getWindow().getGuiScaledWidth() / 2 - 19 + HudResourceAnimator.getBadgeOffsetX(mc);
        int y = mc.getWindow().getGuiScaledHeight() - 49 + HudResourceAnimator.getBadgeOffsetY(mc);
        String heldSpellId = mc.player != null
                ? ClientInputHandler.extractHeldAbilityOrSpellId(mc.player.getInventory().getSelected())
                : "";

        switch (cls) {
            case BARBARIAN -> renderResourceBadge(guiGraphics, startX, y, current > 0 ? RAGE_ACTIVE : RAGE_SPENT, current, 0xFF64311A);
            case BARD -> {
                int dieSize = ClientCharacterData.getBardicInspirationDieSize();
                if (dieSize <= 0) return;
                ResourceLocation activeTex = (dieSize == 8) ? BARD_D8_ACTIVE : (dieSize == 10) ? BARD_D10_ACTIVE : BARD_D6_ACTIVE;
                ResourceLocation spentTex = (dieSize == 8) ? BARD_D8_SPENT : (dieSize == 10) ? BARD_D10_SPENT : BARD_D6_SPENT;
                renderResourceBadge(guiGraphics, startX, y, current > 0 ? activeTex : spentTex, current, 0xFF907800);
            }
            case SORCERER -> renderResourceBadge(guiGraphics, startX, y, current > 0 ? METAMAGIC_ACTIVE : METAMAGIC_SPENT, current, 0xFF400D0D);
            case CLERIC, PALADIN -> renderResourceBadge(guiGraphics, startX, y, current > 0 ? DIVINITY_ACTIVE : DIVINITY_SPENT, current, 0xFF926329);
            case WIZARD -> {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                guiGraphics.blit(current > 0 ? WIZARD_RECOVERY_ACTIVE : WIZARD_RECOVERY_SPENT,
                        startX, y, 0.0f, 0.0f, 9, 9, 9, 9);
                if (current > 0) {
                    // ФИКС БАГА: Число на зарядах восстановления волшебника отображалось как белый прямоугольник.
                    // ПРИЧИНА СБОЯ: У текстуры wizard_recovery_active.png ярко-белый центр звезды (#FFFFFF),
                    // а цифра рисовалась почти белым цветом 0xFFEAE8FF и сливалась с фоном.
                    drawCenteredRoman(guiGraphics, current, startX, y, 0xFF1A104B);
                }
            }
            case DRUID -> renderResourceBadge(guiGraphics, startX, y,
                    current > 0 ? WILD_SHAPE_ACTIVE : WILD_SHAPE_SPENT, current, 0xFF0B260B);
            default -> { }
        }
        HudResourceAnimator.renderClassBadgeOverlay(guiGraphics, mc, cls, startX, y, current, heldSpellId);
    }

    private static void renderResourceBadge(GuiGraphics g, int x, int y, ResourceLocation tex, int current, int romanColor) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        g.blit(tex, x, y, 0.0f, 0.0f, 9, 9, 9, 9);
        if (current > 1) {
            drawCenteredRoman(g, current, x, y, romanColor);
        }
    }

    private static void drawCenteredRoman(GuiGraphics g, int count, int boxX, int boxY, int color) {
        int romanWidth = getRomanWidth(count);
        int textX = boxX + (9 - romanWidth) / 2;
        int textY = boxY + 2;
        drawRoman(g, count, textX, textY, color);
    }

    private static void renderSuperiorityDice(GuiGraphics guiGraphics, Minecraft mc) {
        int subclassDieSize = ClientCharacterData.getSuperiorityDieSize();
        boolean hasMartialAdept = ClientCharacterData.hasFeat("martial_adept");
        if (subclassDieSize <= 0 && !hasMartialAdept) return;

        int max = ClientCharacterData.getMaxClassResource();
        if (max <= 0) return;
        int current = ClientCharacterData.getClassResourceCharges();

        boolean hasOtherClassResource = false;
        if (ClientCharacterData.characterClass != CharacterClass.WARRIOR) {
            CharacterClass characterClass = ClientCharacterData.characterClass;
            int level = ClientCharacterData.level;
            int baseResource = 0;
            if (characterClass == CharacterClass.BARD) {
                baseResource = Math.max(1, ClientCharacterData.getAbilityModifier(AbilityType.CHARISMA));
            } else if (characterClass == CharacterClass.BARBARIAN) {
                baseResource = level >= 6 ? 4 : (level >= 3 ? 3 : 2);
            } else if (characterClass == CharacterClass.DRUID) {
                baseResource = level >= 2 ? 2 : 0;
            } else if (characterClass == CharacterClass.CLERIC) {
                // БАГФИКС: HUD сдвигал кости превосходства для Жреца 1-го уровня, как будто у него уже есть заряд Божественного канала.
                // ПРИЧИНА: Локальная проверка дублировала старую формулу без условия level >= 2.
                baseResource = level >= 6 ? 2 : (level >= 2 ? 1 : 0);
            } else if (characterClass == CharacterClass.SORCERER) {
                baseResource = level == 1 ? 0 : (level == 2 ? 2 : level);
            } else if (characterClass == CharacterClass.PALADIN) {
                baseResource = level >= 3 ? 1 : 0;
            }
            hasOtherClassResource = baseResource > 0;
        }

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int startX = width / 2 - 91 - (hasOtherClassResource ? 9 : 0);
        int y = height - 49;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);

        int spentCount = max - current;
        for (int i = 0; i < max; i++) {
            int slotDieSize = (hasMartialAdept && i == max - 1) ? 6 : subclassDieSize;
            ResourceLocation tex = (i < spentCount)
                    ? ((slotDieSize == 10) ? D10_SPENT : (slotDieSize == 8) ? D8_SPENT : D6_SPENT)
                    : ((slotDieSize == 10) ? D10_ACTIVE : (slotDieSize == 8) ? D8_ACTIVE : D6_ACTIVE);
            int dx = startX + i * 9;
            int dy = y + HudResourceAnimator.getSuperiorityDieOffsetY(i);
            guiGraphics.blit(tex, dx, dy, 0.0f, 0.0f, 9, 9, 9, 9);
            HudResourceAnimator.renderSuperiorityDieOverlay(guiGraphics, i, dx, dy);
        }
    }

    private static void renderInspiredIcon(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        if (isCreativeOrSpectator(mc) || !ClientCharacterData.characterCreated) return;

        int bardicDie = ClientCharacterData.bardicInspirationDice;
        int combatDie = ClientCharacterData.combatInspirationDice;
        if (bardicDie <= 0 && combatDie <= 0 && !HudResourceAnimator.hasInspiredGhost()) return;

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        boolean hasClassPoints = ClientCharacterData.getMaxClassResource() > 0;
        int currentX = hasClassPoints ? (width / 2 - 29) : (width / 2 - 19);
        int y = height - 49;

        HudResourceAnimator.renderInspiredAnimated(guiGraphics, currentX, y, bardicDie, combatDie,
                BARD_D6_ACTIVE, BARD_D8_ACTIVE, BARD_D10_ACTIVE);
    }

    private static void renderConcentrationSlot(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || !ClientCharacterData.characterCreated) return;

        String activeSpell = ClientCharacterData.activeConcentrationSpell;
        if (activeSpell == null || activeSpell.isEmpty()) return;

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        // ФИКС БАГА: Слот концентрации отображался как квадратная золотая рамка вместо ванильного слота левой руки.
        // ПРИЧИНА СБОЯ: Ранее рамка рисовалась тремя renderOutline(...) вместо спрайта hud/hotbar_offhand_left.
        int slotX = width / 2 - 91 - 29 - 26;
        int slotY = height - 23;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.setColor(1.0F, 0.84F, 0.28F, 1.0F);
        guiGraphics.blitSprite(HOTBAR_OFFHAND_LEFT_SPRITE, slotX, slotY, 29, 24);
        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        ItemStack scrollItem;
        if ("fireball".equals(activeSpell)) {
            scrollItem = new ItemStack(ModItems.FIREBALL_SCROLL.get());
        } else if ("firebolt".equals(activeSpell)) {
            scrollItem = new ItemStack(ModItems.FIREBOLT_SCROLL.get());
        } else if ("magic_missile".equals(activeSpell)) {
            scrollItem = new ItemStack(ModItems.MAGIC_MISSILE_SCROLL.get());
        } else if ("misty_step".equals(activeSpell)) {
            scrollItem = new ItemStack(ModItems.MISTY_STEP_SCROLL.get());
        } else if ("scorching_ray".equals(activeSpell)) {
            scrollItem = new ItemStack(ModItems.SCORCHING_RAY_SCROLL.get());
        } else {
            scrollItem = new ItemStack(ModItems.SPELL_SCROLL.get());
            CompoundTag tag = new CompoundTag();
            tag.putString("SpellId", activeSpell);
            scrollItem.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }

        int itemX = slotX + 3;
        int itemY = height - 19;
        guiGraphics.renderItem(scrollItem, itemX, itemY);
        HudResourceAnimator.renderConcentrationOverlay(guiGraphics, slotX, slotY, HOTBAR_OFFHAND_LEFT_SPRITE);

        if (ClientCharacterData.huntersMarkCanRecast) {
            guiGraphics.fill(itemX + 12, itemY + 1, itemX + 15, itemY + 2, 0xFFFFFFFF);
            guiGraphics.fill(itemX + 14, itemY + 2, itemX + 15, itemY + 4, 0xFFFFFFFF);
        }
    }

    private static void renderAllEdgeOverlays(GuiGraphics guiGraphics, Minecraft mc) {
        if (mc.player == null) return;
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.featherFallOverlayTicks, 0x0099CC);
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.invisibilityOverlayTicks, 0x0099CC);
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.enlargeOverlayTicks, 0xFF5500);
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.reduceOverlayTicks, 0xAA00FF);
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.waterWalkOverlayTicks, 0x33FF99);
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.stoneskinOverlayTicks, 0x808080);
        renderFadeEdgeGlow(guiGraphics, mc, ClientModEvents.deathWardOverlayTicks, 0xFFCC00);

        if (mc.player.getPersistentData().getInt("RageTicks") > 0) {
            float pulseOpacity = 0.30f + 0.05f * (float) Math.sin((mc.player.tickCount + mc.getTimer().getGameTimeDeltaTicks()) * 0.08f);
            renderEdgeGlow(guiGraphics, mc, 0x500000, pulseOpacity);
        }
    }

    private static void renderFadeEdgeGlow(GuiGraphics g, Minecraft mc, int ticks, int rgbColor) {
        if (ticks <= 0) return;
        float maxOpacity = (ticks / 20.0f) * 0.45f;
        if (maxOpacity > 0.0f) {
            renderEdgeGlow(g, mc, rgbColor, maxOpacity);
        }
    }

    private static void renderEdgeGlow(GuiGraphics guiGraphics, Minecraft mc, int rgbColor, float maxOpacity) {
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        for (int i = 0; i < 40; i++) {
            float factor = 1.0f - (i / 40.0f);
            int alpha = (int) (maxOpacity * factor * factor * 255.0f);
            if (alpha > 0) {
                guiGraphics.fill(i, 0, i + 1, height, (alpha << 24) | rgbColor);
            }

            float rightFactor = i / 40.0f;
            int rightAlpha = (int) (maxOpacity * rightFactor * rightFactor * 255.0f);
            if (rightAlpha > 0) {
                int rx = width - 40 + i;
                guiGraphics.fill(rx, 0, rx + 1, height, (rightAlpha << 24) | rgbColor);
            }
        }
    }

    private static void renderOffhandIndicator(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        ItemStack offhand = mc.player.getOffhandItem();
        if (!com.dndmod.dndmod.weapon.WeaponManager.canAttackWithOffhand(
                mc.player.getMainHandItem(), offhand,
                ClientCharacterData.hasFeat(com.dndmod.dndmod.weapon.WeaponManager.DUAL_WIELDER_FEAT_ID))) {
            return;
        }

        int cooldown = mc.player.getPersistentData().getInt("OffhandCooldown");
        int maxCooldown = mc.player.getPersistentData().getInt("OffhandMaxCooldown");
        if (maxCooldown <= 0) maxCooldown = 10;

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        AttackIndicatorStatus mode = mc.options.attackIndicator().get();

        boolean hasTarget = mc.hitResult instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof LivingEntity le && le.isAlive();

        if (mode == AttackIndicatorStatus.CROSSHAIR) {
            int x = width / 2;
            int y = height / 2 + 16;
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO
            );
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            if (cooldown > 0) {
                int fillWidth = (int) ((1.0f - (float) cooldown / maxCooldown) * 16.0F);
                guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/crosshair_attack_indicator_background"), x - 8, y, 16, 4);
                if (fillWidth > 0) {
                    guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/crosshair_attack_indicator_progress"), 16, 4, 0, 0, x - 8, y, fillWidth, 4);
                }
            } else if (hasTarget) {
                guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/crosshair_attack_indicator_full"), x - 8, y, 16, 16);
            }
            RenderSystem.defaultBlendFunc();
        } else if (mode == AttackIndicatorStatus.HOTBAR) {
            int x = width / 2 + 97;
            int y = height - 38;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            if (cooldown > 0) {
                int fillHeight = (int) ((1.0f - (float) cooldown / maxCooldown) * 18.0F);
                guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/hotbar_attack_indicator_background"), x, y, 18, 18);
                if (fillHeight > 0) {
                    int offset = 18 - fillHeight;
                    guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/hotbar_attack_indicator_progress"), 18, 18, 0, offset, x, y + offset, 18, fillHeight);
                }
            }
        }
    }

    private static boolean shouldRenderHealthBar(Minecraft mc) {
        if (mc == null || mc.player == null) return false;
        if (ClientMageHandController.isActive()) return true;
        if (mc.player.isCreative() || mc.player.isSpectator()) return false;
        return mc.gameMode == null || mc.gameMode.canHurtPlayer();
    }

    private static ItemStack cachedMageHandScrollIcon = ItemStack.EMPTY;

    private static ItemStack getMageHandScrollIcon() {
        if (cachedMageHandScrollIcon.isEmpty()) {
            ItemStack stack = new ItemStack(ModItems.SPELL_SCROLL.get());
            CompoundTag tag = new CompoundTag();
            tag.putString("SpellId", "mage_hand");
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            cachedMageHandScrollIcon = stack;
        }
        return cachedMageHandScrollIcon;
    }

    private static void renderMageHandHotbar(GuiGraphics g, Minecraft mc) {
        com.dndmod.dndmod.entity.MageHandEntity hand = ClientMageHandController.getControlledHand(mc);
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        // ФИКС БАГА: Спрайт hud/hotbar_offhand_left имеет родной размер 29×24 (ячейка 22×22 слева),
        // а ранее рисовался в 22×22 и сжимался по горизонтали.
        int slotX = width / 2 - 11;
        int slotY = height - 23;
        boolean renderAction = ClientMageHandController.isRenderedActionLayout();

        g.pose().pushPose();
        g.pose().translate(0.0F, ClientMageHandController.getHotbarYOffset(), 0.0F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (renderAction) {
            // Тот же золотистый оттенок, что и у раскладки действий (C) игрока в HotbarAnimationManager
            RenderSystem.setShaderColor(168f / 255f, 121f / 255f, 56f / 255f, 1.0F);
        }
        g.blitSprite(HOTBAR_OFFHAND_LEFT_SPRITE, slotX, slotY, 29, 24);
        g.blitSprite(HOTBAR_SELECTION_SPRITE, slotX - 1, slotY, 24, 23);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        ItemStack display = renderAction
                ? getMageHandScrollIcon()
                : (hand != null ? hand.getHeldItem() : ItemStack.EMPTY);
        if (!display.isEmpty()) {
            g.renderItem(display, slotX + 3, slotY + 4);
            g.renderItemDecorations(mc.font, display, slotX + 3, slotY + 4);
        }
        g.pose().popPose();
    }

    private static void renderCustomHealthBar(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!shouldRenderHealthBar(mc)) return;

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int barWidth = 81;
        int barHeight = 10;
        int x = width / 2 - 91;
        int y = height - 39;

        float currentHp = mc.player.getHealth();
        float tempHp = mc.player.getAbsorptionAmount();
        float maxHp = mc.player.getMaxHealth();
        int arcaneWardHp = mc.player.getPersistentData().getInt("ArcaneWardHp");

        if (ClientMageHandController.isActive()) {
            com.dndmod.dndmod.entity.MageHandEntity hand = ClientMageHandController.getControlledHand(mc);
            currentHp = hand != null ? hand.getHealth() : 1.0f;
            maxHp = hand != null ? hand.getMaxHealth() : 1.0f;
            tempHp = 0.0f;
            arcaneWardHp = 0;
            x = width / 2 - barWidth / 2;
            y = height - 38;
        } else if (mc.player.getPersistentData().getBoolean("IsControllingClone")) {
            currentHp = mc.player.getPersistentData().getFloat("PhysicalBodyHp");
            maxHp = mc.player.getPersistentData().getFloat("PhysicalBodyMaxHp");
            tempHp = mc.player.getPersistentData().getFloat("PhysicalBodyAbsorption");
            arcaneWardHp = 0;
            if (maxHp <= 0) maxHp = 20.0f;
        }

        float totalValue = Math.max(maxHp, currentHp + tempHp + arcaneWardHp);
        float healthRatio = totalValue > 0.0f ? (currentHp / totalValue) : 0.0f;
        float tempRatio = totalValue > 0.0f ? (tempHp / totalValue) : 0.0f;
        float wardRatio = totalValue > 0.0f ? ((float) arcaneWardHp / totalValue) : 0.0f;

        int maxFill = barWidth - 2;
        int wardEnd = Math.min(maxFill, (int) ((healthRatio + tempRatio + wardRatio) * maxFill));
        int tempEnd = Math.min(wardEnd, (int) ((healthRatio + tempRatio) * maxFill));
        int healthEnd = Math.min(tempEnd, (int) (healthRatio * maxFill));

        int healthFillWidth = healthEnd;
        int tempFillWidth = tempEnd - healthEnd;
        int wardFillWidth = wardEnd - tempEnd;

        guiGraphics.fill(x, y, x + barWidth, y + barHeight, 0xFF121212);
        guiGraphics.fill(x + 1, y + 1, x + barWidth - 1, y + barHeight - 1, 0xFF2C2C2C);

        if (healthFillWidth > 0) {
            int startColor = 0xFF9E1B1B;
            int endColor = 0xFFE04343;
            boolean hasWitherOrPoison = false;
            if (mc.player.hasEffect(MobEffects.WITHER)) {
                startColor = 0xFF191919;
                endColor = 0xFF2D2D2D;
                hasWitherOrPoison = true;
            } else if (mc.player.hasEffect(MobEffects.POISON)) {
                startColor = 0xFF9C7A00;
                endColor = 0xFFD0A400;
                hasWitherOrPoison = true;
            }
            guiGraphics.fillGradient(x + 1, y + 1, x + 1 + healthFillWidth, y + barHeight - 1, startColor, endColor);

            if (ClientStatusEffectHandler.airOverlayAlpha > 0.0f && !hasWitherOrPoison) {
                int airFillWidth = (int) Math.round((ClientStatusEffectHandler.renderedAirLevel / 10.0) * healthFillWidth);
                int alphaInt = Math.round(ClientStatusEffectHandler.airOverlayAlpha * 255.0f);
                if (alphaInt > 0) {
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    guiGraphics.fillGradient(x + 1, y + 1, x + 1 + airFillWidth, y + barHeight - 1,
                            (alphaInt << 24) | 0x3A9FD4, (alphaInt << 24) | 0x75D6FB);
                    RenderSystem.disableBlend();
                }
            }
        }

        if (tempFillWidth > 0) {
            int tempXStart = x + 1 + healthFillWidth;
            guiGraphics.fillGradient(tempXStart, y + 1, tempXStart + tempFillWidth, y + barHeight - 1, 0xFFD9A036, 0xFFF1C40F);
        }
        if (wardFillWidth > 0) {
            int wardXStart = x + 1 + healthFillWidth + tempFillWidth;
            guiGraphics.fillGradient(wardXStart, y + 1, wardXStart + wardFillWidth, y + barHeight - 1, 0xFF202688, 0xFF3B44B7);
        }

        String totalText = String.valueOf((int) Math.ceil(currentHp + tempHp + arcaneWardHp));
        int totalTextColor = tempHp > 0.0f ? 0xFFFFFF55 : (arcaneWardHp > 0 ? 0xFF8888FF : 0xFFFFFFFF);
        guiGraphics.drawString(mc.font, totalText, x + (barWidth - mc.font.width(totalText)) / 2, y + (barHeight - 8) / 2, totalTextColor, true);
    }

    public static Entity getEntityLookTarget(Minecraft mc, double distance) {
        if (mc.cameraEntity == null || mc.level == null) return null;

        Vec3 eyePos = mc.cameraEntity.getEyePosition(1.0F);
        Vec3 viewVec = mc.cameraEntity.getViewVector(1.0F);
        Vec3 endVec = eyePos.add(viewVec.scale(distance));
        AABB searchBox = mc.cameraEntity.getBoundingBox().expandTowards(viewVec.scale(distance)).inflate(1.0D);

        EntityHitResult hitResult = ProjectileUtil.getEntityHitResult(
                mc.level, mc.cameraEntity, eyePos, endVec, searchBox,
                entity -> !entity.isSpectator() && entity.isAlive() && (entity instanceof LivingEntity || entity instanceof EndCrystal)
        );
        if (hitResult == null) return null;

        BlockHitResult blockHit = mc.level.clip(new ClipContext(
                eyePos, hitResult.getLocation(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.cameraEntity
        ));
        if (blockHit.getType() != HitResult.Type.MISS) return null;

        Entity ent = hitResult.getEntity();
        return (ent instanceof LivingEntity || ent instanceof EndCrystal) ? ent : null;
    }

    private static void renderActiveMetamagicHotbarBorder(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || ClientCharacterData.activeMetamagic.isEmpty()) return;
        if (mc.player.level().getGameTime() > ClientCharacterData.activeMetamagicExpiryTick) {
            ClientCharacterData.activeMetamagic = "";
            return;
        }
        if (HotbarAnimationManager.getRenderedLayout() == 0) return;

        var inventory = mc.player.getInventory();
        int activeSlot = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
                if (customData != null && customData.copyTag().contains("AbilityId")
                        && ClientCharacterData.activeMetamagic.equals(customData.copyTag().getString("AbilityId"))) {
                    activeSlot = i;
                    break;
                }
            }
        }

        if (activeSlot != -1) {
            int hotbarX = mc.getWindow().getGuiScaledWidth() / 2 - 91 + activeSlot * 20;
            int hotbarY = mc.getWindow().getGuiScaledHeight() - 22;
            g.fill(hotbarX, hotbarY, hotbarX + 18, hotbarY + 18, 0x358A2BE2);
            g.renderOutline(hotbarX - 1, hotbarY - 1, 20, 20, 0xFF9933FF);
        }
    }

    private static int computeAnimatedDieColor(int ticks, boolean success) {
        if (ticks < 47) return 0xFFFFFFFF;
        int targetR = success ? 0x4E : 0xD6;
        int targetG = success ? 0xAE : 0x3E;
        int targetB = success ? 0x5B : 0x3E;
        if (ticks >= 67) return 0xFF000000 | (targetR << 16) | (targetG << 8) | targetB;
        float f = Math.max(0.0f, Math.min(1.0f, (ticks - 47) / 20.0f));
        int r = (int) (255 + f * (targetR - 255));
        int g = (int) (255 + f * (targetG - 255));
        int b = (int) (255 + f * (targetB - 255));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int getSpinningDieRoll(int ticks, int slotSalt) {
        int step = 0;
        for (int k = 0; k < DIE_ROLL_THRESHOLDS.length - 1; k++) {
            if (ticks >= DIE_ROLL_THRESHOLDS[k] && ticks < DIE_ROLL_THRESHOLDS[k + 1]) {
                step = k;
                break;
            }
        }
        int rNum = ((slotSalt + step) * 17) % 20;
        if (rNum < 0) rNum += 20;
        return rNum + 1;
    }

    private static void drawMinigameDieBox(GuiGraphics g, int left, int top, int borderColor, String displayText, int textColor, Minecraft mc, int centerX, int centerY) {
        g.fill(left, top, left + 34, top + 34, 0x80151515);
        g.renderOutline(left, top, 34, 34, borderColor);
        g.drawString(mc.font, displayText, centerX - mc.font.width(displayText) / 2, centerY - 4, textColor, true);
    }

    private static void renderDeathSavesOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null && !(mc.screen instanceof com.dndmod.dndmod.client.gui.DeathSaveChatScreen)) {
            ClientDeathSaveData.shiftStartTimesForPause(net.minecraft.Util.getMillis(), mc.isPaused());
            return;
        }
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();

        long nowMs = net.minecraft.Util.getMillis();
        ClientDeathSaveData.shiftStartTimesForPause(nowMs, mc.isPaused());

        // Считаем уже «приземлившиеся» провалы, чтобы эффект близости к смерти срабатывал в момент остановки куба
        int numRolls = ClientDeathSaveData.rolls == null ? 0 : ClientDeathSaveData.rolls.length;
        int settledFailures = 0;
        for (int i = 0; i < numRolls && i < 5; i++) {
            if (ClientDeathSaveData.rollStartMs[i] == 0L) {
                ClientDeathSaveData.rollStartMs[i] = nowMs;
            }
            long el = Math.max(0L, nowMs - ClientDeathSaveData.rollStartMs[i]);
            if (el >= ClientDeathSaveData.REVEAL_MS) {
                int v = ClientDeathSaveData.rolls[i];
                if (v == 1) {
                    settledFailures += 2;
                } else if (v <= 10) {
                    settledFailures += 1;
                }
            }
        }
        settledFailures = Math.min(3, settledFailures);

        if (!mc.isPaused() && settledFailures > ClientDeathSaveData.revealedFailures) {
            ClientDeathSaveData.revealedFailures = settledFailures;
            ClientDeathSaveData.failImpactMs = nowMs;
            ClientDeathSaveData.failImpactSeverity = settledFailures;
            ClientDeathSaveData.lastHeartbeatMs = nowMs;
            if (settledFailures == 1) {
                // Лёгкий эффект 1-го провала: глухой удар сердца
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, 0.90f, 0.60f));
            } else if (settledFailures == 2) {
                // Тяжёлый эффект 2-го провала: глубокий удар сердца + леденящий шёпот душ
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, 0.68f, 1.0f));
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.SOUL_ESCAPE.value(), 0.58f, 0.75f));
            } else {
                // 3-й провал (гибель): тяжёлый глухой удар сердца (звук BELL_RESONATE убран по запросу)
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, 0.55f, 1.0f));
            }
        }

        // Периодическое сердцебиение между бросками
        if (!mc.isPaused() && ClientDeathSaveData.revealedFailures > 0 && ClientDeathSaveData.revealedFailures < 3) {
            long interval = ClientDeathSaveData.revealedFailures == 1 ? 1350L : 850L;
            if (nowMs - ClientDeathSaveData.lastHeartbeatMs >= interval) {
                ClientDeathSaveData.lastHeartbeatMs = nowMs;
                float pitch = ClientDeathSaveData.revealedFailures == 1 ? 0.92f : 0.72f;
                float vol = ClientDeathSaveData.revealedFailures == 1 ? 0.38f : 0.88f;
                mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, pitch, vol));
            }
        }

        // Прогрессирующее потемнение фона по мере приближения к смерти
        int fails = ClientDeathSaveData.revealedFailures;
        int backdropCol = switch (fails) {
            case 1 -> 0xD6080304;
            case 2 -> 0xE60B0203;
            case 3 -> 0xF2050101;
            default -> 0xCC050505;
        };
        g.fill(0, 0, width, height, backdropCol);

        // Виньетка близости к смерти и вспышка при провале (строго на HUD, БЕЗ тряски камеры)
        float impactAgeMs = ClientDeathSaveData.failImpactMs > 0L
                ? Math.max(0.0f, nowMs - ClientDeathSaveData.failImpactMs) : 99999.0f;
        if (fails > 0) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            double beatPeriod = fails == 1 ? 1350.0 : 850.0;
            double beatPhase = ((nowMs - ClientDeathSaveData.lastHeartbeatMs) % beatPeriod) / beatPeriod;
            if (beatPhase < 0.0) beatPhase += 1.0;
            // Двойной удар «тук-тук» на тяжёлой стадии
            float lubDub = fails == 1
                    ? (0.5f + 0.5f * (float) Math.sin(beatPhase * Math.PI * 2.0))
                    : (float) (Math.exp(-beatPhase * 9.0) + 0.65 * Math.exp(-Math.pow((beatPhase - 0.22) * 10.0, 2.0)));
            lubDub = Math.max(0.0f, Math.min(1.0f, lubDub));

            float vigAlpha = switch (fails) {
                case 1 -> 0.12f + 0.14f * lubDub;
                case 2 -> 0.42f + 0.30f * lubDub;
                default -> 0.68f + 0.18f * lubDub;
            };
            int vigDepthX = Math.round(width * (fails == 1 ? 0.18f : (fails == 2 ? 0.34f : 0.44f)));
            int vigDepthY = Math.round(height * (fails == 1 ? 0.18f : (fails == 2 ? 0.34f : 0.44f)));
            int vigRgb = fails == 1 ? 0x6E0B14 : (fails == 2 ? 0x4A0309 : 0x160103);
            renderDeathVignette(g, width, height, vigDepthX, vigDepthY, vigRgb, vigAlpha);

            float flashDur = ClientDeathSaveData.failImpactSeverity >= 2 ? 650.0f : 450.0f;
            if (impactAgeMs < flashDur) {
                float ft = 1.0f - (impactAgeMs / flashDur);
                float fAlpha = ft * ft * (ClientDeathSaveData.failImpactSeverity >= 2 ? 0.42f : 0.22f);
                int fa = Math.max(0, Math.min(255, Math.round(fAlpha * 255.0f)));
                if (fa > 1) {
                    g.fill(0, 0, width, height, (fa << 24) | (ClientDeathSaveData.failImpactSeverity >= 2 ? 0x7A040C : 0x8A101C));
                }
            }
            RenderSystem.disableBlend();
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        // Лёгкая затухающая UI-дрожь только при тяжёлом 2-м / 3-м провале (камера не двигается)
        int jitterX = 0;
        int jitterY = 0;
        if (!mc.isPaused() && ClientDeathSaveData.failImpactSeverity >= 2 && impactAgeMs < 350.0f) {
            float jt = 1.0f - (impactAgeMs / 350.0f);
            jitterX = Math.round((float) Math.sin(impactAgeMs * 0.11) * 2.5f * jt);
            jitterY = Math.round((float) Math.cos(impactAgeMs * 0.14) * 2.0f * jt);
        }

        int centerX = width / 2 + jitterX;
        int centerY = height / 2 + jitterY;
        // ФИКС БАГА: Заголовок спасбросков от смерти был захардкожен на русском языке.
        Component titleComp = Component.translatable("gui.dndmod.death_saves.title");
        int titleColor = fails >= 2 ? 0xFFFF6666 : (fails == 1 ? 0xFFFFAA44 : 0xFFFFCC00);
        g.drawString(mc.font, titleComp, centerX - mc.font.width(titleComp) / 2, centerY - 56, titleColor, true);

        for (int i = 0; i < 5; i++) {
            int slotX = (i < 3) ? centerX + (i - 1) * 58 : centerX + (i == 3 ? -29 : 29);
            int slotY = (i < 3) ? centerY + 6 : centerY + 56;

            if (i >= numRolls) {
                // ФИКС БАГА: Убраны старые серые квадраты и рамки пустых слотов спасбросков от смерти.
                g.drawString(mc.font, "•", slotX - mc.font.width("•") / 2, slotY - 4, 0x90AAAAAA, true);
            } else {
                int val = ClientDeathSaveData.rolls[i];
                // ФИКС БАГА: Раньше elapsedMs считался как Math.min(2000, ticks * 50) — из-за этого анимация
                // шла с частотой 20 FPS и полностью замирала через 2 секунды без idle-покачивания.
                // РЕШЕНИЕ: Используем высокоточное время Util.getMillis() - ClientDeathSaveData.rollStartMs[i].
                long elapsedMs = Math.max(0L, nowMs - ClientDeathSaveData.rollStartMs[i]);
                int outcome = val == 20
                        ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_SUCCESS
                        : (val == 1
                                ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_CRIT_FAIL
                                : (val >= 11
                                        ? com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_SUCCESS
                                        : com.dndmod.dndmod.weapon.DiceRollVisual.OUTCOME_FAIL));
                float goldAmount = com.dndmod.dndmod.client.dice.HudDiceTrayManager.computeSuccessGoldAmount(
                        outcome, com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_PRIMARY,
                        elapsedMs, com.dndmod.dndmod.client.dice.DiceRollAnimation.SETTLE_MS);
                float radius = 19.5f;
                com.dndmod.dndmod.client.dice.DiceRollAnimation.Pose pose =
                        com.dndmod.dndmod.client.dice.DiceRollAnimation.computeRollPose(
                                com.dndmod.dndmod.client.dice.DieType.D20, val, elapsedMs, radius, 500 + i * 31);
                com.dndmod.dndmod.client.dice.Dice3DRenderer.renderDie(
                        g,
                        com.dndmod.dndmod.client.dice.DieType.D20,
                        val,
                        slotX + pose.offsetX(),
                        slotY + pose.offsetY(),
                        radius * pose.scale(),
                        pose.rotation(),
                        1.0f,
                        1.0f,
                        0,
                        goldAmount,
                        com.dndmod.dndmod.client.dice.DiceSkin.activeSkin()
                );
            }
        }
    }

    private static void renderDeathVignette(GuiGraphics g, int width, int height, int depthX, int depthY, int rgb, float maxAlpha) {
        int step = 4;
        for (int x = 0; x < depthX; x += step) {
            float f = 1.0f - (x / (float) Math.max(1, depthX));
            int a = Math.round(maxAlpha * f * f * 255.0f);
            if (a > 1) {
                int col = (a << 24) | rgb;
                g.fill(x, 0, Math.min(depthX, x + step), height, col);
                g.fill(Math.max(width - depthX, width - x - step), 0, width - x, height, col);
            }
        }
        for (int y = 0; y < depthY; y += step) {
            float f = 1.0f - (y / (float) Math.max(1, depthY));
            int a = Math.round(maxAlpha * f * f * 255.0f);
            if (a > 1) {
                int col = (a << 24) | rgb;
                g.fill(0, y, width, Math.min(depthY, y + step), col);
                g.fill(0, Math.max(height - depthY, height - y - step), width, height - y, col);
            }
        }
    }

    private static void renderFortuneOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        g.fill(0, 0, width, height, 0xCC050505);

        int centerX = width / 2;
        int centerY = height / 2;
        if (ClientFortuneData.resourceItem != null && !ClientFortuneData.resourceItem.isEmpty()) {
            g.renderFakeItem(ClientFortuneData.resourceItem, centerX - 8, centerY - 95);
        }

        int ticks = ClientFortuneData.animationTicks;
        String displayText = ticks < 40 ? String.valueOf(getSpinningDieRoll(ticks, 0)) : String.valueOf(ClientFortuneData.roll);
        int color = ticks < 40 ? 0xFFFFFFFF : computeAnimatedDieColor(ticks, ClientFortuneData.success);
        int borderColor = ticks < 47 ? 0x40FFFFFF : color;
        drawMinigameDieBox(g, centerX - 17, centerY - 17, borderColor, displayText, color, mc, centerX, centerY);
    }

    private static void renderLockpickOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        g.fill(0, 0, width, height, 0xCC050505);

        int centerX = width / 2;
        int centerY = height / 2;

        // ФИКС БАГА: Оверлей взлома/приручения выводил захардкоженные русские строки на любом языке клиента.
        // ПРИЧИНА СБОЯ: Заголовки, название навыка, формула броска и подсказки были заданы строковыми литералами вместо Component.translatable.
        Component titleComp = ClientLockpickData.isTaming
                ? Component.translatable("gui.dndmod.lockpick.title_taming")
                : (ClientLockpickData.isDoor
                        ? Component.translatable("gui.dndmod.lockpick.title_door")
                        : Component.translatable("gui.dndmod.lockpick.title_chest"));
        g.drawString(mc.font, titleComp, centerX - mc.font.width(titleComp) / 2, centerY - 65, 0xFFFFCC00, true);

        Component dcComp = Component.translatable("gui.dndmod.lockpick.dc", ClientLockpickData.dc);
        g.drawString(mc.font, dcComp, centerX - mc.font.width(dcComp) / 2, centerY - 50, 0xFFBBBBBB, true);

        String modStr = ClientLockpickData.modifier >= 0 ? "+" + ClientLockpickData.modifier : String.valueOf(ClientLockpickData.modifier);
        Component skillComp = Component.translatable(ClientLockpickData.isTaming
                ? "gui.dndmod.lockpick.skill_taming"
                : "gui.dndmod.lockpick.skill_lockpick");
        Component modComp = Component.translatable("gui.dndmod.lockpick.modifier", skillComp, modStr);
        g.drawString(mc.font, modComp, centerX - mc.font.width(modComp) / 2, centerY - 37, 0xFFBBBBBB, true);

        int ticks = ClientLockpickData.animationTicks;
        String displayText = ticks < 40 ? String.valueOf(getSpinningDieRoll(ticks, 0)) : String.valueOf(ClientLockpickData.roll);
        int color = ticks < 40 ? 0xFFFFFFFF : computeAnimatedDieColor(ticks, ClientLockpickData.success);
        int borderColor = ticks < 47 ? 0x40FFFFFF : color;
        drawMinigameDieBox(g, centerX - 17, centerY - 17, borderColor, displayText, color, mc, centerX, centerY);

        if (ticks >= 47) {
            int total = ClientLockpickData.roll + ClientLockpickData.modifier;
            String sign = ClientLockpickData.modifier >= 0 ? "+" : "-";
            Component mathComp = Component.translatable("gui.dndmod.lockpick.math",
                    ClientLockpickData.roll, sign, Math.abs(ClientLockpickData.modifier), total);
            g.drawString(mc.font, mathComp, centerX - mc.font.width(mathComp) / 2, centerY + 30, color, true);

            if (ClientLockpickData.success) {
                Component resultComp = Component.translatable("gui.dndmod.lockpick.success");
                g.drawString(mc.font, resultComp, centerX - mc.font.width(resultComp) / 2, centerY + 43, color, true);
            }
        }

        Component hintComp = Component.translatable(ticks < 100
                ? "gui.dndmod.lockpick.hint_skip"
                : "gui.dndmod.lockpick.hint_continue");
        g.drawString(mc.font, hintComp, centerX - mc.font.width(hintComp) / 2, height - 40, 0x80FFFFFF, true);
    }

    public record LiveTargetHp(float currentHp, float maxHp, float tempHp, long syncedAtMs) {}
    private static final java.util.Map<Integer, LiveTargetHp> LIVE_ANALYZED_HP = new java.util.concurrent.ConcurrentHashMap<>();

    public static void updateLiveTargetHp(int entityId, float currentHp, float maxHp, float tempHp) {
        LIVE_ANALYZED_HP.put(entityId, new LiveTargetHp(currentHp, maxHp, tempHp, System.currentTimeMillis()));
    }

    public static void clearLiveTargetHp() {
        LIVE_ANALYZED_HP.clear();
    }

    private static void renderAnalysisTooltip(GuiGraphics guiGraphics, Entity target) {
        Minecraft mc = Minecraft.getInstance();
        UUID uuid = target.getUUID();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int viewportLeft = Math.max(0, (width - height) / 2);

        if (ClientCharacterData.failedAnalyses.contains(uuid)) {
            int boxWidth = 120;
            int boxHeight = 18;
            int boxX = Math.max(5, viewportLeft - boxWidth - 5);
            int boxY = height / 2 - boxHeight / 2;
            guiGraphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0101010);
            guiGraphics.renderOutline(boxX, boxY, boxWidth, boxHeight, 0xFF2E2E2E);
            // БАГФИКС: Сообщение о провале анализа подзорной трубой было захардкожено на русском в HUD.
            // ПРИЧИНА: Строка передавалась литералом вместо Component.translatable.
            guiGraphics.drawString(mc.font, Component.translatable("hud.dndmod.analysis_failed"), boxX + 6, boxY + 5, 0xFFD80000, true);
            return;
        }

        if (!ClientCharacterData.successfulAnalyses.contains(uuid)) return;

        int boxWidth = 120;
        boolean hasKnowYourEnemy = ClientCharacterData.hasFeature(ClassFeatureType.KNOW_YOUR_ENEMY);
        List<String> resists = new ArrayList<>();
        List<String> immunities = new ArrayList<>();
        List<String> vulns = new ArrayList<>();
        List<ActiveRelation> spyglassIcons = new ArrayList<>();

        if (target instanceof LivingEntity livingTarget) {
            String nmTag = Component.translatable("gui.dndmod.hud.nonmagic_tag").getString();
            String nsTag = Component.translatable("gui.dndmod.hud.nonsilver_tag").getString();
            for (DamageType type : DamageType.values()) {
                if (DamageRelations.isImmune(livingTarget, type)) {
                    if (hasKnowYourEnemy) immunities.add(type.getDisplayName());
                    spyglassIcons.add(new ActiveRelation(type, "immune", -1));
                } else if (DamageRelations.isNonMagicalImmune(livingTarget, type)) {
                    if (hasKnowYourEnemy) immunities.add(type.getDisplayName() + " " + nmTag);
                    spyglassIcons.add(new ActiveRelation(type, "nonmagic_immune", -1));
                } else if (DamageRelations.isNonSilveredImmune(livingTarget, type)) {
                    if (hasKnowYourEnemy) immunities.add(type.getDisplayName() + " " + nsTag);
                    spyglassIcons.add(new ActiveRelation(type, "nonsilver_immune", -1));
                } else {
                    if (DamageRelations.isResistant(livingTarget, type)) {
                        if (hasKnowYourEnemy) resists.add(type.getDisplayName());
                        spyglassIcons.add(new ActiveRelation(type, "resistant", -1));
                    } else if (DamageRelations.isNonMagicalResistant(livingTarget, type)) {
                        if (hasKnowYourEnemy) resists.add(type.getDisplayName() + " " + nmTag);
                        spyglassIcons.add(new ActiveRelation(type, "nonmagic_resistant", -1));
                    } else if (DamageRelations.isNonSilveredResistant(livingTarget, type)) {
                        if (hasKnowYourEnemy) resists.add(type.getDisplayName() + " " + nsTag);
                        spyglassIcons.add(new ActiveRelation(type, "nonsilver_resistant", -1));
                    }
                    if (DamageRelations.isVulnerable(livingTarget, type)) {
                        if (hasKnowYourEnemy) vulns.add(type.getDisplayName());
                        spyglassIcons.add(new ActiveRelation(type, "vulnerable", -1));
                    }
                }
            }
        }

        List<FormattedCharSequence> resistLines = new ArrayList<>();
        List<FormattedCharSequence> immunityLines = new ArrayList<>();
        List<FormattedCharSequence> vulnLines = new ArrayList<>();
        int iconRows = spyglassIcons.isEmpty() ? 0 : ((spyglassIcons.size() + 8) / 9);
        int extraLines = 0;
        if (hasKnowYourEnemy) {
            String noneText = Component.translatable("gui.dndmod.hud.none").getString();
            resistLines = mc.font.split(Component.translatable("gui.dndmod.hud.resists", resists.isEmpty() ? noneText : String.join(", ", resists)), boxWidth - 12);
            immunityLines = mc.font.split(Component.translatable("gui.dndmod.hud.immunities", immunities.isEmpty() ? noneText : String.join(", ", immunities)), boxWidth - 12);
            vulnLines = mc.font.split(Component.translatable("gui.dndmod.hud.vulns", vulns.isEmpty() ? noneText : String.join(", ", vulns)), boxWidth - 12);
            extraLines = resistLines.size() + immunityLines.size() + vulnLines.size();
        }

        // Динамическая высота панели: базовая часть (128) + блок текста Know Your Enemy + сетка иконок в футере
        int boxHeight = 128
                + (hasKnowYourEnemy ? 6 + extraLines * 9 : 0)
                + (!spyglassIcons.isEmpty() ? 8 + iconRows * 11 : 0);
        int boxX = Math.max(5, viewportLeft - boxWidth - 5);
        int boxY = height / 2 - boxHeight / 2;

        guiGraphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0101010);
        guiGraphics.renderOutline(boxX, boxY, boxWidth, boxHeight, 0xFF2E2E2E);

        int textY = boxY + 5;
        guiGraphics.drawString(mc.font, target.getName().getString(), boxX + 6, textY, 0xFFFFCC00, true);
        textY += 12;

        // ФИКС БАГА: Интерфейс подзорной трубы смешивал английские и захардкоженные русские строки.
        // ПРИЧИНА СБОЯ: Подписи danger/AC/HP/size/footer выводились строковыми литералами вместо Component.translatable.
        guiGraphics.drawString(mc.font, Component.translatable("gui.dndmod.spyglass.cr", MobDangerRating.getCR(target)), boxX + 6, textY, 0xFFE0E0E0, true);
        textY += 10;

        int ac = 10;
        MobAbilityScores mobScores = MobStats.getMobScores(target);
        if (mobScores != null) {
            ac = mobScores.getArmorClass();
        } else if (target instanceof LivingEntity livingTarget) {
            ac = 10 + livingTarget.getArmorValue();
        }
        guiGraphics.drawString(mc.font, Component.translatable("gui.dndmod.spyglass.ac", ac), boxX + 6, textY, 0xFFE0E0E0, true);
        textY += 10;

        int curHp = 0, maxHp = 0, tempHp = 0;
        LiveTargetHp live = LIVE_ANALYZED_HP.get(target.getId());
        if (live != null && (System.currentTimeMillis() - live.syncedAtMs()) <= 2000L) {
            curHp = (int) Math.ceil(live.currentHp());
            maxHp = (int) Math.ceil(live.maxHp());
            tempHp = (int) Math.ceil(live.tempHp());
        } else if (target instanceof LivingEntity livingTarget) {
            curHp = (int) Math.ceil(livingTarget.getHealth());
            maxHp = (int) Math.ceil(livingTarget.getMaxHealth());
            tempHp = (int) Math.ceil(livingTarget.getAbsorptionAmount());
        } else if (target instanceof EndCrystal) {
            curHp = target.getPersistentData().contains("CrystalHP") ? target.getPersistentData().getInt("CrystalHP") : 50;
            maxHp = 50;
        }
        Component hpText = tempHp > 0
                ? Component.translatable("gui.dndmod.spyglass.hp_temp", curHp, tempHp, maxHp)
                : Component.translatable("gui.dndmod.spyglass.hp", curHp, maxHp);
        guiGraphics.drawString(mc.font, hpText, boxX + 6, textY, 0xFFE0E0E0, true);
        textY += 10;

        CreatureSize size = CreatureSize.get(target);
        guiGraphics.drawString(mc.font, Component.translatable("gui.dndmod.spyglass.size", size.getDisplayName()), boxX + 6, textY, 0xFFE0E0E0, true);
        textY += 10;

        guiGraphics.fill(boxX + 6, textY + 2, boxX + boxWidth - 6, textY + 3, 0xFF3E3E3E);
        textY += 6;

        int[] baseScores = new int[6];
        if (mobScores != null) {
            for (AbilityType t : AbilityType.values()) {
                baseScores[t.ordinal()] = mobScores.getBase(t);
            }
        } else {
            Arrays.fill(baseScores, 10);
        }
        for (AbilityType type : AbilityType.values()) {
            int score = baseScores[type.ordinal()];
            guiGraphics.drawString(mc.font, type.getDisplayName() + ": " + score + " (" + AbilityType.formatModifier(score) + ")", boxX + 6, textY, 0xFFA0A0A0, true);
            textY += 10;
        }

        if (hasKnowYourEnemy) {
            guiGraphics.fill(boxX + 6, textY + 2, boxX + boxWidth - 6, textY + 3, 0xFF3E3E3E);
            textY += 6;
            for (FormattedCharSequence line : resistLines) {
                guiGraphics.drawString(mc.font, line, boxX + 6, textY, 0xFFFFAA00, true);
                textY += 9;
            }
            for (FormattedCharSequence line : immunityLines) {
                guiGraphics.drawString(mc.font, line, boxX + 6, textY, 0xFF55FFFF, true);
                textY += 9;
            }
            for (FormattedCharSequence line : vulnLines) {
                guiGraphics.drawString(mc.font, line, boxX + 6, textY, 0xFFFF5555, true);
                textY += 9;
            }
        }

        // Вместо заглушки footer_wip отображаем иконки сопротивлений, уязвимостей и иммунитетов цели
        if (!spyglassIcons.isEmpty()) {
            guiGraphics.fill(boxX + 6, textY + 2, boxX + boxWidth - 6, textY + 3, 0xFF3E3E3E);
            textY += 6;
            RenderSystem.enableBlend();
            for (int i = 0; i < spyglassIcons.size(); i++) {
                ActiveRelation rel = spyglassIcons.get(i);
                int ix = boxX + 6 + (i % 9) * 11;
                int iy = textY + (i / 9) * 11;
                ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("dndmod",
                        "textures/gui/damage_relations/" + rel.damageType.name().toLowerCase() + "_" + rel.relationType + ".png");
                guiGraphics.blit(loc, ix, iy, 0, 0, 9, 9, 16, 16);
            }
            RenderSystem.disableBlend();
        }
    }

    private record ActiveRelation(DamageType damageType, String relationType, int remainingTicks) {}

    private static int getVulnerabilityRemainingTicks(Player player, DamageType type) {
        if (player == null || type == null) return 0;
        CompoundTag nbt = player.getPersistentData();
        int maxTicks = 0;
        if (type == DamageType.LIGHTNING || type == DamageType.COLD) {
            maxTicks = Math.max(maxTicks, nbt.getInt("WaterVulnerabilityTicks"));
        }
        if (type == DamageType.BLUDGEONING) {
            maxTicks = Math.max(maxTicks, nbt.getInt("BludgeoningVulnerabilityTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("BreezeVulnerabilityTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("ShulkerBulletVulnerabilityTicks"));
        }
        if (type == DamageType.PIERCING) {
            maxTicks = Math.max(maxTicks, nbt.getInt("PiercingVulnerabilityTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("BreezeVulnerabilityTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("ElderGuardianFatigueTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("EvokerJawsVulnerabilityTicks"));
        }
        if (type == DamageType.SLASHING) {
            maxTicks = Math.max(maxTicks, nbt.getInt("SlashingVulnerabilityTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("BreezeVulnerabilityTicks"));
            maxTicks = Math.max(maxTicks, nbt.getInt("EvokerJawsVulnerabilityTicks"));
        }
        if (type == DamageType.FORCE) {
            maxTicks = Math.max(maxTicks, nbt.getInt("ShulkerBulletVulnerabilityTicks"));
        }
        return maxTicks;
    }

    private static void renderDamageRelationsOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        // БАГФИКС: Значки уязвимостей, иммунитетов и сопротивлений отображались в режиме Наблюдателя (Spectator).
        // ПРИЧИНА: renderDamageRelationsOverlay вызывается из RenderGuiEvent.Post без проверки режима игрока.
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return;

        List<ActiveRelation> relations = new ArrayList<>();
        for (DamageType type : DamageType.values()) {
            if (DamageRelations.isImmune(mc.player, type)) {
                relations.add(new ActiveRelation(type, "immune", -1));
            } else if (DamageRelations.isNonMagicalImmune(mc.player, type)) {
                relations.add(new ActiveRelation(type, "nonmagic_immune", -1));
            } else if (DamageRelations.isNonSilveredImmune(mc.player, type)) {
                relations.add(new ActiveRelation(type, "nonsilver_immune", -1));
            } else {
                if (DamageRelations.isResistant(mc.player, type)) {
                    int dur = -1;
                    if (mc.player.getPersistentData().getInt("ElementalAffinityTicks") > 0) {
                        DragonAncestry ancestry = DragonAncestry.fromId(ClientCharacterData.dragonAncestry);
                        if (ancestry != DragonAncestry.NONE && type == ancestry.getDamageType()) {
                            dur = mc.player.getPersistentData().getInt("ElementalAffinityTicks");
                        }
                    }
                    if (mc.player.getPersistentData().getInt("WildMagicAllResistanceTicks") > 0) {
                        dur = mc.player.getPersistentData().getInt("WildMagicAllResistanceTicks");
                    }
                    if (type == DamageType.FIRE && mc.player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                        dur = mc.player.getEffect(MobEffects.FIRE_RESISTANCE).getDuration();
                    }
                    relations.add(new ActiveRelation(type, "resistant", dur));
                } else if (DamageRelations.isNonMagicalResistant(mc.player, type)) {
                    int dur = -1;
                    if (mc.player.getPersistentData().getInt("StoneskinTicks") > 0
                            && DamageRelations.isPhysical(type)) {
                        dur = mc.player.getPersistentData().getInt("StoneskinTicks");
                    }
                    relations.add(new ActiveRelation(type, "nonmagic_resistant", dur));
                } else if (DamageRelations.isNonSilveredResistant(mc.player, type)) {
                    relations.add(new ActiveRelation(type, "nonsilver_resistant", -1));
                }
                if (DamageRelations.isVulnerable(mc.player, type)) {
                    relations.add(new ActiveRelation(type, "vulnerable", getVulnerabilityRemainingTicks(mc.player, type)));
                }
            }
        }
        if (relations.isEmpty()) return;

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        for (int i = 0; i < relations.size(); i++) {
            ActiveRelation rel = relations.get(i);
            int x = width / 2 + 92 + (i / 2) * 11;
            int y = height - 22 + (i % 2) * 11;
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("dndmod",
                    "textures/gui/damage_relations/" + rel.damageType.name().toLowerCase() + "_" + rel.relationType + ".png");

            boolean dim = rel.remainingTicks > 0 && rel.remainingTicks <= 60 && ((mc.level.getGameTime() / 10) % 2 == 0);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, dim ? 0.3F : 1.0F);
            RenderSystem.enableBlend();
            g.blit(loc, x, y, 0, 0, 9, 9, 16, 16);
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void renderAttackRollOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        int remaining = ClientAttackRollData.remainingTicks;
        if (remaining <= 0) return;

        float alpha = remaining <= 20 ? remaining / 20.0f : 1.0f;
        drawDieBox(g, mc, 2, 2, ClientAttackRollData.leftValue, alpha, ClientAttackRollData.hit);
        if (ClientAttackRollData.rightValue != -1) {
            drawDieBox(g, mc, 22, 2, ClientAttackRollData.rightValue, alpha, ClientAttackRollData.hit);
        }
    }

    private static void renderSavingThrowOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getWindow() == null) return;
        int remaining = ClientSavingThrowData.remainingTicks;
        if (remaining <= 0) return;

        float alpha = remaining <= 20 ? remaining / 20.0f : 1.0f;
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        int y = screenHeight - 20;

        if (ClientSavingThrowData.rightValue == -1) {
            drawDieBox(g, mc, screenWidth - 20, y, ClientSavingThrowData.leftValue, alpha, ClientSavingThrowData.success);
        } else {
            drawDieBox(g, mc, screenWidth - 40, y, ClientSavingThrowData.leftValue, alpha, ClientSavingThrowData.success);
            drawDieBox(g, mc, screenWidth - 20, y, ClientSavingThrowData.rightValue, alpha, ClientSavingThrowData.success);
        }
    }

    private static void drawDieBox(GuiGraphics g, Minecraft mc, int x, int y, int value, float alpha, boolean hit) {
        int baseRGB = hit ? 0x4EAE5B : 0xD63E3E;
        int bgCol = ((int) (0x80 * alpha) << 24) | 0x151515;
        int borderCol = ((int) (0xFF * alpha) << 24) | baseRGB;
        g.fill(x, y, x + 18, y + 18, bgCol);
        g.renderOutline(x, y, 18, 18, borderCol);

        String displayText = String.valueOf(value);
        g.drawString(mc.font, displayText, x + 9 - mc.font.width(displayText) / 2, y + 5, borderCol, true);
    }
}

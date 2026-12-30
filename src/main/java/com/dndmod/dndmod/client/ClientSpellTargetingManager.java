package com.dndmod.dndmod.client;

import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Manages client-side spell targeting for multi-target spells (e.g. Magic Missile)
 * and single-target concentration spells (e.g. Hunter's Mark).
 *
 * Architecture:
 * - selectionMode: active as soon as the player holds a targeting spell scroll.
 * - singleTargetMode: true for spells that need exactly 1 target (Hunter's Mark).
 * - selectedTargets: ordered list of entity IDs. Same entity can appear multiple times
 *   (for multi-target spells only).
 * - candidateEntityIds: set of entity IDs visible in the targeting cone (blue glow).
 * - recommendedTargetId: the single best candidate ID (-1 if none).
 *
 * Glow colors:
 * - Candidate (blue, 0x00CCFF): in cone, not yet selected
 * - Selected 1x (red, 0xFF2222)
 * - Selected 2x (darker red, 0xBB0000)
 * - Selected 3x+ (very dark red, 0x7A0000)
 */
public class ClientSpellTargetingManager {

    /** True when player is holding a targeting spell scroll. */
    public static boolean selectionMode = false;

    /** True for spells that need exactly ONE target (e.g. Hunter's Mark). */
    public static boolean singleTargetMode = false;

    /** The active spell being targeted (null if not in selection mode). */
    public static Spell activeSpell = null;

    /** Spell slot level selected by the player (from ClientModEvents). */
    public static int selectedSpellSlotLevel = 1;

    /** Ordered list of entity IDs chosen by the player (via RMB). Same ID may appear multiple times. */
    public static final List<Integer> selectedTargets = new ArrayList<>();

    /** Maximum number of targets (missiles) for the current spell+level. */
    public static int maxTargets = 0;

    /** Entity IDs currently inside the targeting cone (blue glow candidates). */
    public static final LinkedHashSet<Integer> candidateEntityIds = new LinkedHashSet<>();

    /** The single recommended target ID (closest to crosshair, inside cone). -1 = none. */
    public static int recommendedTargetId = -1;

    // -------------------------------------------------------------------------
    // Main update — called every client tick from ClientModEvents
    // -------------------------------------------------------------------------

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }

        String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
        if ("guardian".equals(activeShape)) {
            selectionMode = true;
            singleTargetMode = true;
            maxTargets = 1;
            activeSpell = null;
            updateCandidates(mc);
            if (!candidateEntityIds.isEmpty() || !selectedTargets.isEmpty()) {
                mc.levelRenderer.requestOutlineEffect();
            }
            return;
        }

        // Determine active spell from held item
        ItemStack mainHand = mc.player.getInventory().getSelected();
        String spellId = resolveSpellId(mainHand);

        Spell spell = !spellId.isEmpty() ? SpellRegistry.getSpell(spellId) : null;

        boolean isTwinned = "twinned_spell".equals(ClientCharacterData.activeMetamagic)
                && spell != null
                && !"mage_hand".equals(spell.getId())
                && spell.getRangeFeet() > 0.0
                && (spell.getAoEShape() == null || spell.getAoESizeFeet() <= 0.0);

        Spell.TargetingMode targetingMode = spell != null ? spell.getTargetingMode(ClientCharacterData.level) : Spell.TargetingMode.NONE;
        boolean isSplitEnchantment = spell != null
                && ClientCharacterData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SPLIT_ENCHANTMENT)
                && spell.getSchool() == com.dndmod.dndmod.spell.MagicSchool.ENCHANTMENT
                && spell.getLevel() >= 1
                && targetingMode == Spell.TargetingMode.SINGLE
                && spell.getMaxTargets(selectedSpellSlotLevel, ClientCharacterData.level) == 1
                && !isSpellAttackResolution(spell);
        if (spell != null && (targetingMode != Spell.TargetingMode.NONE || isTwinned)) {
            selectionMode = true;
            singleTargetMode = (targetingMode == Spell.TargetingMode.SINGLE) && !isTwinned && !isSplitEnchantment;
            activeSpell = spell;
            selectedSpellSlotLevel = ClientModEvents.selectedSpellSlotLevel;
            maxTargets = (isTwinned || isSplitEnchantment) ? 2 : spell.getMaxTargets(selectedSpellSlotLevel, ClientCharacterData.level);

            updateCandidates(mc);

            // Request outline shader each tick so the glow actually renders
            if (!candidateEntityIds.isEmpty() || !selectedTargets.isEmpty()) {
                mc.levelRenderer.requestOutlineEffect();
            }
        } else {
            reset();
        }
    }

    // -------------------------------------------------------------------------
    // Candidate update
    // -------------------------------------------------------------------------

    private static void updateCandidates(Minecraft mc) {
        candidateEntityIds.clear();
        recommendedTargetId = -1;

        if (mc.player == null || mc.level == null) return;

        if (activeSpell != null && "heat_metal".equals(activeSpell.getId()) && "heat_metal".equals(ClientCharacterData.activeConcentrationSpell) && !mc.player.isShiftKeyDown()) {
            int existingTargetId = getEntityIdByUuid(ClientCharacterData.heatMetalTargetUuid);
            if (existingTargetId != -1) {
                recommendedTargetId = existingTargetId;
                candidateEntityIds.add(existingTargetId);
                return;
            }
        }

        String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
        if (activeSpell == null && !"guardian".equals(activeShape)) return;

        double rangeBlocks = 16.0;
        if (activeSpell != null) {
            rangeBlocks = Spell.getSpellRange(mc.player, activeSpell);
        }
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 lookVec = mc.player.getLookAngle();

        // ~1/3 of screen = 30 degrees half-angle cone
        double cosThreshold = Math.cos(Math.toRadians(30.0));

        double bestDot = -1.0;

        AABB searchBox = mc.player.getBoundingBox().inflate(rangeBlocks);
        for (LivingEntity le : mc.level.getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (!le.isAlive() || le == mc.player) continue;
            if (activeSpell != null) {
                if (activeSpell.getId().equals("feather_fall") && le.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) continue;
                if ("gaseous_form".equals(activeSpell.getId()) && !(le instanceof net.minecraft.world.entity.player.Player)) continue;
                if ("benign_transposition".equals(activeSpell.getId())
                        && !com.dndmod.dndmod.character.WizardSchoolMechanicsManager.isWillingSmallOrMedium(le, mc.player)) {
                    continue;
                }
                if (activeSpell.getId().equals("heat_metal") && !com.dndmod.dndmod.spell.HeatMetalSpell.isMetalArmorWearing(le) && !com.dndmod.dndmod.spell.HeatMetalSpell.isHeatableItem(le.getMainHandItem())) continue;
                if ("rally".equals(activeSpell.getId())) {
                    boolean isFriendly = false;
                    if (le instanceof net.minecraft.world.entity.player.Player) {
                        isFriendly = true;
                    } else if (le instanceof net.minecraft.world.entity.animal.Animal || le instanceof net.minecraft.world.entity.npc.Villager) {
                        isFriendly = true;
                    } else if (le instanceof net.minecraft.world.entity.NeutralMob neutral) {
                        if (le instanceof net.minecraft.world.entity.Mob mob) {
                            if (mob.getPersistentData().getBoolean("TamedByGnome") || mob.getPersistentData().getBoolean("AnimateDeadSkeleton") || mob.getPersistentData().getBoolean("AnimateDeadZombie")) {
                                isFriendly = true;
                            }
                        }
                    }
                    if (!isFriendly) continue;
                }
            }
            if (activeSpell != null && "lay_on_hands".equals(activeSpell.getId())) {
                boolean isAllowed = false;
                if (le instanceof net.minecraft.world.entity.player.Player) {
                    isAllowed = true;
                } else {
                    boolean isPeaceful = le instanceof net.minecraft.world.entity.animal.Animal 
                            || le instanceof net.minecraft.world.entity.npc.Villager
                            || le instanceof net.minecraft.world.entity.ambient.AmbientCreature
                            || le instanceof net.minecraft.world.entity.animal.IronGolem
                            || le instanceof net.minecraft.world.entity.animal.SnowGolem;
                    boolean isNeutral = le instanceof net.minecraft.world.entity.NeutralMob;
                    if (isPeaceful || isNeutral) {
                        if (le instanceof net.minecraft.world.entity.Mob mob) {
                            LivingEntity target = mob.getTarget();
                            if (target != null) {
                                boolean targetIsPeaceful = target instanceof net.minecraft.world.entity.player.Player
                                        || target instanceof net.minecraft.world.entity.animal.Animal
                                        || target instanceof net.minecraft.world.entity.npc.Villager
                                        || target instanceof net.minecraft.world.entity.ambient.AmbientCreature
                                        || target instanceof net.minecraft.world.entity.animal.IronGolem
                                        || target instanceof net.minecraft.world.entity.animal.SnowGolem;
                                if (!targetIsPeaceful) {
                                    isAllowed = true;
                                }
                            } else {
                                isAllowed = true;
                            }
                        } else {
                            isAllowed = true;
                        }
                    }
                }
                if (!isAllowed) continue;
            }

            Vec3 entityCenter = le.getBoundingBox().getCenter();
            double dist = eyePos.distanceTo(entityCenter);
            if (dist > rangeBlocks) continue;

            // Line-of-sight check (solid blocks) — magic missile ignores walls once targeted,
            // but candidates (blue glow) must be visible
            if (!hasLineOfSight(mc, eyePos, entityCenter)) continue;

            Vec3 toEntity = entityCenter.subtract(eyePos).normalize();
            double dot = lookVec.dot(toEntity);
            if (dot >= cosThreshold) {
                candidateEntityIds.add(le.getId());
                if (dot > bestDot) {
                    bestDot = dot;
                    recommendedTargetId = le.getId();
                }
            }
        }
    }

    /** Simple block line-of-sight check from eye to entity center. */
    private static boolean hasLineOfSight(Minecraft mc, Vec3 from, Vec3 to) {
        if (mc.level == null) return false;
        BlockHitResult hit = mc.level.clip(new ClipContext(
                from, to,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mc.player
        ));
        return hit.getType() == HitResult.Type.MISS;
    }

    // -------------------------------------------------------------------------
    // Target selection / cancellation
    // -------------------------------------------------------------------------

    /**
     * Called on RMB press: add the recommended target (or self if aiming at self).
     * @return true if a target was added
     */
    public static boolean tryAddRecommendedTarget() {
        if (!selectionMode || activeSpell == null) return false;
        if (selectedTargets.size() >= maxTargets) return false;

        if (recommendedTargetId != -1) {
            boolean disallowDuplicate = activeSpell != null
                    && maxTargets == 2
                    && !"magic_missile".equals(activeSpell.getId())
                    && !"scorching_ray".equals(activeSpell.getId())
                    && !"eldritch_blast".equals(activeSpell.getId());
            if (disallowDuplicate && selectedTargets.contains(recommendedTargetId)) {
                return false;
            }
            selectedTargets.add(recommendedTargetId);
            return true;
        }

        // Try direct entity hit result (for self-targeting)
        Minecraft mc = Minecraft.getInstance();
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) {
            net.minecraft.world.phys.EntityHitResult ehr = (net.minecraft.world.phys.EntityHitResult) mc.hitResult;
            if (ehr.getEntity() instanceof LivingEntity le) {
                selectedTargets.add(le.getId());
                return true;
            }
        }
        return false;
    }

    /**
     * Called on Middle Mouse Button press: remove the last selected target.
     * @return true if a target was removed
     */
    public static boolean cancelLastTarget() {
        if (!selectedTargets.isEmpty()) {
            selectedTargets.remove(selectedTargets.size() - 1);
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Query helpers
    // -------------------------------------------------------------------------

    /** How many times entity with given ID appears in selectedTargets. */
    public static int getSelectCount(int entityId) {
        int count = 0;
        for (int id : selectedTargets) {
            if (id == entityId) count++;
        }
        return count;
    }

    public static boolean isCandidate(int entityId) {
        return candidateEntityIds.contains(entityId);
    }

    public static boolean isSelected(int entityId) {
        return selectedTargets.contains(entityId);
    }

    public static boolean isTargetingActive() {
        return selectionMode;
    }

    // -------------------------------------------------------------------------
    // Cast payload builder
    // -------------------------------------------------------------------------

    /**
     * Builds the final ordered target ID list to send to the server on LMB cast.
     * - If player pre-selected targets via RMB: use those, padding remaining missiles to last target.
     * - If no pre-selection but recommended target exists: fill all missiles to recommended target.
     * - Otherwise: empty list (no cast).
     */
    public static List<Integer> buildCastTargetList() {
        List<Integer> result = new ArrayList<>();

        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (activeSpell != null && "heat_metal".equals(activeSpell.getId()) && "heat_metal".equals(ClientCharacterData.activeConcentrationSpell) && mc.player != null && !mc.player.isShiftKeyDown()) {
            int existingTargetId = getEntityIdByUuid(ClientCharacterData.heatMetalTargetUuid);
            if (existingTargetId != -1) {
                result.add(existingTargetId);
                return result;
            }
        }

        // ФИКС БАГА: beacon_of_hope (maxTargets = 1024) и другие групповые заклинания заполняли список 1024 дубликатами цели.
        // ПРИЧИНА СБОЯ: Дублирование оставшихся зарядов в последнюю цель нужно только для многолучевых атак (magic_missile, scorching_ray, eldritch_blast).
        boolean padMultiBeam = activeSpell != null && ("magic_missile".equals(activeSpell.getId())
                || "scorching_ray".equals(activeSpell.getId())
                || "eldritch_blast".equals(activeSpell.getId()));

        if (!selectedTargets.isEmpty()) {
            result.addAll(selectedTargets);
            if (padMultiBeam) {
                int lastId = result.get(result.size() - 1);
                while (result.size() < maxTargets) {
                    result.add(lastId);
                }
            }
        } else if (recommendedTargetId != -1) {
            int count = padMultiBeam ? maxTargets : 1;
            for (int i = 0; i < count; i++) {
                result.add(recommendedTargetId);
            }
        }
        return result;
    }

    // -------------------------------------------------------------------------
    // Reset
    // -------------------------------------------------------------------------

    public static void reset() {
        selectionMode = false;
        singleTargetMode = false;
        activeSpell = null;
        selectedTargets.clear();
        candidateEntityIds.clear();
        recommendedTargetId = -1;
        maxTargets = 0;
    }

    private static boolean isSpellAttackResolution(Spell spell) {
        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd
                && dd.getDefinition() != null && dd.getDefinition().resolution != null) {
            return "SPELL_ATTACK".equalsIgnoreCase(dd.getDefinition().resolution.type);
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static String resolveSpellId(ItemStack stack) {
        String id = SpellScrollHelper.extractAbilityId(stack);
        if (stack.is(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get())) {
            return ("rally".equals(id) || "feinting_attack".equals(id)) ? id : "";
        }
        return id;
    }

    public static int getEntityIdByUuid(String uuidStr) {
        if (uuidStr == null || uuidStr.isEmpty()) return -1;
        try {
            java.util.UUID uuid = java.util.UUID.fromString(uuidStr);
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level != null) {
                for (net.minecraft.world.entity.Entity entity : mc.level.entitiesForRendering()) {
                    if (entity.getUUID().equals(uuid)) {
                        return entity.getId();
                    }
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return -1;
    }
}

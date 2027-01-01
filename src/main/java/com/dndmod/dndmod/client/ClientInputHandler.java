package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.client.gui.DeathSaveChatScreen;
import com.dndmod.dndmod.client.gui.RangerMapScreen;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.network.packet.BreezeJumpRequestPacket;
import com.dndmod.dndmod.network.packet.CastSpellPacket;
import com.dndmod.dndmod.network.packet.DeathSaveNextRollPacket;
import com.dndmod.dndmod.network.packet.ExecuteManeuverPacket;
import com.dndmod.dndmod.network.packet.FinishFortunePacket;
import com.dndmod.dndmod.network.packet.FinishLockpickPacket;
import com.dndmod.dndmod.network.packet.OffhandAttackPacket;
import com.dndmod.dndmod.network.packet.RequestNextFortuneRollPacket;
import com.dndmod.dndmod.network.packet.SwapHotbarPacket;
import com.dndmod.dndmod.network.packet.SyncAttackPacket;
import com.dndmod.dndmod.network.packet.SyncSelectedSpellSlotLevelPacket;
import com.dndmod.dndmod.network.packet.WildShapeAttackPacket;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ClientInputHandler {

    public static final KeyMapping KEY_HOTBAR_C = new KeyMapping(
            "key.dndmod.hotbar_c", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.dndmod");
    public static final KeyMapping KEY_HOTBAR_Z = new KeyMapping(
            "key.dndmod.hotbar_z", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.dndmod");
    public static final KeyMapping KEY_RANGER_MAP = new KeyMapping(
            "key.dndmod.ranger_map", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "key.categories.dndmod");

    static boolean rightClickWasDown = false;
    private static int crownLockedTargetId = -1;
    private static boolean wasJumpKeyDown = false;
    private static boolean fearActive = false;
    private static int fearSourceId = -1;
    private static double fearSourceX = 0.0;
    private static double fearSourceY = 0.0;
    private static double fearSourceZ = 0.0;

    public static void updateFearSource(int sourceEntityId, double x, double y, double z, boolean active) {
        fearActive = active;
        fearSourceId = sourceEntityId;
        fearSourceX = x;
        fearSourceY = y;
        fearSourceZ = z;
    }

    public static void resetFearState() {
        fearActive = false;
        fearSourceId = -1;
        fearSourceX = 0.0;
        fearSourceY = 0.0;
        fearSourceZ = 0.0;
    }

    public static boolean isFearCameraActive(net.minecraft.world.entity.player.Player player) {
        return fearActive && player != null && player.hasEffect(ModEffects.FRIGHTENED)
                && !player.isCreative() && !player.isSpectator();
    }

    @javax.annotation.Nullable
    public static net.minecraft.world.phys.Vec3 getFearSourcePos(net.minecraft.world.level.Level level) {
        if (!fearActive) return null;
        if (level != null && fearSourceId >= 0) {
            Entity ent = level.getEntity(fearSourceId);
            if (ent != null && ent.isAlive()) {
                return ent.getEyePosition();
            }
        }
        return new net.minecraft.world.phys.Vec3(fearSourceX, fearSourceY, fearSourceZ);
    }

    public static void resetCrownOfMadnessState() {
        crownLockedTargetId = -1;
    }

    public static void resetConditionInputState() {
        wasJumpKeyDown = false;
    }

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(KEY_HOTBAR_C);
        event.register(KEY_HOTBAR_Z);
        event.register(KEY_RANGER_MAP);
    }

    @SubscribeEvent
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            boolean isPetrified = mc.player.hasEffect(ModEffects.PETRIFIED) || mc.player.getPersistentData().contains("PetrifiedTicks");
            if ((mc.player.hasEffect(ModEffects.PARALYZED) || isPetrified) && mc.screen == null) {
                event.setCanceled(true);
                return;
            }
            if (mc.player.hasEffect(ModEffects.FRIGHTENED)) {
                event.setCanceled(true);
                return;
            }
            if (mc.player.hasEffect(ModEffects.CHARMED) && event.getButton() == 0 && event.getAction() == 1) {
                UUID charmedSourceUuid = mc.player.getPersistentData().hasUUID("CharmedSource")
                        ? mc.player.getPersistentData().getUUID("CharmedSource") : null;
                if (charmedSourceUuid != null && mc.hitResult instanceof EntityHitResult ehr
                        && ehr.getEntity().getUUID().equals(charmedSourceUuid)) {
                    mc.player.displayClientMessage(Component.translatable("message.dndmod.charmed_friend"), true);
                    event.setCanceled(true);
                    return;
                }
            }
        }

        if (event.getButton() == 0 && event.getAction() == 1) {
            if (ClientDeathSaveData.active
                    && (mc.screen == null || mc.screen instanceof com.dndmod.dndmod.client.gui.DeathSaveChatScreen)
                    && handleDeathSaveClick()) {
                event.setCanceled(true);
            }
        }

        if (event.getButton() == 2 && event.getAction() == 1 && mc.player != null && mc.screen == null) {
            if (ClientSpellTargetingManager.isTargetingActive()) {
                if (!ClientSpellTargetingManager.selectedTargets.isEmpty()) {
                    ClientSpellTargetingManager.selectedTargets.remove(ClientSpellTargetingManager.selectedTargets.size() - 1);
                    mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.8F);
                }
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onScreenMouseButtonPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0) return;
        if (ClientDeathSaveData.active
                && event.getScreen() instanceof com.dndmod.dndmod.client.gui.DeathSaveChatScreen
                && handleDeathSaveClick()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.hasEffect(ModEffects.FRIGHTENED) && event.getKey() != GLFW.GLFW_KEY_ESCAPE) {
            return;
        }
        if (mc.player == null || mc.screen != null || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        if (ClientDeathSaveData.active && (mc.options.keyChat.matches(event.getKey(), event.getScanCode())
                || mc.options.keyCommand.matches(event.getKey(), event.getScanCode()))) {
            mc.setScreen(new DeathSaveChatScreen());
            return;
        }

        if (KEY_RANGER_MAP.matches(event.getKey(), event.getScanCode())) {
            if (ClientCharacterData.characterCreated && ClientCharacterData.hasFeature(ClassFeatureType.NATURAL_EXPLORER)) {
                mc.setScreen(new RangerMapScreen());
                return;
            }
        }
        if (ClientMageHandController.isActive()) {
            if (KEY_HOTBAR_C.matches(event.getKey(), event.getScanCode())) {
                ClientMageHandController.toggleActionLayout();
            } else if (mc.options.keyTogglePerspective.matches(event.getKey(), event.getScanCode())) {
                // Во время управления Волшебной рукой разрешены только 2 режима камеры от третьего лица (без 1-го лица игрока)
                while (mc.options.keyTogglePerspective.consumeClick()) {
                    // consume pending toggle
                }
                net.minecraft.client.CameraType next =
                        mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT
                                ? net.minecraft.client.CameraType.THIRD_PERSON_BACK
                                : net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
                mc.options.setCameraType(next);
            } else if (mc.options.keyInventory.matches(event.getKey(), event.getScanCode())) {
                while (mc.options.keyInventory.consumeClick()) {
                    // блокируем открытие инвентаря игрока
                }
            }
            return;
        }
        if (KEY_HOTBAR_C.matches(event.getKey(), event.getScanCode())) {
            int next = (HotbarAnimationManager.getActiveInteractiveLayout() == 1) ? 0 : 1;
            triggerHotbarSwap(next);
        } else if (KEY_HOTBAR_Z.matches(event.getKey(), event.getScanCode())) {
            int next = (HotbarAnimationManager.getActiveInteractiveLayout() == 2) ? 0 : 2;
            triggerHotbarSwap(next);
        } else if (mc.options.keyInventory.matches(event.getKey(), event.getScanCode())) {
            if (HotbarAnimationManager.getActiveInteractiveLayout() != 0) {
                triggerHotbarSwap(0);
                while (mc.options.keyInventory.consumeClick()) {
                    // consume pending key press
                }
            }
        }
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        boolean isPlayerInventory = event.getNewScreen() instanceof InventoryScreen
                || event.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
        if (isPlayerInventory) {
            if (ClientMageHandController.isActive()) {
                // ФИКС БАГА: В креативе клавиша E открывала CreativeModeInventoryScreen вместо заблокированного InventoryScreen.
                event.setCanceled(true);
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (ModEffects.isIncapacitated(mc.player)) {
                event.setCanceled(true);
                return;
            }
            if (event.getNewScreen() instanceof InventoryScreen
                    && (HotbarAnimationManager.currentLayout != 0 || HotbarAnimationManager.targetLayout != 0)) {
                triggerHotbarSwap(0);
                event.setCanceled(true);
            }
        }
    }

    public static void triggerHotbarSwap(int targetLayout) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int currentLayout = HotbarAnimationManager.getActiveInteractiveLayout();
        HotbarAnimationManager.saveSelectedSlot(currentLayout, mc.player.getInventory().selected);

        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            items.add(mc.player.getInventory().items.get(i));
        }
        HotbarAnimationManager.startTransition(targetLayout, items);
        mc.player.getInventory().selected = HotbarAnimationManager.loadSelectedSlot(targetLayout);

        PacketDistributor.sendToServer(new SwapHotbarPacket(targetLayout));
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        boolean isPetrified = mc.player.hasEffect(ModEffects.PETRIFIED) || mc.player.getPersistentData().contains("PetrifiedTicks");
        if (mc.player.hasEffect(ModEffects.PARALYZED) || isPetrified) {
            event.setCanceled(true);
            return;
        }

        if (HotbarAnimationManager.getActiveInteractiveLayout() == 0) return;

        boolean hasSpellSlots = false;
        if (ClientCharacterData.characterClass != null && ClientCharacterData.characterClass != CharacterClass.WARLOCK) {
            for (int i = 1; i <= 5; i++) {
                if (ClientCharacterData.getMaxSpellSlots(i) > 0 || ClientCharacterData.getCurrentSpellSlots(i) > 0) {
                    hasSpellSlots = true;
                    break;
                }
            }
        }

        if (hasSpellSlots) {
            event.setCanceled(true);
            ItemStack stack = mc.player.getInventory().getSelected();
            if (isSpellOrAbilityItem(stack)) {
                List<Integer> validLevels = getValidSpellSlotLevels(stack);
                if (!validLevels.isEmpty()) {
                    double deltaY = event.getScrollDeltaY();
                    if (deltaY != 0) {
                        int currentIndex = validLevels.indexOf(ClientModEvents.selectedSpellSlotLevel);
                        if (currentIndex == -1) {
                            setSelectedSpellSlotLevel(validLevels.get(0));
                        } else if (deltaY < 0 && currentIndex + 1 < validLevels.size()) {
                            setSelectedSpellSlotLevel(validLevels.get(currentIndex + 1));
                        } else if (deltaY > 0 && currentIndex - 1 >= 0) {
                            setSelectedSpellSlotLevel(validLevels.get(currentIndex - 1));
                        }
                    }
                }
            }
        }
    }

    public static String extractHeldAbilityOrSpellId(ItemStack stack) {
        return SpellScrollHelper.extractAbilityId(stack);
    }

    private static boolean isSpellOrAbilityItem(ItemStack stack) {
        return stack.is(ModItems.SPELL_SCROLL.get())
                || stack.is(ModItems.FIREBALL_SCROLL.get())
                || stack.is(ModItems.FIREBOLT_SCROLL.get())
                || stack.is(ModItems.MAGIC_MISSILE_SCROLL.get())
                || stack.is(ModItems.MISTY_STEP_SCROLL.get())
                || stack.is(ModItems.SCORCHING_RAY_SCROLL.get())
                || stack.is(ModItems.CLASS_ABILITY.get());
    }

    public static List<Integer> getValidSpellSlotLevels(ItemStack stack) {
        List<Integer> list = new ArrayList<>();
        if (stack.isEmpty() || ClientCharacterData.characterClass == null) return list;

        String spellId = extractHeldAbilityOrSpellId(stack);
        if (spellId.isEmpty()) return list;

        if ("slot_to_sorcery_points".equals(spellId)) {
            for (int s = 1; s <= 5; s++) {
                if (ClientCharacterData.getCurrentSpellSlots(s) > 0) {
                    list.add(s);
                }
            }
            if (list.isEmpty()) list.add(1);
            return list;
        }

        if ("sorcery_points_to_slot".equals(spellId)) {
            int charges = ClientCharacterData.getClassResourceCharges();
            for (int s = 1; s <= 5; s++) {
                int cost = switch (s) {
                    case 1 -> 2;
                    case 2 -> 3;
                    case 3 -> 5;
                    case 4 -> 6;
                    case 5 -> 7;
                    default -> 999;
                };
                if (ClientCharacterData.getMaxSpellSlots(s) > 0 && charges >= cost) {
                    list.add(s);
                }
            }
            if (list.isEmpty()) list.add(1);
            return list;
        }

        if ("arcane_recovery".equals(spellId)) {
            int charges = ClientCharacterData.getClassResourceCharges();
            for (int s = 1; s <= 5; s++) {
                if (ClientCharacterData.getMaxSpellSlots(s) > 0
                        && ClientCharacterData.getCurrentSpellSlots(s) < ClientCharacterData.getMaxSpellSlots(s)
                        && s <= charges) {
                    list.add(s);
                }
            }
            if (list.isEmpty()) list.add(1);
            return list;
        }

        Spell spell = SpellRegistry.getSpell(spellId);
        if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && dd.isSpellSlotRestoreSelector()) {
            int charges = ClientCharacterData.getClassResourceCharges();
            for (int s = 1; s <= 5; s++) {
                int cost = dd.getClassResourceCostForLevel(s);
                if (ClientCharacterData.getMaxSpellSlots(s) > 0
                        && ClientCharacterData.getCurrentSpellSlots(s) < ClientCharacterData.getMaxSpellSlots(s)
                        && (cost <= 0 || charges >= cost)) {
                    list.add(s);
                }
            }
            if (list.isEmpty()) list.add(1);
            return list;
        }
        if (spell == null || spell.getLevel() < 1) return list;

        int baseLvl = spell.getLevel();
        for (int s = baseLvl; s <= 5; s++) {
            if (ClientCharacterData.getCurrentSpellSlots(s) > 0) {
                list.add(s);
            }
        }
        if (list.isEmpty()) list.add(baseLvl);
        return list;
    }

    public static void setSelectedSpellSlotLevel(int level) {
        if (ClientModEvents.selectedSpellSlotLevel != level) {
            ClientModEvents.selectedSpellSlotLevel = level;
            PacketDistributor.sendToServer(new SyncSelectedSpellSlotLevelPacket(level));
        }
    }

    public static void validateSelectedSpellSlotLevel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        ItemStack stack = mc.player.getInventory().getSelected();
        List<Integer> validLevels = getValidSpellSlotLevels(stack);
        if (validLevels.isEmpty()) {
            setSelectedSpellSlotLevel(0);
            return;
        }
        if (!validLevels.contains(ClientModEvents.selectedSpellSlotLevel)) {
            setSelectedSpellSlotLevel(validLevels.get(0));
        }
    }

    @SubscribeEvent
    public static void onInteractionKeyMappingTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // ФИКС БАГА: ЛКМ/ПКМ во время управления Волшебной рукой всё ещё выбрасывали игрока из руки.
        // ПРИЧИНА СБОЯ: ClientInputHandler запускался раньше ClientMageHandController (одинаковый приоритет),
        // видел свиток mage_hand в реальной руке игрока и отправлял CastSpellPacket("mage_hand").
        if (ClientMageHandController.isActive()) return;

        // В бесшовном режиме Mislead блокируем обычные ЛКМ/ПКМ по миру, чтобы бегущий двойник не ломал блоки вдалеке
        if (ClientMisleadController.isControllingInvisibleBody()
                && !isSpellOrAbilityItem(mc.player.getInventory().getSelected())
                && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        if (ModEffects.isIncapacitated(mc.player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (event.isPickBlock() && HotbarAnimationManager.getActiveInteractiveLayout() != 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (mc.player.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (ClientModEvents.isPhantomEyesActive && event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
        if (!activeShape.isEmpty()) {
            // ФИКС БАГА: Игрок в форме овцы мог атаковать или совершать другие действия.
            if ("sheep".equals(activeShape)) {
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
            ItemStack held = mc.player.getMainHandItem();
            if (isSpellOrAbilityItem(held) && (event.isAttack() || event.isUseItem())) {
                // ФИКС БАГА: В диком облике попытка использовать druid_recovery, рывок или смену формы перехватывалась и принудительно вызывала revert_form.
                String heldId = extractHeldAbilityOrSpellId(held);
                if (!"druid_recovery".equals(heldId) && !"dash".equals(heldId) && !com.dndmod.dndmod.spell.WildShapeFormRegistry.isWildShape(heldId)) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                    PacketDistributor.sendToServer(new CastSpellPacket("revert_form", List.of(), null, 1));
                    return;
                }
            }
            if (event.isAttack()) {
                event.setCanceled(true);
                event.setSwingHand(false);
                if ("creeper".equals(activeShape)) return;

                int targetId = -1;
                if ("guardian".equals(activeShape)) {
                    targetId = ClientSpellTargetingManager.recommendedTargetId;
                } else if (mc.hitResult instanceof EntityHitResult entityHit) {
                    targetId = entityHit.getEntity().getId();
                }

                mc.player.swing(InteractionHand.MAIN_HAND);
                if (mc.getConnection() != null) {
                    mc.getConnection().send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
                }
                PacketDistributor.sendToServer(new WildShapeAttackPacket(targetId));
                return;
            }
        }

        if (event.isUseItem()) {
            ItemStack offhand = mc.player.getOffhandItem();
            ItemStack mainhand = mc.player.getMainHandItem();
            if (WeaponManager.canAttackWithOffhand(mainhand, offhand,
                    ClientCharacterData.hasFeat(WeaponManager.DUAL_WIELDER_FEAT_ID))) {
                boolean bypass = false;
                boolean mainHandIsWeapon = WeaponStatsRegistry.isWeapon(mainhand.getItem());
                if (mc.hitResult instanceof BlockHitResult blockHit) {
                    BlockState state = mc.level.getBlockState(blockHit.getBlockPos());
                    if (isInteractable(state) || (!mainHandIsWeapon && !mainhand.isEmpty())) {
                        bypass = true;
                    }
                } else if (mc.hitResult instanceof EntityHitResult entityHit && isInteractableEntity(entityHit.getEntity())) {
                    bypass = true;
                }

                if (!bypass) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                    if (rightClickWasDown || mc.player.getPersistentData().getInt("DndLayout2Cooldown") > 0) return;

                    int targetId = -1;
                    if (mc.hitResult instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity le && le.isAlive()) {
                        targetId = le.getId();
                    }

                    // ФИКС БАГА: Удар левой рукой в воздух тратил бонусное действие и запускал перезарядку.
                    // ПРИЧИНА СБОЯ: OffhandCooldown выставлялся и пакет отправлялся даже когда targetId == -1 (нет цели).
                    mc.player.swing(InteractionHand.OFF_HAND);
                    if (mc.getConnection() != null) {
                        mc.getConnection().send(new ServerboundSwingPacket(InteractionHand.OFF_HAND));
                    }
                    if (targetId != -1) {
                        int maxCD = ClientCharacterData.hasFeature(ClassFeatureType.EXTRA_ATTACK) ? 60 : 120;
                        mc.player.getPersistentData().putInt("OffhandCooldown", maxCD);
                        mc.player.getPersistentData().putInt("OffhandMaxCooldown", maxCD);
                        PacketDistributor.sendToServer(new OffhandAttackPacket(targetId));
                    }
                    return;
                }
            }
        }

        ItemStack weapon = mc.player.getInventory().getSelected();
        if (weapon.is(ModItems.BATTLE_MANEUVER.get())) {
            CustomData customData = weapon.get(DataComponents.CUSTOM_DATA);
            String maneuverId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
            if ("evasive_footwork".equals(maneuverId) && event.isAttack()) {
                event.setCanceled(true);
                event.setSwingHand(false);
                int activeLayout = ModEvents.getActiveLayout(mc.player);
                int layoutCd = (activeLayout == 1)
                        ? mc.player.getPersistentData().getInt("DndLayout1Cooldown")
                        : (activeLayout == 2 ? mc.player.getPersistentData().getInt("DndLayout2Cooldown") : 0);
                if (layoutCd <= 0 && (mc.player.isCreative() || ClientCharacterData.classResourceCharges > 0)) {
                    com.dndmod.dndmod.client.fp.FpClassAbilityController.get().triggerAbility("evasive_footwork");
                }
                PacketDistributor.sendToServer(new ExecuteManeuverPacket(maneuverId));
                return;
            }
            if (com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(maneuverId) instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd
                    && !dd.hasBuiltinBehavior()
                    && !dd.isWeaponStrikeManeuver()
                    && (event.isAttack() || event.isUseItem())) {
                event.setCanceled(true);
                event.setSwingHand(false);
                PacketDistributor.sendToServer(new ExecuteManeuverPacket(maneuverId));
                return;
            }
        }

        boolean isTargetingManeuver = false;
        String maneuverSpellId = "";
        if (weapon.is(ModItems.BATTLE_MANEUVER.get())) {
            CustomData customData = weapon.get(DataComponents.CUSTOM_DATA);
            String mId = (customData != null) ? customData.copyTag().getString("ManeuverId") : "";
            if ("rally".equals(mId) || "feinting_attack".equals(mId)) {
                isTargetingManeuver = true;
                maneuverSpellId = mId;
            }
        }

        if (isSpellOrAbilityItem(weapon) || isTargetingManeuver) {
            String spellId = isTargetingManeuver ? maneuverSpellId : extractHeldAbilityOrSpellId(weapon);
            if (!spellId.isEmpty()) {
                if (ClientSpellTargetingManager.isTargetingActive()) {
                    if (event.isUseItem() || event.isAttack()) {
                        event.setCanceled(true);
                        event.setSwingHand(false);

                        if (event.isUseItem()) {
                            boolean added = false;
                            if (isSelfTargetableOnAirRightClick(spellId)
                                    && (ClientSpellTargetingManager.recommendedTargetId == -1 || mc.player.isShiftKeyDown())) {
                                int selfId = mc.player.getId();
                                if (ClientSpellTargetingManager.selectedTargets.size() < ClientSpellTargetingManager.maxTargets
                                        && !ClientSpellTargetingManager.selectedTargets.contains(selfId)) {
                                    ClientSpellTargetingManager.selectedTargets.add(selfId);
                                    triggerSelfBuffGlow(spellId);
                                    added = true;
                                }
                            } else {
                                added = ClientSpellTargetingManager.tryAddRecommendedTarget();
                            }
                            mc.player.playSound(added ? SoundEvents.ARROW_HIT_PLAYER : SoundEvents.ANVIL_LAND,
                                    added ? 1.0F : 0.3F, added ? 1.0F : 1.5F);
                        } else {
                            List<Integer> targetEntityIds = ClientSpellTargetingManager.buildCastTargetList();
                            if (!targetEntityIds.isEmpty()) {
                                dispatchSpellCast(mc, spellId, targetEntityIds, null, ClientModEvents.selectedSpellSlotLevel);
                            } else if ("benign_transposition".equals(spellId)) {
                                Spell btSpell = SpellRegistry.getSpell(spellId);
                                double btRange = btSpell != null ? Spell.getSpellRange(mc.player, btSpell) : 10.0;
                                HitResult btHit = getSpellHitResult(mc.player, btRange);
                                BlockPos btPos = null;
                                if (btHit instanceof BlockHitResult bhr) {
                                    btPos = bhr.getBlockPos().relative(bhr.getDirection());
                                }
                                if (btPos != null) {
                                    dispatchSpellCast(mc, spellId, List.of(), btPos, ClientModEvents.selectedSpellSlotLevel);
                                } else {
                                    mc.player.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
                                }
                            } else {
                                mc.player.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
                            }
                            ClientSpellTargetingManager.reset();
                        }
                        return;
                    }
                }

                if (event.isAttack() || ("mage_hand".equals(spellId) && event.isUseItem())) {
                    if (!"divine_punishment".equals(spellId) && !"reckless_attack".equals(spellId)
                            && !"frenzy_attack".equals(spellId) && !"war_magic_attack".equals(spellId)
                            && !"guided_strike".equals(spellId)) {
                        event.setCanceled(true);
                        event.setSwingHand(false);

                        List<Integer> targetEntityIds = new ArrayList<>();
                        BlockPos targetBlockPos = null;
                        double rangeBlocks = 45.0;
                        Spell spell = SpellRegistry.getSpell(spellId);
                        if (spell != null) {
                            rangeBlocks = Spell.getSpellRange(mc.player, spell);
                            if (rangeBlocks <= 0.0) rangeBlocks = 5.0;
                        }

                        HitResult hitResult = getSpellHitResult(mc.player, rangeBlocks);
                        if (hitResult instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity le) {
                            targetEntityIds.add(le.getId());
                            targetBlockPos = le.blockPosition();
                        } else if (hitResult instanceof BlockHitResult blockHit) {
                            targetBlockPos = blockHit.getBlockPos().relative(blockHit.getDirection());
                        } else {
                            targetBlockPos = BlockPos.containing(hitResult.getLocation());
                        }

                        if (targetEntityIds.isEmpty() && spell != null
                                && (spell.getRangeFeet() == 0.0 || spell.isSelfTargetableOnAirRightClick())) {
                            targetEntityIds.add(mc.player.getId());
                            targetBlockPos = mc.player.blockPosition();
                        }

                        dispatchSpellCast(mc, spellId, targetEntityIds, targetBlockPos, ClientModEvents.selectedSpellSlotLevel);
                        return;
                    }
                }
            }
        }

        ItemStack actualWeapon = ModEvents.getActualCombatWeapon(mc.player, weapon);
        if (!WeaponManager.isTwoHandedValid(mc.player, actualWeapon) && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }

        if (event.isAttack() && !event.isCanceled()) {
            boolean isBow = actualWeapon.is(Items.BOW) || actualWeapon.is(Items.CROSSBOW);
            int combatCd = mc.player.getPersistentData().getInt("DndLayout1CombatCooldown");
            // ФИКС БАГА: Удар в воздух тратил действие на атаку и запускал перезарядку DndLayout1CombatCooldown.
            // ПРИЧИНА СБОЯ: Проверялось только !isTargetingBlock, из-за чего HitResult.Type.MISS (воздух) считался атакой.
            boolean isTargetingEntity = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY;
            String heldAbilityId = (isSpellOrAbilityItem(weapon) || weapon.is(ModItems.BATTLE_MANEUVER.get()))
                    ? extractHeldAbilityOrSpellId(weapon)
                    : "";
            // БАГФИКС: Бонусные атаки классовых умений (frenzy_attack / war_magic_attack) ошибочно блокировались
            // перезарядкой основного действия DndLayout1CombatCooldown и запускали замедление/SyncAttackPacket раскладки 1.
            // ПРИЧИНА: У этих способностей своя перезарядка бонусного действия (DndLayout2Cooldown), проверяемая на сервере.
            boolean isBonusWeaponAbility = "frenzy_attack".equals(heldAbilityId) || "war_magic_attack".equals(heldAbilityId);
            if (!isBonusWeaponAbility && combatCd > 0 && isTargetingEntity) {
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
            if (isTargetingEntity) {
                com.dndmod.dndmod.client.fp.FpClassAbilityProfile fpProfile =
                        com.dndmod.dndmod.client.fp.FpClassAbilityProfile.get(heldAbilityId);
                if (fpProfile != null && fpProfile.attachMainWeapon) {
                    com.dndmod.dndmod.client.fp.FpClassAbilityController.get().triggerAbility(heldAbilityId);
                }
                if (!isBonusWeaponAbility) {
                    if (isBow) {
                        ModEvents.triggerLayout1Cooldown(mc.player, true);
                    } else {
                        ModEvents.applyMeleeSlowdown(mc.player);
                    }
                    PacketDistributor.sendToServer(new SyncAttackPacket());
                }
            }
        }
    }

    private static void dispatchSpellCast(Minecraft mc, String spellId, List<Integer> targetEntityIds,
                                          BlockPos targetBlockPos, int castLevel) {
        Spell spell = SpellRegistry.getSpell(spellId);
        if (mc.player != null && spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell dd && dd.hasCastOptions()) {
            boolean isRecasting = dd.supportsRecast()
                    && spellId.equals(mc.player.getPersistentData().getString(com.dndmod.dndmod.util.NbtKeys.ACTIVE_CONCENTRATION_SPELL))
                    && !mc.player.isShiftKeyDown();
            if (!isRecasting) {
                mc.setScreen(new com.dndmod.dndmod.client.gui.CastOptionSelectionScreen(
                        dd, targetEntityIds, targetBlockPos, castLevel
                ));
                return;
            }
        }
        com.dndmod.dndmod.client.fp.FpSpellCastController.get().triggerCast(spell);
        com.dndmod.dndmod.client.fp.FpClassAbilityController.get().triggerAbility(spellId);
        PacketDistributor.sendToServer(new CastSpellPacket(spellId, targetEntityIds, targetBlockPos, castLevel));
    }

    private static boolean isSelfTargetableOnAirRightClick(String spellId) {
        Spell spell = SpellRegistry.getSpell(spellId);
        return spell != null && spell.isSelfTargetableOnAirRightClick();
    }

    private static void triggerSelfBuffGlow(String spellId) {
        switch (spellId) {
            case "feather_fall" -> ClientModEvents.featherFallOverlayTicks = 20;
            case "invisibility", "greater_invisibility" -> ClientModEvents.invisibilityOverlayTicks = 20;
            case "enlarge" -> ClientModEvents.enlargeOverlayTicks = 20;
            case "reduce" -> ClientModEvents.reduceOverlayTicks = 20;
            case "water_walk" -> ClientModEvents.waterWalkOverlayTicks = 20;
            case "stoneskin" -> ClientModEvents.stoneskinOverlayTicks = 20;
            case "death_ward" -> ClientModEvents.deathWardOverlayTicks = 20;
            default -> { }
        }
    }

    private static boolean handleDeathSaveClick() {
        if (!ClientDeathSaveData.active) return false;
        if (ClientDeathSaveData.rolls == null || ClientDeathSaveData.rolls.length == 0
                || ClientDeathSaveData.successes >= 3 || ClientDeathSaveData.failures >= 3) {
            PacketDistributor.sendToServer(new DeathSaveNextRollPacket());
            return true;
        }
        boolean skipped = false;
        for (int i = 0; i < ClientDeathSaveData.rolls.length; i++) {
            if (ClientDeathSaveData.animationTicks[i] < ClientDeathSaveData.ROLL_INTERVAL_TICKS) {
                ClientDeathSaveData.animationTicks[i] = ClientDeathSaveData.ROLL_INTERVAL_TICKS;
                skipped = true;
            }
        }
        return skipped;
    }

    private static boolean handleLockpickClick() {
        if (!ClientLockpickData.active) return false;
        if (ClientLockpickData.animationTicks < 100) {
            ClientLockpickData.animationTicks = 100;
            return true;
        }
        PacketDistributor.sendToServer(new FinishLockpickPacket());
        ClientLockpickData.active = false;
        Minecraft.getInstance().setScreen(null);
        return true;
    }

    private static boolean handleFortuneClick() {
        if (!ClientFortuneData.active) return false;
        if (ClientFortuneData.animationTicks < 100) {
            ClientFortuneData.animationTicks = 100;
            return true;
        }
        if (ClientFortuneData.success) {
            PacketDistributor.sendToServer(new RequestNextFortuneRollPacket());
            ClientFortuneData.animationTicks = 0;
        } else {
            PacketDistributor.sendToServer(new FinishFortunePacket());
            ClientFortuneData.active = false;
            Minecraft.getInstance().setScreen(null);
        }
        return true;
    }

    private static HitResult getSpellHitResult(Player player, double range) {
        return SpellRaycastHelper.findTarget(player, range);
    }

    private static boolean isInteractable(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock
                || block instanceof ButtonBlock || block instanceof LeverBlock || state.hasBlockEntity()) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        return path.contains("crafting_table") || path.contains("anvil") || path.contains("loom")
                || path.contains("grindstone") || path.contains("cartography") || path.contains("stonecutter")
                || path.contains("smithing") || path.contains("lectern") || path.contains("jukebox") || path.contains("bell");
    }

    private static boolean isInteractableEntity(Entity entity) {
        return entity instanceof Villager || entity instanceof WanderingTrader || entity instanceof AbstractHorse
                || entity instanceof AbstractMinecartContainer || entity instanceof Boat;
    }

    // Проверка безопасности пути при эффекте страха (cliff avoidance & ledge jump).
    private static Vec3 getSafeRunDirection(Player player, Vec3 targetDir) {
        if (isSafe(player, targetDir)) return targetDir;
        double[] angles = {30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};
        for (double angle : angles) {
            Vec3 testDir = rotateY(targetDir, Math.toRadians(angle));
            if (isSafe(player, testDir)) return testDir;
        }
        return targetDir;
    }

    private static boolean isSafe(Player player, Vec3 dir) {
        Level level = player.level();
        BlockPos feetPos = BlockPos.containing(player.getX() + dir.x * 1.2, player.getY(), player.getZ() + dir.z * 1.2);
        BlockPos headPos = feetPos.above();
        BlockPos head2Pos = feetPos.above(2);

        boolean isSolidFeet = isBlockSolid(level, feetPos);
        if (isSolidFeet && (isBlockSolid(level, headPos) || isBlockSolid(level, head2Pos))) {
            return false;
        }
        if (isDangerousBlock(level, feetPos) || isDangerousBlock(level, headPos)) {
            return false;
        }
        if (!isSolidFeet) {
            boolean foundFloor = false;
            for (int dy = 1; dy <= 4; dy++) {
                BlockPos checkFloor = feetPos.below(dy);
                if (isBlockSolid(level, checkFloor)) {
                    foundFloor = true;
                    if (isDangerousBlock(level, checkFloor) || dy > 3) return false;
                    break;
                }
            }
            if (!foundFloor) return false;
        }
        return true;
    }

    private static boolean canJumpOntoLedge(Player player, Vec3 targetDir) {
        Level level = player.level();
        BlockPos frontPos = BlockPos.containing(player.getX() + targetDir.x * 0.8, player.getY(), player.getZ() + targetDir.z * 0.8);
        if (!isBlockSolid(level, frontPos)) return false;
        if (isBlockSolid(level, frontPos.above()) || isBlockSolid(level, frontPos.above(2))) return false;
        return player.onGround();
    }

    private static boolean isBlockSolid(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isCollisionShapeFullBlock(level, pos) || !state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean isDangerousBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        return (block instanceof LiquidBlock && state.getFluidState().is(FluidTags.LAVA))
                || block instanceof BaseFireBlock || block instanceof CampfireBlock
                || block instanceof SweetBerryBushBlock || block instanceof CactusBlock
                || block instanceof MagmaBlock || state.getFluidState().is(FluidTags.LAVA);
    }

    private static Vec3 rotateY(Vec3 v, double angleRad) {
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (player == null) return;

        Minecraft mcInput = Minecraft.getInstance();
        boolean jumpDown = mcInput.screen == null && mcInput.options.keyJump.isDown();
        boolean jumpJustPressed = jumpDown && !wasJumpKeyDown;
        wasJumpKeyDown = jumpDown;

        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        boolean isRestrained = player.hasEffect(ModEffects.RESTRAINED);
        boolean isProne = player.hasEffect(ModEffects.PRONE);
        boolean blockMovement = ModEffects.isImmobilized(player)
                || (!player.isCreative() && !player.isSpectator()
                && com.dndmod.dndmod.combat.SpeedManager.getEffectiveSpeedFeet(player) <= 0);
        if ("armadillo".equals(activeShape) && player.getPersistentData().getBoolean("ArmadilloHunkered")) {
            blockMovement = true;
        } else if ("creeper".equals(activeShape) && ClientModEvents.creeperFuseTicks > 0) {
            blockMovement = true;
        } else if (ClientBeastSenseController.isActive()) {
            blockMovement = true;
        }

        if (!ModEffects.isIncapacitated(player)) {
            if (isRestrained) {
                blockMovement = true;
                if (jumpJustPressed) {
                    PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.ConditionEscapePacket(
                            com.dndmod.dndmod.network.packet.ConditionEscapePacket.ACTION_ESCAPE_RESTRAINED));
                }
            } else if (isProne) {
                // В состоянии «Распластан» игрок может ползти (WASD не блокируем), но пробел пытается встать вместо прыжка.
                event.getInput().jumping = false;
                if (jumpJustPressed) {
                    PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.ConditionEscapePacket(
                            com.dndmod.dndmod.network.packet.ConditionEscapePacket.ACTION_STAND_UP));
                }
            }
        }

        if ("breeze".equals(activeShape)) {
            Input input = event.getInput();
            int status = player.getPersistentData().getInt("BreezeJumpStatus");
            if (status == 1 || status == 2) {
                input.jumping = false;
            } else if (input.jumping && status == 0) {
                // БАГФИКС: Зарядка прыжка Бриза могла запуститься в воздухе (например, при сходе с уступа).
                // ПРИЧИНА: Отсутствовала проверка player.onGround(); при удержании Пробела в воздухе после прыжка
                // повторная зарядка и анимация корректно запустятся сразу в тик приземления.
                input.jumping = false;
                if (player.onGround()) {
                    player.getPersistentData().putInt("BreezeJumpStatus", 1);
                    player.getPersistentData().putInt("BreezeJumpCharge", 10);
                    PacketDistributor.sendToServer(new BreezeJumpRequestPacket());
                }
            }
        }

        if (blockMovement) {
            Input input = event.getInput();
            input.left = false;
            input.right = false;
            input.up = false;
            input.down = false;
            input.leftImpulse = 0.0f;
            input.forwardImpulse = 0.0f;
            input.jumping = false;
            input.shiftKeyDown = false;
        }

        if (isFearCameraActive(player)) {
            net.minecraft.world.phys.Vec3 sourcePos = getFearSourcePos(player.level());
            if (sourcePos != null) {
                double dx = player.getX() - sourcePos.x;
                double dz = player.getZ() - sourcePos.z;
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len > 0.05) {
                    double awayX = dx / len;
                    double awayZ = dz / len;
                    double yawRad = Math.toRadians(player.getYRot());
                    double fwdX = -Math.sin(yawRad);
                    double fwdZ = Math.cos(yawRad);
                    double leftX = Math.cos(yawRad);
                    double leftZ = Math.sin(yawRad);

                    Input input = event.getInput();
                    double moveX = fwdX * input.forwardImpulse + leftX * input.leftImpulse;
                    double moveZ = fwdZ * input.forwardImpulse + leftZ * input.leftImpulse;
                    // Убираем любую составляющую движения в сторону источника страха.
                    double alongAway = moveX * awayX + moveZ * awayZ;
                    if (alongAway < 0.0) {
                        moveX -= alongAway * awayX;
                        moveZ -= alongAway * awayZ;
                    }
                    // Принудительное бегство от источника страха с сохранением возможности обходить препятствия.
                    moveX += awayX;
                    moveZ += awayZ;
                    double moveLen = Math.sqrt(moveX * moveX + moveZ * moveZ);
                    if (moveLen > 1.0) {
                        moveX /= moveLen;
                        moveZ /= moveLen;
                    }
                    float newFwd = (float) net.minecraft.util.Mth.clamp(moveX * fwdX + moveZ * fwdZ, -1.0, 1.0);
                    float newLeft = (float) net.minecraft.util.Mth.clamp(moveX * leftX + moveZ * leftZ, -1.0, 1.0);
                    input.forwardImpulse = newFwd;
                    input.leftImpulse = newLeft;
                    input.up = newFwd > 0.1f;
                    input.down = newFwd < -0.1f;
                    input.left = newLeft > 0.1f;
                    input.right = newLeft < -0.1f;
                }
            }
        }

        if (player.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
            // БАГФИКС: Корона безумия для игрока вызывала сильную тряску экрана и рывки.
            // ПРИЧИНА: Старая логика жёстко перезаписывала player.yRotO/xRotO (ломая интерполяцию
            // partialTick между тиками), не удерживала текущую цель (мигание между мобами),
            // вжималась в хитбокс цели и боролась с вводом мыши (исправлено в MouseHandlerMixin).
            Input input = event.getInput();
            UUID casterUuid = player.getPersistentData().hasUUID("CrownOfMadnessCaster")
                    ? player.getPersistentData().getUUID("CrownOfMadnessCaster") : null;
            boolean excludeCaster = casterUuid != null && !casterUuid.equals(player.getUUID());
            LivingEntity nearestTarget = null;
            LivingEntity lockedCandidate = null;
            double nearestDist = Double.MAX_VALUE;
            double lockedDist = Double.MAX_VALUE;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                List<LivingEntity> entities = mc.level.getEntitiesOfClass(
                        LivingEntity.class,
                        player.getBoundingBox().inflate(20.0),
                        e -> e != player && e.isAlive() && !e.isSpectator()
                                && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
                                && !(e instanceof Player p && p.isCreative())
                                && (!excludeCaster || !e.getUUID().equals(casterUuid))
                );
                for (LivingEntity target : entities) {
                    double dist = player.distanceTo(target);
                    if (target.getId() == crownLockedTargetId) {
                        lockedCandidate = target;
                        lockedDist = dist;
                    }
                    if (dist < nearestDist) {
                        nearestDist = dist;
                        nearestTarget = target;
                    }
                }
            }
            if (lockedCandidate != null && (nearestTarget == null || lockedDist <= nearestDist + 1.5)) {
                nearestTarget = lockedCandidate;
                nearestDist = lockedDist;
            }
            if (nearestTarget != null) {
                crownLockedTargetId = nearestTarget.getId();
                double dx = nearestTarget.getX() - player.getX();
                double dz = nearestTarget.getZ() - player.getZ();
                double dy = (nearestTarget.getY() + nearestTarget.getBbHeight() * 0.65) - player.getEyeY();
                float targetYaw = (float) (Math.atan2(-dx, dz) * 180.0 / Math.PI);
                float targetPitch = Mth.clamp(
                        (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI),
                        -80.0f, 80.0f
                );
                float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
                float pitchDiff = targetPitch - player.getXRot();
                float yawStep = Mth.clamp(yawDiff * 0.22f, -12.0f, 12.0f);
                float pitchStep = Mth.clamp(pitchDiff * 0.22f, -10.0f, 10.0f);
                // НЕ трогаем yRotO/xRotO — Entity.baseTick() уже сохранил предыдущий тик для плавного lerp по кадрам.
                player.setYRot(player.getYRot() + yawStep);
                player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -80.0f, 80.0f));

                boolean shouldMove = nearestDist > 1.85;
                input.up = shouldMove;
                input.forwardImpulse = shouldMove ? 1.0f : 0.0f;
                input.left = false;
                input.right = false;
                input.down = false;
                input.leftImpulse = 0.0f;
                input.jumping = shouldMove && (player.horizontalCollision || player.isInWater());
                input.shiftKeyDown = false;

                if (nearestDist <= 3.2
                        && Math.abs(yawDiff) < 35.0f
                        && player.getAttackStrengthScale(0.0f) >= 1.0f
                        && player.getPersistentData().getInt("DndLayout1CombatCooldown") <= 0
                        && mc.gameMode != null) {
                    mc.gameMode.attack(player, nearestTarget);
                    player.swing(InteractionHand.MAIN_HAND);
                    ModEvents.applyMeleeSlowdown(player);
                    PacketDistributor.sendToServer(new SyncAttackPacket());
                }
            } else {
                crownLockedTargetId = -1;
                input.up = false;
                input.down = false;
                input.left = false;
                input.right = false;
                input.forwardImpulse = 0.0f;
                input.leftImpulse = 0.0f;
                input.jumping = false;
                input.shiftKeyDown = false;
            }
        }

        if (player.hasEffect(ModEffects.FRIGHTENED)) {
            UUID sourceUuid = player.getPersistentData().hasUUID("FrightenedSource")
                    ? player.getPersistentData().getUUID("FrightenedSource") : null;
            Minecraft mc = Minecraft.getInstance();
            Entity source = null;
            if (sourceUuid != null && mc.level != null) {
                for (Entity entity : mc.level.entitiesForRendering()) {
                    if (entity.getUUID().equals(sourceUuid)) {
                        source = entity;
                        break;
                    }
                }
            }

            Vec3 dir;
            if (source != null && source.isAlive()) {
                dir = player.position().subtract(source.position());
            } else {
                long gameTime = player.level().getGameTime();
                boolean hasDir = player.getPersistentData().contains("FrightenedDirX");
                double dx = player.getPersistentData().getDouble("FrightenedDirX");
                double dz = player.getPersistentData().getDouble("FrightenedDirZ");
                if (!hasDir || gameTime % 40 == 0) {
                    Vec3 randDir = new Vec3(player.getRandom().nextDouble() - 0.5, 0.0, player.getRandom().nextDouble() - 0.5).normalize();
                    dx = randDir.x;
                    dz = randDir.z;
                    player.getPersistentData().putDouble("FrightenedDirX", dx);
                    player.getPersistentData().putDouble("FrightenedDirZ", dz);
                }
                dir = new Vec3(dx, 0.0, dz);
            }

            if (dir.horizontalDistanceSqr() > 0.0) {
                dir = getSafeRunDirection(player, dir.normalize());
                float playerYaw = player.getYRot();
                float moveYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
                player.setYRot(playerYaw + Mth.wrapDegrees(moveYaw - playerYaw) * 0.15F);
                player.setXRot(player.getXRot() + (10.0F - player.getXRot()) * 0.15F);

                float rad = Mth.wrapDegrees(moveYaw - player.getYRot()) * 0.017453292F;
                Input input = event.getInput();
                input.forwardImpulse = Mth.cos(rad);
                input.leftImpulse = -Mth.sin(rad);
                input.up = input.forwardImpulse > 0.1F;
                input.down = input.forwardImpulse < -0.1F;
                input.left = input.leftImpulse > 0.1F;
                input.right = input.leftImpulse < -0.1F;
                input.jumping = canJumpOntoLedge(player, dir);
                input.shiftKeyDown = false;
                player.setSprinting(true);
            }
        } else if (player.getPersistentData().contains("FrightenedDirX")) {
            player.getPersistentData().remove("FrightenedDirX");
            player.getPersistentData().remove("FrightenedDirZ");
            player.getPersistentData().remove("FrightenedSource");
        }
    }
}

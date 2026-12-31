package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.network.packet.AnalyzeMobPacket;
import com.dndmod.dndmod.network.packet.CastSpellPacket;
import com.dndmod.dndmod.network.packet.CreeperSwellPacket;
import com.dndmod.dndmod.network.packet.DeathSaveNextRollPacket;
import com.dndmod.dndmod.network.packet.LearnCreativeSpellPacket;
import com.dndmod.dndmod.network.packet.RequestNextFortuneRollPacket;
import com.dndmod.dndmod.network.packet.RevertGaseousFormPacket;
import com.dndmod.dndmod.network.packet.SitRequestPacket;
import com.dndmod.dndmod.network.packet.WildShapeAttackPacket;
import com.dndmod.dndmod.spell.WildShapeFormRegistry;
import com.dndmod.dndmod.util.ClientLayoutHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ClientStatusEffectHandler {

    private static boolean wasSneakingPressedLastTick = false;
    private static int sneakTapTimer = 0;
    private static int tapCount = 0;
    private static int sitCooldown = 0;
    private static int blockShiftTicks = 0;
    private static String lastHoveredSpellId = null;

    static float renderedAirLevel = 10.0f;
    static float airOverlayAlpha = 0.0f;

    private static final Set<UUID> PENDING_ANALYSES = new HashSet<>();
    private static int lastSpyglassHpTargetId = -1;
    private static int spyglassHpSyncCooldown = 0;

    private static final String[] STATUS_TICK_KEYS = {
        "ShieldSpellTicks",
        "BreezeVulnerabilityTicks",
        "EvokerJawsVulnerabilityTicks",
        "ElderGuardianFatigueTicks",
        "WaterVulnerabilityTicks",
        "ShulkerBulletVulnerabilityTicks",
        "BludgeoningVulnerabilityTicks",
        "PiercingVulnerabilityTicks",
        "SlashingVulnerabilityTicks",
        "FalseLifeTicks",
        "WaterWalkTicks",
        "DeathWardTicks",
        "StoneskinTicks",
        "EvasiveFootworkTicks",
        "ElementalAffinityTicks",
        "GaseousFormActive",
        "CrownOfMadnessTicks"
    };

    public static void reset() {
        wasSneakingPressedLastTick = false;
        sneakTapTimer = 0;
        tapCount = 0;
        sitCooldown = 0;
        blockShiftTicks = 0;
        lastHoveredSpellId = null;
        renderedAirLevel = 10.0f;
        airOverlayAlpha = 0.0f;
        PENDING_ANALYSES.clear();
        lastSpyglassHpTargetId = -1;
        spyglassHpSyncCooldown = 0;
        ClientHudRenderer.clearLiveTargetHp();
        ClientInputHandler.resetCrownOfMadnessState();
        ClientInputHandler.resetConditionInputState();
        ClientInputHandler.resetFearState();
        ClientDarkvisionController.reset();
    }

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            DynamicLightManager.updateSources(mc.level);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketHandler.tickToastQueue();

        if (ClientModEvents.identifySendCooldownTicks > 0) {
            ClientModEvents.identifySendCooldownTicks--;
        }

        // БАГФИКС: Удержание [W] при вводе текста в поле поиска креатива или переименования в наковальне
        // случайно запускало прогресс изучения/добавления.
        // ПРИЧИНА: Ранее состояние клавиши W опрашивалось через GLFW напрямую без проверки фокуса EditBox.
        boolean isTypingInEditBox = mc.screen != null
                && mc.screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox editBox
                && editBox.canConsumeInput();

        boolean handledCreativeSpellHold = false;
        if (!isTypingInEditBox && mc.screen instanceof CreativeModeInventoryScreen) {
            String hovered = ClientModEvents.hoveredSpellId;
            if (hovered != null) {
                handledCreativeSpellHold = true;
                if (!hovered.equals(lastHoveredSpellId)) {
                    ClientModEvents.creativeHoldWProgress = 0;
                    lastHoveredSpellId = hovered;
                }
                boolean alreadyKnown = ClientCharacterData.knownSpells.contains(hovered)
                        || ClientCharacterData.knownCantrips.contains(hovered)
                        || ClientCharacterData.chosenMetamagic.contains(hovered)
                        || ClientCharacterData.eldritchInvocations.contains(hovered);
                if (!alreadyKnown) {
                    long window = mc.getWindow().getWindow();
                    boolean wPressed = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_W) == GLFW.GLFW_PRESS;
                    if (wPressed) {
                        ClientModEvents.creativeHoldWProgress++;
                        if (ClientModEvents.creativeHoldWProgress >= 40) {
                            PacketDistributor.sendToServer(new LearnCreativeSpellPacket(hovered));
                            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.0F));
                            ClientModEvents.creativeHoldWProgress = 0;
                        }
                    } else {
                        ClientModEvents.creativeHoldWProgress = 0;
                    }
                } else {
                    ClientModEvents.creativeHoldWProgress = 0;
                }
            } else {
                ClientModEvents.creativeHoldWProgress = 0;
                lastHoveredSpellId = null;
            }
        } else {
            ClientModEvents.creativeHoldWProgress = 0;
            lastHoveredSpellId = null;
            ClientModEvents.hoveredSpellId = null;
        }
        ClientModEvents.hoveredSpellId = null;

        if (!isTypingInEditBox
                && !handledCreativeSpellHold
                && ClientCharacterData.characterCreated
                && ClientModEvents.identifySendCooldownTicks <= 0
                && mc.player != null
                && mc.level != null
                && mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> containerScreen) {
            net.minecraft.world.inventory.Slot hoveredSlot = containerScreen.getSlotUnderMouse();
            boolean eligibleSlot = hoveredSlot != null
                    && hoveredSlot.hasItem()
                    && !(hoveredSlot instanceof net.minecraft.world.inventory.MerchantResultSlot)
                    && !(hoveredSlot instanceof net.minecraft.world.inventory.ResultSlot)
                    && (!(mc.screen instanceof CreativeModeInventoryScreen)
                    || hoveredSlot.container instanceof net.minecraft.world.entity.player.Inventory);

            if (eligibleSlot) {
                ItemStack stack = hoveredSlot.getItem();
                com.dndmod.dndmod.item.ItemIdentificationManager.AttemptState state =
                        com.dndmod.dndmod.item.ItemIdentificationManager.getAttemptState(
                                mc.player, stack, mc.level.getGameTime(),
                                ClientModEvents.getItemIdCooldownExpiry(stack),
                                ClientCharacterData.knownLoreItems);

                if (state == com.dndmod.dndmod.item.ItemIdentificationManager.AttemptState.READY
                        || state == com.dndmod.dndmod.item.ItemIdentificationManager.AttemptState.READY_FAMILIAR) {
                    boolean isPlayerInv = hoveredSlot.container instanceof net.minecraft.world.entity.player.Inventory;
                    int slotIdx = isPlayerInv ? hoveredSlot.getContainerSlot() : hoveredSlot.index;
                    int containerId = containerScreen.getMenu().containerId;

                    if (ClientModEvents.identifyHoveredContainerId != containerId
                            || ClientModEvents.identifyHoveredSlotIndex != slotIdx
                            || ClientModEvents.identifyHoveredIsPlayerInv != isPlayerInv) {
                        ClientModEvents.identifyHoldWProgress = 0;
                        ClientModEvents.identifyHoveredContainerId = containerId;
                        ClientModEvents.identifyHoveredSlotIndex = slotIdx;
                        ClientModEvents.identifyHoveredIsPlayerInv = isPlayerInv;
                    }

                    long window = mc.getWindow().getWindow();
                    boolean wPressed = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_W) == GLFW.GLFW_PRESS;
                    if (wPressed) {
                        ClientModEvents.identifyHoldWProgress++;
                        if (ClientModEvents.identifyHoldWProgress >= 40) {
                            PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.IdentifyItemPacket(
                                    containerId, slotIdx, isPlayerInv));
                            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
                            ClientModEvents.identifyHoldWProgress = 0;
                            ClientModEvents.identifySendCooldownTicks = 10;
                        }
                    } else {
                        ClientModEvents.identifyHoldWProgress = 0;
                    }
                } else {
                    ClientModEvents.identifyHoldWProgress = 0;
                    ClientModEvents.identifyHoveredContainerId = -1;
                    ClientModEvents.identifyHoveredSlotIndex = -1;
                    ClientModEvents.identifyHoveredIsPlayerInv = false;
                }
            } else {
                ClientModEvents.identifyHoldWProgress = 0;
                ClientModEvents.identifyHoveredContainerId = -1;
                ClientModEvents.identifyHoveredSlotIndex = -1;
                ClientModEvents.identifyHoveredIsPlayerInv = false;
            }
        } else {
            ClientModEvents.identifyHoldWProgress = 0;
            ClientModEvents.identifyHoveredContainerId = -1;
            ClientModEvents.identifyHoveredSlotIndex = -1;
            ClientModEvents.identifyHoveredIsPlayerInv = false;
        }

        if (mc.player != null && mc.level != null) {
            if (mc.player.hasEffect(ModEffects.PARALYZED)
                    || mc.player.hasEffect(ModEffects.PETRIFIED)
                    || mc.player.getPersistentData().contains("PetrifiedTicks")) {
                if (!mc.player.getPersistentData().contains("ParalyzedYaw")) {
                    mc.player.getPersistentData().putFloat("ParalyzedYaw", mc.player.getYRot());
                    mc.player.getPersistentData().putFloat("ParalyzedPitch", mc.player.getXRot());
                }
                float yaw = mc.player.getPersistentData().getFloat("ParalyzedYaw");
                float pitch = mc.player.getPersistentData().getFloat("ParalyzedPitch");
                mc.player.setYRot(yaw);
                mc.player.setXRot(pitch);
                mc.player.yRotO = yaw;
                mc.player.xRotO = pitch;
                mc.player.yHeadRot = yaw;
                mc.player.yHeadRotO = yaw;

                if (mc.screen != null && !(mc.screen instanceof PauseScreen) && !(mc.screen instanceof ChatScreen)) {
                    mc.setScreen(null);
                }
            } else if (mc.player.getPersistentData().contains("ParalyzedYaw")) {
                mc.player.getPersistentData().remove("ParalyzedYaw");
                mc.player.getPersistentData().remove("ParalyzedPitch");
            }

            if (ClientBeastSenseController.isActive()) {
                ClientModEvents.soundMultiplier = ClientBeastSenseController.isTargetDeaf() ? 0.0f : 1.0f;
            } else if (mc.player.hasEffect(ModEffects.DEAFENED)) {
                ClientModEvents.soundMultiplier = 0.0f;
            } else if (ClientModEvents.soundMultiplier < 1.0f) {
                ClientModEvents.soundMultiplier = Math.min(1.0f, ClientModEvents.soundMultiplier + 0.02f);
            }
            ClientBeastSenseController.tick(mc);

            String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
            if ("creeper".equals(activeShape)) {
                boolean isAttacking = mc.options.keyAttack.isDown();
                int prevFuse = ClientModEvents.creeperFuseTicks;
                if (isAttacking) {
                    if (ClientModEvents.creeperFuseTicks < 30) {
                        ClientModEvents.creeperFuseTicks++;
                    }
                    if (ClientModEvents.creeperFuseTicks == 1 && prevFuse == 0) {
                        mc.player.level().playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                                SoundEvents.CREEPER_PRIMED, SoundSource.PLAYERS, 1.0F, 0.5F, false);
                    }
                    if (ClientModEvents.creeperFuseTicks >= 30) {
                        PacketDistributor.sendToServer(new WildShapeAttackPacket(-1));
                        ClientModEvents.creeperFuseTicks = 0;
                    }
                } else if (ClientModEvents.creeperFuseTicks > 0) {
                    ClientModEvents.creeperFuseTicks--;
                }

                if (ClientModEvents.creeperFuseTicks != prevFuse) {
                    PacketDistributor.sendToServer(new CreeperSwellPacket(ClientModEvents.creeperFuseTicks));
                }
            } else if (ClientModEvents.creeperFuseTicks > 0) {
                ClientModEvents.creeperFuseTicks = 0;
                PacketDistributor.sendToServer(new CreeperSwellPacket(0));
            }

            if ("guardian".equals(activeShape)) {
                Entity mob = ClientWildShapeRenderer.getGuardianDummy();
                if (mob instanceof Guardian guardian) {
                    float tailAnim = guardian.clientSideTailAnimation;
                    guardian.clientSideTailAnimationO = tailAnim;
                    float tailSpeed = guardian.clientSideTailAnimationSpeed;
                    boolean isMoving = mc.player.walkAnimation.speed() > 0.05F || mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.001;
                    if (!mc.player.isInWater()) {
                        tailSpeed = 2.0F;
                    } else if (isMoving) {
                        tailSpeed = (tailSpeed < 0.5F) ? 4.0F : tailSpeed + (0.5F - tailSpeed) * 0.1F;
                    } else {
                        tailSpeed += (0.125F - tailSpeed) * 0.2F;
                    }
                    guardian.clientSideTailAnimationSpeed = tailSpeed;
                    guardian.clientSideTailAnimation = tailAnim + tailSpeed;

                    float spikesAnim = guardian.clientSideSpikesAnimation;
                    guardian.clientSideSpikesAnimationO = spikesAnim;
                    int targetId = mc.player.getPersistentData().getInt("GuardianAttackTargetId");
                    boolean hasTarget = mc.player.getPersistentData().contains("GuardianAttackTargetId") && targetId != -1;
                    if (!mc.player.isInWater()) {
                        spikesAnim = guardian.getRandom().nextFloat();
                    } else if (hasTarget || !isMoving) {
                        spikesAnim += (1.0F - spikesAnim) * 0.06F;
                    } else {
                        spikesAnim += (0.0F - spikesAnim) * 0.25F;
                    }
                    guardian.clientSideSpikesAnimation = spikesAnim;
                }
            }

            ItemStack weapon = mc.player.getInventory().getSelected();
            boolean isHoldingPhantomEyes = false;
            if (weapon.is(ModItems.CLASS_ABILITY.get())) {
                // БАГФИКС: Ранее проверялся только NBT-ключ "AbilityId" без резервного "SpellId".
                // ПРИЧИНА: Использование единого SpellScrollHelper.extractAbilityId гарантирует работу «Призрачного взора»
                // независимо от того, каким ключом записан ID способности.
                String abilityId = com.dndmod.dndmod.spell.helper.SpellScrollHelper.extractAbilityId(weapon);
                if ("phantom_eyes".equals(abilityId)) {
                    isHoldingPhantomEyes = true;
                }
            }

            if (isHoldingPhantomEyes && mc.options.keyAttack.isDown()) {
                if (!ClientModEvents.isPhantomEyesActive) {
                    int activeLayout = ClientLayoutHelper.getActiveInteractiveLayout();
                    int cd = (activeLayout == 1) ? ClientPacketHandler.layout1Cooldown : ((activeLayout == 2) ? ClientPacketHandler.layout2Cooldown : 0);
                    if (cd > 0) {
                        if (mc.player.tickCount % 10 == 0) {
                            mc.player.playSound(SoundEvents.ANVIL_LAND, 0.3F, 1.5F);
                        }
                    } else {
                        ClientModEvents.isPhantomEyesActive = true;
                    }
                }
            } else if (ClientModEvents.isPhantomEyesActive) {
                ClientModEvents.isPhantomEyesActive = false;
                PacketDistributor.sendToServer(new CastSpellPacket("phantom_eyes", new ArrayList<>(), null, 1));
            }

            // Перенесено из onRenderGui: отправка запроса анализа существа выполняется в тике, а не в цикле рендеринга кадра.
            boolean usingSpyglass = (mc.player.isUsingItem() && mc.player.getUseItem().is(Items.SPYGLASS)) || ClientModEvents.isPhantomEyesActive;
            if (!usingSpyglass) {
                PENDING_ANALYSES.clear();
                lastSpyglassHpTargetId = -1;
                spyglassHpSyncCooldown = 0;
            } else {
                double lookRange = ClientCharacterData.hasSubclassOption("aspect_eagle") ? 128.0D : 64.0D;
                Entity target = ClientHudRenderer.getEntityLookTarget(mc, lookRange);
                if (target != null) {
                    UUID uuid = target.getUUID();
                    if (!ClientCharacterData.successfulAnalyses.contains(uuid)
                            && !ClientCharacterData.failedAnalyses.contains(uuid)
                            && PENDING_ANALYSES.add(uuid)) {
                        PacketDistributor.sendToServer(new AnalyzeMobPacket(target.getId()));
                    } else if (ClientCharacterData.successfulAnalyses.contains(uuid)) {
                        // Периодически запрашиваем актуальное ХП у сервера (4 раза в секунду),
                        // чтобы подзорная труба обновляла ХП и временные хиты в разгар боя.
                        if (target.getId() != lastSpyglassHpTargetId || spyglassHpSyncCooldown <= 0) {
                            lastSpyglassHpTargetId = target.getId();
                            spyglassHpSyncCooldown = 5;
                            PacketDistributor.sendToServer(new AnalyzeMobPacket(target.getId()));
                        } else {
                            spyglassHpSyncCooldown--;
                        }
                    }
                }
            }
        } else {
            PENDING_ANALYSES.clear();
            lastSpyglassHpTargetId = -1;
            spyglassHpSyncCooldown = 0;
        }

        if (mc.options != null) {
            ClientInputHandler.rightClickWasDown = mc.options.keyUse.isDown();
        }

        ClientSpellTargetingManager.clientTick();
        ClientAttackRollData.tick();
        ClientSavingThrowData.tick();
        com.dndmod.dndmod.client.gui.ClientIdentifyRollOverlay.tick();

        if (ClientModEvents.featherFallOverlayTicks > 0) ClientModEvents.featherFallOverlayTicks--;
        if (ClientModEvents.invisibilityOverlayTicks > 0) ClientModEvents.invisibilityOverlayTicks--;
        if (ClientModEvents.enlargeOverlayTicks > 0) ClientModEvents.enlargeOverlayTicks--;
        if (ClientModEvents.reduceOverlayTicks > 0) ClientModEvents.reduceOverlayTicks--;
        if (ClientModEvents.waterWalkOverlayTicks > 0) ClientModEvents.waterWalkOverlayTicks--;
        if (ClientModEvents.stoneskinOverlayTicks > 0) ClientModEvents.stoneskinOverlayTicks--;
        if (ClientModEvents.deathWardOverlayTicks > 0) ClientModEvents.deathWardOverlayTicks--;

        if (mc.player != null) {
            CompoundTag nbt = mc.player.getPersistentData();
            for (String key : STATUS_TICK_KEYS) {
                if ("WaterVulnerabilityTicks".equals(key) && mc.player.isInWaterOrRain()) {
                    continue;
                }
                int val = nbt.getInt(key);
                if (val > 0) {
                    nbt.putInt(key, val - 1);
                }
            }

            if (nbt.getInt("EvasiveFootworkTicks") == 0) {
                nbt.remove("EvasiveFootworkAcBonus");
            }
            if (nbt.getInt("GaseousFormActive") == 0 && nbt.contains("GaseousFormExpiry")) {
                nbt.remove("GaseousFormExpiry");
                mc.player.refreshDimensions();
            }
            if (nbt.getInt("CrownOfMadnessTicks") == 0 && nbt.contains("CrownOfMadnessCaster")) {
                nbt.remove("CrownOfMadnessCaster");
                ClientInputHandler.resetCrownOfMadnessState();
            }

            boolean hasWitherOrPoison = mc.player.hasEffect(MobEffects.WITHER) || mc.player.hasEffect(MobEffects.POISON);
            boolean showAir = !hasWitherOrPoison && (mc.player.isEyeInFluid(FluidTags.WATER) || mc.player.getAirSupply() < mc.player.getMaxAirSupply());
            if (showAir) {
                airOverlayAlpha = Math.min(1.0f, airOverlayAlpha + 0.1f);
                int targetBubbles = Math.max(0, Math.min(10, (int) Math.ceil(mc.player.getAirSupply() / 30.0)));
                renderedAirLevel += (targetBubbles - renderedAirLevel) * 0.15f;
                if (Math.abs(renderedAirLevel - targetBubbles) < 0.01f) {
                    renderedAirLevel = targetBubbles;
                }
            } else {
                airOverlayAlpha = Math.max(0.0f, airOverlayAlpha - 0.1f);
                renderedAirLevel += (10.0f - renderedAirLevel) * 0.1f;
            }
        }

        ClientInputHandler.validateSelectedSpellSlotLevel();

        if (sitCooldown > 0) sitCooldown--;
        if (blockShiftTicks > 0) {
            blockShiftTicks--;
            mc.options.keyShift.setDown(false);
        }

        if (ClientPacketHandler.layout1Cooldown > 0) {
            ClientPacketHandler.layout1Cooldown--;
        } else {
            ClientPacketHandler.layout1DynamicMaxCooldown = 0;
        }
        if (ClientPacketHandler.layout1CombatCooldown > 0) {
            ClientPacketHandler.layout1CombatCooldown--;
        } else {
            ClientPacketHandler.layout1CombatMaxCooldown = 0;
        }
        if (ClientPacketHandler.layout2Cooldown > 0) {
            ClientPacketHandler.layout2Cooldown--;
        }
        if (ClientPacketHandler.reactionCooldown > 0) {
            ClientPacketHandler.reactionCooldown--;
        }
        if (mc.player != null) {
            mc.player.getPersistentData().putInt("DndLayout1Cooldown", ClientPacketHandler.layout1Cooldown);
            mc.player.getPersistentData().putInt("DndLayout1CombatCooldown", ClientPacketHandler.layout1CombatCooldown);
            mc.player.getPersistentData().putInt("DndLayout2Cooldown", ClientPacketHandler.layout2Cooldown);
            mc.player.getPersistentData().putInt(com.dndmod.dndmod.combat.ReactionManager.NBT_REACTION_COOLDOWN, ClientPacketHandler.reactionCooldown);
        }

        if (mc.player == null || !mc.player.isAlive()) {
            HotbarAnimationManager.currentLayout = 0;
            HotbarAnimationManager.targetLayout = 0;
            ClientModEvents.isSittingClient = false;
        }

        if (mc.level != null && mc.player != null) {
            HotbarAnimationManager.updateLayout0Cache(mc.player);
            if (ClientDeathSaveData.active) {
                if (mc.player.getForcedPose() != Pose.SWIMMING) {
                    mc.player.setForcedPose(Pose.SWIMMING);
                }
            } else if (mc.player.getForcedPose() == Pose.SWIMMING) {
                mc.player.setForcedPose(null);
            }

            LocalPlayer player = mc.player;
            if (player.hurtTime > 0 && ClientModEvents.isSittingClient) {
                ClientModEvents.isSittingClient = false;
                player.setForcedPose(null);
                player.refreshDimensions();
                PacketDistributor.sendToServer(new SitRequestPacket());
                sitCooldown = 15;
            }

            if (ClientModEvents.isSittingClient && !ClientMageHandController.isActive()
                    && !ClientMisleadController.isControllingInvisibleBody()) {
                if (player.getForcedPose() != Pose.SITTING) {
                    player.setForcedPose(Pose.SITTING);
                    player.refreshDimensions();
                }
                boolean moving = mc.options.keyUp.isDown()
                        || mc.options.keyDown.isDown()
                        || mc.options.keyLeft.isDown()
                        || mc.options.keyRight.isDown()
                        || mc.options.keyJump.isDown();
                if (moving) {
                    ClientModEvents.isSittingClient = false;
                    player.setForcedPose(null);
                    player.refreshDimensions();
                    PacketDistributor.sendToServer(new SitRequestPacket());
                    sitCooldown = 15;
                }
            } else if (player.getForcedPose() == Pose.SITTING) {
                player.setForcedPose(null);
                player.refreshDimensions();
            }
        }

        if (mc.level != null && mc.player != null && mc.screen == null) {
            boolean isSneakDown = mc.options.keyShift.isDown();
            if (sneakTapTimer > 0) {
                sneakTapTimer--;
            } else {
                tapCount = 0;
            }

            if (isSneakDown && !wasSneakingPressedLastTick && sitCooldown == 0 && !mc.player.isPassenger()) {
                if (sneakTapTimer > 0 && tapCount == 1) {
                    LocalPlayer player = mc.player;
                    if (player.getPersistentData().getInt("GaseousFormActive") > 0) {
                        PacketDistributor.sendToServer(new RevertGaseousFormPacket());
                        sneakTapTimer = 0;
                        tapCount = 0;
                        wasSneakingPressedLastTick = isSneakDown;
                        return;
                    }
                    if (ClientMageHandController.isActive() || ClientMisleadController.isActive()) {
                        // Двойной Shift при управлении Волшебной рукой или Mislead возвращает в тело (тело не садится)
                        PacketDistributor.sendToServer(new SitRequestPacket());
                        sitCooldown = 20;
                        sneakTapTimer = 0;
                        tapCount = 0;
                        wasSneakingPressedLastTick = isSneakDown;
                        return;
                    }
                    if (player.onGround()
                            && !player.getAbilities().flying
                            && !player.isInWater()
                            && !player.isSwimming()
                            && player.getPose() != Pose.SWIMMING
                            && !ClientModEvents.isSittingClient) {
                        ClientModEvents.isSittingClient = true;
                        blockShiftTicks = 10;
                        player.setForcedPose(Pose.SITTING);
                        player.refreshDimensions();
                        PacketDistributor.sendToServer(new SitRequestPacket());
                        sitCooldown = 20;
                    }
                    sneakTapTimer = 0;
                    tapCount = 0;
                } else {
                    sneakTapTimer = 10;
                    tapCount = 1;
                }
            }
            wasSneakingPressedLastTick = isSneakDown;
        } else {
            tapCount = 0;
            sneakTapTimer = 0;
            wasSneakingPressedLastTick = false;
        }

        if (mc.level == null || mc.player == null) {
            ClientDarkvisionController.reset();
            return;
        }

        if (ClientDeathSaveData.active) {
            // После закрытия меню паузы (mc.screen == null) сразу возвращаем чат спасбросков от смерти
            if (mc.screen == null) {
                mc.setScreen(new com.dndmod.dndmod.client.gui.DeathSaveChatScreen());
            }
            boolean canAdvance = !mc.isPaused() && (mc.screen == null || mc.screen instanceof com.dndmod.dndmod.client.gui.DeathSaveChatScreen);
            if (canAdvance && ClientDeathSaveData.rolls != null) {
                // ФИКС БАГА: Между спасбросками от смерти была задержка 5 секунд (100 тиков), оставшаяся от старой 2D-анимации.
                // ПРИЧИНА СБОЯ: После перехода на 3D-кубы (SETTLE_MS = 720 мс) порог ожидания следующего броска не обновлялся.
                for (int i = 0; i < ClientDeathSaveData.rolls.length; i++) {
                    if (ClientDeathSaveData.animationTicks[i] < ClientDeathSaveData.ROLL_INTERVAL_TICKS) {
                        ClientDeathSaveData.animationTicks[i]++;
                    }
                }
                int len = ClientDeathSaveData.rolls.length;
                if (len > 0 && len > ClientDeathSaveData.lastSentRollCount
                        && ClientDeathSaveData.animationTicks[len - 1] >= ClientDeathSaveData.ROLL_INTERVAL_TICKS) {
                    PacketDistributor.sendToServer(new DeathSaveNextRollPacket());
                    ClientDeathSaveData.lastSentRollCount = len;
                }
            }
        } else {
            Arrays.fill(ClientDeathSaveData.animationTicks, 9999);
            Arrays.fill(ClientDeathSaveData.rollStartMs, 0L);
            ClientDeathSaveData.lastSentRollCount = 0;
        }

        if (ClientLockpickData.active) {
            if (ClientLockpickData.animationTicks < 18) {
                ClientLockpickData.animationTicks++;
            } else {
                // Автоматически завершаем взлом/приручение после плавной остановки 3D-куба (~0.9с) без отдельного окна
                PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.FinishLockpickPacket());
                ClientLockpickData.active = false;
                ClientLockpickData.animationTicks = 9999;
            }
        } else {
            ClientLockpickData.animationTicks = 9999;
        }

        if (ClientFortuneData.active) {
            if (ClientFortuneData.animationTicks < 26) {
                ClientFortuneData.animationTicks++;
            } else if (ClientFortuneData.success) {
                PacketDistributor.sendToServer(new RequestNextFortuneRollPacket());
                ClientFortuneData.animationTicks = 0;
            } else {
                PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.FinishFortunePacket());
                ClientFortuneData.active = false;
                ClientFortuneData.animationTicks = 9999;
            }
        } else {
            ClientFortuneData.animationTicks = 9999;
        }

        ClientDarkvisionController.tick(mc);
    }

    @SubscribeEvent
    public static void onComputeFovModifier(ComputeFovModifierEvent event) {
        if (ClientModEvents.isPhantomEyesActive) {
            event.setNewFovModifier(0.1F);
        } else if (event.getPlayer().isUsingItem() && event.getPlayer().getUseItem().is(Items.BOW)) {
            int useDuration = event.getPlayer().getTicksUsingItem();
            boolean hasExtraAttack = ClientCharacterData.hasFeature(ClassFeatureType.EXTRA_ATTACK);
            int maxDrawTicks = hasExtraAttack ? 60 : 120;
            float f = (float) useDuration / maxDrawTicks;
            f = (f > 1.0F) ? 1.0F : f * f;
            event.setNewFovModifier(1.0F - f * 0.15F);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
            if (!activeShape.isEmpty()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onCalculatePlayerTurn(CalculatePlayerTurnEvent event) {
        if (ClientModEvents.isPhantomEyesActive) {
            event.setMouseSensitivity(event.getMouseSensitivity() * 0.5);
        }
    }
}

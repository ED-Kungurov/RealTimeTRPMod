package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.MobDangerRating;
import com.dndmod.dndmod.character.AbilityScores;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.combat.CombatSystem;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.command.ModCommands;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.character.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Mob;
import com.dndmod.dndmod.ai.NoiseManager;
import com.dndmod.dndmod.ai.MobGroupAlertManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;


@EventBusSubscriber(modid = DnDMod.MOD_ID)
public class WorldInteractionHandler {

    @SubscribeEvent
    public static void onEntityInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        handleEntityInteractMain(event);
        handlePlayerInteractEntity(event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        handlePlayerInteractBlock(event);
        handleRightClickBlockGuard(event);
    }

    @SubscribeEvent
    public static void onRightClickItem(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        handlePlayerInteractItem(event);
        handleRightClickItemGuard(event);
    }

    public static boolean isElixir(ItemStack stack) {
        if (stack == null || !stack.is(net.minecraft.world.item.Items.LINGERING_POTION)) {
            return false;
        }
        net.minecraft.world.item.alchemy.PotionContents contents = stack
                .get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (contents == null)
            return false;

        for (net.minecraft.world.effect.MobEffectInstance effect : contents.getAllEffects()) {
            var type = effect.getEffect();
            if (type == net.minecraft.world.effect.MobEffects.NIGHT_VISION ||
                    type == net.minecraft.world.effect.MobEffects.JUMP ||
                    type == net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE ||
                    type == net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN ||
                    type == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE ||
                    type == net.minecraft.world.effect.MobEffects.WATER_BREATHING ||
                    type == net.minecraft.world.effect.MobEffects.DAMAGE_BOOST ||
                    type == net.minecraft.world.effect.MobEffects.WEAKNESS ||
                    type == net.minecraft.world.effect.MobEffects.WIND_CHARGED ||
                    type == net.minecraft.world.effect.MobEffects.WEAVING ||
                    type == net.minecraft.world.effect.MobEffects.OOZING ||
                    type == net.minecraft.world.effect.MobEffects.INFESTED) {
                return true;
            }
        }
        return false;
    }

    public static net.minecraft.network.chat.Component getElixirName(ItemStack stack) {
        net.minecraft.world.item.alchemy.PotionContents contents = stack
                .get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (contents != null) {
            for (net.minecraft.world.effect.MobEffectInstance effect : contents.getAllEffects()) {
                var type = effect.getEffect();
                if (type == net.minecraft.world.effect.MobEffects.NIGHT_VISION) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.night_vision");
                }
                if (type == net.minecraft.world.effect.MobEffects.JUMP) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.jump_boost");
                }
                if (type == net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.fire_resistance");
                }
                if (type == net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) {
                    boolean hasResistance = false;
                    for (net.minecraft.world.effect.MobEffectInstance e2 : contents.getAllEffects()) {
                        if (e2.getEffect() == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) {
                            hasResistance = true;
                            break;
                        }
                    }
                    if (hasResistance) {
                        return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.turtle_master");
                    }
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.slowness");
                }
                if (type == net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.turtle_master");
                }
                if (type == net.minecraft.world.effect.MobEffects.WATER_BREATHING) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.water_breathing");
                }
                if (type == net.minecraft.world.effect.MobEffects.DAMAGE_BOOST) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.strength");
                }
                if (type == net.minecraft.world.effect.MobEffects.WEAKNESS) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.weakness");
                }
                if (type == net.minecraft.world.effect.MobEffects.WIND_CHARGED) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.wind_charged");
                }
                if (type == net.minecraft.world.effect.MobEffects.WEAVING) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.weaving");
                }
                if (type == net.minecraft.world.effect.MobEffects.OOZING) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.oozing");
                }
                if (type == net.minecraft.world.effect.MobEffects.INFESTED) {
                    return net.minecraft.network.chat.Component.translatable("item.dndmod.elixir.infested");
                }
            }
        }
        return net.minecraft.network.chat.Component.translatable("item.minecraft.lingering_potion");
    }


    private static void handleEntityInteractMain(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (player != null && player.getPersistentData().getBoolean("IsControllingClone")) {
            event.setCanceled(true);
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        net.minecraft.world.entity.Entity target = event.getTarget();
        if (com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.isSoundLureEntity(target)) {
            if (serverPlayer.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                        target.getX(), target.getY() + 0.4, target.getZ(),
                        6, 0.25, 0.25, 0.25, 0.02);
            }
            event.setCanceled(true);
            return;
        }
        net.minecraft.world.item.ItemStack stack = event.getItemStack();
        CharacterData data = CharacterCapability.getCharacterData(serverPlayer);

        if (!data.isCharacterCreated()) {
            return;
        }

        // 1. Taming Wolf/Cat/Parrot for all players
        if (target instanceof net.minecraft.world.entity.TamableAnimal tamable && !tamable.isTame()) {
            boolean isTamingFood = false;
            if (tamable instanceof net.minecraft.world.entity.animal.Wolf) {
                isTamingFood = stack.is(net.minecraft.world.item.Items.BONE);
            } else if (tamable instanceof net.minecraft.world.entity.animal.Cat) {
                isTamingFood = stack.is(net.minecraft.world.item.Items.COD)
                        || stack.is(net.minecraft.world.item.Items.SALMON);
            } else if (tamable instanceof net.minecraft.world.entity.animal.Parrot) {
                isTamingFood = EntityAiEventHandler.isParrotFood(stack);
            }

            if (isTamingFood) {
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                event.setCanceled(true);

                if (!serverPlayer.isCreative()) {
                    stack.shrink(1);
                }

                MinigameEventHandler.startTamingProcess(serverPlayer, tamable, 14);
                return;
            }
        }

        // 2. Taming Bee for Forest Gnome with Sugar
        if (target instanceof net.minecraft.world.entity.animal.Bee bee) {
            if (data.getCharacterSubrace() == com.dndmod.dndmod.character.CharacterSubrace.FOREST_GNOME) {
                net.minecraft.nbt.CompoundTag nbt = bee.getPersistentData();
                if (!nbt.getBoolean("TamedByGnome")) {
                    if (stack.is(net.minecraft.world.item.Items.SUGAR)) {
                        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                        event.setCanceled(true);

                        if (!serverPlayer.isCreative()) {
                            stack.shrink(1);
                        }

                        MinigameEventHandler.startTamingProcess(serverPlayer, bee, 14);
                        return;
                    }
                }
            }
        }

        // 3. Thieves' Cant Illager Trading
        if (target instanceof net.minecraft.world.entity.monster.Pillager ||
                target instanceof net.minecraft.world.entity.monster.Vindicator ||
                target instanceof net.minecraft.world.entity.monster.Evoker) {

            if (data.isCharacterCreated()
                    && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.THIEVES_CANT)) {
                if (target instanceof net.minecraft.world.entity.LivingEntity living && !living.isAlive()) {
                    return;
                }

                net.minecraft.world.entity.raid.Raider raider = (net.minecraft.world.entity.raid.Raider) target;
                if (raider.getTarget() != null) {
                    return;
                }
                // ФИКС БАГА: Плут мог открыть торговлю со злодеянами во время активного рейда
                // или в течение 10 минут после атаки по ним, если текущая цель моба была временно null.
                // ПРИЧИНА: Здесь не вызывалась общая проверка нейтральности рейдера.
                if (!EntityAiEventHandler.isRaiderNeutralToPlayer(raider, serverPlayer)) {
                    return;
                }

                event.setCancellationResult(
                        net.minecraft.world.InteractionResult.sidedSuccess(serverPlayer.level().isClientSide()));
                event.setCanceled(true);

                if (!serverPlayer.level().isClientSide()) {
                    net.minecraft.world.item.trading.MerchantOffers offers = getOrGenerateIllagerOffers(raider);
                    if (offers != null && !offers.isEmpty()) {
                        CompanionGoals.IllagerMerchant merchant = new CompanionGoals.IllagerMerchant(serverPlayer, raider, offers);
                        merchant.openTradingScreen(serverPlayer, raider.getDisplayName(), 1);
                    }
                }
                return;
            }
        }
    }


    @SubscribeEvent
    public static void onLivingDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.isSoundLureEntity(event.getEntity())) {
            event.getDrops().clear();
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof net.minecraft.world.entity.animal.PolarBear polarBear) {
            boolean droppedFish = false;
            for (net.minecraft.world.entity.item.ItemEntity itemEntity : event.getDrops()) {
                net.minecraft.world.item.Item item = itemEntity.getItem().getItem();
                if (item == net.minecraft.world.item.Items.COD || item == net.minecraft.world.item.Items.SALMON) {
                    droppedFish = true;
                    break;
                }
            }
            if (droppedFish) {
                int count = 1 + polarBear.getRandom().nextInt(2); // 1 to 2
                net.minecraft.world.entity.item.ItemEntity toothEntity = new net.minecraft.world.entity.item.ItemEntity(
                        polarBear.level(),
                        polarBear.getX(), polarBear.getY(), polarBear.getZ(),
                        new ItemStack(com.dndmod.dndmod.item.ModItems.BEAR_TOOTH.get(), count));
                event.getDrops().add(toothEntity);
            }
        }

        if (event.getEntity() instanceof net.minecraft.world.entity.animal.Wolf wolf) {
            if (wolf.getRandom().nextFloat() < 0.5f) {
                int count = 1 + wolf.getRandom().nextInt(2); // 1 to 2
                net.minecraft.world.entity.item.ItemEntity woolEntity = new net.minecraft.world.entity.item.ItemEntity(
                        wolf.level(),
                        wolf.getX(), wolf.getY(), wolf.getZ(),
                        new ItemStack(com.dndmod.dndmod.item.ModItems.WOLF_WOOL.get(), count));
                event.getDrops().add(woolEntity);
            }
        }
    }

    @SubscribeEvent
    public static void onItemToss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
        Player player = event.getPlayer();
        if (player != null) {
            if (player.getPersistentData().getBoolean("IsControllingClone")) {
                event.setCanceled(true);
                return;
            }
            ItemStack stack = event.getEntity().getItem();
            boolean isLayoutActive = HotbarLayoutManager.getActiveLayout(player) != 0;
            boolean isScroll = stack.is(com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get())
                    || stack.is(com.dndmod.dndmod.item.ModItems.FIREBALL_SCROLL.get())
                    || stack.is(com.dndmod.dndmod.item.ModItems.FIREBOLT_SCROLL.get())
                    || stack.is(com.dndmod.dndmod.item.ModItems.MAGIC_MISSILE_SCROLL.get())
                    || stack.is(com.dndmod.dndmod.item.ModItems.MISTY_STEP_SCROLL.get())
                    || stack.is(com.dndmod.dndmod.item.ModItems.SCORCHING_RAY_SCROLL.get());
            if (isLayoutActive || isScroll) {
                event.setCanceled(true);
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
            }
        }
    }


    @SubscribeEvent
    public static void onLeftClickBlock(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player != null && player.getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (player != null && player.getPersistentData().getBoolean("IsControllingClone")) {
            event.setCanceled(true);
            return;
        }
        if (player.getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
            return;
        }

        String activeShape = player.getPersistentData().getString("ActiveWildShape");
        if (!activeShape.isEmpty()) {
            if (!"creeper".equals(activeShape)) {
                event.setCanceled(true);
                return;
            }
        }
        ItemStack weapon = CombatEventHandler.getActualCombatWeapon(player, player.getMainHandItem());
        if (!com.dndmod.dndmod.weapon.WeaponManager.isTwoHandedValid(player, weapon)) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer sp) {
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.0f);
                String logEntry = "Для использования этого оружия левая рука должна быть свободна.";
                com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logEntry, sp);
            }
        }
    }

    private static void handlePlayerInteractBlock(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() != null && event.getEntity().getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity().getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
            return;
        }

        net.minecraft.world.level.block.entity.BlockEntity be = event.getLevel().getBlockEntity(event.getPos());
        if (!event.getLevel().isClientSide()
                && be instanceof net.minecraft.world.level.block.entity.BrewingStandBlockEntity bsbe
                && event.getEntity() instanceof ServerPlayer sp) {
            com.dndmod.dndmod.crafting.ArtisanCraftManager.recordBrewingStandInteraction(sp, event.getPos(), bsbe);
        }
        if (be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rc) {
            net.minecraft.world.level.block.state.BlockState state = event.getLevel().getBlockState(event.getPos());
            net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity lockedContainer = rc;
            net.minecraft.world.level.block.entity.BlockEntity lockedBe = be;

            if (state.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE)) {
                net.minecraft.world.level.block.state.properties.ChestType chestType = state
                        .getValue(net.minecraft.world.level.block.ChestBlock.TYPE);
                if (chestType != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                    net.minecraft.core.Direction connectedDir = net.minecraft.world.level.block.ChestBlock
                            .getConnectedDirection(state);
                    net.minecraft.core.BlockPos otherPos = event.getPos().relative(connectedDir);
                    net.minecraft.world.level.block.entity.BlockEntity otherBe = event.getLevel()
                            .getBlockEntity(otherPos);
                    if (otherBe instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity otherRc) {
                        // Use whichever has the loot table or has not been unlocked
                        if (rc.getLootTable() == null && otherRc.getLootTable() != null) {
                            lockedContainer = otherRc;
                            lockedBe = otherBe;
                        }
                    }
                }
            }

            if (lockedContainer.getLootTable() != null
                    && !lockedBe.getPersistentData().getBoolean("DndChestUnlocked")) {
                int dc = 16;
                if (!event.getLevel().isClientSide()) {
                    dc = MinigameEventHandler.getChestLockDC((net.minecraft.server.level.ServerLevel) event.getLevel(),
                            lockedBe.getBlockPos(), lockedContainer.getLootTable());
                }
                if (dc > 0) {
                    event.setCanceled(true);
                    if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer player) {
                        ModEvents.unlockTutorial(player, "lockpicking", true);
                        ItemStack heldStack = player.getItemInHand(event.getHand());
                        if (heldStack.is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)) {
                            MinigameEventHandler.startLockpickProcess(player, lockedBe.getBlockPos(), -1, dc);
                        } else {
                            player.displayClientMessage(Component.translatable("message.dndmod.chest_locked")
                                    .withStyle(net.minecraft.ChatFormatting.RED), true);
                        }
                    }
                    return;
                }
            }
        }

        // Запертые медные двери в камерах испытаний (Trial Chambers): вскрываются отмычкой, DC зависит от окисления.
        if (!event.getLevel().isClientSide() && event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.world.level.block.state.BlockState doorState = serverLevel.getBlockState(event.getPos());
            int doorDc = com.dndmod.dndmod.world.TrialChamberDoorLockData.getLockedTrialChamberDoorDC(
                    serverLevel, event.getPos(), doorState);
            if (doorDc > 0) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
                net.minecraft.core.BlockPos basePos =
                        com.dndmod.dndmod.world.TrialChamberDoorLockData.normalizeDoorPos(doorState, event.getPos());
                net.minecraft.world.level.block.state.BlockState baseState = serverLevel.getBlockState(basePos);
                net.minecraft.core.BlockPos upperPos = basePos.above();
                net.minecraft.world.level.block.state.BlockState upperState = serverLevel.getBlockState(upperPos);
                serverLevel.sendBlockUpdated(basePos, baseState, baseState, 3);
                serverLevel.sendBlockUpdated(upperPos, upperState, upperState, 3);

                if (event.getEntity() instanceof ServerPlayer player) {
                    ModEvents.unlockTutorial(player, "lockpicking", true);
                    ItemStack heldStack = player.getItemInHand(event.getHand());
                    boolean hasLockpick = heldStack.is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)
                            || (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                                    && heldStack.isEmpty()
                                    && player.getOffhandItem().is(net.minecraft.world.item.Items.TRIPWIRE_HOOK));
                    if (hasLockpick) {
                        MinigameEventHandler.startLockpickProcess(player, basePos, -1, doorDc, true);
                    } else {
                        serverLevel.playSound(null, basePos, net.minecraft.sounds.SoundEvents.CHEST_LOCKED,
                                net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.2f);
                        player.displayClientMessage(Component.translatable("message.dndmod.door_locked")
                                .withStyle(net.minecraft.ChatFormatting.RED), true);
                    }
                }
                return;
            }
        }

        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer player) {
            net.minecraft.world.level.block.state.BlockState state = event.getLevel().getBlockState(event.getPos());
            if (state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock ||
                    state.getBlock() instanceof net.minecraft.world.level.block.BarrelBlock ||
                    state.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock) {
                applyChestInteractionPenalty(player, net.minecraft.world.phys.Vec3.atCenterOf(event.getPos()), 2);
            }
        }
    }


    @SubscribeEvent
    public static void onRegisterBrewingRecipes(
            net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent event) {
        net.minecraft.world.item.alchemy.PotionBrewing.Builder builder = event.getBuilder();
        builder.potionMixes.removeIf(mix ->
                mix.to().is(net.minecraft.world.item.alchemy.Potions.TURTLE_MASTER)
                        && mix.ingredient().test(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TURTLE_HELMET)));

        builder.addMix(net.minecraft.world.item.alchemy.Potions.AWKWARD, net.minecraft.world.item.Items.TURTLE_SCUTE,
                net.minecraft.world.item.alchemy.Potions.TURTLE_MASTER);
    }

    @SubscribeEvent
    public static void onBlockPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof net.minecraft.world.entity.player.Player) {
            net.minecraft.world.level.block.entity.BlockEntity be = event.getLevel().getBlockEntity(event.getPos());
            if (be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity) {
                be.getPersistentData().putBoolean("PlayerPlaced", true);
            }
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel sl
                    && com.dndmod.dndmod.world.TrialChamberDoorLockData.getCopperDoorLockDC(event.getPlacedBlock()) > 0) {
                com.dndmod.dndmod.world.TrialChamberDoorLockData.get(sl).markUnlocked(
                        com.dndmod.dndmod.world.TrialChamberDoorLockData.normalizeDoorPos(event.getPlacedBlock(), event.getPos()));
            }
        }
    }

    private static void handlePlayerInteractItem(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() != null && event.getEntity().getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity().getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
            return;
        }

        if (event.getItemStack().getItem() instanceof net.minecraft.world.item.ShieldItem) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.PASS);
        }
    }

    private static void handlePlayerInteractEntity(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() != null && event.getEntity().getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity().getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
            return;
        }

        if (event.getTarget() instanceof net.minecraft.world.entity.vehicle.MinecartChest mc) {
            if (mc.getLootTable() != null && !mc.getPersistentData().getBoolean("DndChestUnlocked")) {
                int dc = 16;
                if (!event.getLevel().isClientSide()) {
                    dc = MinigameEventHandler.getChestLockDC((net.minecraft.server.level.ServerLevel) event.getLevel(), mc.blockPosition(),
                            mc.getLootTable());
                }
                if (dc > 0) {
                    event.setCanceled(true);
                    if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer player) {
                        ModEvents.unlockTutorial(player, "lockpicking", true);
                        ItemStack heldStack = player.getItemInHand(event.getHand());
                        if (heldStack.is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)) {
                            MinigameEventHandler.startLockpickProcess(player, null, mc.getId(), dc);
                        } else {
                            player.displayClientMessage(Component.translatable("message.dndmod.chest_locked")
                                    .withStyle(net.minecraft.ChatFormatting.RED), true);
                        }
                    }
                    return;
                }
            }

            if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer player) {
                applyChestInteractionPenalty(player, mc.position(), 2);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerInteractEntitySpecific(
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity().getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
        }
    }


    @SubscribeEvent
    public static void onBlockBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getPlayer() != null && event.getPlayer().getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (event.getPlayer() != null && event.getPlayer().getPersistentData().getBoolean("IsControllingClone")) {
            event.setCanceled(true);
            return;
        }
        if (event.getPlayer() != null && event.getPlayer().getPersistentData().getBoolean("IsInDeathSaves")) {
            event.setCanceled(true);
            return;
        }

        if (!event.getLevel().isClientSide() && event.getPlayer() instanceof ServerPlayer player) {
            net.minecraft.world.level.block.entity.BlockEntity be = event.getLevel().getBlockEntity(event.getPos());
            if (be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                boolean playerPlaced = chest.getPersistentData().getBoolean("PlayerPlaced");
                if (!playerPlaced) {
                    net.minecraft.nbt.CompoundTag pTag = HotbarLayoutManager.getPersistedData(player);
                    boolean lockpickingAlreadyUnlocked = pTag.getBoolean("DndTutorialLockpickingUnlocked");
                    
                    if (!pTag.getBoolean("DndTutorialChest_breakingUnlocked")) {
                        pTag.putBoolean("DndTutorialChest_breakingUnlocked", true);
                        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("chest_breaking", true, true));
                    }
                    
                    if (!lockpickingAlreadyUnlocked) {
                        pTag.putBoolean("DndTutorialLockpickingUnlocked", true);
                        PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncTutorialUnlockPacket("lockpicking", true, false));
                    }
                }
            }

            if (player.isCreative())
                return;

            // Check if it's an ore block
            if (event.getState().is(MinigameEventHandler.ORES_TAG)) {
                net.minecraft.world.item.ItemStack tool = player.getMainHandItem();
                int fortuneLevel = 0;
                int silkTouchLevel = 0;
                net.minecraft.world.item.enchantment.ItemEnchantments toolEnchants = tool.getEnchantments();
                if (toolEnchants != null) {
                    for (net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder : toolEnchants
                            .keySet()) {
                        if (holder.is(net.minecraft.world.item.enchantment.Enchantments.FORTUNE)) {
                            fortuneLevel = toolEnchants.getLevel(holder);
                        }
                        if (holder.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH)) {
                            silkTouchLevel = toolEnchants.getLevel(holder);
                        }
                    }
                }

                if (fortuneLevel > 0 && silkTouchLevel == 0) {
                    // Get base drops without Fortune
                    net.minecraft.world.item.ItemStack toolWithoutFortune = new net.minecraft.world.item.ItemStack(
                            tool.getItem());
                    net.minecraft.world.level.block.entity.BlockEntity blockEntity = event.getLevel()
                            .getBlockEntity(event.getPos());
                    java.util.List<net.minecraft.world.item.ItemStack> baseDrops = net.minecraft.world.level.block.Block
                            .getDrops(
                                    event.getState(),
                                    (net.minecraft.server.level.ServerLevel) player.level(),
                                    event.getPos(),
                                    blockEntity,
                                    player,
                                    toolWithoutFortune);

                    if (!baseDrops.isEmpty()) {
                        net.minecraft.world.item.ItemStack firstDrop = net.minecraft.world.item.ItemStack.EMPTY;
                        for (net.minecraft.world.item.ItemStack stack : baseDrops) {
                            if (!stack.isEmpty()) {
                                firstDrop = stack;
                                break;
                            }
                        }

                        if (!firstDrop.isEmpty()) {
                            // Cancel the block break so we can handle it via the minigame
                            event.setCanceled(true);

                            // Destroy block on server level (plays break sound & particles, but no drops)
                            net.minecraft.server.level.ServerLevel serverLevel = (net.minecraft.server.level.ServerLevel) player
                                    .level();
                            serverLevel.destroyBlock(event.getPos(), false);

                            // Trigger Fortune start process!
                            MinigameEventHandler.startFortuneProcess(player, firstDrop, fortuneLevel);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onBlockDrops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        // Дополнительная добыча пшеницы при использовании серпа.
        // Серп срезает колосья эффективнее, поэтому гарантирует получение +1 пшеницы.
        if (!event.getLevel().isClientSide() && event.getBreaker() instanceof ServerPlayer player) {
            net.minecraft.world.item.ItemStack tool = event.getTool();
            if (tool.is(com.dndmod.dndmod.item.ModItems.IRON_SICKLE.get())
                    || tool.is(com.dndmod.dndmod.item.ModItems.GOLDEN_SICKLE.get())
                    || tool.is(com.dndmod.dndmod.item.ModItems.DIAMOND_SICKLE.get())
                    || tool.is(com.dndmod.dndmod.item.ModItems.NETHERITE_SICKLE.get())) {
                
                boolean hasWheat = false;
                net.minecraft.world.phys.Vec3 pos = null;
                for (net.minecraft.world.entity.item.ItemEntity itemEntity : event.getDrops()) {
                    if (itemEntity.getItem().is(net.minecraft.world.item.Items.WHEAT)) {
                        hasWheat = true;
                        pos = itemEntity.position();
                        break;
                    }
                }
                if (hasWheat) {
                    if (pos == null) {
                        pos = new net.minecraft.world.phys.Vec3(event.getPos().getX() + 0.5, event.getPos().getY() + 0.5, event.getPos().getZ() + 0.5);
                    }
                    net.minecraft.world.entity.item.ItemEntity extraWheat = new net.minecraft.world.entity.item.ItemEntity(
                            (net.minecraft.world.level.Level) event.getLevel(),
                            pos.x, pos.y, pos.z,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHEAT)
                    );
                    event.getDrops().add(extraWheat);
                }
            }
        }
    }


    @SubscribeEvent
    public static void onItemAttributeModifier(net.neoforged.neoforge.event.ItemAttributeModifierEvent event) {
        if (event.getItemStack().isEmpty())
            return;

        double vanillaAddition = 0.0;
        for (var entry : event.getModifiers()) {
            if (entry.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) {
                if (entry.slot() == net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND) {
                    if (entry.modifier()
                            .operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
                        vanillaAddition += entry.modifier().amount();
                    }
                }
            }
        }

        double vanillaAttackSpeed = 4.0 + vanillaAddition;
        double slowdown = 2.0;
        net.minecraft.world.item.Item item = event.getItemStack().getItem();
        if (com.dndmod.dndmod.weapon.WeaponStatsRegistry.isWeapon(item)) {
            slowdown = com.dndmod.dndmod.weapon.WeaponStatsRegistry.getStats(item).getAttackCooldownSlowdown();
        }

        double newSpeed = vanillaAttackSpeed / slowdown;
        double modifierValue = newSpeed - 2.0;

        event.removeIf(entry -> entry.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)
                && entry.slot() == net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);

        net.minecraft.resources.ResourceLocation modifierId = net.minecraft.resources.ResourceLocation
                .fromNamespaceAndPath("dndmod", "melee_attack_speed");
        net.minecraft.world.entity.ai.attributes.AttributeModifier mod = new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                modifierId,
                modifierValue,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
        event.addModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, mod,
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
    }

    @SubscribeEvent
    public static void onArrowLoose(net.neoforged.neoforge.event.entity.player.ArrowLooseEvent event) {
        int useDuration = event.getCharge();
        boolean hasExtraAttack = false;
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability
                .getCharacterData(event.getEntity());
        if (data != null && data.isCharacterCreated()) {
            hasExtraAttack = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
        }
        int maxDrawTicks = hasExtraAttack ? 60 : 120;
        float scaledTicks = ((float) useDuration / maxDrawTicks) * 20.0F;
        int newCharge = (int) scaledTicks;
        event.setCharge(newCharge);

        float power = net.minecraft.world.item.BowItem.getPowerForTime(newCharge);
        event.getEntity().getPersistentData().putFloat("LastBowTension", power);
        HotbarLayoutManager.triggerCHotbarCooldown(event.getEntity());
    }


    @SubscribeEvent
    public static void onItemCrafted(net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent event) {
        ItemStack craftedStack = event.getCrafting();
        if (craftedStack.is(net.minecraft.world.item.Items.POTION)) {
            net.minecraft.world.item.alchemy.PotionContents contents = craftedStack
                    .get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            if (contents != null && contents.potion().isPresent()) {
                net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potionHolder = contents.potion()
                        .get();
                if (potionHolder.is(net.minecraft.world.item.alchemy.Potions.HEALING)) {
                    boolean hasMelon = false;
                    boolean hasBeetroot = false;
                    boolean hasGlisteringMelon = false;

                    net.minecraft.world.Container matrix = event.getInventory();
                    for (int i = 0; i < matrix.getContainerSize(); i++) {
                        ItemStack stack = matrix.getItem(i);
                        if (stack.is(net.minecraft.world.item.Items.MELON_SLICE)) {
                            hasMelon = true;
                        } else if (stack.is(net.minecraft.world.item.Items.BEETROOT)) {
                            hasBeetroot = true;
                        } else if (stack.is(net.minecraft.world.item.Items.GLISTERING_MELON_SLICE)) {
                            hasGlisteringMelon = true;
                        }
                    }

                    int bottlesToRemove = 0;
                    if (hasMelon || hasBeetroot) {
                        bottlesToRemove = craftedStack.getCount();
                    } else if (hasGlisteringMelon) {
                        bottlesToRemove = craftedStack.getCount() / 3;
                    }

                    if (bottlesToRemove > 0) {
                        final int count = bottlesToRemove;
                        Player player = event.getEntity();
                        if (!player.level().isClientSide() && player.level().getServer() != null) {
                            player.level().getServer().execute(() -> {
                                int remaining = count;
                                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                                    ItemStack invStack = player.getInventory().getItem(slot);
                                    if (invStack.is(net.minecraft.world.item.Items.GLASS_BOTTLE)) {
                                        int toRemove = Math.min(remaining, invStack.getCount());
                                        invStack.shrink(toRemove);
                                        remaining -= toRemove;
                                        if (remaining <= 0)
                                            break;
                                    }
                                }

                                if (remaining > 0 && player.containerMenu != null) {
                                    for (net.minecraft.world.inventory.Slot slot : player.containerMenu.slots) {
                                        ItemStack slotStack = slot.getItem();
                                        if (slotStack.is(net.minecraft.world.item.Items.GLASS_BOTTLE)) {
                                            int toRemove = Math.min(remaining, slotStack.getCount());
                                            slotStack.shrink(toRemove);
                                            remaining -= toRemove;
                                            slot.setChanged();
                                            if (remaining <= 0)
                                                break;
                                        }
                                    }
                                }
                            });
                        }
                    }
                }
            }
        } else if (craftedStack.is(net.minecraft.world.item.Items.TIPPED_ARROW)) {
            boolean hasPotion = false;
            net.minecraft.world.Container matrix = event.getInventory();
            for (int i = 0; i < matrix.getContainerSize(); i++) {
                ItemStack stack = matrix.getItem(i);
                if (stack.is(net.minecraft.world.item.Items.POTION)) {
                    hasPotion = true;
                    break;
                }
            }
            if (hasPotion) {
                Player player = event.getEntity();
                if (!player.level().isClientSide() && player.level().getServer() != null) {
                    player.level().getServer().execute(() -> {
                        ItemStack bottle = new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE);
                        if (!player.getInventory().add(bottle)) {
                            player.drop(bottle, false);
                        }
                    });
                }
            }
        }
    }


    public static void applyChestInteractionPenalty(Player player, net.minecraft.world.phys.Vec3 pos, int penalty) {
        if (player.level().isClientSide())
            return;
        double radius = 16.0;
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                pos.x - radius, pos.y - radius, pos.z - radius,
                pos.x + radius, pos.y + radius, pos.z + radius);
        java.util.List<net.minecraft.world.entity.npc.Villager> villagers = player.level().getEntitiesOfClass(
                net.minecraft.world.entity.npc.Villager.class,
                area);
        for (net.minecraft.world.entity.npc.Villager villager : villagers) {
            villager.getGossips().add(player.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MINOR_NEGATIVE,
                    penalty);
        }
    }

    public static void applyVillagerReputationPenalty(net.minecraft.world.entity.npc.Villager victim, Player player,
            boolean isKill) {
        if (player.level().isClientSide())
            return;
        boolean isBaby = victim.isBaby();
        double radius = 16.0;
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                victim.getX() - radius, victim.getY() - radius, victim.getZ() - radius,
                victim.getX() + radius, victim.getY() + radius, victim.getZ() + radius);
        java.util.List<net.minecraft.world.entity.npc.Villager> villagers = player.level().getEntitiesOfClass(
                net.minecraft.world.entity.npc.Villager.class,
                area);

        for (net.minecraft.world.entity.npc.Villager v : villagers) {
            if (isBaby) {
                // -20 reputation: weight -5 * 4 = -20
                v.getGossips().add(player.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_NEGATIVE, 4);
            } else {
                if (isKill) {
                    // -10 reputation: weight -5 * 2 = -10
                    v.getGossips().add(player.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_NEGATIVE,
                            2);
                } else {
                    // -2 reputation: weight -1 * 2 = -2
                    v.getGossips().add(player.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MINOR_NEGATIVE,
                            2);
                }
            }
        }
    }


    public static net.minecraft.world.item.trading.MerchantOffers getOrGenerateIllagerOffers(
            net.minecraft.world.entity.raid.Raider raider) {
        net.minecraft.nbt.CompoundTag dataTag = raider.getPersistentData();
        net.minecraft.world.item.trading.MerchantOffers offers = new net.minecraft.world.item.trading.MerchantOffers();
        net.minecraft.core.HolderLookup.Provider registryAccess = raider.level().registryAccess();
        com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops = registryAccess
                .createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);

        if (dataTag.contains("IllagerOffers")) {
            net.minecraft.world.item.trading.MerchantOffers.CODEC
                    .parse(ops, dataTag.get("IllagerOffers"))
                    .resultOrPartial(msg -> {
                    })
                    .ifPresent(o -> offers.addAll(o));
        }

        if (offers.isEmpty()) {
            net.minecraft.world.entity.npc.VillagerProfession prof = null;
            if (raider instanceof net.minecraft.world.entity.monster.Pillager) {
                prof = raider.getRandom().nextDouble() < 0.7
                        ? net.minecraft.world.entity.npc.VillagerProfession.FLETCHER
                        : net.minecraft.world.entity.npc.VillagerProfession.CARTOGRAPHER;
            } else if (raider instanceof net.minecraft.world.entity.monster.Vindicator) {
                prof = net.minecraft.world.entity.npc.VillagerProfession.WEAPONSMITH;
            } else if (raider instanceof net.minecraft.world.entity.monster.Evoker) {
                prof = net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN;
            }

            if (prof != null) {
                it.unimi.dsi.fastutil.ints.Int2ObjectMap<net.minecraft.world.entity.npc.VillagerTrades.ItemListing[]> tradesMap = net.minecraft.world.entity.npc.VillagerTrades.TRADES
                        .get(prof);
                if (tradesMap != null) {
                    for (int lvl = 1; lvl <= 5; lvl++) {
                        net.minecraft.world.entity.npc.VillagerTrades.ItemListing[] listings = tradesMap.get(lvl);
                        if (listings != null && listings.length > 0) {
                            int countToPick = (lvl == 5) ? 1 : 2;
                            countToPick = Math.min(countToPick, listings.length);
                            java.util.ArrayList<net.minecraft.world.entity.npc.VillagerTrades.ItemListing> list = new java.util.ArrayList<>(
                                    java.util.Arrays.asList(listings));
                            java.util.Collections.shuffle(list);
                            for (int i = 0; i < countToPick; i++) {
                                net.minecraft.world.item.trading.MerchantOffer offer = list.get(i).getOffer(raider,
                                        raider.getRandom());
                                if (offer != null) {
                                    offers.add(offer);
                                }
                            }
                        }
                    }
                }
            }

            if (!offers.isEmpty()) {
                net.minecraft.world.item.trading.MerchantOffers.CODEC
                        .encodeStart(ops, offers)
                        .resultOrPartial(msg -> {
                        })
                        .ifPresent(tag -> dataTag.put("IllagerOffers", tag));
            }
        }

        return offers;
    }

    @SubscribeEvent
    public static void onAdvancementProgress(
            net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementProgressEvent event) {
        if (event
                .getProgressType() == net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementProgressEvent.ProgressType.GRANT) {
            net.minecraft.resources.ResourceLocation advId = event.getAdvancement().id();
            String idStr = advId.toString();

            boolean isOverworld = idStr.equals("minecraft:adventure/adventuring_time");
            boolean isNether = idStr.equals("minecraft:nether/explore_nether");

            if (isOverworld || isNether) {
                int completedCount = 0;
                for (String key : event.getAdvancementProgress().getCompletedCriteria()) {
                    completedCount++;
                }

                int xp = 0;
                if (isOverworld) {
                    xp = calculateOverworldBiomeXp(completedCount);
                } else {
                    xp = calculateNetherBiomeXp(completedCount);
                }

                if (xp > 0 && event.getEntity() instanceof ServerPlayer player) {
                    com.dndmod.dndmod.character.CharacterData charData = com.dndmod.dndmod.capability.CharacterCapability
                            .getCharacterData(player);
                    if (charData.isCharacterCreated()) {
                        charData.addXp(xp);
                        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(charData));
                    }
                }
            }
        }
    }

    public static int calculateOverworldBiomeXp(int count) {
        if (count <= 1)
            return 0; // First biome is spawn, no XP
        if (count <= 30)
            return 25;
        int xp = 25;
        for (int i = 31; i <= count; i++) {
            xp = (int) Math.ceil(xp * 1.12);
        }
        return xp;
    }

    public static int calculateNetherBiomeXp(int count) {
        if (count <= 1)
            return 0; // First entered biome is spawn, no XP
        if (count <= 2)
            return 25;
        int xp = 25;
        for (int i = 3; i <= count; i++) {
            xp = (int) Math.ceil(xp * 1.12);
        }
        return xp;
    }

    public static int getStructureXP(String id) {
        // Exceptions (0 XP): buried treasure, trail ruins, fossils
        if (id.contains("buried_treasure") || id.contains("trail_ruins") || id.contains("fossil")) {
            return 0;
        }

        // Common (35 XP): village, shipwreck, ruined portal
        if (id.contains("village") || id.contains("shipwreck") || id.contains("ruined_portal")) {
            return 35;
        }

        // Uncommon (70 XP): outpost, ocean_ruin, igloo, swamp_hut, desert_pyramid
        if (id.contains("pillager_outpost") || id.contains("ocean_ruin") || id.contains("igloo")
                || id.contains("swamp_hut") || id.contains("desert_pyramid")) {
            return 70;
        }

        // Rare (100 XP): jungle_temple, monument, fortress, bastion_remnant, mineshaft,
        // trial_chambers
        if (id.contains("jungle_temple") || id.contains("monument") || id.contains("fortress") || id.contains("bastion")
                || id.contains("mineshaft") || id.contains("trial_chambers")) {
            return 100;
        }

        // Extremely Rare (300 XP): end_city, stronghold, ancient_city
        if (id.contains("end_city") || id.contains("stronghold") || id.contains("ancient_city")) {
            return 300;
        }

        // Ultra Rare (600 XP): woodland mansion
        if (id.contains("mansion")) {
            return 600;
        }

        // Fallback default (70 XP)
        return 70;
    }


    private static void handleRightClickBlockGuard(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() != null && event.getEntity().getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() != null && event.getEntity().getPersistentData().getBoolean("IsControllingClone")) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerContainerOpen(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer sp
                && event.getContainer() instanceof net.minecraft.world.inventory.BrewingStandMenu menu) {
            com.dndmod.dndmod.crafting.ArtisanCraftManager.onBrewingStandMenuOpen(sp, menu);
        }
    }

    @SubscribeEvent
    public static void onPlayerContainerClose(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer sp
                && event.getContainer() instanceof net.minecraft.world.inventory.BrewingStandMenu) {
            com.dndmod.dndmod.crafting.ArtisanCraftManager.onBrewingStandMenuClose(sp);
        }
    }

    private static void handleRightClickItemGuard(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() != null && event.getEntity().getPersistentData().contains("GaseousFormExpiry")) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() != null && event.getEntity().getPersistentData().getBoolean("IsControllingClone")) {
            if (!event.getItemStack().is(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get())) {
                event.setCanceled(true);
            }
        }
    }


}

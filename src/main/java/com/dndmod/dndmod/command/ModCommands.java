package com.dndmod.dndmod.command;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.LevelSystem;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Серверные команды мода:
 * /dnd recreate — сброс персонажа
 * /dnd xp set <amount> — установить XP
 * /dnd xp add <amount> — добавить XP
 * /dnd level set <level> — установить уровень
 */
public class ModCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("dnd")
                        // /dnd recreate
                        .then(Commands.literal("recreate")
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                    data.resetForRecreate();
                                    com.dndmod.dndmod.event.ModEvents.applyRacialModifiers(player, data);
                                    com.dndmod.dndmod.event.ModEvents.resetWarlockRestFeatures(player, data);
                                    
                                    // ФИКС БАГА: Сброс NBT-флагов при /dnd recreate чистил PlayerPersisted для ключей, которые хранятся в корневом NBT.
                                    // ПРИЧИНА СБОЯ: TidesOfChaos*, ActiveMetamagic*, DarkOnesOwnLuckUsed, DndStealth* хранятся в player.getPersistentData() (ROOT),
                                    // а не в getPersistedData() (PlayerPersisted), из-за чего они не сбрасывались при recreate.
                                    net.minecraft.nbt.CompoundTag pTag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
                                    pTag.putBoolean("SecondWindUsed", false);
                                    pTag.putBoolean("ActionSurgeUsed", false);
                                    pTag.putBoolean("IndomitableUsed", false);
                                    pTag.putBoolean("LayOnHandsUsed", false);
                                    pTag.putBoolean("DragonBreathUsed", false);
                                    pTag.putBoolean("NaturalRecoveryUsed", false);
                                    pTag.putBoolean("ShapechangerUsed", false);
                                    com.dndmod.dndmod.spell.custom.CustomAbilityResourceManager.clearAll(player);
                                    com.dndmod.dndmod.character.WizardSchoolMechanicsManager.clearLongRestImmunities(player);
                                    // BUGFIX: Фикс нежелательного открытия GUI книги заклинаний при /dnd recreate
                                    // ПРИЧИНА: SyncHotbarsPacket при обработке на клиенте открывает SpellbookScreen.
                                    // Удаление NBT-тегов на сервере очищает хотбары без вызова ответа открытием GUI.
                                    pTag.remove("DndHotbarAction");
                                    pTag.remove("DndHotbarBonus");
                                    pTag.remove("DndHotbarNormal");
                                    pTag.remove("DndActiveHotbarLayout");

                                    net.minecraft.nbt.CompoundTag rootTag = player.getPersistentData();
                                    rootTag.putBoolean("TidesOfChaosUsed", false);
                                    rootTag.remove("TidesOfChaosActive");
                                    rootTag.remove("ActiveMetamagic");
                                    rootTag.remove("ActiveMetamagicExpiryTick");
                                    rootTag.remove("DarkOnesOwnLuckUsed");
                                    rootTag.remove("DndStealthActiveRoll");
                                    rootTag.remove("DndStealthCooldowns");
                                    rootTag.remove(com.dndmod.dndmod.util.NbtKeys.SHORT_REST_COOLDOWN_UNTIL);
                                    rootTag.remove(com.dndmod.dndmod.util.NbtKeys.HAS_RESTED_THIS_SITTING);
                                    if (rootTag.getBoolean(com.dndmod.dndmod.util.NbtKeys.IS_SITTING)) {
                                        com.dndmod.dndmod.event.RestSystemHandler.standUp(player);
                                    }
                                    // БАГФИКС: Сброс обучения при вызове команды /dnd recreate.
                                    // ПРИЧИНА: Раньше при сбросе персонажа удалялись NBT-теги разблокировки обучения и отправлялись пакеты блокировки,
                                    // из-за чего мета-прогресс игрока терялся, и при игре за нового персонажа снова сыпались уведомления.
                                    // РЕШЕНИЕ: Обучение больше не сбрасывается при recreate, сохраняясь между персонажами.
                                    rootTag.putInt("DndLayout1Cooldown", 0);
                                    rootTag.putInt("DndLayout2Cooldown", 0);
                                    rootTag.putInt("DndReactionCooldown", 0);
                                    com.dndmod.dndmod.event.ExhaustionManager.resetTracking(player);
                                    com.dndmod.dndmod.character.RacialTraitsHelper.clearRacialInnateCooldowns(player);

                                    com.dndmod.dndmod.world.WorldCharacterRulesData worldRules =
                                            com.dndmod.dndmod.world.WorldCharacterRulesData.get(player.getServer());
                                    worldRules.clearPendingRolls(player.getUUID());
                                    if (com.dndmod.dndmod.world.WorldCharacterRulesData.isHostOrOp(player)) {
                                        worldRules.unlockModeForHost(player);
                                    } else {
                                        com.dndmod.dndmod.world.WorldCharacterRulesData.syncToPlayer(player);
                                    }
                                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                                    PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncActiveMetamagicPacket("", 0));
                                    PacketDistributor.sendToPlayer(player, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(0, 0, 0, 0));
                                    // БАГФИКС: Сообщение после /dnd recreate всегда выводилось на русском языке.
                                    // ПРИЧИНА: Использовался Component.literal вместо Component.translatable с ключами в lang-файлах.
                                    context.getSource().sendSuccess(() ->
                                            Component.translatable("command.dndmod.recreate.success"), false);
                                    return 1;
                                })
                        )
                        // /dnd xp set <amount>
                        .then(Commands.literal("xp")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                                .executes(context -> {
                                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                                    int amount = IntegerArgumentType.getInteger(context, "amount");
                                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                                    data.setXp(amount);
                                                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                                                    return 1;
                                                })
                                        )
                                )
                                // /dnd xp add <amount>
                                .then(Commands.literal("add")
                                        .then(Commands.argument("amount", IntegerArgumentType.integer())
                                                .executes(context -> {
                                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                                    int amount = IntegerArgumentType.getInteger(context, "amount");
                                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                                    data.addXp(amount);
                                                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                                                    return 1;
                                                })
                                        )
                                )
                        )
                        // /dnd level set <level>
                        .then(Commands.literal("level")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, LevelSystem.MAX_LEVEL))
                                                .executes(context -> {
                                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                                    int level = IntegerArgumentType.getInteger(context, "level");
                                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                                    data.setLevel(level);
                                                    if (data.getCharacterClass() == com.dndmod.dndmod.character.CharacterClass.SORCERER && level >= 3) {
                                                        for (com.dndmod.dndmod.spell.MetamagicRegistry.MetamagicInfo meta : com.dndmod.dndmod.spell.MetamagicRegistry.getAll()) {
                                                            data.getChosenMetamagic().add(meta.id());
                                                        }
                                                    }
                                                    com.dndmod.dndmod.event.ModEvents.applyRacialModifiers(player, data);
                                                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                                                    return 1;
                                                })
                                        )
                                )
                        )
                        // /dnd longrest
                        .then(Commands.literal("longrest")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                    com.dndmod.dndmod.event.ModEvents.performLongRest(player, data);
                                    return 1;
                                })
                        )
                        // /dnd shortrest
                        .then(Commands.literal("shortrest")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                    com.dndmod.dndmod.event.ModEvents.performShortRest(player, data, true);
                                    return 1;
                                })
                        )
                        // /dnd short rest
                        .then(Commands.literal("short")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("rest")
                                        .executes(context -> {
                                            ServerPlayer player = context.getSource().getPlayerOrException();
                                            CharacterData data = CharacterCapability.getCharacterData(player);
                                            com.dndmod.dndmod.event.ModEvents.performShortRest(player, data, true);
                                            return 1;
                                        })
                                )
                        )
                        // /dnd rest
                        .then(Commands.literal("rest")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                    com.dndmod.dndmod.event.ModEvents.performLongRest(player, data);
                                    return 1;
                                })
                        )
                        .then(buildResourceCommand("rage"))
                        .then(buildResourceCommand("inspiration"))
                        .then(buildResourceCommand("metamagic"))
                        .then(buildResourceCommand("divinity"))
                        // /dnd reload_spells
                        .then(Commands.literal("reload_spells")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    int count = com.dndmod.dndmod.spell.custom.CustomSpellManager.reloadAllAndSync(context.getSource().getServer());
                                    context.getSource().sendSuccess(() ->
                                            Component.translatable("command.dndmod.reload_spells.success", count), true);
                                    return 1;
                                })
                        )
                        // /dnd create_example_spell
                        .then(Commands.literal("create_example_spell")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    com.dndmod.dndmod.spell.custom.SpellDefinition example =
                                            com.dndmod.dndmod.spell.custom.SpellDefinition.createExampleArcaneBolt();
                                    java.util.List<String> errors = com.dndmod.dndmod.spell.custom.CustomSpellManager.saveCustomSpell(
                                            example, context.getSource().getServer());
                                    if (errors.isEmpty()) {
                                        context.getSource().sendSuccess(() ->
                                                Component.translatable("command.dndmod.example_spell.created", example.id), true);
                                        return 1;
                                    }
                                    context.getSource().sendFailure(
                                            Component.translatable("command.dndmod.example_spell.error", String.join("; ", errors)));
                                    return 0;
                                })
                        )
                        // /dnd effect give <target> <effect> <caster> [duration] [amplifier]
                        .then(Commands.literal("effect")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("give")
                                        .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.entity())
                                                .then(Commands.argument("effect", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                        .then(Commands.argument("caster", net.minecraft.commands.arguments.EntityArgument.entity())
                                                                .executes(context -> {
                                                                    return applyCustomEffect(context, 600, 0);
                                                                })
                                                                .then(Commands.argument("duration", IntegerArgumentType.integer(0))
                                                                        .executes(context -> {
                                                                            return applyCustomEffect(context, IntegerArgumentType.getInteger(context, "duration") * 20, 0);
                                                                        })
                                                                        .then(Commands.argument("amplifier", IntegerArgumentType.integer(0))
                                                                                .executes(context -> {
                                                                                    return applyCustomEffect(context, IntegerArgumentType.getInteger(context, "duration") * 20, IntegerArgumentType.getInteger(context, "amplifier"));
                                                                                })
                                                                        )
                                                                )
                                                        )
                                                )
                                        )
                                )
                        )
        );
    }

    private static int applyCustomEffect(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context, int durationTicks, int amplifier) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.world.entity.Entity target = net.minecraft.commands.arguments.EntityArgument.getEntity(context, "target");
        net.minecraft.resources.ResourceLocation effectId = net.minecraft.commands.arguments.ResourceLocationArgument.getId(context, "effect");
        net.minecraft.world.entity.Entity caster = net.minecraft.commands.arguments.EntityArgument.getEntity(context, "caster");
        
        net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effectHolder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(effectId).orElse(null);
        if (effectHolder == null) {
            context.getSource().sendFailure(Component.translatable("command.dndmod.effect.not_found", effectId.toString()));
            return 0;
        }
        
        if (target instanceof net.minecraft.world.entity.LivingEntity livingTarget) {
            if (effectHolder.value() == com.dndmod.dndmod.effect.ModEffects.FRIGHTENED.get()) {
                livingTarget.getPersistentData().putUUID("FrightenedSource", caster.getUUID());
            } else if (effectHolder.value() == com.dndmod.dndmod.effect.ModEffects.CHARMED.get()) {
                livingTarget.getPersistentData().putUUID("CharmedSource", caster.getUUID());
            }
            
            net.minecraft.world.effect.MobEffectInstance instance = new net.minecraft.world.effect.MobEffectInstance(
                    effectHolder,
                    durationTicks,
                    amplifier,
                    false, // ambient
                    true,  // showParticles
                    true   // showIcon
            );
            livingTarget.addEffect(instance);
            
            context.getSource().sendSuccess(() ->
                    Component.translatable("command.dndmod.effect.applied", effectId.toString(), target.getDisplayName(), caster.getDisplayName()), true);
            return 1;
        } else {
            context.getSource().sendFailure(Component.translatable("command.dndmod.effect.not_living"));
            return 0;
        }
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildResourceCommand(String literal) {
        String genitiveKey = "command.dndmod.resource." + literal + ".genitive";
        String nominativeKey = "command.dndmod.resource." + literal + ".nominative";
        return Commands.literal(literal)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("spend")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    int amount = IntegerArgumentType.getInteger(context, "amount");
                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                    data.setClassResourceCharges(data.getClassResourceCharges() - amount);
                                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                                    context.getSource().sendSuccess(() ->
                                            Component.translatable("command.dndmod.resource.spend",
                                                    amount, Component.translatable(genitiveKey), data.getClassResourceCharges()), false);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("restore")
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            CharacterData data = CharacterCapability.getCharacterData(player);
                            data.setClassResourceCharges(data.getMaxClassResource());
                            PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                            context.getSource().sendSuccess(() ->
                                    Component.translatable("command.dndmod.resource.restore",
                                            Component.translatable(nominativeKey), data.getClassResourceCharges()), false);
                            return 1;
                        })
                )
                .then(Commands.literal("set")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    int amount = IntegerArgumentType.getInteger(context, "amount");
                                    CharacterData data = CharacterCapability.getCharacterData(player);
                                    data.setClassResourceCharges(amount);
                                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                                    context.getSource().sendSuccess(() ->
                                            Component.translatable("command.dndmod.resource.set",
                                                    Component.translatable(nominativeKey), data.getClassResourceCharges()), false);
                                    return 1;
                                })
                        )
                );
    }
}

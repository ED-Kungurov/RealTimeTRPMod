package com.dndmod.dndmod.event;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncPlayerWildShapePacket;
import com.dndmod.dndmod.spell.WildShapeFormRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Управляет превращением в дикий облик (Wild Shape) и возвратом в гуманоидную форму.
 * Выделен из CastSpellPacket в рамках декомпозиции.
 */
public final class WildShapeManager {

    private WildShapeManager() {
    }

    public static void applyWildShape(ServerPlayer player, CharacterData data, WildShapeFormRegistry.FormInfo formInfo) {
        CompoundTag tag = player.getPersistentData();
        String previousForm = tag.getString("ActiveWildShape");
        if (previousForm.isEmpty()) {
            tag.putInt("DruidHumanoidStr", data.getAbilityScores().getBase(AbilityType.STRENGTH));
            tag.putInt("DruidHumanoidDex", data.getAbilityScores().getBase(AbilityType.DEXTERITY));
            tag.putInt("DruidHumanoidCon", data.getAbilityScores().getBase(AbilityType.CONSTITUTION));
            tag.putFloat("DruidHumanoidHp", player.getHealth());
        }

        if ("slime".equals(formInfo.id())) {
            tag.putInt("SlimeStage", 0);
        }

        tag.putString("ActiveWildShape", formInfo.id());
        tag.putInt("WildShapeHp", formInfo.maxHp());
        tag.putInt("WildShapeMaxHp", formInfo.maxHp());

        data.getAbilityScores().setBase(AbilityType.STRENGTH, formInfo.str());
        data.getAbilityScores().setBase(AbilityType.DEXTERITY, formInfo.dex());
        data.getAbilityScores().setBase(AbilityType.CONSTITUTION, formInfo.con());

        var hpAttr = player.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.removeModifier(ModEvents.DWARVEN_TOUGHNESS_MOD_ID);
            hpAttr.removeModifier(ModEvents.TOUGH_FEAT_MOD_ID);
            hpAttr.setBaseValue(formInfo.maxHp());
        }
        player.setHealth(formInfo.maxHp());

        var speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.setBaseValue(0.1 * formInfo.speedMultiplier());
        }

        if (formInfo.hasFlight() && !"allay".equals(formInfo.id()) && !"blaze".equals(formInfo.id()) && !"parrot".equals(formInfo.id())) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }

        player.refreshDimensions();

        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncPlayerWildShapePacket(
                player.getId(),
                formInfo.id(),
                formInfo.maxHp(),
                formInfo.maxHp(),
                0,
                0
        ));

        CombatLogManager.logAndSync("Друид принимает Дикий облик: " + formInfo.nameRu() + " (ХП формы: " + formInfo.maxHp() + ")!", player);

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    public static void revertWildShape(ServerPlayer player, CharacterData data) {
        CompoundTag tag = player.getPersistentData();
        if (tag.contains("DruidHumanoidStr")) {
            data.getAbilityScores().setBase(AbilityType.STRENGTH, tag.getInt("DruidHumanoidStr"));
            data.getAbilityScores().setBase(AbilityType.DEXTERITY, tag.getInt("DruidHumanoidDex"));
            data.getAbilityScores().setBase(AbilityType.CONSTITUTION, tag.getInt("DruidHumanoidCon"));
            tag.remove("DruidHumanoidStr");
            tag.remove("DruidHumanoidDex");
            tag.remove("DruidHumanoidCon");
        }

        String formId = tag.getString("ActiveWildShape");
        WildShapeFormRegistry.FormInfo formInfo = WildShapeFormRegistry.getForm(formId);

        tag.remove("ActiveWildShape");
        tag.remove("WildShapeHp");
        tag.remove("WildShapeMaxHp");
        tag.remove("ArmadilloHunkered");
        com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.clearPlayerTransformRecord(player.getUUID());

        if ("slime".equals(formId)) {
            tag.remove("SlimeStage");
            List<Slime> slimes = player.level().getEntitiesOfClass(
                    Slime.class,
                    player.getBoundingBox().inflate(32.0),
                    slime -> player.getUUID().equals(slime.getPersistentData().getUUID("SummonerUuid"))
            );
            for (Slime slime : slimes) {
                slime.discard();
            }
        }

        ModEvents.applyRacialModifiers(player, data);

        float humanoidHp = tag.getFloat("DruidHumanoidHp");
        tag.remove("DruidHumanoidHp");
        if (humanoidHp > 0.0f) {
            player.setHealth(humanoidHp);
        }

        var speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.setBaseValue(0.1);
        }

        if (formInfo != null && formInfo.hasFlight()) {
            if (!player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
        tag.putInt("InvulnerabilityFrames", 10);

        player.refreshDimensions();

        PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncPlayerWildShapePacket(
                player.getId(),
                "",
                0,
                0,
                0,
                0
        ));

        CombatLogManager.logAndSync("Друид возвращается в форму гуманоида.", player);

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0f, 1.0f);
    }
}

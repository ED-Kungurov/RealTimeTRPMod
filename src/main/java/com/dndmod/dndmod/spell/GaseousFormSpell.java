package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

public class GaseousFormSpell extends Spell {
    public GaseousFormSpell() {
        super(
                "gaseous_form",
                "Газообразная форма (Gaseous Form)",
                MagicSchool.TRANSMUTATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.FEATHER), 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                13.5, // Touch range = 4.5 blocks
                null, // No direct damage
                Set.of(CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) return false;

        CharacterClass cls = data.getCharacterClass();
        if (cls == CharacterClass.DRUID) {
            return com.dndmod.dndmod.character.SubclassIdentifiers.CIRCLE_OF_LAND.equals(data.getCharacterSubclass());
        }

        return getAllowedClasses().contains(cls);
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        if (!(target instanceof ServerPlayer targetPlayer)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.literal("§cЦелью заклинания Газообразная форма может быть только игрок!"), true);
            return;
        }

        // Play cast sounds
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.PHANTOM_FLAP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.PHANTOM_AMBIENT, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.2f);

        // Store Gaseous Form info on target (duration 1 hour = 72000 ticks)
        targetPlayer.getPersistentData().putLong("GaseousFormExpiry", targetPlayer.level().getGameTime() + 72000);
        targetPlayer.getPersistentData().putString("GaseousFormCaster", caster.getStringUUID());

        // Store on caster
        caster.getPersistentData().putString("GaseousFormTarget", targetPlayer.getStringUUID());
        caster.getPersistentData().putInt("GaseousFormDuration", 72000);

        // Refresh target dimensions for height change (1 block high)
        targetPlayer.refreshDimensions();

        // Start concentration on caster
        SpellRegistry.startConcentration(caster, this);

        // Sync Gaseous Form active status to target client and tracking players
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(targetPlayer, new com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket(targetPlayer.getId(), true));

        CombatLogManager.logAndSync("Spell [Gaseous Form]: Наложено на " + targetPlayer.getName().getString() + " на 1 час (превращен в туманное облако).", caster);
        if (targetPlayer != caster) {
            CombatLogManager.logAndSync("Spell [Gaseous Form]: На вас наложена Газообразная форма на 1 час.", targetPlayer);
        }
    }
}

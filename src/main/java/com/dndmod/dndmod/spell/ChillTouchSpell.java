package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.network.packet.SyncVulnerabilityTicksPacket;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

public class ChillTouchSpell extends Spell {
    public ChillTouchSpell() {
        super(
                "chill_touch",
                "Леденящее прикосновение (Chill Touch)",
                MagicSchool.NECROMANCY,
                0,
                true, true, false, null, 0,
                false, false, false, null,
                180.0,
                DamageType.NECROTIC,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER, CharacterClass.WARLOCK)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        SpellRaycastHelper.TargetResult resolved = SpellRaycastHelper.resolveSingleTarget(caster, this, targets, targetBlockPos);
        LivingEntity target = resolved.target();

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0f, 0.8f);

        SpellCombatHelper.spawnParticleBeam(caster, caster.getEyePosition().subtract(0, 0.2, 0), resolved.endPos(), ParticleTypes.SMOKE, 2);

        if (target == null || !target.isAlive()) return;

        SpellCombatHelper.SpellAttackOutcome outcome = SpellCombatHelper.performSpellAttack(caster, data, target, "Chill Touch", null);
        if (outcome.hit()) {
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 1.0f, 1.2f);
            SpellCombatHelper.spawnImpactParticles(caster, target, ParticleTypes.SMOKE, 15, 0.25, 0.02);

            int playerLvl = data.getLevel();
            int diceCount = (playerLvl >= 11) ? 3 : (playerLvl >= 5 ? 2 : 1);
            if (outcome.critical()) {
                diceCount *= 2;
            }
            int dmg = 0;
            for (int i = 0; i < diceCount; i++) {
                dmg += WeaponManager.roll(8);
            }
            SpellCombatHelper.applySpellDamage(caster, target, this, DamageType.NECROTIC, dmg, outcome.critical());

            target.getPersistentData().putInt("ChillTouchNoHealTicks", 240);
            if (target instanceof ServerPlayer targetPlayer) {
                PacketDistributor.sendToPlayer(targetPlayer, new SyncVulnerabilityTicksPacket("ChillTouchNoHealTicks", 240));
                ModEvents.sendNotification(targetPlayer, "spell.dndmod.chill_touch", "chill_touch");
            }
            if (target.getType().is(EntityTypeTags.UNDEAD)) {
                target.getPersistentData().putInt("ChillTouchDisadv_" + caster.getUUID(), 240);
                CombatLogManager.logAndSync(
                        "Леденящее прикосновение: Наложена помеха на броски атаки нежити "
                                + target.getName().getString() + " по " + caster.getName().getString() + " на 12 секунд.",
                        caster
                );
            }
        }
    }
}

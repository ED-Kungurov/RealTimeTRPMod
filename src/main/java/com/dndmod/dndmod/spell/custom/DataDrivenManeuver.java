package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.spell.Maneuver;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

/**
 * Боевой приём, описанный JSON-файлом ({@link SpellDefinition} с {@code abilityKind = "MANEUVER"}).
 * Делегирует исполнение эффектов, таргетинга и VFX в {@link DataDrivenSpell}, добавляя логику костей превосходства.
 */
public class DataDrivenManeuver extends Maneuver {

    private final SpellDefinition def;
    private final DataDrivenSpell delegate;
    private final Set<String> allowedSubclasses;

    public DataDrivenManeuver(SpellDefinition def) {
        super(
                def.id,
                def.nameRu != null && !def.nameRu.isEmpty() ? def.nameRu : def.id,
                def.bonusAction,
                DataDrivenSpell.parseAllowedClasses(def.allowedClasses)
        );
        def.normalizeDefaults();
        this.def = def;
        this.delegate = new DataDrivenSpell(def);
        this.allowedSubclasses = def.allowedSubclasses != null && !def.allowedSubclasses.isEmpty()
                ? Set.copyOf(def.allowedSubclasses)
                : Set.of();
    }

    public SpellDefinition getDefinition() {
        return def;
    }

    public DataDrivenSpell getDelegate() {
        return delegate;
    }

    public boolean hasBuiltinBehavior() {
        return def.builtinBehavior != null && !def.builtinBehavior.isBlank();
    }

    public boolean isWeaponStrikeManeuver() {
        return "ON_WEAPON_HIT".equalsIgnoreCase(def.runtime.executionMode);
    }

    public boolean isRequiresBattleMaster() {
        return def.maneuver.requiresBattleMaster;
    }

    public int getSuperiorityDieCost() {
        return Math.max(0, def.maneuver.superiorityDieCost);
    }

    public int getMinLevel() {
        return Math.max(1, def.minLevel);
    }

    public Set<String> getAllowedSubclasses() {
        return allowedSubclasses;
    }

    public boolean isEligibleFor(com.dndmod.dndmod.character.CharacterClass cls, String subclass, int level,
                                 com.dndmod.dndmod.character.CharacterRace race,
                                 com.dndmod.dndmod.character.CharacterSubrace subrace,
                                 String subclassOption, String dragonAncestry,
                                 java.util.Collection<String> eldritchInvocations) {
        return delegate.isEligibleFor(cls, subclass, level, race, subrace, subclassOption, dragonAncestry, eldritchInvocations);
    }

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public String getDescription() {
        return delegate.getDescription();
    }

    @Override
    public void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos) {
        if (hasBuiltinBehavior()) {
            Maneuver builtin = ManeuverRegistry.getBuiltinManeuver(def.builtinBehavior);
            if (builtin != null) {
                builtin.execute(executor, targets, targetBlockPos);
                if (!def.effects.isEmpty()) {
                    delegate.castWithFlatBonus(executor, targets, targetBlockPos, 1, 0);
                }
                return;
            }
        }
        CharacterData data = CharacterCapability.getCharacterData(executor);
        if (data == null || !data.isCharacterCreated()) return;

        int activeLayout = ModEvents.getActiveLayout(executor);
        if (activeLayout == 1 && executor.getPersistentData().getInt("DndLayout1Cooldown") > 0) {
            executor.displayClientMessage(Component.translatable("message.dndmod.action_recharging"), true);
            return;
        }
        if (activeLayout == 2 && executor.getPersistentData().getInt("DndLayout2Cooldown") > 0) {
            executor.displayClientMessage(Component.translatable("message.dndmod.bonus_recharging"), true);
            return;
        }

        int cost = getSuperiorityDieCost();
        if (cost > 0 && !executor.isCreative() && data.getClassResourceCharges() < cost) {
            executor.displayClientMessage(Component.translatable("message.dndmod.no_superiority_dice"), true);
            return;
        }

        if (cost > 0 && !executor.isCreative()) {
            data.setClassResourceCharges(data.getClassResourceCharges() - cost);
            PacketDistributor.sendToPlayer(executor, SyncCharacterPacket.from(data));
        }

        if (activeLayout == 1) {
            ModEvents.triggerLayout1Cooldown(executor, false);
        } else if (activeLayout == 2) {
            ModEvents.triggerLayout2Cooldown(executor);
        }

        int supBonus = rollSuperiorityBonus(executor, data, cost, false);
        delegate.castWithFlatBonus(executor, targets, targetBlockPos, 1, supBonus);
    }

    public boolean executeOnDirectWeaponHit(ServerPlayer executor, LivingEntity target, boolean isRangedAttack,
                                            boolean isCritical, int activeLayout, boolean isLayoutOnCooldown) {
        if (executor == null || target == null || !target.isAlive()) return false;
        if (def.runtime.weaponMeleeOnly && isRangedAttack) return false;
        if (isLayoutOnCooldown) return false;

        CharacterData data = CharacterCapability.getCharacterData(executor);
        if (data == null || !data.isCharacterCreated()) return false;

        int cost = getSuperiorityDieCost();
        if (cost > 0 && !executor.isCreative() && data.getClassResourceCharges() < cost) {
            executor.displayClientMessage(Component.translatable("message.dndmod.no_superiority_dice"), true);
            return false;
        }

        if (cost > 0 && !executor.isCreative()) {
            data.setClassResourceCharges(data.getClassResourceCharges() - cost);
            PacketDistributor.sendToPlayer(executor, SyncCharacterPacket.from(data));
        }

        if (activeLayout == 1) {
            ModEvents.triggerLayout1Cooldown(executor, true);
        } else if (activeLayout == 2) {
            ModEvents.triggerLayout2Cooldown(executor);
        }

        int supBonus = rollSuperiorityBonus(executor, data, cost, isCritical);
        delegate.executeTriggeredStrikeWithBonus(executor, target, 1, isCritical, supBonus);
        ModEvents.sendNotification(executor, getName(), getId());
        return true;
    }

    private int rollSuperiorityBonus(ServerPlayer executor, CharacterData data, int cost, boolean isCritical) {
        if (!def.maneuver.addSuperiorityDieToEffect) {
            return 0;
        }
        int dieSize = data.getNextSuperiorityDieSize();
        if (dieSize <= 0) dieSize = 8;
        int diceCount = Math.max(1, cost) * (isCritical ? 2 : 1);
        int total = 0;
        for (int i = 0; i < diceCount; i++) {
            total += WeaponManager.roll(dieSize);
        }
        CombatLogManager.logAndSync(
                getName() + ": бросок кости превосходства (" + diceCount + "d" + dieSize + ") = +" + total,
                executor
        );
        return total;
    }
}

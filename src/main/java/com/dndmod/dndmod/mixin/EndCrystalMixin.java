package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.world.EndTowerDestructionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndCrystal.class)
public abstract class EndCrystalMixin extends Entity {

    public EndCrystalMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void onHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (this.level().isClientSide()) return;

        // Initialize crystal HP to 50 using persistent data
        net.minecraft.nbt.CompoundTag tag = this.getPersistentData();
        if (!tag.contains("CrystalHP")) {
            tag.putInt("CrystalHP", 50);
        }

        int currentHp = tag.getInt("CrystalHP");

        // Resolve D&D attack roll vs AC 14
        // ФИКС БАГА: Ветка попадания снарядом по Кристаллу Энда была недостижимой, так как source.getEntity() у стрелы тоже ServerPlayer.
        // ПРИЧИНА СБОЯ: Условие `attacker instanceof ServerPlayer` перехватывало и снаряды, запуская логику ближнего боя вместо снаряда.
        // РЕШЕНИЕ: Различаем ближний бой (direct == attacker) и снаряды (direct != attacker), а общую логику вынесли в dndmod$handlePlayerCrystalAttack.
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (direct == attacker && attacker instanceof net.minecraft.server.level.ServerPlayer player) {
            if (dndmod$handlePlayerCrystalAttack(player, null, tag, cir)) {
                return;
            }
        } else if (direct != null && direct != attacker && attacker instanceof net.minecraft.server.level.ServerPlayer player) {
            if (dndmod$handlePlayerCrystalAttack(player, direct, tag, cir)) {
                return;
            }
        }

        // If HP reaches 0, check if this was the last crystal
        if (tag.getInt("CrystalHP") <= 0) {
            if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                boolean lastCrystal = true;
                for (Entity ent : serverLevel.getAllEntities()) {
                    if (ent instanceof EndCrystal other && other != (Object) this && other.isAlive()) {
                        lastCrystal = false;
                        break;
                    }
                }
                if (lastCrystal) {
                    // Trigger animated tower destruction!
                    java.util.List<BlockPos> centers = EndTowerDestructionManager.findTowerCenters(serverLevel);
                    EndTowerDestructionManager.startDestruction(serverLevel, centers);
                }
            }
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean dndmod$handlePlayerCrystalAttack(net.minecraft.server.level.ServerPlayer player, Entity projectile,
                                                    net.minecraft.nbt.CompoundTag tag, CallbackInfoReturnable<Boolean> cir) {
        com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) {
            return false;
        }

        boolean isRanged = projectile != null;
        com.dndmod.dndmod.weapon.D20RollResult rollResult = com.dndmod.dndmod.weapon.WeaponManager.rollD20(
                player,
                com.dndmod.dndmod.weapon.RollType.NORMAL,
                data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING
        );

        int attackMod = isRanged
                ? data.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.DEXTERITY)
                : com.dndmod.dndmod.weapon.WeaponManager.getAttackModifier(player, player.getMainHandItem(), data);
        int prof = data.getProficiencyBonus();
        int attackValue = rollResult.getFinalRoll() + attackMod + prof;
        int targetAC = 14;
        boolean hit = rollResult.isCritSuccess() || (!rollResult.isCritFailure() && attackValue >= targetAC);

        int leftValueLocal = attackValue;
        int rightValueLocal = -1;
        if (rollResult.getType() != com.dndmod.dndmod.weapon.RollType.NORMAL) {
            int r1 = rollResult.getRoll1();
            int r2 = rollResult.getRoll2();
            int chosenRoll = rollResult.getFinalRoll();
            int otherRoll = (chosenRoll == r1) ? r2 : r1;
            int bonuses = attackMod + prof;
            leftValueLocal = chosenRoll + bonuses;
            rightValueLocal = otherRoll + bonuses;
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.dndmod.dndmod.network.packet.SyncAttackRollPacket(leftValueLocal, rightValueLocal, hit));

        String rollDisplay = rollResult.getFormattedRolls();
        if (rollResult.isCritSuccess()) rollDisplay += " (Критический успех!)";
        else if (rollResult.isCritFailure()) rollDisplay += " (Критический провал!)";

        if (!hit) {
            String actionDesc = isRanged ? " shot at End Crystal\n" : " attacked End Crystal\n";
            String logMsg = player.getName().getString() + actionDesc +
                    "Attack Roll: " + rollDisplay + " + " + attackMod + " (Mod) + " + prof + " (Prof) = " + attackValue + " vs AC " + targetAC + "\n" +
                    "Miss!";
            com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);
            if (isRanged) {
                projectile.discard();
            }
            cir.setReturnValue(false);
            return true;
        }

        int damage;
        String damageCalcStr;
        com.dndmod.dndmod.weapon.DamageType dmgType;
        if (isRanged) {
            int diceCount = rollResult.isCritSuccess() ? 2 : 1;
            damage = 0;
            for (int i = 0; i < diceCount; i++) {
                damage += com.dndmod.dndmod.weapon.WeaponManager.roll(6);
            }
            damage += attackMod;
            damageCalcStr = "1d6 + " + attackMod;
            dmgType = (projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow)
                    ? com.dndmod.dndmod.weapon.DamageType.getArrowDamageType(arrow)
                    : com.dndmod.dndmod.weapon.DamageType.PIERCING;
        } else {
            net.minecraft.world.item.ItemStack weapon = player.getMainHandItem();
            com.dndmod.dndmod.weapon.WeaponProperties stats = com.dndmod.dndmod.weapon.WeaponStatsRegistry.getStats(weapon.getItem());
            com.dndmod.dndmod.weapon.DamageFormula formula = stats != null ? stats.getPrimaryDamage() : com.dndmod.dndmod.weapon.DamageFormula.parse("1d4");
            int diceCount = formula.getDiceCount();
            if (rollResult.isCritSuccess()) {
                diceCount *= 2;
            }
            damage = 0;
            for (int i = 0; i < diceCount; i++) {
                damage += com.dndmod.dndmod.weapon.WeaponManager.roll(formula.getDiceSides());
            }
            damage += attackMod;
            damageCalcStr = formula.getDiceCount() + "d" + formula.getDiceSides() + " + " + attackMod;
            dmgType = com.dndmod.dndmod.weapon.DamageType.getItemDamageType(weapon);
        }

        int currentHp = Math.max(0, tag.getInt("CrystalHP") - damage);
        tag.putInt("CrystalHP", currentHp);

        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(this,
                new com.dndmod.dndmod.network.packet.SyncCrystalHpPacket(this.getId(), currentHp));

        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(this,
                new com.dndmod.dndmod.network.packet.SpawnDamageNumberPacket(
                        this.getX(), this.getY() + this.getBbHeight(), this.getZ(),
                        damage, dmgType.name(), rollResult.isCritSuccess()));

        String hitDesc = isRanged ? " hit End Crystal with projectile\n" : " hit End Crystal\n";
        String logMsg = player.getName().getString() + hitDesc +
                "Attack Roll: " + rollDisplay + " + " + attackMod + " + " + prof + " = " + attackValue + " vs AC " + targetAC + " (Hit!)\n" +
                "Damage Roll: " + damage + " [" + damageCalcStr + "]\n" +
                "Crystal HP: " + currentHp + " / 50";
        com.dndmod.dndmod.combat.CombatLogManager.logAndSync(logMsg, player);

        if (currentHp > 0) {
            if (isRanged) {
                projectile.discard();
            }
            if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 10, 0.2, 0.2, 0.2, 0.0);
            }
            cir.setReturnValue(true);
            return true;
        }
        return false;
    }
}

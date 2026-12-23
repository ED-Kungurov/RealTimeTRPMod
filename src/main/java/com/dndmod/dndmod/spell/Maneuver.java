package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import java.util.List;
import java.util.Set;

public abstract class Maneuver {
    private final String id;
    private final String name;
    private final boolean isBonusAction;
    private final Set<CharacterClass> allowedClasses;

    public Maneuver(String id, String name, boolean isBonusAction, Set<CharacterClass> allowedClasses) {
        this.id = id;
        this.name = name;
        this.isBonusAction = isBonusAction;
        this.allowedClasses = allowedClasses;
    }

    public String getId() { return id; }
    public String getName() { return net.minecraft.network.chat.Component.translatable("spell.dndmod." + id).getString(); }
    public String getDescription() { return ""; }
    public boolean isBonusAction() { return isBonusAction; }
    public Set<CharacterClass> getAllowedClasses() { return allowedClasses; }

    public abstract void execute(ServerPlayer executor, List<LivingEntity> targets, BlockPos targetBlockPos);
}

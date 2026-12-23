package com.dndmod.dndmod.character;

public class MobAbilityScores extends AbilityScores {
    private int armorClass;

    public MobAbilityScores(int str, int dex, int con, int intel, int wis, int cha, int armorClass) {
        super();
        setBase(AbilityType.STRENGTH, str);
        setBase(AbilityType.DEXTERITY, dex);
        setBase(AbilityType.CONSTITUTION, con);
        setBase(AbilityType.INTELLIGENCE, intel);
        setBase(AbilityType.WISDOM, wis);
        setBase(AbilityType.CHARISMA, cha);
        this.armorClass = armorClass;
    }

    public int getArmorClass() {
        return armorClass;
    }

    public void setArmorClass(int armorClass) {
        this.armorClass = armorClass;
    }

    @Override
    public int getFinalScore(AbilityType type, CharacterSubrace subrace) {
        return getBase(type);
    }

    @Override
    public int getModifier(AbilityType type, CharacterSubrace subrace) {
        return AbilityType.modifier(getBase(type));
    }

    public int getFinalScore(AbilityType type) {
        return getBase(type);
    }

    public int getModifier(AbilityType type) {
        return AbilityType.modifier(getBase(type));
    }
}

package com.dndmod.dndmod.character;

public enum CharacterBackground {
    ARTIST("artist", "Артист", Skill.ACROBATICS, Skill.PERFORMANCE),
    URCHIN("urchin", "Беспризорник", Skill.SLEIGHT_OF_HAND, Skill.STEALTH),
    NOBLE("noble", "Благородный", Skill.HISTORY, Skill.PERSUASION),
    GUILD_ARTISAN("guild_artisan", "Гильдейский ремесленник", Skill.INSIGHT, Skill.PERSUASION),
    SAILOR("sailor", "Моряк", Skill.ATHLETICS, Skill.PERCEPTION),
    SAGE("sage", "Мудрец", Skill.HISTORY, Skill.ARCANA),
    FOLK_HERO("folk_hero", "Народный герой", Skill.SURVIVAL, Skill.ANIMAL_HANDLING),
    HERMIT("hermit", "Отшельник", Skill.MEDICINE, Skill.RELIGION),
    PIRATE("pirate", "Пират", Skill.ATHLETICS, Skill.PERCEPTION),
    CRIMINAL("criminal", "Преступник", Skill.DECEPTION, Skill.STEALTH),
    ACOLYTE("acolyte", "Прислужник", Skill.INSIGHT, Skill.RELIGION),
    SOLDIER("soldier", "Солдат", Skill.ATHLETICS, Skill.INTIMIDATION),
    OUTLANDER("outlander", "Чужеземец", Skill.ATHLETICS, Skill.SURVIVAL),
    CHARLATAN("charlatan", "Шарлатан", Skill.SLEIGHT_OF_HAND, Skill.DECEPTION);

    private final String id;
    private final String displayName;
    private final Skill skill1;
    private final Skill skill2;

    CharacterBackground(String id, String displayName, Skill skill1, Skill skill2) {
        this.id = id;
        this.displayName = displayName;
        this.skill1 = skill1;
        this.skill2 = skill2;
    }

    public String getId() { return id; }
    public String getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("background.dndmod." + id).getString();
    }
    public Skill getSkill1() { return skill1; }
    public Skill getSkill2() { return skill2; }

    public boolean grantsArtisanToolChoice() {
        return this == GUILD_ARTISAN || this == FOLK_HERO;
    }

    public static CharacterBackground fromId(String id) {
        for (CharacterBackground cb : values()) {
            if (cb.id.equals(id)) return cb;
        }
        return SOLDIER; // default fallback
    }
}

package com.dndmod.dndmod.character;

public enum Feat {
    LIGHTLY_ARMORED("lightly_armored", "Знаток легких доспехов", "Увеличьте значение Силы или Ловкости на 1 (макс. 20). Вы получаете владение легкими доспехами."),
    SAVAGE_ATTACKER("savage_attacker", "Дикий атакующий", "Кубы урона оружия прокидываются дважды, выбирается лучший результат (работает на каждую вторую атаку с Extra Attack)."),
    TAVERN_BRAWLER("tavern_brawler", "Драчун", "Увеличьте Силу или Телосложение на 1 (макс. 20). Безоружные удары и обычные предметы наносят 1к4 + мод. Силы."),
    TOUGH("tough", "Крепкий", "Максимум хитов увеличивается на удвоенный уровень при взятии черты, и на 2 за каждый уровень в дальнейшем."),
    MARTIAL_ADEPT("martial_adept", "Воинский адепт", "Вы получаете одну кость превосходства к6, которая добавляется к другим костям превосходства и используется в ваших приёмах с самым низким приоритетом. Дает доступ ко всем приемам.");

    private final String id;
    private final String displayName;
    private final String description;

    Feat(String id, String displayName, String description) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
    }

    public String getId() { return id; }
    public String getDisplayName() { return net.minecraft.network.chat.Component.translatable("feat.dndmod." + id).getString(); }
    public String getDescription() { return net.minecraft.network.chat.Component.translatable("feat_desc.dndmod." + id).getString(); }

    public static Feat fromId(String id) {
        for (Feat f : values()) {
            if (f.id.equals(id)) return f;
        }
        return null;
    }
}

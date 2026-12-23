package com.dndmod.dndmod.character;

import java.util.List;

public class ClassFeature {
    private final int level;
    private final ClassFeatureType type;
    private final List<String> data;

    public ClassFeature(int level, ClassFeatureType type, List<String> data) {
        this.level = level;
        this.type = type;
        this.data = data;
    }

    public int getLevel() { return level; }
    public ClassFeatureType getType() { return type; }
    public List<String> getData() { return data; }

    public String getDisplayName() {
        return type.getDisplayName();
    }
}

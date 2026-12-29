package com.dndmod.dndmod.client.dice;

/**
 * Поддерживаемые виды многогранных 3D-кубов.
 */
public enum DieType {
    D4(4),
    D6(6),
    D8(8),
    D10(10),
    D12(12),
    D20(20);

    private final int sides;

    DieType(int sides) {
        this.sides = sides;
    }

    public int getSides() {
        return sides;
    }

    public int clampValue(int value) {
        if (value < 1) return 1;
        if (value > sides) return sides;
        return value;
    }

    public static DieType fromSides(int sides) {
        if (sides <= 4) return D4;
        if (sides <= 6) return D6;
        if (sides <= 8) return D8;
        if (sides <= 10) return D10;
        if (sides <= 12) return D12;
        return D20;
    }
}

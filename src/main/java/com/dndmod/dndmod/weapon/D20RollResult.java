package com.dndmod.dndmod.weapon;

public class D20RollResult {
    private final int finalRoll;
    private final boolean isCritSuccess;
    private final boolean isCritFailure;
    
    private final RollType type;
    private final int roll1;
    private final int roll2;
    private final boolean wasLuckyRerolled;
    private final int luckyRoll1;
    private final int luckyRoll2;
    private final int auraBonus;
    private final int inspirationBonus;
    private final int blessBonus;
    private final int customBonus;

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, 0, 0, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2, int auraBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, 0, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2, int auraBonus, int inspirationBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, inspirationBonus, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2, int auraBonus, int inspirationBonus, int blessBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, inspirationBonus, blessBonus, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2,
                         int auraBonus, int inspirationBonus, int blessBonus, int customBonus) {
        this.finalRoll = finalRoll;
        this.isCritSuccess = isCritSuccess;
        this.isCritFailure = isCritFailure;
        this.type = type;
        this.roll1 = roll1;
        this.roll2 = roll2;
        this.wasLuckyRerolled = wasLuckyRerolled;
        this.luckyRoll1 = luckyRoll1;
        this.luckyRoll2 = luckyRoll2;
        this.auraBonus = auraBonus;
        this.inspirationBonus = inspirationBonus;
        this.blessBonus = blessBonus;
        this.customBonus = customBonus;
    }

    public boolean checkImprovedCritical() {
        return checkImprovedCritical(1);
    }

    public boolean checkImprovedCritical(int totalReduction) {
        int threshold = 20 - totalReduction;
        int checkR1 = wasLuckyRerolled ? luckyRoll1 : roll1;
        int checkR2 = wasLuckyRerolled ? luckyRoll2 : roll2;
        if (type == RollType.ADVANTAGE) {
            return (checkR1 >= threshold || checkR2 >= threshold);
        } else if (type == RollType.DISADVANTAGE) {
            return (checkR1 >= threshold && checkR2 >= threshold);
        } else {
            return (checkR1 >= threshold);
        }
    }

    public D20RollResult withCritSuccess(boolean crit) {
        return new D20RollResult(finalRoll, crit, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, inspirationBonus, blessBonus, customBonus);
    }

    public D20RollResult withPortentRoll(int portentRoll) {
        return new D20RollResult(portentRoll, portentRoll == 20, portentRoll == 1, type, portentRoll, 0, false, 0, 0, auraBonus, inspirationBonus, blessBonus, customBonus);
    }

    public int getRawD20Roll() { return finalRoll; }
    public int getFinalRoll() { return finalRoll + auraBonus + inspirationBonus + blessBonus + customBonus; }
    public boolean isCritSuccess() { return isCritSuccess; }
    public boolean isCritFailure() { return isCritFailure; }
    public RollType getType() { return type; }
    public int getRoll1() { return roll1; }
    public int getRoll2() { return roll2; }
    public boolean wasLuckyRerolled() { return wasLuckyRerolled; }
    public int getLuckyRoll1() { return luckyRoll1; }
    public int getLuckyRoll2() { return luckyRoll2; }
    public int getAuraBonus() { return auraBonus; }
    public int getInspirationBonus() { return inspirationBonus; }
    public int getBlessBonus() { return blessBonus; }
    public int getCustomBonus() { return customBonus; }

    public String getFormattedRolls() {
        String baseStr;
        if (type == RollType.NORMAL) {
            baseStr = wasLuckyRerolled ? roll1 + " (Lucky: " + finalRoll + ")" : String.valueOf(finalRoll);
        } else {
            String orig = roll1 + ", " + roll2 + " -> Using " + determineIntermediate();
            if (wasLuckyRerolled) {
                baseStr = orig + " (Lucky Re-roll with " + type + ": " + luckyRoll1 + ", " + luckyRoll2 + " -> Using " + finalRoll + ")";
            } else {
                baseStr = orig;
            }
        }
        if (auraBonus > 0) {
            baseStr = baseStr + " + " + auraBonus + " (Аура защиты)";
        }
        if (inspirationBonus > 0) {
            baseStr = baseStr + " + " + inspirationBonus + " (Вдохновение барда)";
        }
        if (blessBonus > 0) {
            baseStr = baseStr + " + " + blessBonus + " (Благословение)";
        }
        if (customBonus > 0) {
            baseStr = baseStr + " + " + customBonus + " (Модификатор)";
        } else if (customBonus < 0) {
            baseStr = baseStr + " - " + Math.abs(customBonus) + " (Штраф)";
        }
        return baseStr;
    }

    private int determineIntermediate() {
        return (type == RollType.ADVANTAGE) ? Math.max(roll1, roll2) : Math.min(roll1, roll2);
    }
}

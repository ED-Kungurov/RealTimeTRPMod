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
    private final int inspirationDieSize;
    private final int darkLuckBonus;

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, 0, 0, 0, 0, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2, int auraBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, 0, 0, 0, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2, int auraBonus, int inspirationBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, inspirationBonus, 0, 0, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2, int auraBonus, int inspirationBonus, int blessBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2, auraBonus, inspirationBonus, blessBonus, 0, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2,
                         int auraBonus, int inspirationBonus, int blessBonus, int customBonus) {
        this(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2,
                auraBonus, inspirationBonus, blessBonus, customBonus, 0, 0);
    }

    public D20RollResult(int finalRoll, boolean isCritSuccess, boolean isCritFailure,
                         RollType type, int roll1, int roll2,
                         boolean wasLuckyRerolled, int luckyRoll1, int luckyRoll2,
                         int auraBonus, int inspirationBonus, int blessBonus, int customBonus,
                         int inspirationDieSize, int darkLuckBonus) {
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
        this.inspirationDieSize = inspirationDieSize;
        this.darkLuckBonus = darkLuckBonus;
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
        return new D20RollResult(finalRoll, crit, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2,
                auraBonus, inspirationBonus, blessBonus, customBonus, inspirationDieSize, darkLuckBonus);
    }

    public D20RollResult withPortentRoll(int portentRoll) {
        return new D20RollResult(portentRoll, portentRoll == 20, portentRoll == 1, type, portentRoll, 0, false, 0, 0,
                auraBonus, inspirationBonus, blessBonus, customBonus, inspirationDieSize, darkLuckBonus);
    }

    /**
     * ФИКС БАГА: Бонус «Удачи Темнейшего» (1d10) раньше напрямую прибавлялся к полю finalRoll,
     * из-за чего «сырой» бросок d20 выходил за пределы 1..20 и ломал визуальное отображение кубов.
     */
    public D20RollResult withDarkLuckBonus(int bonus) {
        return new D20RollResult(finalRoll, isCritSuccess, isCritFailure, type, roll1, roll2, wasLuckyRerolled, luckyRoll1, luckyRoll2,
                auraBonus, inspirationBonus, blessBonus, customBonus, inspirationDieSize, this.darkLuckBonus + bonus);
    }

    public int getRawD20Roll() { return finalRoll; }
    public int getFinalRoll() { return finalRoll + auraBonus + inspirationBonus + blessBonus + customBonus + darkLuckBonus; }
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
    public int getInspirationDieSize() { return inspirationDieSize; }
    public int getDarkLuckBonus() { return darkLuckBonus; }

    /**
     * Собирает список 3D-кубов для показа на клиенте: основной d20, отброшенный d20
     * при преимуществе/помехе и дополнительные кубы (Благословение d4, Вдохновение барда, Удача Темнейшего d10).
     */
    public java.util.List<DiceRollVisual.DieEntry> toVisualDice() {
        java.util.List<DiceRollVisual.DieEntry> dice = new java.util.ArrayList<>(4);
        int rawMain = Math.max(1, Math.min(20, finalRoll));
        dice.add(new DiceRollVisual.DieEntry(20, rawMain, DiceRollVisual.ROLE_PRIMARY));
        if (type != RollType.NORMAL) {
            int r1 = wasLuckyRerolled ? luckyRoll1 : roll1;
            int r2 = wasLuckyRerolled ? luckyRoll2 : roll2;
            if (r1 > 0 && r2 > 0) {
                int other = (finalRoll == r1) ? r2 : r1;
                dice.add(new DiceRollVisual.DieEntry(20, Math.max(1, Math.min(20, other)), DiceRollVisual.ROLE_DISCARDED));
            }
        }
        if (blessBonus > 0) {
            dice.add(new DiceRollVisual.DieEntry(4, Math.max(1, Math.min(4, blessBonus)), DiceRollVisual.ROLE_BONUS));
        }
        if (inspirationBonus > 0) {
            int dieSides = inspirationDieSize > 0 ? inspirationDieSize : 6;
            dice.add(new DiceRollVisual.DieEntry(dieSides, Math.max(1, Math.min(dieSides, inspirationBonus)), DiceRollVisual.ROLE_BONUS));
        }
        if (darkLuckBonus > 0) {
            dice.add(new DiceRollVisual.DieEntry(10, Math.max(1, Math.min(10, darkLuckBonus)), DiceRollVisual.ROLE_BONUS));
        }
        return dice;
    }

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
        if (darkLuckBonus > 0) {
            baseStr = baseStr + " + " + darkLuckBonus + " (Удача Темнейшего 1d10)";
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

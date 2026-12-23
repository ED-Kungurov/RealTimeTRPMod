package com.dndmod.dndmod.weapon;

public class DamageFormula {
    private final int diceCount;
    private final int diceSides;
    private final int modifier;
    private final String rawFormula;

    public DamageFormula(int diceCount, int diceSides, int modifier) {
        this.diceCount = diceCount;
        this.diceSides = diceSides;
        this.modifier = modifier;
        
        StringBuilder sb = new StringBuilder();
        sb.append(diceCount).append("d").append(diceSides);
        if (modifier > 0) {
            sb.append(" + ").append(modifier);
        } else if (modifier < 0) {
            sb.append(" - ").append(Math.abs(modifier));
        }
        this.rawFormula = sb.toString();
    }

    public static DamageFormula parse(String formula) {
        if (formula == null || formula.trim().isEmpty()) {
            return new DamageFormula(1, 6, 0); // Default to d6
        }
        String clean = formula.replaceAll("\\s+", "");
        int diceCount = 1;
        int diceSides = 6;
        int modifier = 0;

        try {
            int signIdx = -1;
            boolean isPlus = true;
            if (clean.contains("+")) {
                signIdx = clean.indexOf('+');
                isPlus = true;
            } else if (clean.contains("-")) {
                signIdx = clean.indexOf('-');
                isPlus = false;
            }

            String dicePart = clean;
            if (signIdx != -1) {
                dicePart = clean.substring(0, signIdx);
                String modPart = clean.substring(signIdx + 1);
                int modVal = Integer.parseInt(modPart);
                modifier = isPlus ? modVal : -modVal;
            }

            String[] dSplit = dicePart.split("d");
            if (dSplit.length == 2) {
                if (!dSplit[0].isEmpty()) {
                    diceCount = Integer.parseInt(dSplit[0]);
                } else {
                    diceCount = 1;
                }
                diceSides = Integer.parseInt(dSplit[1]);
            } else if (dSplit.length == 1 && dicePart.startsWith("d")) {
                diceCount = 1;
                diceSides = Integer.parseInt(dSplit[0].substring(1));
            } else if (dSplit.length == 1) {
                diceCount = 1;
                diceSides = Integer.parseInt(dSplit[0]);
            }
        } catch (Exception e) {
            diceCount = 1;
            diceSides = 6;
            modifier = 0;
        }

        return new DamageFormula(diceCount, diceSides, modifier);
    }

    public int getDiceCount() { return diceCount; }
    public int getDiceSides() { return diceSides; }
    public int getModifier() { return modifier; }
    public String getRawFormula() { return rawFormula; }

    public int roll(java.util.Random random) {
        int total = 0;
        for (int i = 0; i < diceCount; i++) {
            total += random.nextInt(diceSides) + 1;
        }
        return total + modifier;
    }

    @Override
    public String toString() {
        return rawFormula;
    }
}

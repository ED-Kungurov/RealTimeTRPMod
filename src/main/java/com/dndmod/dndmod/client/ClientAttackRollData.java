package com.dndmod.dndmod.client;

public class ClientAttackRollData {
    public static int leftValue = -1;
    public static int rightValue = -1;
    public static boolean hit = false;
    public static int remainingTicks = 0;

    public static void setAttackRoll(int left, int right, boolean hitVal) {
        leftValue = left;
        rightValue = right;
        hit = hitVal;
        remainingTicks = 100; // 5 seconds (100 ticks)
    }

    public static void tick() {
        if (remainingTicks > 0) {
            remainingTicks--;
        }
    }

    public static void reset() {
        leftValue = -1;
        rightValue = -1;
        hit = false;
        remainingTicks = 0;
    }
}

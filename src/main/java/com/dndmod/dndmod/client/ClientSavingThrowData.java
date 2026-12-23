package com.dndmod.dndmod.client;

public class ClientSavingThrowData {
    public static int leftValue = -1;
    public static int rightValue = -1;
    public static boolean success = false;
    public static int remainingTicks = 0;

    public static void setSavingThrow(int left, int right, boolean successVal) {
        leftValue = left;
        rightValue = right;
        success = successVal;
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
        success = false;
        remainingTicks = 0;
    }
}

package com.dndmod.dndmod.client;

public class ClientDeathSaveData {
    public static boolean active = false;
    public static int[] rolls = new int[0];
    public static int successes = 0;
    public static int failures = 0;
    
    // Tracks elapsed ticks for each of the 5 possible saving throw roll animations
    public static final int[] animationTicks = new int[5];
    public static int lastSentRollCount = 0;

    static {
        java.util.Arrays.fill(animationTicks, 9999);
    }

    public static void reset() {
        active = false;
        rolls = new int[0];
        successes = 0;
        failures = 0;
        java.util.Arrays.fill(animationTicks, 9999);
        lastSentRollCount = 0;
    }
}

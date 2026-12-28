package com.dndmod.dndmod.client;

import net.minecraft.core.BlockPos;

public class ClientLockpickData {
    public static boolean active = false;
    public static int roll = 0;
    public static int modifier = 0;
    public static int dc = 0;
    public static boolean success = false;
    public static BlockPos chestPos = null;
    public static int chestEntityId = -1;
    public static int animationTicks = 9999;
    public static boolean isTaming = false;
    public static boolean isDoor = false;

    public static void reset() {
        active = false;
        roll = 0;
        modifier = 0;
        dc = 0;
        success = false;
        chestPos = null;
        chestEntityId = -1;
        animationTicks = 9999;
        isTaming = false;
        isDoor = false;
    }
}

package com.dndmod.dndmod.client;

import net.minecraft.world.item.ItemStack;

public class ClientFortuneData {
    public static boolean active = false;
    public static ItemStack resourceItem = ItemStack.EMPTY;
    public static int baseDropCount = 0;
    public static int roll = 0;
    public static int modifier = 0;
    public static int dc = 14;
    public static boolean success = false;
    public static int animationTicks = 9999;
    public static String skillName = "Выживание";
    public static int successCount = 0;
    public static int fortuneLevel = 1;

    public static void reset() {
        active = false;
        resourceItem = ItemStack.EMPTY;
        baseDropCount = 0;
        roll = 0;
        modifier = 0;
        dc = 14;
        success = false;
        animationTicks = 9999;
        skillName = "Выживание";
        successCount = 0;
        fortuneLevel = 1;
    }
}

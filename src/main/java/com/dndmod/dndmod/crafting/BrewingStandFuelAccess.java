package com.dndmod.dndmod.crafting;

/**
 * Мост к приватному полю {@code fuel} в {@code BrewingStandBlockEntity}.
 */
public interface BrewingStandFuelAccess {
    int dnd$getFuel();
    void dnd$setFuel(int fuel);
}

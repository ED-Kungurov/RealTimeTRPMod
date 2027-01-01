package com.dndmod.dndmod.item;

import net.minecraft.sounds.SoundEvents;

/**
 * 3D-лира барда: светлое арпеджио (Note Block Harp), полупрозрачные струны
 * и полная поддержка фокусировки и анимаций барда от 1-го и 3-го лица.
 */
public class LyreItem extends LuteItem {

    private static final float[] LYRE_PITCHES = {
            1.0F, 1.1225F, 1.2599F, 1.4983F,
            1.6818F, 1.4983F, 1.2599F, 1.1225F
    };

    public LyreItem(Properties properties) {
        super(
                properties,
                InstrumentKind.LYRE,
                SoundEvents.NOTE_BLOCK_HARP.value(),
                LYRE_PITCHES,
                "tooltip.dndmod.lyre.desc",
                "tooltip.dndmod.lyre.focus"
        );
    }
}

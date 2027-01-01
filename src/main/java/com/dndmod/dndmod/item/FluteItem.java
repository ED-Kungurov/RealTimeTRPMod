package com.dndmod.dndmod.item;

import net.minecraft.sounds.SoundEvents;

/**
 * 3D-флейта барда: певучая мелодия (Note Block Flute), поперечный двуручный хват
 * и полная поддержка фокусировки и анимаций барда от 1-го и 3-го лица.
 */
public class FluteItem extends LuteItem {

    private static final float[] FLUTE_PITCHES = {
            1.0F, 1.1225F, 1.3348F, 1.4983F,
            1.3348F, 1.1225F, 1.0F, 0.8909F
    };

    public FluteItem(Properties properties) {
        super(
                properties,
                InstrumentKind.FLUTE,
                SoundEvents.NOTE_BLOCK_FLUTE.value(),
                FLUTE_PITCHES,
                "tooltip.dndmod.flute.desc",
                "tooltip.dndmod.flute.focus"
        );
    }
}

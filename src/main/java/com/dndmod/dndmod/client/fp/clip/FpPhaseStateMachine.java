package com.dndmod.dndmod.client.fp.clip;

import com.dndmod.dndmod.client.fp.data.FpClipLoader;
import net.minecraft.client.player.LocalPlayer;

/**
 * Трёхфазный конечный автомат длительных действий Punchy! v2:
 * IDLE -> START -> LOOP -> END -> IDLE, плюс одиночный ACTION (например, lute_swing).
 * Все переходы используют startFromCurrent для исключения рывков на стыках.
 */
public final class FpPhaseStateMachine {
    public enum Phase {
        IDLE,
        START,
        LOOP,
        END,
        ACTION
    }

    private final FpRigClipPlayer player = new FpRigClipPlayer();
    private Phase phase = Phase.IDLE;

    public Phase getPhase() {
        return phase;
    }

    public boolean isActive() {
        return phase != Phase.IDLE && player.isActive();
    }

    public void updateSustained(
            boolean holding,
            String startId,
            String loopId,
            String endId,
            float sideSign,
            float dt,
            LocalPlayer localPlayer) {
        switch (phase) {
            case IDLE -> {
                if (holding) {
                    playClip(startId, Phase.START, sideSign, localPlayer);
                }
            }
            case START -> {
                if (!holding) {
                    playClip(endId, Phase.END, sideSign, localPlayer);
                } else {
                    player.update(dt, localPlayer);
                    if (player.isFinished()) {
                        playClip(loopId, Phase.LOOP, sideSign, localPlayer);
                    }
                }
            }
            case LOOP -> {
                if (!holding) {
                    playClip(endId, Phase.END, sideSign, localPlayer);
                } else {
                    player.update(dt, localPlayer);
                }
            }
            case END -> {
                if (holding) {
                    playClip(startId, Phase.START, sideSign, localPlayer);
                } else {
                    player.update(dt, localPlayer);
                    if (player.isFinished()) {
                        phase = Phase.IDLE;
                        player.clearActive();
                    }
                }
            }
            case ACTION -> {
                if (holding) {
                    playClip(startId, Phase.START, sideSign, localPlayer);
                } else {
                    player.update(dt, localPlayer);
                    if (player.isFinished()) {
                        phase = Phase.IDLE;
                        player.clearActive();
                    }
                }
            }
        }
    }

    public void triggerAction(String clipId, float sideSign, LocalPlayer localPlayer) {
        playClip(clipId, Phase.ACTION, sideSign, localPlayer);
    }

    private void playClip(String clipId, Phase nextPhase, float sideSign, LocalPlayer localPlayer) {
        FpRigClip clip = FpClipLoader.INSTANCE.getClip(clipId);
        if (clip == null) {
            phase = Phase.IDLE;
            player.clearActive();
            return;
        }
        phase = nextPhase;
        player.play(clip, sideSign, localPlayer);
    }

    public void sampleInto(FpRigFrame out) {
        if (phase == Phase.IDLE || !player.isActive()) {
            out.setZero();
            return;
        }
        player.sampleInto(out);
    }

    public void reset() {
        phase = Phase.IDLE;
        player.reset();
    }
}

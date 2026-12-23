package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.custom.CustomSoundManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.PointerBuffer;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Клиентский OpenAL-плеер для пользовательских аудиофайлов (.ogg Vorbis / .wav PCM)
 * с выбором файла через системный Проводник и реальной PCM DSP-обработкой:
 * - muffle: 2-каскадный 1-полюсный low-pass фильтр (~12 дБ/окт),
 * - distortDrive: мягкий tanh-овердрайв,
 * - автоматический даунмикс стерео в моно для 3D-затухания в OpenAL.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientCustomSoundPlayer {

    private static final int MAX_DECODED_SAMPLES = 48_000 * 2 * 30; // ~30 сек стерео 48 кГц
    private static final int MAX_ACTIVE_SOURCES = 24;

    private record DecodedAudio(int contentHash, short[] samples, int channels, int sampleRate) {}
    private record ActiveSource(int sourceId, int tempBufferId) {}

    private static final class ShortList {
        private short[] data = new short[4096];
        private int size = 0;

        void add(short v) {
            if (size >= data.length) {
                if (data.length >= MAX_DECODED_SAMPLES) {
                    return;
                }
                int nextLen = Math.min(MAX_DECODED_SAMPLES, data.length * 2);
                data = Arrays.copyOf(data, nextLen);
            }
            data[size++] = v;
        }

        int size() {
            return size;
        }

        short[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }

    private static final Map<String, DecodedAudio> DECODED_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> CACHED_DRY_BUFFERS = new ConcurrentHashMap<>();
    private static final List<ActiveSource> ACTIVE_SOURCES = new ArrayList<>();
    private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

    private static long lastAlContext = 0L;
    private static int tickCounter = 0;

    private ClientCustomSoundPlayer() {}

    public static void openAudioFileDialogAsync(String title, Consumer<Path> onPicked, Runnable onCancelled) {
        if (!DIALOG_OPEN.compareAndSet(false, true)) {
            return;
        }
        Thread pickerThread = new Thread(() -> {
            String selected = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(2);
                filters.put(stack.UTF8("*.ogg"));
                filters.put(stack.UTF8("*.wav"));
                filters.flip();
                selected = TinyFileDialogs.tinyfd_openFileDialog(
                        title != null ? title : "Select Audio File",
                        "",
                        filters,
                        "Audio Files (*.ogg, *.wav)",
                        false
                );
            } catch (Throwable t) {
                DnDMod.LOGGER.error("Failed to open OS audio file picker dialog", t);
            } finally {
                DIALOG_OPEN.set(false);
            }

            final String result = selected;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.execute(() -> {
                    if (result != null && !result.isBlank()) {
                        onPicked.accept(Path.of(result));
                    } else if (onCancelled != null) {
                        onCancelled.run();
                    }
                });
            }
        }, "dndmod-audio-picker");
        pickerThread.setDaemon(true);
        pickerThread.start();
    }

    public static void playUi(String soundId, float volume, float pitch, float muffle, int distortDrive) {
        play(soundId, 0.0, 0.0, 0.0, volume, pitch, true, muffle, distortDrive);
    }

    public static synchronized void play(String soundId, double x, double y, double z,
                                         float volume, float pitch, boolean relative,
                                         float muffle, int distortDrive) {
        long ctx = ensureContextValid();
        if (ctx == 0L) {
            return;
        }
        cleanupStoppedSources();

        CustomSoundManager.SoundEntry entry = CustomSoundManager.getSound(soundId);
        if (entry == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        float masterVol = mc != null && mc.options != null
                ? mc.options.getSoundSourceVolume(SoundSource.MASTER) * mc.options.getSoundSourceVolume(SoundSource.PLAYERS)
                : 1.0f;
        float effectiveGain = Math.max(0.0f, Math.min(2.0f, volume * masterVol));
        if (effectiveGain <= 0.001f) {
            return;
        }

        DecodedAudio audio = getOrDecode(entry);
        if (audio == null || audio.samples.length == 0) {
            return;
        }

        // OpenAL затухает в 3D только для моно-буферов, поэтому для мира стерео сводим в моно.
        boolean forceMono = !relative && audio.channels == 2;
        int outChannels = forceMono ? 1 : audio.channels;
        int alFormat = outChannels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
        boolean hasDsp = muffle > 0.001f || distortDrive > 0;

        int bufferId;
        int tempBufferId = 0;

        if (!hasDsp) {
            String bufKey = entry.id() + (outChannels == 1 ? ":m" : ":s");
            Integer cached = CACHED_DRY_BUFFERS.get(bufKey);
            if (cached != null && cached != 0) {
                bufferId = cached;
            } else {
                short[] pcm = forceMono ? downmixToMono(audio.samples) : audio.samples;
                bufferId = AL10.alGenBuffers();
                AL10.alBufferData(bufferId, alFormat, pcm, audio.sampleRate);
                CACHED_DRY_BUFFERS.put(bufKey, bufferId);
            }
        } else {
            short[] pcm = forceMono ? downmixToMono(audio.samples) : audio.samples.clone();
            applyDspInPlace(pcm, outChannels, audio.sampleRate, muffle, distortDrive);
            tempBufferId = AL10.alGenBuffers();
            AL10.alBufferData(tempBufferId, alFormat, pcm, audio.sampleRate);
            bufferId = tempBufferId;
        }

        while (ACTIVE_SOURCES.size() >= MAX_ACTIVE_SOURCES) {
            ActiveSource oldest = ACTIVE_SOURCES.remove(0);
            deleteActiveSource(oldest);
        }

        int src = AL10.alGenSources();
        AL10.alSourcei(src, AL10.AL_BUFFER, bufferId);
        AL10.alSourcef(src, AL10.AL_GAIN, effectiveGain);
        AL10.alSourcef(src, AL10.AL_PITCH, Math.max(0.25f, Math.min(2.0f, pitch)));
        if (relative) {
            AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(src, AL10.AL_POSITION, 0.0f, 0.0f, 0.0f);
        } else {
            AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_FALSE);
            AL10.alSource3f(src, AL10.AL_POSITION, (float) x, (float) y, (float) z);
            AL10.alSourcef(src, AL10.AL_ROLLOFF_FACTOR, 1.0f);
            AL10.alSourcef(src, AL10.AL_REFERENCE_DISTANCE, 4.0f);
            AL10.alSourcef(src, AL10.AL_MAX_DISTANCE, 48.0f);
        }
        AL10.alSourcePlay(src);
        ACTIVE_SOURCES.add(new ActiveSource(src, tempBufferId));
    }

    public static synchronized void invalidate(String bareId) {
        if (bareId == null || bareId.isEmpty()) return;
        DECODED_CACHE.remove(bareId);
        long ctx = ALC10.alcGetCurrentContext();
        boolean validCtx = ctx != 0L && ctx == lastAlContext;
        removeDryBuffer(bareId + ":m", validCtx);
        removeDryBuffer(bareId + ":s", validCtx);
    }

    public static synchronized void reset() {
        long ctx = ALC10.alcGetCurrentContext();
        boolean validCtx = ctx != 0L && ctx == lastAlContext;
        if (validCtx) {
            for (ActiveSource as : ACTIVE_SOURCES) {
                deleteActiveSource(as);
            }
            for (int buf : CACHED_DRY_BUFFERS.values()) {
                if (buf != 0) {
                    AL10.alDeleteBuffers(buf);
                }
            }
        }
        ACTIVE_SOURCES.clear();
        CACHED_DRY_BUFFERS.clear();
        DECODED_CACHE.clear();
        lastAlContext = ctx;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        tickCounter++;
        if (tickCounter >= 10) {
            tickCounter = 0;
            cleanupStoppedSources();
        }
    }

    private static synchronized void cleanupStoppedSources() {
        if (ACTIVE_SOURCES.isEmpty()) return;
        long ctx = ensureContextValid();
        if (ctx == 0L) return;
        Iterator<ActiveSource> it = ACTIVE_SOURCES.iterator();
        while (it.hasNext()) {
            ActiveSource as = it.next();
            if (AL10.alGetSourcei(as.sourceId, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) {
                deleteActiveSource(as);
                it.remove();
            }
        }
    }

    private static void deleteActiveSource(ActiveSource as) {
        AL10.alSourceStop(as.sourceId);
        AL10.alSourcei(as.sourceId, AL10.AL_BUFFER, 0);
        AL10.alDeleteSources(as.sourceId);
        if (as.tempBufferId != 0) {
            AL10.alDeleteBuffers(as.tempBufferId);
        }
    }

    private static void removeDryBuffer(String key, boolean validCtx) {
        Integer old = CACHED_DRY_BUFFERS.remove(key);
        if (old != null && old != 0 && validCtx) {
            AL10.alDeleteBuffers(old);
        }
    }

    /**
     * Защита от перезагрузки SoundEngine / смены аудиоустройства:
     * при смене OpenAL-контекста нельзя вызывать alDelete* на старых хендлах.
     */
    private static long ensureContextValid() {
        long ctx = ALC10.alcGetCurrentContext();
        if (ctx == 0L) {
            return 0L;
        }
        if (ctx != lastAlContext) {
            ACTIVE_SOURCES.clear();
            CACHED_DRY_BUFFERS.clear();
            lastAlContext = ctx;
        }
        return ctx;
    }

    private static DecodedAudio getOrDecode(CustomSoundManager.SoundEntry entry) {
        DecodedAudio cached = DECODED_CACHE.get(entry.id());
        if (cached != null && cached.contentHash == entry.contentHash()) {
            return cached;
        }
        try {
            DecodedAudio decoded = "ogg".equals(entry.ext())
                    ? decodeOgg(entry)
                    : decodeWav(entry);
            if (decoded != null) {
                DECODED_CACHE.put(entry.id(), decoded);
            }
            return decoded;
        } catch (Exception e) {
            DnDMod.LOGGER.warn("Failed to decode custom sound '{}' (.{}): {}", entry.id(), entry.ext(), e.getMessage());
            return null;
        }
    }

    private static DecodedAudio decodeOgg(CustomSoundManager.SoundEntry entry) throws IOException {
        try (JOrbisAudioStream stream = new JOrbisAudioStream(new ByteArrayInputStream(entry.data()))) {
            AudioFormat fmt = stream.getFormat();
            int channels = fmt.getChannels();
            int sampleRate = Math.max(8000, Math.round(fmt.getSampleRate()));
            if (channels != 1 && channels != 2) {
                throw new IOException("Unsupported OGG channel count: " + channels);
            }
            ShortList out = new ShortList();
            boolean more = true;
            while (more && out.size() < MAX_DECODED_SAMPLES) {
                more = stream.readChunk(sample -> {
                    float clamped = Math.max(-1.0f, Math.min(1.0f, sample));
                    out.add((short) Math.round(clamped * 32767.0f));
                });
            }
            return new DecodedAudio(entry.contentHash(), out.toArray(), channels, sampleRate);
        }
    }

    private static DecodedAudio decodeWav(CustomSoundManager.SoundEntry entry) throws Exception {
        try (AudioInputStream raw = AudioSystem.getAudioInputStream(new BufferedInputStream(new ByteArrayInputStream(entry.data())))) {
            AudioFormat srcFmt = raw.getFormat();
            int channels = srcFmt.getChannels();
            int sampleRate = Math.max(8000, Math.round(srcFmt.getSampleRate()));
            if (channels != 1 && channels != 2) {
                throw new IOException("Unsupported WAV channel count: " + channels);
            }

            boolean alreadyPcm16Le = srcFmt.getEncoding() == AudioFormat.Encoding.PCM_SIGNED
                    && srcFmt.getSampleSizeInBits() == 16
                    && !srcFmt.isBigEndian();
            AudioFormat targetFmt = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    srcFmt.getSampleRate(),
                    16,
                    channels,
                    channels * 2,
                    srcFmt.getSampleRate(),
                    false
            );

            AudioInputStream pcmStream = raw;
            AudioInputStream converted = null;
            if (!alreadyPcm16Le) {
                if (!AudioSystem.isConversionSupported(targetFmt, srcFmt)) {
                    throw new IOException("Unsupported WAV format conversion from " + srcFmt);
                }
                converted = AudioSystem.getAudioInputStream(targetFmt, raw);
                pcmStream = converted;
            }

            try {
                ShortList out = new ShortList();
                byte[] buf = new byte[8192];
                boolean hasCarry = false;
                byte carry = 0;
                int read;
                while ((read = pcmStream.read(buf)) != -1 && out.size() < MAX_DECODED_SAMPLES) {
                    int idx = 0;
                    if (hasCarry && read > 0) {
                        int lo = carry & 0xFF;
                        int hi = buf[0];
                        out.add((short) ((hi << 8) | lo));
                        hasCarry = false;
                        idx = 1;
                    }
                    while (idx + 1 < read && out.size() < MAX_DECODED_SAMPLES) {
                        int lo = buf[idx] & 0xFF;
                        int hi = buf[idx + 1];
                        out.add((short) ((hi << 8) | lo));
                        idx += 2;
                    }
                    if (idx < read) {
                        carry = buf[idx];
                        hasCarry = true;
                    }
                }
                return new DecodedAudio(entry.contentHash(), out.toArray(), channels, sampleRate);
            } finally {
                if (converted != null) {
                    converted.close();
                }
            }
        }
    }

    private static short[] downmixToMono(short[] stereo) {
        int frames = stereo.length / 2;
        short[] mono = new short[frames];
        for (int i = 0; i < frames; i++) {
            mono[i] = (short) ((stereo[i * 2] + stereo[i * 2 + 1]) >> 1);
        }
        return mono;
    }

    private static void applyDspInPlace(short[] pcm, int channels, int sampleRate, float muffle, int distortDrive) {
        // 1. 2-каскадный low-pass фильтр (~12 дБ/окт) для реалистичного приглушения.
        if (muffle > 0.001f) {
            float m = Math.min(0.95f, muffle);
            double cutoffHz = 6000.0 * Math.pow(0.06, m);
            double dt = 1.0 / Math.max(8000, sampleRate);
            double rc = 1.0 / (2.0 * Math.PI * cutoffHz);
            float alpha = (float) Math.max(0.01, Math.min(1.0, dt / (rc + dt)));

            for (int ch = 0; ch < channels; ch++) {
                float y1 = 0.0f;
                float y2 = 0.0f;
                for (int i = ch; i < pcm.length; i += channels) {
                    float x = pcm[i];
                    y1 += alpha * (x - y1);
                    y2 += alpha * (y1 - y2);
                    pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(y2)));
                }
            }
        }

        // 2. Мягкий tanh-овердрайв (сатурация/дисторшн).
        if (distortDrive > 0) {
            float gain = 1.0f + Math.min(4, distortDrive) * 2.2f;
            for (int i = 0; i < pcm.length; i++) {
                double norm = (pcm[i] / 32767.0) * gain;
                double sat = Math.tanh(norm) * 0.85;
                pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(sat * 32767.0)));
            }
        }
    }
}

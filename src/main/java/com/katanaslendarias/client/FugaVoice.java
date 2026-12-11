package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Splits God Wand's "Fuga" chant around the aim: God Wand says "Fu..." and we cut its chant right before "ga";
 * the flame build-up keeps playing while you aim, and the "ga!" is played from the same recording when you release.
 * Uses God Wand's own sound file at runtime (nothing of it is copied into this mod).
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class FugaVoice {
    private static final ResourceLocation VOICE = KatanasLendarias.id("fuga_voice");
    private static final ResourceLocation GW_CHARGE = ResourceLocation.fromNamespaceAndPath("godwand", "fuga_charge");
    /** positions in God Wand's fuga_charge recording, in seconds */
    private static final float FU_END = 0.90F;
    private static final float GA_START = 0.92F;
    private static final float GA_END = 1.55F;
    private static final float CHARGE_END = 12.5F;
    private static final int CUT_TICKS = 18;

    private static int caster = -1;
    private static int ticks = -1;
    private static Segment ambience;

    private FugaVoice() {
    }

    private static void log(String s) {
        if (Boolean.getBoolean("katanaslendarias.autotest")) {
            KatanasLendarias.LOGGER.info("KLTEST fuga voice: {}", s);
        }
    }

    /** stage 0: the chant started; stage 1: the arrow was released */
    public static void cue(int stage, int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (stage == 0) {
            caster = entityId;
            ticks = 0;
            stopAmbience();
            log("start");
        } else {
            stopAmbience();
            if (ticks >= 0 && ticks < CUT_TICKS) {
                cut();
            }
            ticks = -1;
            play(GA_START, GA_END, entityId);
            log("ga");
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (ticks < 0) {
            return;
        }
        ticks++;
        if (ticks == CUT_TICKS) {
            cut();
            ambience = play(GA_END, CHARGE_END, caster);
            log("cut after Fu");
        }
        if (ticks > 20 * 30) {
            ticks = -1;
            stopAmbience();
        }
    }

    /** stops God Wand's chant before it reaches "ga" */
    private static void cut() {
        Minecraft.getInstance().getSoundManager().stop(GW_CHARGE, null);
    }

    private static void stopAmbience() {
        if (ambience != null) {
            Minecraft.getInstance().getSoundManager().stop(ambience);
            ambience = null;
        }
    }

    private static Segment play(float from, float to, int entityId) {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level.getEntity(entityId);
        boolean self = mc.player != null && mc.player.getId() == entityId;
        Segment s = new Segment(from, to, self ? null : e);
        mc.getSoundManager().play(s);
        return s;
    }

    /** plays a slice [from, to) of the recording */
    private static final class Segment extends AbstractSoundInstance {
        private final float from;
        private final float to;

        Segment(float from, float to, Entity at) {
            super(VOICE, SoundSource.PLAYERS, RandomSource.create());
            this.from = from;
            this.to = to;
            this.volume = 1.0F;
            this.pitch = 1.0F;
            if (at == null) {
                this.relative = true;
                this.attenuation = SoundInstance.Attenuation.NONE;
                this.x = 0;
                this.y = 0;
                this.z = 0;
            } else {
                this.attenuation = SoundInstance.Attenuation.LINEAR;
                this.x = at.getX();
                this.y = at.getEyeY();
                this.z = at.getZ();
            }
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return buffers.getStream(sound.getPath(), false).thenApply(inner -> new Slice(inner, this.from, this.to));
        }
    }

    /** an audio stream that skips to `from` and ends at `to` */
    private static final class Slice implements AudioStream {
        private final AudioStream inner;
        private final int skip;
        private int budget;
        private boolean started;

        Slice(AudioStream inner, float from, float to) {
            this.inner = inner;
            AudioFormat f = inner.getFormat();
            int frame = Math.max(1, f.getChannels() * f.getSampleSizeInBits() / 8);
            double bytesPerSecond = f.getSampleRate() * frame;
            this.skip = (int) (from * bytesPerSecond) / frame * frame;
            this.budget = (int) ((to - from) * bytesPerSecond) / frame * frame;
        }

        @Override
        public AudioFormat getFormat() {
            return this.inner.getFormat();
        }

        @Override
        public ByteBuffer read(int size) throws IOException {
            if (!this.started) {
                this.started = true;
                int skipped = 0;
                while (skipped < this.skip) {
                    ByteBuffer b = this.inner.read(Math.min(65536, this.skip - skipped));
                    if (b == null || !b.hasRemaining()) {
                        return ByteBuffer.allocateDirect(0);
                    }
                    int n = b.remaining();
                    if (skipped + n > this.skip) {
                        b.position(b.position() + (this.skip - skipped));
                        skipped = this.skip;
                        return this.limit(b);
                    }
                    skipped += n;
                }
            }
            if (this.budget <= 0) {
                return ByteBuffer.allocateDirect(0);
            }
            ByteBuffer b = this.inner.read(Math.min(size, this.budget));
            return b == null ? ByteBuffer.allocateDirect(0) : this.limit(b);
        }

        private ByteBuffer limit(ByteBuffer b) {
            if (b.remaining() > this.budget) {
                b.limit(b.position() + this.budget);
            }
            this.budget -= b.remaining();
            return b;
        }

        @Override
        public void close() throws IOException {
            this.inner.close();
        }
    }
}

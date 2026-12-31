package dev.enginestransmission.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** The sound of a running engine, borrowed from the mod that is there: Diesel Generators, else Petrochem. */
public final class EngineSound {
    private static final List<ResourceLocation> SOUNDS = List.of(
        ResourceLocation.fromNamespaceAndPath("createdieselgenerators", "engine_normal"), ResourceLocation.fromNamespaceAndPath("petrochem", "diesel")
    );

    private EngineSound() {
    }

    public static Object tick(Object handle, BlockPos pos, boolean running, float pitch, float volume) {
        Loop s = handle instanceof Loop e ? e : null;
        if (running) {
            if (s == null || s.ending || s.isStopped()) {
                s = new Loop(event(), pos);
                Minecraft.getInstance().getSoundManager().play(s);
            }

            s.wanted = 3;
            s.pitchGoal = pitch;
            s.volumeGoal = volume;
        } else if (s != null) {
            s.ending = true;
        }

        return s;
    }

    public static Object stop(Object handle) {
        if (handle instanceof Loop e) {
            e.ending = true;
        }

        return null;
    }

    private static SoundEvent event() {
        for (ResourceLocation id : SOUNDS) {
            SoundEvent e = BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(null);
            if (e != null) {
                return e;
            }
        }

        return SoundEvents.MINECART_RIDING;
    }

    /** Starts quietly, follows the engine and fades out when the engine stops or is gone. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private int wanted = 3;
        private boolean ending;
        private float pitchGoal = 0.5F;
        private float volumeGoal = 0.5F;

        private Loop(SoundEvent event, BlockPos pos) {
            super(event, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.05F;
            this.pitch = 0.5F;
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.5;
            this.z = pos.getZ() + 0.5;
        }

        @Override
        public void tick() {
            if (--this.wanted < 0) {
                this.ending = true;
            }

            if (this.ending) {
                this.volume -= 0.05F;
                this.pitch = Math.max(0.5F, this.pitch - 0.06F);
                if (this.volume <= 0.0F) {
                    this.stop();
                }
            } else {
                this.volume = Mth.lerp(0.3F, this.volume, this.volumeGoal);
                this.pitch = Mth.lerp(0.2F, this.pitch, this.pitchGoal);
            }
        }
    }
}

package dev.enginestransmission.client;

import com.jesz.createdieselgenerators.CDGSoundEvents;
import com.jesz.createdieselgenerators.content.diesel_engine.EngineSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class EngineSound {
    private EngineSound() {
    }

    public static Object tick(Object handle, BlockPos pos, boolean running, float pitch, float volume) {
        EngineSoundInstance s = handle instanceof EngineSoundInstance e ? e : null;
        if (running) {
            if (s == null || !s.active()) {
                s = new EngineSoundInstance(CDGSoundEvents.ENGINE_NORMAL.get(), SoundSource.NEUTRAL, Vec3.atCenterOf(pos), 0.2F);
                Minecraft.getInstance().getSoundManager().play(s);
            }

            s.keepAlive();
            s.setPitch(pitch);
            s.setVolume(volume);
        } else if (s != null) {
            s.fadeOut();
        }

        return s;
    }

    public static Object stop(Object handle) {
        if (handle instanceof EngineSoundInstance e) {
            e.fadeOut();
        }

        return null;
    }
}

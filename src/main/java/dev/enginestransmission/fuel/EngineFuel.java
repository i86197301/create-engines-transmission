package dev.enginestransmission.fuel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** What an engine with 4 cylinders gets from a fluid: its speed (96 = the full speed of the engine), its power in SU and how many mB it burns in a tick. */
public record EngineFuel(float speed, float strength, float burn) {
    public static final Codec<EngineFuel> CODEC = RecordCodecBuilder.create(
        i -> i.group(
                Codec.FLOAT.optionalFieldOf("speed", 96.0F).forGetter(EngineFuel::speed),
                Codec.FLOAT.fieldOf("strength").forGetter(EngineFuel::strength),
                Codec.FLOAT.optionalFieldOf("burn_rate", 0.05F).forGetter(EngineFuel::burn)
            )
            .apply(i, EngineFuel::new)
    );
}

package dev.enginestransmission.registry;

import com.mojang.serialization.Codec;
import dev.enginestransmission.trolley.TrolleyRopeItem;
import dev.enginestransmission.wire.CableWork;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.DataComponents;

public final class ETComponents {
    public static final DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "create_engines_transmission");
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> KEY_OUT = COMPONENTS.registerComponentType(
        "key_out", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TrolleyRopeItem.Start>> ROPE_START = COMPONENTS.registerComponentType(
        "rope_start", b -> b.persistent(TrolleyRopeItem.Start.CODEC).networkSynchronized(TrolleyRopeItem.Start.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CableWork>> CABLE_WORK = COMPONENTS.registerComponentType(
        "cable_work", b -> b.persistent(CableWork.CODEC).networkSynchronized(CableWork.STREAM_CODEC)
    );

    private ETComponents() {
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
    }
}

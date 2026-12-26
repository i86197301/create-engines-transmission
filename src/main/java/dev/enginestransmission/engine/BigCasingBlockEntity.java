package dev.enginestransmission.engine;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public class BigCasingBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    public BigCasingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    private EngineBlockEntity controller() {
        return this.level == null ? null : EngineBlock.controllerAt(this.level, this.worldPosition);
    }

    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        EngineBlockEntity c = this.controller();
        return c == null ? null : c.tank;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        EngineBlockEntity c = this.controller();
        return c != null && c.addToGoggleTooltip(tooltip, isPlayerSneaking);
    }
}

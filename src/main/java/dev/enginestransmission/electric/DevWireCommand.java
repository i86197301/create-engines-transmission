package dev.enginestransmission.electric;

import com.george_vi.electroenergetics.CEEWireTypes;
import com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.desk.DeskGeometry;
import dev.enginestransmission.desk.Placed;
import dev.enginestransmission.engine.EngineType;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.trolley.FittingBlockEntity;
import dev.enginestransmission.trolley.TrolleyBaseBlockEntity;
import dev.enginestransmission.trolley.TrolleyLimits;
import dev.enginestransmission.trolley.TrolleyPayload;
import dev.enginestransmission.trolley.TrolleyPole;
import dev.enginestransmission.util.Reach;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.io.Serializable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;

public final class DevWireCommand {
    private static final Map<DeskBlockEntity, long[]> HOLDS = new HashMap<>();
    private static final Map<Object, int[]> GAPS = new WeakHashMap<>();
    private static DevWireCommand.Run run;

    private static int trolleys(CommandSourceStack src) {
        StringBuilder sb = new StringBuilder("bases:");

        for (TrolleyBaseBlockEntity be : TrolleyBaseBlockEntity.all(src.getLevel())) {
            TrolleyLimits lim = TrolleyLimits.get();
            sb.append("\nBASE ")
                .append(be.getBlockPos().getX())
                .append(' ')
                .append(be.getBlockPos().getY())
                .append(' ')
                .append(be.getBlockPos().getZ())
                .append(String.format(" volts %.1f body %s", be.volts(), be.body() != null))
                .append(" dead ticks ")
                .append(Arrays.toString(GAPS.getOrDefault(be, new int[2])));

            for (TrolleyPole p : be.poles) {
                Vec3 tip = be.frame().world(p.point(p.yaw, p.pitch, p.length(lim)));
                sb.append(
                    String.format(
                        "\n  %s %s %s pitch %.1f yaw %.1f goal %.1f %.1f amps %.2f tip %.2f %.2f %.2f",
                        p.index == 0 ? "L" : "R",
                        be.isPlus(p.index) ? "+" : "-",
                        p.state,
                        p.pitch,
                        p.yaw,
                        p.goalPitch,
                        p.goalYaw,
                        p.amps(),
                        tip.x,
                        tip.y,
                        tip.z
                    )
                );
                if (p.sections() > 0) {
                    sb.append(" length ").append(p.length(lim)).append(" in sections");

                    for (int i = 0; i < p.sections(); i++) {
                        sb.append(" ").append(p.section(i));
                    }
                }

                if (p.rope != null) {
                    sb.append(
                        String.format(
                            " rope %.2f of %.2f (%.2f..%.2f)%s",
                            p.rope.length,
                            p.ropeSpan(lim),
                            p.shortest(lim),
                            p.longest(lim),
                            p.rope.inHand() ? " IN HAND" : ""
                        )
                    );
                }

                if (p.contact != null) {
                    sb.append(
                        String.format(" on %s t %.3f gap %.4f", p.contact.span().wire(), p.contact.t(), p.contact.span().at(p.contact.t()).distanceTo(tip))
                    );
                }
            }
        }

        for (FittingBlockEntity be : FittingBlockEntity.all(src.getLevel())) {
            sb.append("\nFITTING ").append(be.getBlockPos().toShortString()).append(' ').append(be.getBlockState()).append(" safe ").append(be.safeSpeed());
        }

        src.sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static TrolleyBaseBlockEntity base(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        if (level.getBlockEntity(BlockPosArgument.getBlockPos(c, "a")) instanceof TrolleyBaseBlockEntity be) {
            return be;
        } else {
            for (TrolleyBaseBlockEntity be : TrolleyBaseBlockEntity.all(level)) {
                if (be.body() != null) {
                    return be;
                }
            }

            return null;
        }
    }

    private static Player hand(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Vec3 eye = Vec3Argument.getVec3(c, "eye");
        Vec3 d = Vec3Argument.getVec3(c, "to").subtract(eye);
        FakePlayer fp = FakePlayerFactory.getMinecraft(c.getSource().getLevel());
        fp.setGameMode(GameType.SURVIVAL);
        fp.setPos(eye.x, eye.y - fp.getEyeHeight(), eye.z);
        fp.setYRot((float)Math.toDegrees(Math.atan2(-d.x, d.z)));
        fp.setYBodyRot(fp.getYRot());
        fp.setYHeadRot(fp.getYRot());
        fp.setXRot((float)(-Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)))));
        return fp;
    }

    private DevWireCommand() {
    }

    public static void tick(Post event) {
        for (ServerLevel l : event.getServer().getAllLevels()) {
            for (TrolleyBaseBlockEntity be : TrolleyBaseBlockEntity.all(l)) {
                if (be.bothOn()) {
                    int[] n = GAPS.computeIfAbsent(be, k -> new int[2]);
                    n[1]++;
                    if (Math.abs(be.volts()) < 1.0) {
                        n[0]++;
                    }
                }
            }
        }

        if (run != null && !run.over) {
            run.look();
            run.tick(event.getServer());
        }

        HOLDS.entrySet().removeIf(e -> {
            boolean over = e.getKey().isRemoved() || e.getKey().getLevel().getGameTime() > e.getValue()[1];
            e.getKey().hold(over ? 0 : (int)e.getValue()[0]);
            return over;
        });
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher()
            .register(
                Commands.literal("etwire")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("na", IntegerArgumentType.integer(0))
                                    .then(
                                        Commands.argument("b", BlockPosArgument.blockPos())
                                            .then(
                                                Commands.argument("nb", IntegerArgumentType.integer(0))
                                                    .executes(
                                                        c -> {
                                                            ServerLevel level = c.getSource().getLevel();
                                                            BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "a");
                                                            BlockPos b = BlockPosArgument.getLoadedBlockPos(c, "b");
                                                            InfrastructureSavedData sd = InfrastructureSavedData.load(level);
                                                            sd.connect(
                                                                new InWorldNode(IntegerArgumentType.getInteger(c, "na"), a),
                                                                new InWorldNode(IntegerArgumentType.getInteger(c, "nb"), b),
                                                                CEEWireTypes.COPPER.get()
                                                            );
                                                            c.getSource().sendSuccess(() -> Component.literal("wired"), false);
                                                            return 1;
                                                        }
                                                    )
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etcable")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("na", IntegerArgumentType.integer(0))
                                    .then(
                                        Commands.argument("b", BlockPosArgument.blockPos())
                                            .then(
                                                Commands.argument("nb", IntegerArgumentType.integer(0))
                                                    .executes(
                                                        c -> {
                                                            InfrastructureSavedData sd = InfrastructureSavedData.load(c.getSource().getLevel());
                                                            sd.connect(
                                                                new InWorldNode(
                                                                    IntegerArgumentType.getInteger(c, "na"), BlockPosArgument.getLoadedBlockPos(c, "a")
                                                                ),
                                                                new InWorldNode(
                                                                    IntegerArgumentType.getInteger(c, "nb"), BlockPosArgument.getLoadedBlockPos(c, "b")
                                                                ),
                                                                ThrottleCable.TYPE.get()
                                                            );
                                                            c.getSource().sendSuccess(() -> Component.literal("cable"), false);
                                                            return 1;
                                                        }
                                                    )
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etdesk")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .executes(c -> deskInfo(c.getSource(), deskAt(c)))
                            .then(Commands.argument("key", IntegerArgumentType.integer(0, 3)).executes(c -> {
                                BlockPos a = deskAt(c);
                                if (c.getSource().getLevel().getBlockEntity(a) instanceof DeskBlockEntity be) {
                                    be.setKey(DeskBlockEntity.KeyPos.values()[IntegerArgumentType.getInteger(c, "key")]);
                                }

                                return deskInfo(c.getSource(), a);
                            }))
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etplace")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("id", StringArgumentType.word())
                            .then(
                                Commands.argument("a", BlockPosArgument.blockPos())
                                    .then(
                                        Commands.argument("dir", StringArgumentType.word())
                                            .executes(
                                                c -> {
                                                    ServerLevel level = c.getSource().getLevel();
                                                    EngineType t = EngineType.byId(StringArgumentType.getString(c, "id"));
                                                    Direction dir = Direction.byName(StringArgumentType.getString(c, "dir"));
                                                    if (t != null && dir != null) {
                                                        ItemStack stack = new ItemStack(ETItems.ENGINES.get(t).get());
                                                        DirectionalPlaceContext ctx = new DirectionalPlaceContext(
                                                            level, BlockPosArgument.getLoadedBlockPos(c, "a"), dir.getOpposite(), stack, Direction.UP
                                                        );
                                                        InteractionResult r = ((BlockItem)stack.getItem()).place(ctx);
                                                        c.getSource().sendSuccess(() -> Component.literal("place " + r), false);
                                                        return 1;
                                                    } else {
                                                        return 0;
                                                    }
                                                }
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etclick")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("n", IntegerArgumentType.integer(0))
                                    .then(
                                        Commands.argument("item", ResourceLocationArgument.id())
                                            .executes(
                                                c -> {
                                                    ServerLevel level = c.getSource().getLevel();
                                                    BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "a");
                                                    int n = IntegerArgumentType.getInteger(c, "n");
                                                    BlockState state = level.getBlockState(a);
                                                    Vec3 at = null;
                                                    if (n < 100 && state.getBlock() instanceof ElectricalDeviceBlock<?> db) {
                                                        at = db.getNodePosition(level, a, state, n);
                                                    }

                                                    if (n >= 100 && level.getBlockEntity(a) instanceof DeskBlockEntity be) {
                                                        for (Placed p : be.items()) {
                                                            if (p.slot == n - 100) {
                                                                at = DeskGeometry.toWorld(
                                                                    p.kind.surface, p.u, 0.5, p.v, state.getValue(DeskBlock.FACING), BlockPos.ZERO
                                                                );
                                                            }
                                                        }
                                                    }

                                                    if (at == null) {
                                                        return 0;
                                                    }

                                                    Item item = BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(c, "item"));
                                                    FakePlayer fp = FakePlayerFactory.getMinecraft(level);
                                                    fp.setGameMode(GameType.SURVIVAL);
                                                    fp.setPos(a.getX() + 0.5, a.getY() + 1, a.getZ() + 0.5);
                                                    InteractionHand hand = InteractionHand.MAIN_HAND;
                                                    if (!fp.getItemInHand(hand).is(item)) {
                                                        fp.setItemInHand(hand, new ItemStack(item, item.getDefaultMaxStackSize()));
                                                    }

                                                    InteractionResult r = fp.gameMode
                                                        .useItemOn(
                                                            fp,
                                                            level,
                                                            fp.getItemInHand(hand),
                                                            hand,
                                                            new BlockHitResult(at.add(a.getX(), a.getY(), a.getZ()), Direction.UP, a, false)
                                                        );
                                                    c.getSource()
                                                        .sendSuccess(
                                                            () -> Component.literal("click " + r + ", hand " + fp.getItemInHand(hand).getComponentsPatch()),
                                                            false
                                                        );
                                                    return 1;
                                                }
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etaim")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("eye", Vec3Argument.vec3(false))
                            .then(
                                Commands.argument("to", Vec3Argument.vec3(false))
                                    .then(
                                        Commands.argument("item", ResourceLocationArgument.id())
                                            .then(Commands.literal("sneak").executes(c -> aim(c, true)))
                                            .executes(c -> aim(c, false))
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etput")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("u", IntegerArgumentType.integer())
                                    .then(
                                        Commands.argument("v", IntegerArgumentType.integer())
                                            .then(
                                                Commands.argument("item", ResourceLocationArgument.id())
                                                    .then(Commands.literal("sneak").executes(c -> put(c, true)))
                                                    .executes(c -> put(c, false))
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etpedals")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("bits", IntegerArgumentType.integer(0, 3))
                                    .then(Commands.argument("ticks", IntegerArgumentType.integer(1)).executes(c -> {
                                        BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "a");
                                        if (c.getSource().getLevel().getBlockEntity(a) instanceof DeskBlockEntity be) {
                                            int var5 = IntegerArgumentType.getInteger(c, "bits");
                                            int ticks = IntegerArgumentType.getInteger(c, "ticks");
                                            HOLDS.put(be, new long[]{var5, c.getSource().getLevel().getGameTime() + ticks});
                                            return 1;
                                        } else {
                                            return 0;
                                        }
                                    }))
                            )
                    )
            );
        event.getDispatcher().register(Commands.literal("etdesks").requires(s -> s.hasPermission(2)).executes(c -> {
            try {
                for (BlockPos p : desks(c.getSource().getLevel())) {
                    c.getSource().sendSuccess(() -> Component.literal("DESK " + p.getX() + " " + p.getY() + " " + p.getZ()), false);
                    deskInfo(c.getSource(), p);
                }

                return 1;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }));
        event.getDispatcher()
            .register(
                Commands.literal("etsteer")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.argument("a", BlockPosArgument.blockPos()).then(Commands.argument("deg", IntegerArgumentType.integer()).executes(c -> {
                        if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getLoadedBlockPos(c, "a")) instanceof DeskBlockEntity be) {
                            be.setSteer(IntegerArgumentType.getInteger(c, "deg"));
                            return 1;
                        } else {
                            return 0;
                        }
                    })))
            );
        event.getDispatcher()
            .register(
                Commands.literal("etcontrol")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("lever", IntegerArgumentType.integer())
                                    .then(Commands.argument("way", IntegerArgumentType.integer(0, 2)).executes(c -> {
                                        ServerLevel level = c.getSource().getLevel();
                                        BlockPos a = deskAt(c);
                                        if (level.getBlockEntity(a) instanceof DeskBlockEntity be) {
                                            be.reverser.set(level, a, FakePlayerFactory.getMinecraft(level), IntegerArgumentType.getInteger(c, "way") - 1);
                                            be.motorControl.setLever(IntegerArgumentType.getInteger(c, "lever"));
                                            return deskInfo(c.getSource(), a);
                                        } else {
                                            return 0;
                                        }
                                    }))
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etlabel")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("slot", IntegerArgumentType.integer(0))
                                    .then(Commands.argument("text", StringArgumentType.greedyString()).executes(c -> {
                                        if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getLoadedBlockPos(c, "a")) instanceof DeskBlockEntity be) {
                                            be.setLabel(be.bySlot(IntegerArgumentType.getInteger(c, "slot")), StringArgumentType.getString(c, "text"));
                                            return 1;
                                        } else {
                                            return 0;
                                        }
                                    }))
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("ettrolley")
                    .requires(s -> s.hasPermission(2))
                    .executes(c -> trolleys(c.getSource()))
                    .then(
                        Commands.literal("rope")
                            .then(
                                Commands.argument("a", BlockPosArgument.blockPos())
                                    .then(
                                        Commands.argument("pole", IntegerArgumentType.integer(0, 1))
                                            .then(
                                                Commands.argument("b", BlockPosArgument.blockPos())
                                                    .then(Commands.argument("nb", IntegerArgumentType.integer(0)).executes(c -> {
                                                        if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getBlockPos(c, "a")) instanceof TrolleyBaseBlockEntity be
                                                            )
                                                         {
                                                            int var6 = IntegerArgumentType.getInteger(c, "pole");
                                                            int n = IntegerArgumentType.getInteger(c, "nb");
                                                            String problem = be.ropeProblem(var6, BlockPosArgument.getBlockPos(c, "b"), n);
                                                            boolean ok = be.attachRope(var6, BlockPosArgument.getBlockPos(c, "b"), n);
                                                            c.getSource().sendSuccess(() -> Component.literal("rope " + ok + " " + problem), false);
                                                            return 1;
                                                        } else {
                                                            return 0;
                                                        }
                                                    }))
                                            )
                                    )
                            )
                    )
                    .then(
                        Commands.literal("reel")
                            .then(
                                Commands.argument("a", BlockPosArgument.blockPos())
                                    .then(
                                        Commands.argument("pole", IntegerArgumentType.integer(0, 1))
                                            .then(Commands.argument("way", IntegerArgumentType.integer()).executes(c -> {
                                                TrolleyBaseBlockEntity be = base(c);
                                                if (be == null) {
                                                    return 0;
                                                }

                                                be.reelFar(IntegerArgumentType.getInteger(c, "pole"), IntegerArgumentType.getInteger(c, "way") / 100.0);
                                                return 1;
                                            }))
                                    )
                            )
                    )
                    .then(
                        Commands.literal("hand")
                            .then(
                                Commands.argument("eye", Vec3Argument.vec3(false))
                                    .then(
                                        Commands.argument("to", Vec3Argument.vec3(false))
                                            .executes(c -> {
                                                hand(c);
                                                return 1;
                                            })
                                            .then(
                                                Commands.argument("a", BlockPosArgument.blockPos())
                                                    .then(
                                                        Commands.argument("pole", IntegerArgumentType.integer(0, 1))
                                                            .then(
                                                                Commands.argument("action", IntegerArgumentType.integer(0))
                                                                    .then(
                                                                        Commands.argument("value", IntegerArgumentType.integer())
                                                                            .then(
                                                                                Commands.argument("at", BlockPosArgument.blockPos())
                                                                                    .executes(
                                                                                        c -> {
                                                                                            TrolleyBaseBlockEntity be = base(c);
                                                                                            if (be == null) {
                                                                                                return 0;
                                                                                            }

                                                                                            new TrolleyPayload(
                                                                                                    be.getBlockPos(),
                                                                                                    IntegerArgumentType.getInteger(c, "pole"),
                                                                                                    IntegerArgumentType.getInteger(c, "action"),
                                                                                                    IntegerArgumentType.getInteger(c, "value"),
                                                                                                    BlockPosArgument.getBlockPos(c, "at")
                                                                                                )
                                                                                                .act(hand(c));
                                                                                            return 1;
                                                                                        }
                                                                                    )
                                                                            )
                                                                    )
                                                            )
                                                    )
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etrun")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.literal("log").executes(c -> {
                        c.getSource().sendSuccess(() -> Component.literal(run == null ? "none" : "over " + run.over + run.log), false);
                        return 1;
                    }))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .then(
                                Commands.argument("speed", IntegerArgumentType.integer(1))
                                    .then(
                                        Commands.argument("y", IntegerArgumentType.integer())
                                            .then(
                                                Commands.argument("yaw", IntegerArgumentType.integer())
                                                    .then(Commands.argument("points", StringArgumentType.greedyString()).executes(c -> {
                                                        TrolleyBaseBlockEntity be = base(c);
                                                        if (be == null) {
                                                            return 0;
                                                        }

                                                        DevWireCommand.Run r = new DevWireCommand.Run();
                                                        r.be = be;
                                                        r.speed = IntegerArgumentType.getInteger(c, "speed") / 10.0;
                                                        r.y = IntegerArgumentType.getInteger(c, "y") / 100.0;
                                                        r.yaw0 = IntegerArgumentType.getInteger(c, "yaw");

                                                        for (String p : StringArgumentType.getString(c, "points").split(" ")) {
                                                            r.points.add(Arrays.stream(p.split(",")).mapToDouble(Double::parseDouble).toArray());
                                                        }

                                                        run = r;
                                                        return 1;
                                                    }))
                                            )
                                    )
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etroute")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.argument("a", BlockPosArgument.blockPos()).then(Commands.argument("way", IntegerArgumentType.integer(-1, 1)).executes(c -> {
                        if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getBlockPos(c, "a")) instanceof DeskBlockEntity be) {
                            be.turnRoute(IntegerArgumentType.getInteger(c, "way"));
                            c.getSource().sendSuccess(() -> Component.literal("route " + be.route()), false);
                            return 1;
                        } else {
                            return 0;
                        }
                    })))
            );
        event.getDispatcher()
            .register(Commands.literal("etassemble").requires(s -> s.hasPermission(2)).then(Commands.argument("a", BlockPosArgument.blockPos()).executes(c -> {
                BlockEntity be = c.getSource().getLevel().getBlockEntity(BlockPosArgument.getBlockPos(c, "a"));
                if (be == null) {
                    return 0;
                }

                try {
                    be.getClass().getMethod("assembleOrDisassemble").invoke(be);
                    Object why = be.getClass().getMethod("getLastAssemblyException").invoke(be);
                    c.getSource().sendSuccess(() -> Component.literal("assembler: " + (why == null ? "ok" : ((Exception)why).getMessage())), false);
                } catch (ReflectiveOperationException e) {
                    c.getSource().sendFailure(Component.literal(e.toString()));
                }

                return 1;
            })));
        event.getDispatcher()
            .register(Commands.literal("etbreak").requires(s -> s.hasPermission(2)).then(Commands.argument("a", BlockPosArgument.blockPos()).executes(c -> {
                ServerLevel level = c.getSource().getLevel();
                FakePlayer fp = FakePlayerFactory.getMinecraft(level);
                fp.setGameMode(GameType.SURVIVAL);
                boolean ok = fp.gameMode.destroyBlock(BlockPosArgument.getLoadedBlockPos(c, "a"));
                c.getSource().sendSuccess(() -> Component.literal("break " + ok), false);
                return 1;
            })));
        event.getDispatcher()
            .register(
                Commands.literal("etwires")
                    .requires(s -> s.hasPermission(2))
                    .then(
                        Commands.argument("a", BlockPosArgument.blockPos())
                            .executes(
                                c -> {
                                    ServerLevel level = c.getSource().getLevel();
                                    InfrastructureSavedData sd = InfrastructureSavedData.load(level);
                                    StringBuilder sb = new StringBuilder();
                                    BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "a");

                                    for (InWorldNodeData data : sd.getNodesAt(a)) {
                                        InWorldNode n = data.node;
                                        sb.append("NODE ")
                                            .append(n.id())
                                            .append(
                                                String.format(" at %.2f %.2f %.2f", sd.getNodePosition(n).x, sd.getNodePosition(n).y, sd.getNodePosition(n).z)
                                            );

                                        for (InWorldNodeConnection con : sd.getConnections(n)) {
                                            InWorldNode o = con.node1().equals(n) ? con.node2() : con.node1();
                                            WireData d = sd.getConnectionData(con);
                                            double far = sd.getNodePosition(n).distanceTo(sd.getNodePosition(o));
                                            sb.append(
                                                String.format(
                                                    " -> %d@%s %.2f sag %.2f ohm %.4f",
                                                    o.id(),
                                                    o.sourcePos().toShortString().replace(",", ""),
                                                    far,
                                                    d.getSag(far),
                                                    d.getResistance()
                                                )
                                            );
                                        }

                                        sb.append('\n');
                                    }

                                    c.getSource().sendSuccess(() -> Component.literal(sb.isEmpty() ? "no contacts" : sb.toString()), false);
                                    return 1;
                                }
                            )
                    )
            );
        event.getDispatcher()
            .register(
                Commands.literal("etunwire")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.argument("a", BlockPosArgument.blockPos()).then(Commands.argument("na", IntegerArgumentType.integer(0)).executes(c -> {
                        ServerLevel level = c.getSource().getLevel();
                        InfrastructureSavedData sd = InfrastructureSavedData.load(level);
                        InWorldNode n = new InWorldNode(IntegerArgumentType.getInteger(c, "na"), BlockPosArgument.getLoadedBlockPos(c, "a"));
                        int k = 0;

                        for (InWorldNodeConnection con : sd.getConnections(n)) {
                            sd.removeConnectionNoDrops(con);
                            k++;
                        }

                        int cut = k;
                        c.getSource().sendSuccess(() -> Component.literal("cut " + cut), false);
                        return 1;
                    })))
            );
    }

    private static int aim(CommandContext<CommandSourceStack> c, boolean sneak) throws CommandSyntaxException {
        ServerLevel level = c.getSource().getLevel();
        Vec3 eye = Vec3Argument.getVec3(c, "eye");
        Vec3 to = Vec3Argument.getVec3(c, "to");
        FakePlayer fp = FakePlayerFactory.getMinecraft(level);
        fp.setGameMode(GameType.SURVIVAL);
        fp.setPos(eye.x, eye.y - fp.getEyeHeight(), eye.z);
        BlockPos in = BlockPos.containing(eye);
        BlockState st = level.getBlockState(in);
        String body = " free="
            + level.noCollision(fp, fp.getBoundingBox())
            + " eyeIn="
            + st.getBlock().builtInRegistryHolder().key().location().getPath()
            + " black="
            + (st.isViewBlocking(level, in) && st.getRenderShape() != RenderShape.INVISIBLE)
            + " suffocates="
            + fp.isInWall();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(to.subtract(eye).normalize().scale(4.5)), Block.OUTLINE, Fluid.NONE, fp));
        Item item = BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(c, "item"));
        ItemStack stack = new ItemStack(item);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        if (item instanceof WireSpoolItem && fp.getItemInHand(hand).is(item)) {
            stack = fp.getItemInHand(hand);
        } else if (item.getDefaultMaxStackSize() > 1) {
            stack.setCount(16);
        }

        fp.setItemInHand(hand, stack);
        fp.setShiftKeyDown(sneak);
        Serializable r = hit.getType() == Type.MISS ? "MISS" : fp.gameMode.useItemOn(fp, level, stack, hand, hit);
        fp.setShiftKeyDown(false);
        String after = " hand=" + fp.getItemInHand(hand) + fp.getItemInHand(hand).getComponentsPatch();
        c.getSource()
            .sendSuccess(() -> Component.literal("hit " + hit.getBlockPos().toShortString() + " " + hit.getDirection() + " -> " + r + after + body), false);
        return 1;
    }

    private static int put(CommandContext<CommandSourceStack> c, boolean sneak) throws CommandSyntaxException {
        ServerLevel level = c.getSource().getLevel();
        BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "a");
        Direction facing = level.getBlockState(a).getValue(DeskBlock.FACING);
        double u = IntegerArgumentType.getInteger(c, "u") / 100.0;
        double v = IntegerArgumentType.getInteger(c, "v") / 100.0;
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(c, "item")));
        DeskBlock.Instrument kind = DeskBlock.Instrument.of(stack);
        DeskGeometry.Surface on = kind == null ? DeskGeometry.Surface.PANEL : kind.surface;
        Vec3 eye = DeskGeometry.toWorld(on, 10.0, 26.0, 2.0, facing, a);
        Vec3 to = DeskGeometry.toWorld(on, u, 0.0, v, facing, a);
        FakePlayer fp = FakePlayerFactory.getMinecraft(level);
        fp.setGameMode(GameType.SURVIVAL);
        fp.setPos(eye.x, eye.y - fp.getEyeHeight(), eye.z);
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(to.subtract(eye).scale(1.5)), Block.OUTLINE, Fluid.NONE, fp));
        InteractionHand hand = InteractionHand.MAIN_HAND;
        fp.setItemInHand(hand, stack);
        fp.setShiftKeyDown(sneak);
        InteractionResult r = fp.gameMode.useItemOn(fp, level, stack, hand, hit);
        fp.setShiftKeyDown(false);
        StringBuilder sb = new StringBuilder(
            "put "
                + facing
                + " hit "
                + hit.getBlockPos().toShortString()
                + " off="
                + String.format("%.4f", hit.getLocation().distanceTo(to) * 16.0)
                + "px -> "
                + r
                + " hand="
                + fp.getItemInHand(hand)
                + fp.getItemInHand(hand).getComponentsPatch()
        );
        if (level.getBlockEntity(a) instanceof DeskBlockEntity be) {
            for (Placed p : be.items()) {
                sb.append(String.format("; %d %s %.3f %.3f", p.slot, p.kind.id(), p.u, p.v));
            }
        }

        c.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static List<BlockPos> desks(ServerLevel level) throws ReflectiveOperationException {
        Field f = Level.class.getDeclaredField("blockEntityTickers");
        f.setAccessible(true);
        List<BlockPos> out = new ArrayList<>();

        for (Object t : (List)f.get(level)) {
            BlockPos p = ((TickingBlockEntity)t).getPos();
            if (p != null && level.getBlockEntity(p) instanceof DeskBlockEntity) {
                out.add(p);
            }
        }

        return out;
    }

    private static BlockPos deskAt(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerLevel level = c.getSource().getLevel();
        if (BlockPosArgument.getBlockPos(c, "a").equals(BlockPos.ZERO)) {
            try {
                BlockPos best = null;
                ServerPlayer who = level.players().isEmpty() ? null : level.players().get(0);

                for (BlockPos p : desks(level)) {
                    if (SableCompanion.INSTANCE.getContaining(level, p) != null && (best == null || who != null && Reach.sqr(who, p) < Reach.sqr(who, best))) {
                        best = p;
                    }
                }

                if (best != null) {
                    return best;
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        return BlockPosArgument.getLoadedBlockPos(c, "a");
    }

    private static int deskInfo(CommandSourceStack src, BlockPos a) {
        if (!(src.getLevel().getBlockEntity(a) instanceof DeskBlockEntity be)) {
            return 0;
        } else {
            StringBuilder var8 = new StringBuilder(
                "key="
                    + be.key()
                    + " throttle="
                    + be.throttle()
                    + " engine="
                    + be.engineName()
                    + " rpm="
                    + be.rpm()
                    + " tacho="
                    + be.tachoPowered()
                    + " amps="
                    + String.format("%.2f", be.amps())
            );

            for (Placed p : be.items()) {
                var8.append(
                    String.format("\n [%d] %s %.3f %.3f %s %s", p.slot, p.kind.id(), p.u, p.v, p.kind.isSwitch() ? (p.closed() ? "ON" : "off") : "", p.label())
                );
            }

            var8.append(
                    String.format(
                        "\n steer %.1f gas %.0f brake %.0f -> throttle %.0f; wheels %d/%d",
                        be.steer(),
                        be.gas(),
                        be.brake(),
                        be.effectiveThrottle(),
                        be.steeredWheels(),
                        be.allWheels()
                    )
                )
                .append(be.wheelOrders());
            var8.append(
                String.format(
                    "\n controller %d reverser %s way %d -> %.0f %%, %.0f V, motors %d",
                    be.motorControl.lever(),
                    be.reverser.describe().getString(),
                    be.reverser.way(),
                    be.motorControl.demand(),
                    be.motorControl.volts(),
                    be.motorControl.motors()
                )
            );

            for (DeskBlock.Stud ct : be.studs()) {
                var8.append("\n ").append(ct.id()).append(" ").append(ct.label().getString()).append(" -> ");

                for (Component e : be.connections(ct.id())) {
                    var8.append(e.getString()).append("; ");
                }
            }

            src.sendSuccess(() -> Component.literal(var8.toString()), false);
            return 1;
        }
    }

    private static final class Run {
        TrolleyBaseBlockEntity be;
        double speed;
        double y;
        double done;
        double yaw0;
        double yaw = Double.NaN;
        List<double[]> points = new ArrayList<>();
        final String[] last = new String[2];
        final StringBuilder log = new StringBuilder();
        boolean over;

        void tick(MinecraftServer server) {
            double left = this.done;
            this.done += this.speed / 20.0;

            for (int i = 0; i + 1 < this.points.size(); i++) {
                double[] a = this.points.get(i);
                double[] b = this.points.get(i + 1);
                double n = Math.hypot(b[0] - a[0], b[1] - a[1]);
                if (!(left > n)) {
                    double to = Math.toDegrees(Math.atan2(a[0] - b[0], b[1] - a[1]));
                    double step = Double.isNaN(this.yaw) ? 0.0 : Mth.wrapDegrees(to - this.yaw);
                    this.yaw = Double.isNaN(this.yaw) ? to : this.yaw + Mth.clamp(step, -this.speed, this.speed);
                    server.getCommands()
                        .performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(),
                            String.format(
                                Locale.ROOT,
                                "sable teleport @e[limit=1] %.4f %.3f %.4f %.2f 0",
                                a[0] + (b[0] - a[0]) * left / n,
                                this.y,
                                a[1] + (b[1] - a[1]) * left / n,
                                this.yaw0 + this.yaw
                            )
                        );
                    return;
                }

                left -= n;
            }

            this.over = true;
        }

        void look() {
            for (TrolleyPole p : this.be.poles) {
                TrolleyPole.Contact k = p.contact;
                String s = p.state
                    + (
                        k == null
                            ? ""
                            : (
                                k.span().rail() == null
                                    ? " wire " + k.span().node(0).sourcePos().toShortString() + "|" + k.span().node(1).sourcePos().toShortString()
                                    : " RAIL "
                                        + k.span().rail().fitting().toShortString()
                                        + " "
                                        + k.span().wire().node1().id()
                                        + "-"
                                        + k.span().wire().node2().id()
                                        + (k.span().rail().dead(k.t()) ? " dead" : "")
                            )
                    )
                    + (p.node() == null ? " no node" : "");
                if (!s.equals(this.last[p.index])) {
                    this.last[p.index] = s;
                    this.log.append(String.format("%n%5.1f v %.1f %s %s | %.0f V", this.done, this.be.speed(), p.index == 0 ? "L" : "R", s, this.be.volts()));
                }
            }
        }
    }
}

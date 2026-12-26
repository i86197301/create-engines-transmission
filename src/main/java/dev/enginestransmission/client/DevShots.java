package dev.enginestransmission.client;

import com.george_vi.electroenergetics.foundation.CEEHoldInteractionHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

public final class DevShots {
    private static Deque<String> script;
    private static int wait = 60;
    private static int idle;

    private DevShots() {
    }

    public static void tick(Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) {
            mc.options.pauseOnLostFocus = false;

            try {
                if (script == null) {
                    script = new ArrayDeque<>(Files.readAllLines(Path.of(System.getProperty("et.shots"))));
                }

                while (--wait <= 0) {
                    String l = script.poll();
                    if (l == null) {
                        mc.stop();
                        return;
                    }

                    l = l.trim();
                    if (!l.isEmpty() && !l.startsWith("#")) {
                        String[] t = l.split(" ");
                        switch (t[0]) {
                            case "wait":
                                wait = Integer.parseInt(t[1]);
                                break;
                            case "shot":
                            case "hud":
                                if (mc.options.hideGui == t[0].equals("shot")) {
                                    Screenshot.grab(mc.gameDirectory, t[1] + ".png", mc.getMainRenderTarget(), c -> {});
                                    wait = 2;
                                } else {
                                    mc.options.hideGui = t[0].equals("shot");
                                    script.addFirst(l);
                                    wait = 4;
                                }
                                break;
                            case "desk":
                                DeskScreen.open(new BlockPos(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3])));
                                break;
                            case "close":
                                mc.setScreen(null);
                                break;
                            case "use":
                                mc.options.keyUse.setDown(t[1].equals("1"));
                                if (t[1].equals("1")) {
                                    KeyMapping.click(mc.options.keyUse.getKey());
                                }

                                wait = 1;
                                break;
                            case "mouse":
                                CEEHoldInteractionHandler.onPlayerMove(Double.parseDouble(t[1]), 0.0);
                                break;
                            case "left":
                                mc.options.keyLeft.setDown(t[1].equals("1"));
                                break;
                            case "right":
                                mc.options.keyRight.setDown(t[1].equals("1"));
                                break;
                            case "wheel":
                                double notches = Double.parseDouble(t[1]);
                                if (!TrolleyHands.wheel(notches)) {
                                    DeskHold.wheel(notches);
                                }
                                break;
                            case "look":
                                mc.player.setYRot(Float.parseFloat(t[1]));
                                mc.player.setYHeadRot(mc.player.getYRot());
                                mc.player.setXRot(Float.parseFloat(t[2]));
                                break;
                            case "me":
                                System.out
                                    .println(
                                        "shots me: "
                                            + String.valueOf(mc.player.position())
                                            + " eye "
                                            + String.valueOf(mc.player.getEyePosition())
                                            + " yaw "
                                            + mc.player.getYRot()
                                            + " pitch "
                                            + mc.player.getXRot()
                                            + " body "
                                            + mc.player.yBodyRot
                                            + " rides "
                                            + String.valueOf(mc.player.getVehicle())
                                            + " looks at "
                                            + (
                                                mc.hitResult instanceof BlockHitResult h
                                                    ? h.getBlockPos() + " " + mc.level.getBlockState(h.getBlockPos())
                                                    : mc.hitResult
                                            )
                                    );
                                break;
                            case "camera":
                                mc.options.setCameraType(CameraType.values()[Integer.parseInt(t[1])]);
                                break;
                            case "sneak":
                                mc.options.keyShift.setDown(t[1].equals("1"));
                                break;
                            case "forward":
                                mc.options.keyUp.setDown(t[1].equals("1"));
                                break;
                            case "back":
                                mc.options.keyDown.setDown(t[1].equals("1"));
                                break;
                            default:
                                IntegratedServer server = mc.getSingleplayerServer();
                                String cmd = l;
                                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd));
                                wait = 2;
                        }
                    }
                }
            } catch (Exception e) {
                throw new IllegalStateException("shots script", e);
            }
        } else {
            if (script == null && ++idle % 100 == 0) {
                System.out.println("shots: waiting on " + (mc.screen == null ? null : mc.screen.getClass().getName() + " " + mc.screen.getTitle().getString()));
                if (idle >= 500) {
                    mc.stop();
                }
            }
        }
    }
}

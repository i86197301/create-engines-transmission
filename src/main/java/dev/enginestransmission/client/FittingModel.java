package dev.enginestransmission.client;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.trolley.CurveBlock;
import dev.enginestransmission.trolley.Fitting;
import dev.enginestransmission.trolley.FittingBlock;
import dev.enginestransmission.trolley.FittingLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/**
 * The model of a fitting's block. As long as the fitting is not turned by some degrees, that is the one of its block state. For a turned one, and
 * for curves always, the whole fitting is turned as it lies, and every block gets the faces that come to it.
 */
public class FittingModel extends BakedModelWrapper<BakedModel> {
    private static final int CORNER = 8;
    private final FittingModel.Meshes meshes;

    private FittingModel(BakedModel was, FittingModel.Meshes meshes) {
        super(was);
        this.meshes = meshes;
    }

    static void wrap(ModifyBakingResult event) {
        FittingModel.Meshes meshes = new FittingModel.Meshes(Map.copyOf(event.getModels()), event.getTextureGetter());
        List<Block> blocks = new ArrayList<>(List.of(ETBlocks.fittings()));
        blocks.add(ETBlocks.LINE_PART.get());

        for (Block b : blocks) {
            for (BlockState s : b.getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s), (k, was) -> new FittingModel(was, meshes));
            }
        }
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        Fitting.Piece p = data.get(Fitting.PIECE);
        if (p == null) {
            return super.getQuads(state, side, random, data, type);
        } else {
            return side == null ? this.meshes.of(p) : List.of();
        }
    }

    private static final class Meshes {
        private final Map<ModelResourceLocation, BakedModel> models;
        private final Function<Material, TextureAtlasSprite> sprites;
        private final LoadingCache<Fitting, Map<FittingLayout.Cell, List<BakedQuad>>> made = CacheBuilder.newBuilder()
            .maximumSize(64L)
            .build(CacheLoader.from(this::make));

        Meshes(Map<ModelResourceLocation, BakedModel> models, Function<Material, TextureAtlasSprite> sprites) {
            this.models = models;
            this.sprites = sprites;
        }

        List<BakedQuad> of(Fitting.Piece p) {
            return this.made.getUnchecked(p.fitting()).getOrDefault(p.to(), List.of());
        }

        /** All faces of the fitting, sorted by the blocks they come to: so far to the east and the south of the first one. */
        private Map<FittingLayout.Cell, List<BakedQuad>> make(Fitting f) {
            List<FittingLayout.Cell> cells = f.places().stream().map(p -> new FittingLayout.Cell(p.getX(), p.getZ())).toList();
            Map<FittingLayout.Cell, List<BakedQuad>> out = new HashMap<>();

            for (BakedQuad q : f.block() instanceof CurveBlock ? this.curve(f) : this.parts(f)) {
                int[] v = q.getVertices().clone();
                double x = 0.0;
                double z = 0.0;

                for (int i = 0; i < 4; i++) {
                    Vec3 p = FittingLayout.turn(corner(v, i), f.angle());
                    x += p.x / 4.0;
                    z += p.z / 4.0;
                    set(v, i, p);
                }

                FittingLayout.Cell to = FittingLayout.nearest(cells, new Vec3(x, 0.0, z));

                for (int i = 0; i < 4; i++) {
                    set(v, i, corner(v, i).subtract(to.x(), 0.0, to.z()));
                }

                out.computeIfAbsent(to, k -> new ArrayList<>()).add(quad(v, q.getSprite()));
            }

            return out;
        }

        /** The faces of a fitting that has a model for each of its cells, as it lies when it looks to the north. */
        private List<BakedQuad> parts(Fitting f) {
            List<BakedQuad> out = new ArrayList<>();
            FittingBlock b = f.block();
            BlockState north = f.state().setValue(FittingBlock.FACING, Direction.NORTH);

            for (FittingLayout.Cell c : b.layout(north).cells) {
                BlockState s = new Fitting(BlockPos.ZERO, north, 0).in(c);
                BakedModel m = this.models.get(BlockModelShaper.stateToModelLocation(s));
                List<BakedQuad> all = new ArrayList<>(m.getQuads(s, null, RandomSource.create(42L), ModelData.EMPTY, null));

                for (Direction d : Direction.values()) {
                    all.addAll(m.getQuads(s, d, RandomSource.create(42L), ModelData.EMPTY, null));
                }

                for (BakedQuad q : all) {
                    int[] v = q.getVertices().clone();

                    for (int i = 0; i < 4; i++) {
                        set(v, i, corner(v, i).add(c.x(), 0.0, c.z()));
                    }

                    out.add(quad(v, q.getSprite()));
                }
            }

            return out;
        }

        private List<BakedQuad> curve(Fitting f) {
            List<BakedQuad> out = new ArrayList<>();
            FittingLayout l = f.block().layout(f.state());

            for (CurveMesh.Face face : CurveMesh.of(l.path(l.rails.get(0)), l.path(l.rails.get(1)))) {
                TextureAtlasSprite s = this.sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, EnginesTransmission.rl("block/overhead/" + face.look())));
                int[] v = new int[4 * CORNER];

                for (int i = 0; i < 4; i++) {
                    set(v, i, face.corners().get(i));
                    v[i * CORNER + 3] = -1;
                    v[i * CORNER + 4] = Float.floatToRawIntBits(s.getU(i == 1 || i == 2 ? (float)face.w() : 0.0F));
                    v[i * CORNER + 5] = Float.floatToRawIntBits(s.getV(i > 1 ? (float)face.h() : 0.0F));
                }

                out.add(quad(v, s));
            }

            return out;
        }

        private static Vec3 corner(int[] v, int i) {
            int at = i * CORNER;
            return new Vec3(Float.intBitsToFloat(v[at]), Float.intBitsToFloat(v[at + 1]), Float.intBitsToFloat(v[at + 2]));
        }

        private static void set(int[] v, int i, Vec3 p) {
            int at = i * CORNER;
            v[at] = Float.floatToRawIntBits((float)p.x);
            v[at + 1] = Float.floatToRawIntBits((float)p.y);
            v[at + 2] = Float.floatToRawIntBits((float)p.z);
        }

        /** A face with the light and the shade that go with the way it looks now. */
        private static BakedQuad quad(int[] v, TextureAtlasSprite sprite) {
            Vec3 a = corner(v, 0);
            Vec3 n = corner(v, 2).subtract(a).cross(corner(v, 3).subtract(corner(v, 1))).normalize();
            int packed = (byte)Math.round(n.x * 127.0) & 0xFF | ((byte)Math.round(n.y * 127.0) & 0xFF) << 8 | ((byte)Math.round(n.z * 127.0) & 0xFF) << 16;

            for (int i = 0; i < 4; i++) {
                v[i * CORNER + 7] = packed;
            }

            return new BakedQuad(v, -1, Direction.getNearest(n.x, n.y, n.z), sprite, true, false);
        }
    }
}

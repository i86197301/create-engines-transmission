package dev.enginestransmission.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import dev.enginestransmission.EnginesTransmission;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.jetbrains.annotations.Nullable;

/** The guide book. What is in it and in which order is in assets/create_engines_transmission/guide/book.json, made by tools/guide.py. */
public class GuideScreen extends Screen {
    private static final ResourceLocation PAPER = EnginesTransmission.rl("textures/gui/guide.png");
    private static final ResourceLocation BOOK = EnginesTransmission.rl("guide/book.json");
    private static final String KEY = "create_engines_transmission.guide.ui.";
    private static final int W = 312;
    private static final int H = 208;
    private static final int LEFT = 16;
    private static final int RIGHT = 166;
    private static final int TOP = 15;
    private static final int COLUMN = 130;
    private static final int ROOM = 166;
    private static final int ROW = 15;
    private static final int INK = 0xFF3A2C1E;
    private static final int TITLE = 0xFF1F4B54;
    private static final int FAINT = 0xFF8C7A5E;
    private static final int LINE = 0x608C7A5E;
    private static final int RIBBON_X = 292;
    private static final int RIBBON_Y = -4;

    /** Where the book was closed: it opens there again. */
    private static int lastChapter = -1;
    private static int lastSpread;

    private final List<Chapter> chapters = new ArrayList<>();
    /** The pages of what is open now, two are seen at once. */
    private final List<List<Placed>> pages = new ArrayList<>();
    private int chapter = lastChapter;
    private int spread = lastSpread;
    private int x0;
    private int y0;
    private PageButton back;
    private PageButton forward;
    private ItemStack pointed = ItemStack.EMPTY;

    private GuideScreen() {
        super(Component.translatable(KEY + "title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new GuideScreen());
    }

    private record Chapter(String title, ItemStack icon, List<JsonObject> blocks) {
    }

    private interface Part {
        void draw(GuiGraphics g, int x, int y, int mouseX, int mouseY);
    }

    private record Placed(int y, Part part) {
    }

    /** Something that has to stay in one piece. */
    private record Piece(int height, int gap, boolean staysWithNext, Part part) {
    }

    @Override
    protected void init() {
        this.x0 = (this.width - W) / 2;
        this.y0 = Math.max(6, (this.height - H) / 2);
        if (this.chapters.isEmpty()) {
            this.read();
        }

        this.back = this.addRenderableWidget(new PageButton(this.x0 + 14, this.y0 + H - 23, false, b -> this.turn(-1), false));
        this.forward = this.addRenderableWidget(new PageButton(this.x0 + W - 37, this.y0 + H - 23, true, b -> this.turn(1), false));
        this.show(this.chapter < this.chapters.size() ? this.chapter : -1, this.spread);
    }

    private void read() {
        try (Reader r = this.minecraft.getResourceManager().openAsReader(BOOK)) {
            for (JsonElement e : GsonHelper.getAsJsonArray(GsonHelper.parse(r), "chapters")) {
                JsonObject c = e.getAsJsonObject();
                List<JsonObject> blocks = new ArrayList<>();
                GsonHelper.getAsJsonArray(c, "blocks").forEach(b -> blocks.add(b.getAsJsonObject()));
                this.chapters.add(new Chapter(GsonHelper.getAsString(c, "title"), item(GsonHelper.getAsString(c, "icon")), blocks));
            }
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("Cannot read the guide book", e);
        }
    }

    /** Empty if the mod that has this item is not there. */
    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** Opens a chapter, -1 is the contents. */
    private void show(int chapter, int spread) {
        this.chapter = chapter;
        this.pages.clear();
        this.lay(chapter < 0 ? this.contents() : this.pieces(this.chapters.get(chapter)));
        this.spread = Math.clamp(spread, 0, this.spreads() - 1);
        this.remember();
    }

    private void remember() {
        lastChapter = this.chapter;
        lastSpread = this.spread;
        this.back.visible = this.spread > 0 || this.chapter >= 0;
        this.forward.visible = this.spread < this.spreads() - 1 || this.chapter < this.chapters.size() - 1;
    }

    private int spreads() {
        return Math.max(1, (this.pages.size() + 1) / 2);
    }

    /** Past the last page comes the next chapter, before the first one the chapter before. */
    private void turn(int way) {
        int to = this.spread + way;
        if (to >= 0 && to < this.spreads()) {
            this.spread = to;
            this.remember();
        } else if (way > 0 && this.chapter < this.chapters.size() - 1) {
            this.show(this.chapter + 1, 0);
        } else if (way < 0 && this.chapter >= 0) {
            this.show(this.chapter - 1, Integer.MAX_VALUE);
        } else {
            return;
        }

        this.rustle();
    }

    private void rustle() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    private void lay(List<Piece> pieces) {
        List<Placed> page = new ArrayList<>();
        int y = 0;

        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            int need = p.height;

            for (int k = i; pieces.get(k).staysWithNext && k + 1 < pieces.size(); k++) {
                need += pieces.get(k).gap + pieces.get(k + 1).height;
            }

            if (y > 0 && y + need > ROOM) {
                this.pages.add(page);
                page = new ArrayList<>();
                y = 0;
            }

            page.add(new Placed(y, p.part));
            y += p.height + p.gap;
        }

        this.pages.add(page);
    }

    private void lines(List<Piece> out, Component text, int color, int gap, boolean staysWithNext) {
        List<FormattedCharSequence> lines = this.font.split(text, COLUMN);

        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            boolean last = i == lines.size() - 1;
            out.add(new Piece(9, last ? gap : 0, staysWithNext || i == 0 && !last, (g, x, y, mx, my) -> g.drawString(this.font, line, x, y, color, false)));
        }
    }

    private List<Piece> contents() {
        List<Piece> out = new ArrayList<>();
        this.lines(out, this.title.copy().withStyle(Style.EMPTY.withBold(true)), TITLE, 2, false);
        this.lines(out, Component.translatable(KEY + "about"), FAINT, 5, false);

        for (int i = 0; i < this.chapters.size(); i++) {
            int n = i;
            Chapter c = this.chapters.get(i);
            Component name = Component.translatable(c.title);
            out.add(new Piece(ROW, 0, false, (g, x, y, mx, my) -> {
                boolean on = over(mx, my, x, y, COLUMN, ROW);
                if (on) {
                    g.fill(x - 2, y, x + COLUMN, y + ROW, 0x30A07840);
                    this.hovered = n;
                }

                g.renderItem(c.icon, x, y);
                g.drawString(this.font, name, x + 20, y + 4, on ? TITLE : INK, false);
            }));
        }

        return out;
    }

    private List<Piece> pieces(Chapter c) {
        List<Piece> out = new ArrayList<>();
        Component name = Component.translatable(c.title).withStyle(Style.EMPTY.withBold(true));
        out.add(new Piece(20, 4, true, (g, x, y, mx, my) -> {
            g.renderItem(c.icon, x, y);
            g.drawString(this.font, name, x + 20, y + 4, TITLE, false);
            g.hLine(x, x + COLUMN - 1, y + 18, LINE);
        }));

        for (JsonObject b : c.blocks) {
            if (b.has("head")) {
                this.lines(out, Component.translatable(GsonHelper.getAsString(b, "head")).withStyle(Style.EMPTY.withBold(true)), TITLE, 2, true);
            } else if (b.has("text")) {
                this.lines(out, Component.translatable(GsonHelper.getAsString(b, "text")), INK, 4, false);
            } else if (b.has("items")) {
                List<ItemStack> stacks = new ArrayList<>();
                GsonHelper.getAsJsonArray(b, "items").forEach(e -> stacks.add(item(e.getAsString())));
                stacks.removeIf(ItemStack::isEmpty);
                if (!stacks.isEmpty()) {
                    int left = (COLUMN - stacks.size() * 22) / 2;
                    out.add(new Piece(18, 5, false, (g, x, y, mx, my) -> {
                        for (int i = 0; i < stacks.size(); i++) {
                            this.slot(g, stacks.get(i), x + left + i * 22 + 2, y, mx, my);
                        }
                    }));
                }
            } else if (b.has("recipe")) {
                Piece p = this.recipe(ResourceLocation.parse(GsonHelper.getAsString(b, "recipe")));
                if (p != null) {
                    out.add(p);
                }
            }
        }

        return out;
    }

    @Nullable
    private Piece recipe(ResourceLocation id) {
        if (this.minecraft.level == null) {
            return null;
        }

        Recipe<?> r = this.minecraft.level.getRecipeManager().byKey(id).<Recipe<?>>map(RecipeHolder::value).orElse(null);
        if (r == null) {
            return null;
        }

        ItemStack result = r.getResultItem(this.minecraft.level.registryAccess());
        List<Ingredient> in = r.getIngredients();
        if (r instanceof ShapedRecipe shaped) {
            int across = shaped.getWidth();
            int down = shaped.getHeight();
            int high = down * 18;
            int left = (COLUMN - across * 18 - 42) / 2;
            return new Piece(high, 6, false, (g, x, y, mx, my) -> {
                for (int i = 0; i < across * down; i++) {
                    this.slot(g, one(in.get(i)), x + left + i % across * 18, y + i / across * 18, mx, my);
                }

                this.result(g, result, x + left + across * 18, y + high / 2 - 9, mx, my);
            });
        }

        int left = Math.max(0, (COLUMN - in.size() * 18 - 42) / 2);
        return new Piece(18, 6, false, (g, x, y, mx, my) -> {
            for (int i = 0; i < in.size(); i++) {
                this.slot(g, one(in.get(i)), x + left + i * 18, y, mx, my);
            }

            this.result(g, result, x + left + in.size() * 18, y, mx, my);
        });
    }

    /** What fits here, one after another. */
    private static ItemStack one(Ingredient in) {
        ItemStack[] all = in.getItems();
        return all.length == 0 ? ItemStack.EMPTY : all[(int)(System.currentTimeMillis() / 1200L % all.length)];
    }

    private void result(GuiGraphics g, ItemStack stack, int x, int y, int mx, int my) {
        g.hLine(x + 5, x + 16, y + 8, FAINT);
        g.hLine(x + 5, x + 16, y + 9, FAINT);

        for (int i = 0; i < 4; i++) {
            g.vLine(x + 14 + i, y + 4 + i, y + 13 - i, FAINT);
        }

        this.slot(g, stack, x + 23, y, mx, my);
    }

    private void slot(GuiGraphics g, ItemStack stack, int x, int y, int mx, int my) {
        g.fill(x, y, x + 18, y + 18, 0x38705030);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0x40FFFFFF);
        if (!stack.isEmpty()) {
            g.renderItem(stack, x + 1, y + 1);
            g.renderItemDecorations(this.font, stack, x + 1, y + 1);
            if (over(mx, my, x, y, 18, 18)) {
                g.fill(x + 1, y + 1, x + 17, y + 17, 0x40FFFFFF);
                this.pointed = stack;
            }
        }
    }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** The chapter under the mouse in the contents, -1 = none. */
    private int hovered = -1;

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.renderBackground(g, mouseX, mouseY, pt);
        g.blit(PAPER, this.x0, this.y0, 0, 0, W, H, 512, 256);
        if (this.chapter >= 0) {
            g.blit(PAPER, this.x0 + RIBBON_X, this.y0 + RIBBON_Y, this.overRibbon(mouseX, mouseY) ? 336 : 320, 0, 12, 26, 512, 256);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        super.render(g, mouseX, mouseY, pt);
        this.pointed = ItemStack.EMPTY;
        this.hovered = -1;

        for (int side = 0; side < 2; side++) {
            int n = this.spread * 2 + side;
            if (n < this.pages.size()) {
                for (Placed p : this.pages.get(n)) {
                    p.part.draw(g, this.x0 + (side == 0 ? LEFT : RIGHT), this.y0 + TOP + p.y, mouseX, mouseY);
                }

                if (this.pages.size() > 1) {
                    String number = String.valueOf(n + 1);
                    int middle = this.x0 + (side == 0 ? LEFT : RIGHT) + COLUMN / 2;
                    g.drawString(this.font, number, middle - this.font.width(number) / 2, this.y0 + H - 20, FAINT, false);
                }
            }
        }

        if (!this.pointed.isEmpty()) {
            g.renderTooltip(this.font, this.pointed, mouseX, mouseY);
        } else if (this.overRibbon(mouseX, mouseY)) {
            g.renderTooltip(this.font, Component.translatable(KEY + "contents"), mouseX, mouseY);
        }
    }

    private boolean overRibbon(double mx, double my) {
        return this.chapter >= 0 && over(mx, my, this.x0 + RIBBON_X, this.y0 + RIBBON_Y, 12, 26);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (this.chapter >= 0 && (button == 1 || button == 0 && this.overRibbon(mouseX, mouseY))) {
            this.show(-1, 0);
            this.rustle();
            return true;
        }

        if (button == 0 && this.chapter < 0 && this.hovered >= 0) {
            this.show(this.hovered, 0);
            this.rustle();
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0.0) {
            this.turn(scrollY < 0.0 ? 1 : -1);
        }

        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) {
            return true;
        }

        // Page up and down, the arrows, backspace.
        switch (key) {
            case 266, 263 -> this.turn(-1);
            case 267, 262 -> this.turn(1);
            case 259 -> {
                if (this.chapter >= 0) {
                    this.show(-1, 0);
                    this.rustle();
                }
            }
            default -> {
                if (!this.minecraft.options.keyInventory.matches(key, scan)) {
                    return false;
                }

                this.onClose();
            }
        }

        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

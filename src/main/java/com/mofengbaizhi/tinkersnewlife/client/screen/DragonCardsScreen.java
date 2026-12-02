package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;

/** Client-only previews: do not add the detached dragon entities to the level. */
public final class DragonCardsScreen extends Screen {
    private static final String PREFIX = "screen.tinkersnewlife.dragon_cards.";
    private static final int TURN_TICKS = 8;
    private final List<CompoundTag> cards;
    private final UUID session;
    private final boolean pitAvailable;
    private final boolean pitRunning;
    private int remainingTicks;
    private boolean pitRequested;
    private final LivingEntity[] previews;
    private final boolean[] attempted;
    private int index;
    private int turnDirection;
    private int turnAge = TURN_TICKS;
    private boolean pressed;
    private boolean dragged;
    private double dragDistance;
    private float yaw;
    private float pitch;
    private boolean helpOpen;
    private int backgroundTicks;

    public DragonCardsScreen(List<CompoundTag> cards, UUID session, boolean pitAvailable, int remainingTicks) {
        super(text("title"));
        this.cards = cards.stream().map(CompoundTag::copy).toList();
        this.session = session;
        this.pitAvailable = pitAvailable;
        this.pitRunning = remainingTicks > 0;
        this.remainingTicks = remainingTicks;
        previews = new LivingEntity[cards.size()];
        attempted = new boolean[cards.size()];
    }

    public boolean updateStoredHealth(List<CompoundTag> updated, UUID token) {
        if (!session.equals(token) || cards.size() != updated.size()) return false;
        for (int i = 0; i < cards.size(); i++) {
            if (!cards.get(i).getString("uuid").equals(updated.get(i).getString("uuid"))) return false;
        }
        for (var card : cards) for (var next : updated) {
            if (!card.getString("uuid").equals(next.getString("uuid"))) continue;
            for (String key : List.of("hp", "maxHp", "state", "reviveAt", "name", "renameAvailable")) {
                if (next.contains(key)) card.put(key, next.get(key).copy());
            }
            break;
        }
        return true;
    }

    private static Component text(String key, Object... args) { return Component.translatable(PREFIX + key, args); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        backgroundTicks++;
        if (turnAge < TURN_TICKS) turnAge++;
        if (remainingTicks > 0) remainingTicks--;
    }

    private boolean warAvailable() { return !cards.isEmpty() && cards.get(0).getBoolean("warAvailable"); }

    @Override protected void init() {
        addRenderableWidget(Button.builder(Component.literal("?"), button -> helpOpen = !helpOpen)
                .bounds(width / 2 + font.width(title) / 2 + 5, 4, 15, 15).build());
        if (warAvailable() && !releaseLocked()) {
            addRenderableWidget(Button.builder(Component.translatable("screen.tinkersnewlife.dragon_war.open"), button -> {
                TinkersNewlife.CHANNEL.sendToServer(new com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Begin(session));
            }).bounds(width / 2 - 55, pitAvailable ? 43 : 21, 110, 20).build());
        }
        if (pitAvailable && !releaseLocked()) {
            int buttonWidth = Math.max(120, font.width(text("pit.start")) + 16);
            addRenderableWidget(Button.builder(text("pit.start"), button -> confirmPit())
                    .bounds((width - buttonWidth) / 2, 21, buttonWidth, 20)
                    .tooltip(Tooltip.create(text("pit.warning"))).build());
        }
    }

    private void confirmPit() {
        pressed = false;
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                pitRequested = true;
                TinkersNewlife.CHANNEL.sendToServer(new DragonCards.StartPit(session));
            }
            minecraft.setScreen(this);
        }, text("pit.confirm_title"), text("pit.warning"), text("pit.start"), Component.translatable("gui.cancel")) {
            @Override public boolean isPauseScreen() { return false; }
            @Override public boolean keyPressed(int key, int scan, int modifiers) {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    minecraft.setScreen(DragonCardsScreen.this);
                    return true;
                }
                return super.keyPressed(key, scan, modifiers);
            }
        });
    }

    // Only the next server Open can unlock release, even when the local countdown reaches zero.
    private boolean releaseLocked() { return pitRunning || pitRequested; }
    private int headerExtra() { return (pitAvailable || releaseLocked() ? 22 : 0) + (warAvailable() && !releaseLocked() ? 22 : 0); }
    private int cardWidth() { return Math.max(80, Math.min(218, width - 116)); }
    private int cardHeight() { return Math.max(112, Math.min(222, height - 54 - headerExtra())); }
    private int cardLeft() { return (width - cardWidth()) / 2; }
    private int top() { return Math.max(23 + headerExtra(), (height - cardHeight() + headerExtra()) / 2); }
    private int spacing() { return cardWidth() / 2 + sideWidth() / 2 + 7; }
    private int sideWidth() { return Math.max(21, Math.min(84, (width - cardWidth()) / 2 - 13)); }
    private int neighbor(int direction) { return Math.floorMod(index + direction, cards.size()); }

    private void turn(int direction) {
        if (cards.size() < 2 || pressed) return;
        index = neighbor(direction);
        yaw = pitch = 0;
        turnDirection = direction;
        turnAge = 0;
    }

    @Override public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        renderBackground(gui);
        gui.drawCenteredString(font, title, width / 2, 8, 0xF8E2B2);
        if (releaseLocked()) {
            Component pitStatus = remainingTicks > 0 ? text("pit.countdown", (remainingTicks + 19) / 20)
                    : text(pitRequested ? "pit.starting" : "pit.waiting");
            centeredFit(gui, pitStatus, width / 2, 27, width - 16, 0xF0CA8D);
        }
        if (cards.isEmpty()) {
            gui.drawCenteredString(font, text("empty"), width / 2, height / 2 - 4, 0xDDCDB0);
            super.render(gui, mouseX, mouseY, partialTick);
            if (helpOpen) drawHelp(gui);
            return;
        }
        int mid = width / 2;
        float progress = Mth.clamp((turnAge + partialTick) / TURN_TICKS, 0f, 1f);
        float easing = 1 - (1 - progress) * (1 - progress) * (1 - progress);
        drawSide(gui, -1);
        drawSide(gui, 1);
        // Slide the next card in and narrow it briefly to suggest a card turning on its vertical axis.
        gui.pose().pushPose();
        try {
            gui.pose().translate(mid + turnDirection * 24 * (1 - easing), 0, 0);
            gui.pose().scale(.73f + .27f * easing, 1, 1);
            gui.pose().translate(-mid, 0, 0);
            drawMain(gui);
        } finally { gui.pose().popPose(); }
        gui.drawCenteredString(font, text("page", index + 1, cards.size()), mid, top() + cardHeight() + 3, 0xF8E2B2);

        super.render(gui, mouseX, mouseY, partialTick);
        if (helpOpen) drawHelp(gui);
    }

    private void drawHelp(GuiGraphics gui) {
        int w = Math.min(276, width - 16), x = (width - w) / 2, y = 22;
        var lines = font.split(text("help.details"), Math.max(1, w - 20));
        gui.pose().pushPose();
        try {
            gui.pose().translate(0, 0, 350);
            frame(gui, x, y, w, 25 + lines.size() * 12, 0xFFDAB778, 0xFF211C31);
            gui.drawString(font, text("help.title"), x + 10, y + 7, 0xFFFFDF99);
            int lineY = y + 21;
            for (var line : lines) { gui.drawString(font, line, x + 10, lineY, 0xFFE5D9CB); lineY += 12; }
        } finally { gui.pose().popPose(); }
    }

    private void stars(GuiGraphics gui, int x, int y, int w, int h, int seed) {
        double time = backgroundTicks + (minecraft == null ? 0 : minecraft.getFrameTime());
        for (int i = 0; i < (w > 100 ? 36 : 15); i++) {
            long hash = (i + seed * 41L) * 0x9E3779B97F4A7C15L;
            hash ^= hash >>> 29;
            double life = 170 + (hash >>> 48 & 127);
            double phase = (time / life + (hash & 1023) / 1024.0) % 1;
            double angle = (hash >>> 10 & 1023) * Math.PI / 512;
            double vx = Math.cos(angle) * (3 + (hash >>> 32 & 15));
            double vy = Math.sin(angle) * (3 + (hash >>> 36 & 15));
            int sx = x + 3 + (int)((hash >>> 20 & 1023) * (w - 6) / 1024d + phase * vx);
            int sy = y + 3 + (int)((hash >>> 40 & 1023) * (h - 6) / 1024d + phase * vy);
            if (sx < x + 3 || sx >= x + w - 3 || sy < y + 3 || sy >= y + h - 3) continue;
            int alpha = (int)(150 * Math.sin(Math.PI * phase));
            gui.fill(sx, sy, sx + 1, sy + 1, alpha << 24 | ((i & 3) == 0 ? 0xF7D892 : 0xA8BAFF));
            if ((i & 7) == 0) {
                gui.fill(sx - 1, sy, sx + 2, sy + 1, (alpha / 3) << 24 | 0xBDD3FF);
                gui.fill(sx, sy - 1, sx + 1, sy + 2, (alpha / 3) << 24 | 0xBDD3FF);
            }
        }
    }

    private void sigil(GuiGraphics gui, int x, int y, int radius) {
        int gold = 0x78CAAE77, ink = 0x486D72AD;
        for (int ring : new int[]{radius, radius - 3, radius * 2 / 3}) {
            for (int i = 0; i < 64; i++) {
                double a = i * Math.PI / 32, b = (i + 1) * Math.PI / 32;
                sigilStroke(gui, x + ring * Math.cos(a), y + ring * Math.sin(a),
                        x + ring * Math.cos(b), y + ring * Math.sin(b), ring == radius ? gold : ink);
            }
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 - Math.PI / 2, b = a + 2 * Math.PI / 3;
            double r = radius - 6;
            sigilStroke(gui, x + r * Math.cos(a), y + r * Math.sin(a), x + r * Math.cos(b), y + r * Math.sin(b), ink);
            int px = x + (int)Math.round(radius * Math.cos(a)), py = y + (int)Math.round(radius * Math.sin(a));
            gui.fill(px - 1, py - 2, px + 2, py + 3, gold);
            gui.fill(px - 2, py - 1, px + 3, py + 2, gold);
        }
    }

    private static void sigilStroke(GuiGraphics gui, double x, double y, double toX, double toY, int color) {
        gui.pose().pushPose();
        gui.pose().translate(x, y, 0);
        gui.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float)Math.atan2(toY - y, toX - x)));
        gui.fill(0, 0, (int)Math.ceil(Math.hypot(toX - x, toY - y)), 1, color);
        gui.pose().popPose();
    }

    private void drawSide(GuiGraphics gui, int direction) {
        int w = sideWidth(), h = cardHeight() * 3 / 4;
        int left = width / 2 + spacing() * direction - w / 2;
        int y = top() + (cardHeight() - h) / 2;
        boolean present = cards.size() > 1;
        frame(gui, left, y, w, h, present ? 0xB5665545 : 0x85504642, 0xE81E1719);
        if (!present) return;
        stars(gui, left, y, w, h, direction + 19);
        CompoundTag card = cards.get(neighbor(direction));
        centeredFit(gui, name(card), left + w / 2, y + 8, w - 8, 0xDBC8A3);
        if (card.getInt("state") == 2) {
            gui.fill(left + 1, y + 1, left + w - 1, y + h - 1, 0xA0454545);
            cooldownRing(gui, left + w / 2, y + h / 2, Math.min(14, (w - 4) / 2), card);
        } else gui.drawCenteredString(font, direction < 0 ? "‹" : "›", left + w / 2, y + h / 2, 0xF8DFA7);
        centeredFit(gui, status(card), left + w / 2, y + h - 16, w - 8, 0xD9BA89);
    }

    private void drawMain(GuiGraphics gui) {
        CompoundTag card = cards.get(index);
        int x = cardLeft(), y = top(), w = cardWidth(), h = cardHeight();
        int mid = width / 2;
        frame(gui, x, y, w, h, 0xFFE0B673, 0xFC241A1B);
        stars(gui, x, y, w, h, 31);
        centeredFit(gui, name(card), mid, y + 8, w - 16, 0xFFE4AE);
        centeredFit(gui, status(card), mid, y + 20, w - 16, stored(card) ? 0x9BDBAD : 0xE9B582);
        int statsTop = y + h - 60;
        int previewTop = y + 32;
        if (statsTop - previewTop >= 14) drawDragon(gui, mid, previewTop, statsTop - 2, card);
        centeredFit(gui, text("identity", text(card.getBoolean("male") ? "male" : "female"), card.getInt("stage"), card.getInt("days")), mid, statsTop, w - 12, 0xE9D8B5);
        centeredFit(gui, text("health", stat(card, "hp"), stat(card, "maxHp")), mid, statsTop + 11, w - 12, 0xF4B1A6);
        centeredFit(gui, text("defense", stat(card, "armor"), stat(card, "toughness")), mid, statsTop + 22, w - 12, 0xB9D1ED);
        centeredFit(gui, text("attack", stat(card, "attack")), mid, statsTop + 33, w - 12, 0xF0CA8D);
        boolean canRelease = stored(card) && !releaseLocked();
        String releaseLabel = canRelease ? "release" : stored(card) ? "pit.browse_only" : "unavailable";
        if (card.getInt("state") == 2) {
            gui.pose().pushPose();
            gui.pose().translate(0, 0, 200);
            gui.fill(x, y, x + w, y + h, 0xB05B5B5B);
            cooldownRing(gui, mid, y + h / 2, Math.min(23, w / 4), card);
            gui.pose().popPose();
        } else centeredFit(gui, text(releaseLabel), mid, statsTop + 46, w - 12, canRelease ? 0xFFF2C7 : 0xB5A395);
    }

    private void cooldownRing(GuiGraphics gui, int x, int y, int radius, CompoundTag card) {
        if (minecraft == null || minecraft.level == null || radius < 3) return;
        long remaining = Math.max(0, card.getLong("reviveAt") - minecraft.level.getGameTime());
        double progress = 1 - Math.min(1, remaining / 72000.0);
        int outer = radius * radius, inner = (radius - 3) * (radius - 3);
        for (int dy = -radius; dy <= radius; dy++) for (int dx = -radius; dx <= radius; dx++) {
            int square = dx * dx + dy * dy;
            if (square < inner || square > outer) continue;
            double angle = (Math.atan2(dx, -dy) + 2 * Math.PI) % (2 * Math.PI);
            gui.fill(x + dx, y + dy, x + dx + 1, y + dy + 1,
                    angle < progress * 2 * Math.PI ? 0xFFEEEEEE : 0xFF303030);
        }
        if (radius >= 18) gui.drawCenteredString(font, Math.round(progress * 100) + "%", x, y - 4, 0xFFFFFFFF);
    }

    private void drawDragon(GuiGraphics gui, int mid, int y1, int y2, CompoundTag card) {
        LivingEntity dragon = preview(index, card);
        if (dragon == null) {
            centeredFit(gui, text("preview_unavailable"), mid, (y1 + y2) / 2, cardWidth() - 14, 0xB5A395);
            return;
        }
        int midY = (y1 + y2) / 2;
        sigil(gui, mid, midY, Math.max(4, Math.min(cardWidth() - 14, y2 - y1 - 6) / 2));
        Quaternionf rotation = new Quaternionf().rotationZ((float)Math.PI)
                .rotateX((float)Math.toRadians(pitch - 8)).rotateY((float)Math.toRadians(yaw + 30));
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        var corner = new org.joml.Vector3f();
        for (var box : previewBounds.computeIfAbsent(dragon, DragonCardsScreen::collectBounds)) for (int i = 0; i < 8; i++) {
            corner.set((float)((i & 1) == 0 ? box.minX : box.maxX),
                    (float)((i & 2) == 0 ? box.minY : box.maxY),
                    (float)((i & 4) == 0 ? box.minZ : box.maxZ));
            rotation.transform(corner);
            minX = Math.min(minX, corner.x); maxX = Math.max(maxX, corner.x);
            minY = Math.min(minY, corner.y); maxY = Math.max(maxY, corner.y);
        }
        int scale = Mth.clamp((int)Math.floor(Math.min((cardWidth() - 14) / (maxX - minX),
                (y2 - y1 - 6) / (maxY - minY))), 1, 100);
        int anchorX = mid - Math.round((minX + maxX) * .5f * scale);
        int anchorY = midY - Math.round((minY + maxY) * .5f * scale);
        // Keep the models out of the header/stats even where Ice and Fire's wings exceed the hitbox.
        gui.enableScissor(cardLeft() + 4, y1, cardLeft() + cardWidth() - 4, y2);
        try {
            InventoryScreen.renderEntityInInventory(gui, anchorX, anchorY, scale, rotation, null, dragon);
        } finally { gui.disableScissor(); }
    }

    private final java.util.Map<LivingEntity, List<net.minecraft.world.phys.AABB>> previewBounds = new java.util.IdentityHashMap<>();

    private static List<net.minecraft.world.phys.AABB> collectBounds(LivingEntity dragon) {
        var boxes = new java.util.ArrayList<net.minecraft.world.phys.AABB>();
        boxes.add(dragon.getBoundingBox().move(dragon.position().scale(-1)));
        // Ice and Fire independently registers its parts rather than returning them from Forge getParts().
        // Rebuild dimensions on the detached preview only; never tick parts or add them to the level.
        try {
            Class<?> type = dragon.getClass();
            while (type != null && !type.getSimpleName().equals("EntityDragonBase")) type = type.getSuperclass();
            if (type != null) {
                dragon.refreshDimensions();
                boxes.set(0, dragon.getBoundingBox().move(dragon.position().scale(-1)));
                for (var field : type.getDeclaredFields()) {
                    if (!field.getType().getSimpleName().equals("EntityDragonPart") || !field.trySetAccessible()
                            || !(field.get(dragon) instanceof net.minecraft.world.entity.Entity part)) continue;
                    Class<?> base = part.getClass();
                    while (base != null && !base.getSimpleName().equals("EntityMutlipartPart")) base = base.getSuperclass();
                    if (base == null) continue;
                    double radius = partValue(base, part, "radius"), angle = partValue(base, part, "angleYaw");
                    double y = partValue(base, part, "offsetY");
                    double x = radius * Math.cos(angle), z = radius * Math.sin(angle);
                    var size = part.getDimensions(part.getPose());
                    double half = Math.max(.05, size.width / 2);
                    boxes.add(new net.minecraft.world.phys.AABB(x - half, y, z - half,
                            x + half, y + Math.max(.05, size.height), z + half));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // An alternate Ice and Fire version can still use the Forge bounds or base hitbox.
        }
        var parts = dragon.getParts();
        if (parts != null) for (var part : parts) if (part != null) boxes.add(part.getBoundingBox().move(dragon.position().scale(-1)));
        return boxes.stream().map(box -> box.inflate(Math.max(.04, dragon.getBbWidth() * .14))).toList();
    }

    private static float partValue(Class<?> base, Object part, String name) throws ReflectiveOperationException {
        var field = base.getDeclaredField(name);
        field.setAccessible(true);
        return field.getFloat(part);
    }

    private LivingEntity preview(int slot, CompoundTag card) {
        if (attempted[slot] || minecraft == null || minecraft.level == null) return previews[slot];
        attempted[slot] = true;
        CompoundTag nbt = card.getCompound("data").copy();
        if (!nbt.contains("id", 8)) nbt.putString("id", card.getString("type"));
        nbt.remove("Passengers");
        try {
            EntityType.create(nbt, minecraft.level).ifPresent(entity -> {
                if (entity instanceof LivingEntity living) {
                    living.setPos(0, 0, 0);
                    living.setYRot(0);
                    living.setXRot(0);
                    living.yBodyRot = living.yBodyRotO = 0;
                    living.yHeadRot = living.yHeadRotO = 0;
                    previews[slot] = living;
                }
            });
        } catch (RuntimeException failure) {
            TinkersNewlife.LOGGER.debug("Cannot render detached dragon preview", failure);
        }
        return previews[slot];
    }

    private static boolean stored(CompoundTag card) { return card.getInt("state") == 1; }
    private static Component status(CompoundTag card) { return text(card.getInt("state") == 2 ? "recovering" : stored(card) ? "stored" : card.getBoolean("live") ? "released" : "snapshot"); }
    private static Component name(CompoundTag card) {
        String name = card.getString("name");
        Component label = name.isBlank() ? text("unnamed") : Component.literal(name);
        return card.getBoolean("pitWinner") ? text("pit.winner", label) : label;
    }
    private static String stat(CompoundTag card, String key) {
        if (!card.contains(key, 99)) return "—";
        double n = card.getDouble(key);
        return Double.isFinite(n) ? String.format(java.util.Locale.ROOT, "%.1f", n) : "—";
    }
    private void centeredFit(GuiGraphics gui, Component line, int x, int y, int maxWidth, int color) {
        int length = font.width(line);
        if (length <= maxWidth) { gui.drawCenteredString(font, line, x, y, color); return; }
        float scale = Math.max(.58f, (float)maxWidth / length);
        String clip = font.plainSubstrByWidth(line.getString(), (int)(maxWidth / scale));
        gui.pose().pushPose();
        try {
            gui.pose().translate(x, y, 0);
            gui.pose().scale(scale, scale, 1);
            gui.drawString(font, clip, -font.width(clip) / 2, 0, color);
        } finally { gui.pose().popPose(); }
    }
    private static void frame(GuiGraphics gui, int x, int y, int w, int h, int edge, int background) {
        gui.fill(x, y, x + w, y + h, edge);
        gui.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, background, 0xFC120D16);
    }
    private boolean mainContains(double x, double y) {
        return x >= cardLeft() && x < cardLeft() + cardWidth() && y >= top() && y < top() + cardHeight();
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (helpOpen) {
            if (button == 0) helpOpen = false;
            return true;
        }
        if (super.mouseClicked(x, y, button)) return true;
        if (button == 1 && !cards.isEmpty() && turnAge >= TURN_TICKS) {
            int selected = mainContains(x, y) ? index : -1;
            if (selected < 0 && cards.size() > 1 && y >= top() && y < top() + cardHeight()) {
                for (int direction : new int[]{-1, 1}) {
                    if (Math.abs(x - (width / 2 + spacing() * direction)) < sideWidth() / 2.0) {
                        selected = neighbor(direction);
                        break;
                    }
                }
            }
            if (selected >= 0 && cards.get(selected).getBoolean("renameAvailable")) {
                CompoundTag card = cards.get(selected);
                minecraft.setScreen(new RenameScreen(UUID.fromString(card.getString("uuid")), card.getString("name")));
                return true;
            }
        }
        if (button == 0 && !cards.isEmpty()) {
            if (mainContains(x, y)) {
                pressed = true;
                dragged = false;
                dragDistance = 0;
                return true;
            }
            if (cards.size() > 1 && y >= top() && y < top() + cardHeight()) {
                for (int dir : new int[]{-1, 1}) {
                    int side = width / 2 + spacing() * dir;
                    if (Math.abs(x - side) < sideWidth() / 2.0) { turn(dir); return true; }
                }
            }
        }
        return false;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && pressed) {
            dragDistance += Math.abs(dx) + Math.abs(dy);
            dragged |= dragDistance >= 3;
            if (dragged) {
                yaw = (yaw + (float)dx * 1.7f) % 360;
                pitch = Mth.clamp(pitch - (float)dy, -58, 58);
            }
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && pressed) {
            pressed = false;
            if (!dragged && mainContains(x, y) && turnAge >= TURN_TICKS) release();
            return true;
        }
        return super.mouseReleased(x, y, button);
    }
    private final class RenameScreen extends Screen {
        private final UUID dragon;
        private String draft;
        private net.minecraft.client.gui.components.EditBox input;
        private Button confirm;

        private RenameScreen(UUID dragon, String name) {
            super(text("rename.title"));
            this.dragon = dragon;
            this.draft = name;
        }

        @Override protected void init() {
            int center = width / 2;
            int top = height / 2 - 32;
            input = addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font, center - 100, top, 200, 20, title));
            input.setMaxLength(DragonCards.MAX_NAME_LENGTH);
            input.setValue(draft);
            confirm = addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> submit())
                    .bounds(center - 100, top + 30, 96, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                    .bounds(center + 4, top + 30, 96, 20).build());
            confirm.active = !input.getValue().isBlank();
            input.setResponder(value -> {
                draft = value;
                confirm.active = !value.isBlank();
            });
            setInitialFocus(input);
        }

        private void submit() {
            if (!confirm.active) return;
            String name = input.getValue().strip();
            onClose();
            TinkersNewlife.CHANNEL.sendToServer(new DragonCards.Rename(session, dragon, name));
        }

        @Override public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
            renderBackground(gui);
            gui.drawCenteredString(font, title, width / 2, height / 2 - 52, 0xFFFFFF);
            super.render(gui, mouseX, mouseY, partialTick);
        }

        @Override public boolean keyPressed(int key, int scan, int modifiers) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                submit();
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override public boolean isPauseScreen() { return false; }
        @Override public void onClose() { minecraft.setScreen(DragonCardsScreen.this); }
    }

    private void release() {
        if (releaseLocked()) return;
        var card = cards.get(index);
        if (!stored(card)) return;
        UUID dragon;
        try { dragon = UUID.fromString(card.getString("uuid")); }
        catch (IllegalArgumentException invalid) { return; }
        TinkersNewlife.CHANNEL.sendToServer(new DragonCards.Release(session, dragon));
        onClose();
    }
    @Override public boolean mouseScrolled(double x, double y, double amount) {
        if (helpOpen) return true;
        if (!cards.isEmpty() && amount != 0) { turn(amount > 0 ? -1 : 1); return true; }
        return super.mouseScrolled(x, y, amount);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (helpOpen) { if (key == GLFW.GLFW_KEY_ESCAPE) helpOpen = false; return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) { turn(-1); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) { turn(1); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
}

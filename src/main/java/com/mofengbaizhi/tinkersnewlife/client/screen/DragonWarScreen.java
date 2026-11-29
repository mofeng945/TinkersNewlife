package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Tactical controls over the real client level; all accepted orders remain server-authoritative. */
public final class DragonWarScreen extends Screen {
    private static final String PREFIX = "screen.tinkersnewlife.dragon_war.";
    private static final double SIZE = 128, INITIAL_SPAN = 65, MIN_SPAN = 10;
    private static final int DEPLOY = 0, MOVE = 1, ATTACK = 2, BREATH = 3, FOLLOW = 4, CANCEL = 5, RECALL = 6, SPELL_MENU = 9, CAST_SPELL = 10;
    private static final int FRIEND = 0xFF69E8C3, OTHER = 0xFFFF826E, PICKED = 0xFFFFDE91;
    private final DragonCardsScreen parent;
    private final UUID token;
    private final BlockPos center;
    private List<DragonWar.DeployOption> deployment;
    private BlockPos deployPoint;
    private List<DragonWar.SpellOption> spells;
    private net.minecraft.resources.ResourceLocation chosenSpell;
    private int menuX, menuY, scroll;
    private boolean commandsOpen;
    private Set<UUID> allies;
    private UUID selected;
    private int aim = -1;
    private boolean pressed, dragged;
    private double pressX, pressY, panX, panZ, span = INITIAL_SPAN;
    private DragonWarCamera.Frame frame;
    private final List<Button> commands = new ArrayList<>();

    public DragonWarScreen(DragonCardsScreen parent, UUID token, BlockPos center, List<DragonWar.DeployOption> deployment, Set<UUID> allies) {
        super(text("title"));
        this.parent = parent;
        this.token = token;
        this.center = center.immutable();
        this.deployment = List.copyOf(deployment);
        this.allies = Set.copyOf(allies);
    }

    /** Call from the server-open packet's main-thread client handler. */
    public static void open(DragonCardsScreen parent, UUID token, BlockPos center, List<DragonWar.DeployOption> deployment, Set<UUID> allies) {
        Minecraft.getInstance().setScreen(new DragonWarScreen(parent, token, center, deployment, allies));
    }

    /** Replace the session's commandable dragons with the server's authoritative list. */
    public static void updateRoster(UUID token, List<DragonWar.DeployOption> deployment, Set<UUID> allies) {
        if (Minecraft.getInstance().screen instanceof DragonWarScreen screen && screen.token.equals(token)) {
            screen.allies = Set.copyOf(allies);
            screen.deployment = List.copyOf(deployment);
            screen.scroll = Math.min(screen.scroll, screen.maxScroll());
            screen.menuY = Math.min(screen.menuY, Math.max(4, screen.height - screen.menuHeight() - 4));
            if (screen.selected != null && !screen.allies.contains(screen.selected)) {
                screen.selected = null;
                screen.aim = -1;
            }
        }
    }

    public static void showSpells(UUID token, UUID dragon, List<DragonWar.SpellOption> choices) {
        if (Minecraft.getInstance().screen instanceof DragonWarScreen screen && screen.token.equals(token)
                && dragon.equals(screen.selected)) {
            screen.deployPoint = null;
            screen.spells = List.copyOf(choices);
            screen.scroll = 0;
            screen.menuX = 8;
            screen.menuY = Math.max(4, screen.height - 42 - screen.menuHeight());
        }
    }

    private static Component text(String key, Object... args) { return Component.translatable(PREFIX + key, args); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() {
        minecraft.setScreen(parent);
        send(7, new UUID(0, 0), center, -1);
    }

    @Override protected void init() {
        frame = null;
        pressed = dragged = false;
        deployPoint = null; spells = null;
        commands.clear();
        int[] actions = {MOVE, ATTACK, BREATH, SPELL_MENU, FOLLOW, CANCEL};
        String[] labels = {"move", "attack", "breath", "spell_magic", "follow", "cancel"};
        for (int i = 0; i < actions.length; i++) {
            int action = actions[i];
            commands.add(addRenderableWidget(Button.builder(text(labels[i]), button -> {
                commandsOpen = false;
                if (action <= BREATH) aim = action;
                else if (action == SPELL_MENU && selected != null) send(SPELL_MENU, selected, center, -1);
                else immediate(action);
                refreshButtons();
            }).bounds(9, Math.max(4, height - 40 - actions.length * 21) + i * 21, 106, 20).build()));
        }
        refreshButtons();
    }

    private boolean menuOpen() { return deployPoint != null || spells != null; }
    private int optionCount() { return spells == null ? deployment.size() : spells.size(); }
    private int menuRows() { return Math.max(1, Math.min(8, (height - 24) / 18)); }
    private int maxScroll() { return Math.max(0, optionCount() - menuRows()); }
    private int menuWidth() { return Math.min(168, Math.max(1, width - 8)); }
    private int menuHeight() { return (1 + Math.max(1, Math.min(menuRows(), optionCount()))) * 18; }
    private boolean inMenu(double x, double y) {
        return menuOpen() && x >= menuX && x < menuX + menuWidth() && y >= menuY && y < menuY + menuHeight();
    }

    private double viewportHeight() { return Math.max(1, height); }
    private boolean inView(double x, double y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    Vec3 cameraPosition() {
        double heightFactor = minecraft.getWindow().getHeight() / minecraft.getWindow().getGuiScale() / viewportHeight();
        double altitude = SIZE * heightFactor / (2 * Math.tan(Math.toRadians(DragonWarCamera.FOV / 2)));
        return new Vec3(center.getX() + .5 + panX, center.getY() + altitude, center.getZ() + .5 + panZ);
    }

    double cameraFov() {
        return Math.toDegrees(2 * Math.atan(span / SIZE * Math.tan(Math.toRadians(DragonWarCamera.FOV / 2))));
    }

    void setFrame(DragonWarCamera.Frame frame) { this.frame = frame; }

    private boolean inArea(BlockPos p) {
        return DragonWar.inHorizontalArea(center, p);
    }

    private void clampPan() {
        double limit = (SIZE - span) / 2;
        double horizontal = Math.max(0, (SIZE - span * width / viewportHeight()) / 2);
        panX = Mth.clamp(panX, -horizontal, horizontal);
        panZ = Mth.clamp(panZ, -limit, limit);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (menuOpen()) {
            if (inMenu(x, y) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                int row = ((int)y - menuY) / 18 - 1;
                if (row >= 0 && row + scroll < optionCount()) {
                    if (spells != null) {
                        chosenSpell = spells.get(row + scroll).id();
                        aim = CAST_SPELL;
                    } else send(DEPLOY, deployment.get(row + scroll).id(), deployPoint, -1);
                    spells = null;
                    deployPoint = null;
                }
                return true;
            }
            deployPoint = null; spells = null;
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && Math.hypot(x - 24, y - (height - 22)) <= 15) {
            commandsOpen = !commandsOpen;
            refreshButtons();
            return true;
        }
        if (super.mouseClicked(x, y, button)) return true;
        commandsOpen = false;
        refreshButtons();
        if (!inView(x, y)) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            pressed = true;
            dragged = false;
            pressX = x;
            pressY = y;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            Entity entity = entityAt(x, y);
            if (entity != null && allies.contains(entity.getUUID())) {
                send(RECALL, entity.getUUID(), entity.blockPosition(), entity.getId());
                return true;
            }
            BlockPos point = ground(x, y);
            if (point != null) {
                send(8, new UUID(0, 0), center, -1);
                deployPoint = point;
                scroll = 0;
                menuX = Mth.clamp((int)x, 4, Math.max(4, width - menuWidth() - 4));
                menuY = Mth.clamp((int)y, 4, Math.max(4, height - menuHeight() - 4));
            }
            return true;
        }
        return false;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (pressed && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (!dragged && Math.hypot(x - pressX, y - pressY) >= 3) {
                dragged = true;
                dx = x - pressX;
                dy = y - pressY;
            }
            if (dragged) {
                panX -= dx * span / viewportHeight();
                panZ -= dy * span / viewportHeight();
                clampPan();
            }
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (pressed && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            pressed = false;
            if (!dragged && inView(x, y)) orderAt(x, y);
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double steps) {
        if (inMenu(x, y)) {
            scroll = Mth.clamp(scroll - (int)Math.signum(steps), 0, maxScroll());
            return true;
        }
        if (!inView(x, y)) return super.mouseScrolled(x, y, steps);
        double next = Mth.clamp(span * Math.pow(.82, steps), MIN_SPAN, SIZE);
        panX += (x - width / 2.0) * (span - next) / viewportHeight();
        panZ += (y - height / 2.0) * (span - next) / viewportHeight();
        span = next;
        clampPan();
        return true;
    }

    private BlockPos ground(double x, double y) {
        if (frame == null || minecraft.level == null || minecraft.player == null) return null;
        Vec3 end = frame.unproject(x, y, .9998f);
        BlockHitResult hit = minecraft.level.clip(new ClipContext(frame.eye(), end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, minecraft.player));
        if (hit.getType() != HitResult.Type.BLOCK || !inArea(hit.getBlockPos())) return null;
        BlockPos point = hit.getBlockPos().above();
        return minecraft.level.hasChunkAt(point) ? point : null;
    }

    private void orderAt(double x, double y) {
        Entity target = entityAt(x, y);
        if (target != null && allies.contains(target.getUUID())) {
            selected = target.getUUID();
            aim = -1;
            refreshButtons();
        } else if (selected != null) {
            BlockPos point = target == null ? ground(x, y) : target.blockPosition();
            if (point == null) return;
            if (aim == CAST_SPELL) {
                if (target != null && chosenSpell != null) {
                    TinkersNewlife.CHANNEL.sendToServer(new DragonWar.Command(token, CAST_SPELL, selected, point, target.getId(), chosenSpell));
                    aim = -1;
                }
                return;
            }
            int action = aim >= 0 ? aim : target == null ? MOVE : ATTACK;
            if (action == MOVE && target != null || action == ATTACK && target == null) return;
            send(action, selected, point, target == null ? -1 : target.getId());
            aim = -1;
        }
    }

    private void immediate(int action) {
        if (selected != null) send(action, selected, center, -1);
        aim = -1;
    }

    private void send(int action, UUID dragon, BlockPos position, int targetEntity) {
        TinkersNewlife.CHANNEL.sendToServer(new DragonWar.Command(token, action, dragon, position, targetEntity));
    }

    private void refreshButtons() {
        for (Button command : commands) { command.visible = commandsOpen; command.active = selected != null; }
    }

    private record Marker(Entity entity, Vec3 pixel) {}

    private List<Marker> markers(float partialTick) {
        List<Marker> result = new ArrayList<>();
        if (frame == null || minecraft.level == null) return result;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (hideMarker(entity) || !entity.isAlive() || entity.isSpectator() || !inArea(entity.blockPosition())) continue;
            Vec3 label = entity.getPosition(partialTick).add(0, entity.getBbHeight() + .12, 0);
            Vec3 projected = frame.project(label);
            if (projected != null && inView(projected.x, projected.y)) result.add(new Marker(entity, projected));
        }
        return result;
    }

    private static boolean hideMarker(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.item.ItemEntity
                || entity instanceof net.minecraft.world.entity.ExperienceOrb
                || entity instanceof net.minecraftforge.entity.PartEntity<?>) return true;
        // Ice and Fire registers its multipart children as ordinary Entity instances.
        var id = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return id != null && id.getNamespace().equals("iceandfire")
                && (id.getPath().equals("multipart") || id.getPath().endsWith("_multipart"));
    }

    private boolean isOrderTarget(Entity entity) {
        return entity instanceof LivingEntity && entity != minecraft.player
                && (entity.isPickable() || allies.contains(entity.getUUID()));
    }

    private Entity entityAt(double x, double y) {
        Entity candidate = null;
        double closest = 81;
        for (Marker marker : markers(minecraft.getFrameTime())) {
            Entity entity = marker.entity;
            if (!isOrderTarget(entity)) continue;
            double dx = x - marker.pixel.x, dy = y - marker.pixel.y;
            double distance = dx * dx + dy * dy;
            if (distance < closest) {
                closest = distance;
                candidate = entity;
            }
        }
        if (candidate != null || frame == null || minecraft.level == null) return candidate;
        Vec3 eye = frame.eye(), end = frame.unproject(x, y, .9998f);
        double nearest = eye.distanceToSqr(end);
        if (minecraft.player != null) {
            var hit = minecraft.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, minecraft.player));
            if (hit.getType() == HitResult.Type.BLOCK) nearest = eye.distanceToSqr(hit.getLocation());
        }
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (!isOrderTarget(entity) || !entity.isAlive() || entity.isSpectator() || !inArea(entity.blockPosition())) continue;
            var hit = entity.getBoundingBox().clip(eye, end);
            if (hit.isEmpty()) continue;
            double distance = eye.distanceToSqr(hit.get());
            if (distance < nearest) {
                nearest = distance;
                candidate = entity;
            }
        }
        return candidate;
    }

    @Override public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        int r = width, b = height;
        if (frame == null) gui.fill(0, 0, r, b, 0xFF161B23);
        drawBoundary(gui);
        for (Marker marker : markers(partialTick)) {
            UUID id = marker.entity.getUUID();
            int x = (int) Math.round(marker.pixel.x), y = (int) Math.round(marker.pixel.y);
            int color = id.equals(selected) ? PICKED
                    : allies.contains(id) || marker.entity == minecraft.player ? FRIEND : OTHER;
            int radius = id.equals(selected) ? 4 : 3;
            var type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(marker.entity.getType());
            boolean dragonBody = type != null && type.getNamespace().equals("iceandfire")
                    && type.getPath().endsWith("_dragon");
            if (!dragonBody) {
                gui.fill(x - radius - 1, y - radius - 1, x + radius + 2, y + radius + 2, 0xCD11151C);
                gui.renderOutline(x - radius, y - radius, 2 * radius + 1, 2 * radius + 1, color);
            }
            var name = marker.entity.getDisplayName();
            int labelWidth = font.width(name);
            int labelX = x - labelWidth / 2, labelY = y - radius - font.lineHeight - 3;
            gui.fill(labelX - 2, labelY - 1, labelX + labelWidth + 2, labelY + font.lineHeight, 0xCD11151C);
            gui.drawString(font, name, labelX, labelY, color, false);
        }

        int blocks = span >= 96 ? 32 : span >= 48 ? 16 : span >= 24 ? 8 : 4;
        int pixels = Math.max(1, (int)Math.round(viewportHeight() * blocks / span));
        int scaleX = r - pixels - 8, scaleY = b - 33;
        var scale = text("scale", blocks);
        gui.fill(scaleX - 4, scaleY - font.lineHeight - 5, r - 4, scaleY + 5, 0xDD11151C);
        gui.drawCenteredString(font, scale, scaleX + pixels / 2, scaleY - font.lineHeight - 3, 0xFFE3E7EE);
        gui.fill(scaleX, scaleY, scaleX + pixels + 1, scaleY + 1, 0xFFE3E7EE);
        gui.fill(scaleX, scaleY - 2, scaleX + 1, scaleY + 3, 0xFFE3E7EE);
        gui.fill(scaleX + pixels, scaleY - 2, scaleX + pixels + 1, scaleY + 3, 0xFFE3E7EE);
        gui.fill(0, 0, width, 34, 0xB511151C);
        gui.drawCenteredString(font, title, width / 2, 7, PICKED);
        gui.drawCenteredString(font, text(aim == CAST_SPELL ? "aim_spell" : aim == BREATH ? "aim_breath" : aim == MOVE ? "aim_move" : aim == ATTACK ? "aim_attack" : "controls"), width / 2, 21, 0xFFE3E7EE);
        refreshButtons();
        for (int y = -15; y <= 15; y++) {
            int dx = (int)Math.sqrt(225 - y * y);
            gui.fill(24 - dx, height - 22 + y, 25 + dx, height - 21 + y, commandsOpen ? 0xFF846A43 : 0xED303B4B);
        }
        gui.drawCenteredString(font, commandsOpen ? "−" : "+", 24, height - 26, PICKED);
        super.render(gui, mouseX, mouseY, partialTick);
        if (menuOpen()) {
            int w = menuWidth();
            gui.fill(menuX, menuY, menuX + w, menuY + menuHeight(), 0xFB171E29);
            gui.renderOutline(menuX, menuY, w, menuHeight(), PICKED);
            gui.drawString(font, text(spells == null ? "deploy_menu" : "spell_magic"), menuX + 5, menuY + 5, PICKED);
            if (optionCount() == 0) gui.drawString(font, text(spells == null ? "deploy_empty" : "spell_empty"), menuX + 5, menuY + 23, OTHER);
            for (int row = 0; row < menuRows() && row + scroll < optionCount(); row++) {
                int y = menuY + (row + 1) * 18;
                if (inMenu(mouseX, mouseY) && mouseY >= y && mouseY < y + 18) {
                    gui.fill(menuX + 1, y, menuX + w - 1, y + 18, 0xFF3A4A61);
                }
                var name = spells == null ? deployment.get(row + scroll).name()
                        : Component.translatable(spells.get(row + scroll).name()).getString() + " · " + spells.get(row + scroll).level();
                gui.drawString(font, font.plainSubstrByWidth(name.isBlank() ? "—" : name, w - 10), menuX + 5, y + 5, 0xFFE3E7EE);
            }
        }
    }

    private void drawBoundary(GuiGraphics gui) {
        if (frame == null) return;
        double x = center.getX() - SIZE / 2, y = center.getY(), z = center.getZ() - SIZE / 2;
        Vec3 nw = frame.project(new Vec3(x, y, z));
        Vec3 ne = frame.project(new Vec3(x + SIZE, y, z));
        Vec3 se = frame.project(new Vec3(x + SIZE, y, z + SIZE));
        Vec3 sw = frame.project(new Vec3(x, y, z + SIZE));
        line(gui, nw, ne);
        line(gui, ne, se);
        line(gui, se, sw);
        line(gui, sw, nw);
    }

    private static void line(GuiGraphics gui, Vec3 from, Vec3 to) {
        if (from == null || to == null) return;
        double dx = to.x - from.x, dy = to.y - from.y;
        gui.pose().pushPose();
        gui.pose().translate(from.x, from.y, 0);
        gui.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        gui.fill(0, 0, (int) Math.ceil(Math.hypot(dx, dy)), 1, 0xCFFFE09F);
        gui.pose().popPose();
    }
}

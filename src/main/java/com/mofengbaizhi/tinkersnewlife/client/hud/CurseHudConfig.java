package com.mofengbaizhi.tinkersnewlife.client.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 咒术 HUD 的位置/宽度存储（<b>独立小文件</b>，由游戏内拖动界面写入）。
 *
 * <p>为什么不放 Forge 主配置：主配置是 COMMON 类型、由 Forge 统一管理写回时机，
 * 游戏内频繁拖动时直接改它容易和 Forge 的写回打架；这里用一个自己的
 * {@code config/mofengbaizhi/curse_hud.json}，读写完全可控、也能手改。
 */
public final class CurseHudConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FMLPaths.CONFIGDIR.get().resolve("mofengbaizhi/curse_hud.json");

    public static boolean enabled = true;
    public static int x = 6;
    public static int y = 6;
    public static int width = 104;

    /**
     * 星象仪信息块的位置（<b>可独立拖动</b> ✓ 用户口径 ✓）。
     * <p>只有佩戴星象仪时才出现 ⇒ 用独立位置，免得跟咒力条挤在一起 ✓。
     * 默认放在咒力条下方（y=46）✓ 不与默认布局重叠 ✓。
     */
    public static int planetariumX = 6;
    public static int planetariumY = 46;
    public static int spellX = -1;
    public static int spellY = -1;

    /**
     * §818 <b>「心」的 HUD 显示开关</b>（用户口径：在 HUD 调整界面里自由开关 ✓ 默认开 ✓）。
     * <p>与 {@link #enabled}（咒力条）各管各的 ✓ —— 关掉这个只影响那颗心的图标 ✓。
     */
    public static boolean conscienceHud = true;

    private static boolean loaded = false;

    private CurseHudConfig() {}

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        load();
    }

    public static void load() {
        try {
            if (!Files.exists(PATH)) return;
            String text = Files.readString(PATH, StandardCharsets.UTF_8);
            JsonObject o = JsonParser.parseString(text).getAsJsonObject();
            if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
            if (o.has("x")) x = o.get("x").getAsInt();
            if (o.has("y")) y = o.get("y").getAsInt();
            if (o.has("width")) width = o.get("width").getAsInt();
            if (o.has("planetarium_x")) planetariumX = o.get("planetarium_x").getAsInt();
            if (o.has("planetarium_y")) planetariumY = o.get("planetarium_y").getAsInt();
            if (o.has("spell_x")) spellX = o.get("spell_x").getAsInt();
            if (o.has("spell_y")) spellY = o.get("spell_y").getAsInt();
            if (o.has("conscience_hud")) conscienceHud = o.get("conscience_hud").getAsBoolean();
        } catch (Throwable t) {
            TinkersNewlife.LOGGER.warn("[咒术HUD] 读取 curse_hud.json 失败，使用默认位置: {}", t.toString());
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", enabled);
            o.addProperty("x", x);
            o.addProperty("y", y);
            o.addProperty("width", width);
            o.addProperty("planetarium_x", planetariumX);
            o.addProperty("planetarium_y", planetariumY);
            o.addProperty("spell_x", spellX);
            o.addProperty("spell_y", spellY);
            o.addProperty("conscience_hud", conscienceHud);
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(o), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            TinkersNewlife.LOGGER.warn("[咒术HUD] 写入 curse_hud.json 失败: {}", t.toString());
        }
    }

    public static int spellCenterX(int value, int width) {
        return width < 34 ? width / 2 : Math.max(17, Math.min(width - 17, value < 0 ? width - 25 : value));
    }

    public static int spellCenterY(int value, int height) {
        return height < 132 ? height / 2 : Math.max(66, Math.min(height - 66, value < 0 ? height / 2 : value));
    }

    public static int getSpellX(int width) {
        ensureLoaded();
        return spellCenterX(spellX, width);
    }

    public static int getSpellY(int height) {
        ensureLoaded();
        return spellCenterY(spellY, height);
    }

    public static boolean isEnabled() {
        ensureLoaded();
        return enabled;
    }

    public static int getX() {
        ensureLoaded();
        return x;
    }

    public static int getY() {
        ensureLoaded();
        return y;
    }

    public static int getWidth() {
        ensureLoaded();
        return width;
    }

    /** §818 「心」的 HUD 是否显示（默认开 ✓ 在咒术 HUD 调整界面里开关 ✓） */
    public static boolean isConscienceHudEnabled() {
        ensureLoaded();
        return conscienceHud;
    }

    /** 星象仪信息块的位置（独立拖动 ✓） */
    public static int getPlanetariumX() {
        ensureLoaded();
        return planetariumX;
    }

    public static int getPlanetariumY() {
        ensureLoaded();
        return planetariumY;
    }
}

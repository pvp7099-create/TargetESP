package com.targetesp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TargetESPConfig {
    public enum Style {
        CIRCLE("Circle"), GHOSTS("Ghosts"), SQUARE("Square");

        public final String label;
        Style(String label) { this.label = label; }

        public Style next() {
            Style[] v = values();
            return v[(ordinal() + 1) % v.length];
        }
    }

    public static final String[] COLOR_NAMES = {"White", "Purple", "Blue", "Green", "Red", "Pink", "Yellow"};
    public static final float[][] COLORS = {
            {1.00f, 1.00f, 1.00f}, // White
            {0.65f, 0.25f, 1.00f}, // Purple
            {0.20f, 0.45f, 1.00f}, // Blue
            {0.15f, 1.00f, 0.35f}, // Green
            {1.00f, 0.15f, 0.15f}, // Red
            {1.00f, 0.40f, 0.75f}, // Pink
            {1.00f, 0.92f, 0.20f}  // Yellow
    };

    public static Style style = Style.CIRCLE;
    public static int color = 1;
    public static float glow = 1.0f;   // 0.2 - 2.0
    public static float speed = 1.0f;  // 0.2 - 3.0

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data {
        String style = "CIRCLE";
        int color = 1;
        float glow = 1.0f;
        float speed = 1.0f;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("targetesp.json");
    }

    public static void load() {
        try {
            Path p = path();
            if (!Files.exists(p)) { save(); return; }
            try (Reader r = Files.newBufferedReader(p)) {
                Data d = GSON.fromJson(r, Data.class);
                if (d == null) return;
                try { style = Style.valueOf(d.style); } catch (Exception ignored) { style = Style.CIRCLE; }
                color = Math.max(0, Math.min(COLORS.length - 1, d.color));
                glow = Math.max(0.2f, Math.min(2.0f, d.glow));
                speed = Math.max(0.2f, Math.min(3.0f, d.speed));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void save() {
        try {
            Data d = new Data();
            d.style = style.name();
            d.color = color;
            d.glow = glow;
            d.speed = speed;
            try (Writer w = Files.newBufferedWriter(path())) {
                GSON.toJson(d, w);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private TargetESPConfig() {}
}

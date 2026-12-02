package com.targetesp;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class TargetESPRenderer {
    private static final double RANGE = 24.0;
    private static final int SEG = 48;
    private static final float TAU = (float) (Math.PI * 2.0);

    private static Entity shown;
    private static float fade;
    private static long lastNs = System.nanoTime();

    private TargetESPRenderer() {}

    // ------------------------------------------------------------------ target

    private static Entity findTarget(MinecraftClient mc, float td) {
        PlayerEntity player = mc.player;
        Vec3d start = player.getCameraPosVec(td);
        Vec3d dir = player.getRotationVec(td);
        Vec3d end = start.add(dir.multiply(RANGE));

        // Walls block the target -> no ESP through blocks
        HitResult blockHit = mc.world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getPos();
        }
        double maxSq = start.squaredDistanceTo(end);
        Box box = player.getBoundingBox().stretch(dir.multiply(RANGE)).expand(1.0);

        EntityHitResult hit = ProjectileUtil.raycast(player, start, end, box,
                e -> e instanceof LivingEntity
                        && e != player
                        && e.isAlive()
                        && !e.isSpectator()
                        && !(e instanceof ArmorStandEntity)
                        && !e.isInvisibleTo(player),   // no invisible players/mobs
                maxSq);

        return hit == null ? null : hit.getEntity();
    }

    // ------------------------------------------------------------------ render

    public static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || ctx.matrixStack() == null) return;

        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNs) / 1.0e9f);
        lastNs = now;

        float td = mc.getRenderTickCounter().getTickDelta(true);

        Entity t = findTarget(mc, td);
        if (t != null) {
            shown = t;
            fade = Math.min(1f, fade + dt * 6f);
        } else {
            fade = Math.max(0f, fade - dt * 4f);
        }

        if (shown == null || fade <= 0.001f || shown.isRemoved() || !shown.isAlive()
                || shown.isInvisibleTo(mc.player)) {
            if (fade <= 0.001f || (shown != null && (shown.isRemoved() || !shown.isAlive()))) shown = null;
            return;
        }

        Camera cam = ctx.camera();
        Vec3d cp = cam.getPos();
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();

        double ex = MathHelper.lerp(td, shown.prevX, shown.getX()) - cp.x;
        double ey = MathHelper.lerp(td, shown.prevY, shown.getY()) - cp.y;
        double ez = MathHelper.lerp(td, shown.prevZ, shown.getZ()) - cp.z;
        float w = shown.getWidth();
        float h = shown.getHeight();

        float time = (now / 1.0e9f % 100000f) * TargetESPConfig.speed;
        float pulse = 0.5f + 0.5f * MathHelper.sin(time * 2.5f);
        float[] rgb = TargetESPConfig.COLORS[TargetESPConfig.color];
        float glow = TargetESPConfig.glow;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();     // walls hide the effect
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        float baseAlpha = fade * (0.55f + 0.45f * pulse) * Math.min(1f, 0.45f + 0.4f * glow);
        float core = 0.015f + 0.012f * glow;
        float glowW = 0.05f + 0.07f * glow;
        float radius = w * 0.5f + 0.3f;

        switch (TargetESPConfig.style) {
            case CIRCLE, SQUARE -> {
                boolean square = TargetESPConfig.style == TargetESPConfig.Style.SQUARE;
                for (int k = 0; k < 3; k++) {
                    float lag = k * 0.4f;
                    float yy = (float) ey + h * (0.5f + 0.5f * MathHelper.sin(time * 1.6f - lag));
                    float a = baseAlpha * (1f - k * 0.35f);
                    float r = radius * (1f + 0.08f * pulse);
                    if (square) {
                        polyRing(b, m, (float) ex, yy, (float) ez, 4, time * 1.4f - lag + 0.785f,
                                r * 1.15f, core, glowW, rgb, a);
                    } else {
                        polyRing(b, m, (float) ex, yy, (float) ez, SEG, 0f, r, core, glowW, rgb, a);
                    }
                }
            }
            case GHOSTS -> {
                Vector3f right = new Vector3f(1, 0, 0).rotate(cam.getRotation());
                Vector3f up = new Vector3f(0, 1, 0).rotate(cam.getRotation());
                int trail = 14;
                for (int g = 0; g < 3; g++) {
                    for (int k = 0; k < trail; k++) {
                        float tt = time * 2.2f - k * 0.06f;
                        float ang = tt + g * (TAU / 3f);
                        float hy = h * (0.5f + 0.4f * MathHelper.sin(tt * 1.3f + g * 2f));
                        float px = (float) ex + MathHelper.cos(ang) * radius;
                        float py = (float) ey + hy;
                        float pz = (float) ez + MathHelper.sin(ang) * radius;
                        float f = 1f - k / (float) trail;
                        float size = (0.10f + 0.12f * glow) * f * (0.8f + 0.4f * pulse);
                        disc(b, m, px, py, pz, size, right, up, rgb, fade * f * Math.min(1f, 0.5f + 0.4f * glow));
                    }
                }
            }
        }

        BuiltBuffer built = b.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------ shapes

    /** Soft glowing polygon ring in the XZ plane (circle when sides is large, square when 4). */
    private static void polyRing(BufferBuilder b, Matrix4f m, float cx, float cy, float cz,
                                 int sides, float rot, float radius, float core, float glowW,
                                 float[] rgb, float alpha) {
        float[] radii = {
                Math.max(0f, radius - core - glowW), radius - core, radius + core, radius + core + glowW
        };
        float[] alphas = {0f, alpha, alpha, 0f};

        for (int i = 0; i < sides; i++) {
            float a0 = rot + i * TAU / sides;
            float a1 = rot + (i + 1) * TAU / sides;
            float c0 = MathHelper.cos(a0), s0 = MathHelper.sin(a0);
            float c1 = MathHelper.cos(a1), s1 = MathHelper.sin(a1);
            for (int k = 0; k < 3; k++) {
                float r0 = radii[k], r1 = radii[k + 1];
                float al0 = alphas[k], al1 = alphas[k + 1];
                b.vertex(m, cx + c0 * r0, cy, cz + s0 * r0).color(rgb[0], rgb[1], rgb[2], al0);
                b.vertex(m, cx + c0 * r1, cy, cz + s0 * r1).color(rgb[0], rgb[1], rgb[2], al1);
                b.vertex(m, cx + c1 * r1, cy, cz + s1 * r1).color(rgb[0], rgb[1], rgb[2], al1);
                b.vertex(m, cx + c1 * r0, cy, cz + s1 * r0).color(rgb[0], rgb[1], rgb[2], al0);
            }
        }
    }

    /** Camera-facing soft glow disc (bright center fading to transparent). */
    private static void disc(BufferBuilder b, Matrix4f m, float x, float y, float z, float size,
                             Vector3f right, Vector3f up, float[] rgb, float alpha) {
        int n = 10;
        for (int i = 0; i < n; i++) {
            float a0 = i * TAU / n, a1 = (i + 1) * TAU / n;
            float c0 = MathHelper.cos(a0) * size, s0 = MathHelper.sin(a0) * size;
            float c1 = MathHelper.cos(a1) * size, s1 = MathHelper.sin(a1) * size;

            float x0 = x + right.x * c0 + up.x * s0, y0 = y + right.y * c0 + up.y * s0, z0 = z + right.z * c0 + up.z * s0;
            float x1 = x + right.x * c1 + up.x * s1, y1 = y + right.y * c1 + up.y * s1, z1 = z + right.z * c1 + up.z * s1;

            b.vertex(m, x, y, z).color(rgb[0], rgb[1], rgb[2], alpha);
            b.vertex(m, x0, y0, z0).color(rgb[0], rgb[1], rgb[2], 0f);
            b.vertex(m, x1, y1, z1).color(rgb[0], rgb[1], rgb[2], 0f);
            b.vertex(m, x1, y1, z1).color(rgb[0], rgb[1], rgb[2], 0f);
        }
    }
}

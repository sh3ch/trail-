package com.example.sandevistan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class AfterimageManager {
    private static final long LIFETIME_MS = 520L;
    private static final double MIN_STEP_SQ = 0.045D;
    private static final long MIN_INTERVAL_MS = 32L;
    private static final int MAX_GHOSTS = 96;

    // Неоновая палитра в стиле Сандевистана из Cyberpunk: Edgerunners
    private static final int[] PALETTE = new int[] {
            0x00F5D4, // неоновый циан
            0x2BF06B, // кислотно-зелёный
            0xFFE600, // электрический жёлтый
            0xFF3399, // горячий розовый / маджента
            0x3B82FF  // холодный синий
    };

    private static final Deque<Snapshot> GHOSTS = new ArrayDeque<>();
    private static final Map<UUID, Long> LAST_SPAWN_MS = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static int colorCursor = 0;

    private AfterimageManager() {
    }

    public static void clear() {
        GHOSTS.clear();
        LAST_SPAWN_MS.clear();
        LAST_POS.clear();
        colorCursor = 0;
    }

    public static void recordPlayer(Player player) {
        long now = System.currentTimeMillis();
        UUID id = player.getUUID();
        Vec3 pos = player.position();

        Vec3 prevPos = LAST_POS.get(id);
        Long prevTime = LAST_SPAWN_MS.get(id);
        if (prevPos != null && prevTime != null) {
            if (now - prevTime < MIN_INTERVAL_MS) {
                return;
            }
            if (pos.distanceToSqr(prevPos) < MIN_STEP_SQ) {
                return;
            }
        }

        LAST_POS.put(id, pos);
        LAST_SPAWN_MS.put(id, now);

        int rgb = PALETTE[colorCursor % PALETTE.length];
        colorCursor++;

        float phase = (float) (player.tickCount * 0.55F);
        float swing = Mth.sin(phase) * 0.52F;

        GHOSTS.addLast(new Snapshot(
                pos.x,
                pos.y,
                pos.z,
                player.yBodyRot,
                player.getYRot(),
                player.getXRot(),
                swing,
                player.isCrouching(),
                rgb,
                now
        ));

        while (GHOSTS.size() > MAX_GHOSTS) {
            GHOSTS.removeFirst();
        }
    }

    public static void renderAll(PoseStack poseStack, Vec3 cameraPos) {
        if (GHOSTS.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        Iterator<Snapshot> it = GHOSTS.iterator();
        while (it.hasNext()) {
            if (now - it.next().createdMs >= LIFETIME_MS) {
                it.remove();
            }
        }
        if (GHOSTS.isEmpty()) {
            return;
        }

        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());

        for (Snapshot g : GHOSTS) {
            float progress = (now - g.createdMs) / (float) LIFETIME_MS;
            float alpha = Mth.clamp((1.0F - progress) * 0.58F, 0.0F, 0.58F);
            if (alpha <= 0.01F) {
                continue;
            }

            int r = (g.rgb >> 16) & 0xFF;
            int gr = (g.rgb >> 8) & 0xFF;
            int b = g.rgb & 0xFF;
            int a = (int) (alpha * 255.0F);

            float crouchOffset = g.crouching ? -0.18F : 0.0F;
            float bodyRad = -g.bodyYaw * ((float) Math.PI / 180.0F);

            poseStack.pushPose();
            poseStack.translate(g.x - cameraPos.x, g.y - cameraPos.y, g.z - cameraPos.z);

            // Поворот корпуса по направлению движения
            poseStack.mulPose(new org.joml.Quaternionf().rotateY(bodyRad));

            // Ноги с шагом
            drawPart(poseStack, consumer, -0.10F, 0.0F, 0.0F, 0.19F, 0.72F + crouchOffset, 0.19F, g.limbSwing, r, gr, b, a);
            drawPart(poseStack, consumer, 0.10F, 0.0F, 0.0F, 0.19F, 0.72F + crouchOffset, 0.19F, -g.limbSwing, r, gr, b, a);

            // Торс
            drawBox(poseStack.last().pose(), consumer, -0.22F, 0.72F + crouchOffset, -0.11F, 0.22F, 1.40F + crouchOffset, 0.11F, r, gr, b, a);

            // Руки в противофазе
            drawPart(poseStack, consumer, -0.32F, 0.74F + crouchOffset, 0.0F, 0.17F, 0.66F, 0.17F, -g.limbSwing * 0.9F, r, gr, b, a);
            drawPart(poseStack, consumer, 0.32F, 0.74F + crouchOffset, 0.0F, 0.17F, 0.66F, 0.17F, g.limbSwing * 0.9F, r, gr, b, a);

            // Голова
            float headRelYaw = -(g.headYaw - g.bodyYaw) * ((float) Math.PI / 180.0F);
            float headPitch = g.headPitch * ((float) Math.PI / 180.0F);
            poseStack.pushPose();
            poseStack.translate(0.0F, 1.42F + crouchOffset, 0.0F);
            poseStack.mulPose(new org.joml.Quaternionf().rotateY(headRelYaw).rotateX(headPitch));
            drawBox(poseStack.last().pose(), consumer, -0.22F, 0.0F, -0.22F, 0.22F, 0.44F, 0.22F, r, gr, b, a);
            poseStack.popPose();

            poseStack.popPose();
        }

        buffers.endBatch(RenderType.debugQuads());
    }

    private static void drawPart(
            PoseStack poseStack,
            VertexConsumer consumer,
            float cx,
            float baseY,
            float cz,
            float w,
            float h,
            float d,
            float rotX,
            int r,
            int g,
            int b,
            int a
    ) {
        poseStack.pushPose();
        poseStack.translate(cx, baseY + h, cz);
        poseStack.mulPose(new org.joml.Quaternionf().rotateX(rotX));
        drawBox(poseStack.last().pose(), consumer, -w * 0.5F, -h, -d * 0.5F, w * 0.5F, 0.0F, d * 0.5F, r, g, b, a);
        poseStack.popPose();
    }

    private static void drawBox(
            Matrix4f m,
            VertexConsumer vc,
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            int r,
            int g,
            int b,
            int a
    ) {
        // Передняя грань (z1)
        quad(m, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
        // Задняя грань (z0)
        quad(m, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a);
        // Левая грань (x0)
        quad(m, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
        // Правая грань (x1)
        quad(m, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a);
        // Верхняя грань (y1)
        quad(m, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a);
        // Нижняя грань (y0)
        quad(m, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
    }

    private static void quad(
            Matrix4f m,
            VertexConsumer vc,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float dx, float dy, float dz,
            int r, int g, int b, int a
    ) {
        vc.addVertex(m, ax, ay, az).setColor(r, g, b, a);
        vc.addVertex(m, bx, by, bz).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, cz).setColor(r, g, b, a);
        vc.addVertex(m, dx, dy, dz).setColor(r, g, b, a);
    }

    private record Snapshot(
            double x,
            double y,
            double z,
            float bodyYaw,
            float headYaw,
            float headPitch,
            float limbSwing,
            boolean crouching,
            int rgb,
            long createdMs
    ) {
    }
}

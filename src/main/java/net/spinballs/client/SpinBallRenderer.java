package net.spinballs.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.util.Identifier;
import net.spinballs.SpinBallsMod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Renders either the steel ball or wrecking ball entity as an animated
 * quad billboard (always faces camera) using the 16x1024 spritesheet.
 *
 * 64 frames, cycling every 2 ticks (32 FPS animation).
 * The ball also visually spins (rotates on its own axis).
 */
public class SpinBallRenderer extends EntityRenderer<ThrownItemEntity> {

    private static final Identifier STEEL_TEX    =
        new Identifier(SpinBallsMod.MOD_ID, "textures/entity/steel_ball_spin.png");
    private static final Identifier WRECKING_TEX =
        new Identifier(SpinBallsMod.MOD_ID, "textures/entity/wrecking_ball_spin.png");

    private static final int   FRAME_COUNT      = 16;
    private static final int   TICKS_PER_FRAME  = 2;   // advance every 2 game ticks
    private static final float FRAME_HEIGHT_UV  = 1f / FRAME_COUNT; // 1/16 of texture height

    private final boolean isWrecking;

    public SpinBallRenderer(EntityRendererFactory.Context ctx, boolean isWrecking) {
        super(ctx);
        this.isWrecking = isWrecking;
    }

    @Override
    public Identifier getTexture(ThrownItemEntity entity) {
        return isWrecking ? WRECKING_TEX : STEEL_TEX;
    }

    @Override
    public void render(ThrownItemEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {

        matrices.push();

        // ── Billboard: face the camera ──────────────────────────────────────
        Quaternionf camRot = new Quaternionf(dispatcher.camera.getRotation());
        matrices.multiply(camRot);

        // ── Scale: wrecking ball is bigger ──────────────────────────────────
        float scale = isWrecking ? 0.6f : 0.4f;
        matrices.scale(scale, scale, scale);

        // ── Spin rotation (visual only) ─────────────────────────────────────
        float spinAngle = (entity.age + tickDelta) * (isWrecking ? 18f : 28f);
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(spinAngle));

        // ── Animation frame ──────────────────────────────────────────────────
        int frame = (entity.age / TICKS_PER_FRAME) % FRAME_COUNT;
        float v0  = frame * FRAME_HEIGHT_UV;
        float v1  = v0 + FRAME_HEIGHT_UV;

        // ── Render quad ──────────────────────────────────────────────────────
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumer vc = vertexConsumers.getBuffer(
            RenderLayer.getEntityTranslucent(getTexture(entity)));

        float h = 0.5f; // half-size of quad

        // Quad verts: bottom-left, bottom-right, top-right, top-left
        // UV: u goes 0→1 (full 16px width), v goes v0→v1 (one frame)
        vc.vertex(matrix, -h, -h, 0).color(255,255,255,255).texture(0f, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0,0,1).next();
        vc.vertex(matrix,  h, -h, 0).color(255,255,255,255).texture(1f, v1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0,0,1).next();
        vc.vertex(matrix,  h,  h, 0).color(255,255,255,255).texture(1f, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0,0,1).next();
        vc.vertex(matrix, -h,  h, 0).color(255,255,255,255).texture(0f, v0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0,0,1).next();

        matrices.pop();

        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }
}

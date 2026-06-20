package net.spinballs.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.spinballs.SpinBallsMod;

public class SpinBallsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Register animated sprite renderers
        EntityRendererRegistry.register(SpinBallsMod.STEEL_BALL_ENTITY,
            ctx -> new SpinBallRenderer(ctx, false));
        EntityRendererRegistry.register(SpinBallsMod.WRECKING_BALL_ENTITY,
            ctx -> new SpinBallRenderer(ctx, true));

        // Register shot meter HUD
        HudRenderCallback.EVENT.register(ShotMeterHud::render);
    }
}

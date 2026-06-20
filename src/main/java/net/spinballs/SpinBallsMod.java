package net.spinballs;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.spinballs.entity.SteelBallEntity;
import net.spinballs.entity.WreckingBallEntity;
import net.spinballs.item.SteelBallItem;
import net.spinballs.item.WreckingBallItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SpinBallsMod implements ModInitializer {

    public static final String MOD_ID = "spinballs";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // ── Packet IDs ──────────────────────────────────────────────────────────
    /** Client → Server: player released the charge meter.
     *  float accuracy, boolean isSteelBall */
    public static final Identifier THROW_PACKET = new Identifier(MOD_ID, "throw");

    // ── Entity types ────────────────────────────────────────────────────────
    public static EntityType<SteelBallEntity>    STEEL_BALL_ENTITY;
    public static EntityType<WreckingBallEntity> WRECKING_BALL_ENTITY;

    // ── Items ───────────────────────────────────────────────────────────────
    public static Item STEEL_BALL;
    public static Item WRECKING_BALL;

    @Override
    public void onInitialize() {

        // Entity types
        STEEL_BALL_ENTITY = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(MOD_ID, "steel_ball"),
            FabricEntityTypeBuilder.<SteelBallEntity>create(SpawnGroup.MISC, SteelBallEntity::new)
                .dimensions(EntityDimensions.fixed(0.3f, 0.3f))
                .trackRangeBlocks(64).trackedUpdateRate(3).build()
        );

        WRECKING_BALL_ENTITY = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(MOD_ID, "wrecking_ball"),
            FabricEntityTypeBuilder.<WreckingBallEntity>create(SpawnGroup.MISC, WreckingBallEntity::new)
                .dimensions(EntityDimensions.fixed(0.5f, 0.5f))
                .trackRangeBlocks(64).trackedUpdateRate(3).build()
        );

        // Items
        STEEL_BALL = Registry.register(
            Registries.ITEM,
            new Identifier(MOD_ID, "steel_ball"),
            new SteelBallItem(new Item.Settings().maxCount(1).maxDamage(0))
        );

        WRECKING_BALL = Registry.register(
            Registries.ITEM,
            new Identifier(MOD_ID, "wrecking_ball"),
            new WreckingBallItem(new Item.Settings().maxCount(1).maxDamage(0))
        );

        // Server packet handler
        ServerPlayNetworking.registerGlobalReceiver(THROW_PACKET, (server, player, handler, buf, sender) -> {
            float   accuracy    = buf.readFloat();
            boolean isSteelBall = buf.readBoolean();
            server.execute(() -> {
                if (isSteelBall) SteelBallItem.serverThrow(player, accuracy);
                else             WreckingBallItem.serverThrow(player, accuracy);
            });
        });

        // Add to the vanilla Combat creative tab so players can find them easily
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(STEEL_BALL);
            entries.add(WRECKING_BALL);
        });

        LOGGER.info("[SpinBalls] Gyro and Wekapipo have entered the world.");
    }
}

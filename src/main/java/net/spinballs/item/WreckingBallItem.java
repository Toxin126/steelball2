package net.spinballs.item;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;
import net.spinballs.SpinBallsMod;
import net.spinballs.entity.WreckingBallEntity;
import net.spinballs.util.ChargeMeter;
import net.spinballs.util.CooldownTracker;

public class WreckingBallItem extends Item {

    public WreckingBallItem(Settings s) { super(s); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        long tick = world.getTime();

        if (CooldownTracker.isOnCooldown(user.getUuid(), false, tick)) {
            if (world.isClient) {
                int rem = CooldownTracker.getRemainingTicks(user.getUuid(), false, tick);
                user.sendMessage(Text.literal("§6⏱ Wrecking Ball: " + String.format("%.1f", rem / 20f) + "s"), true);
            }
            return TypedActionResult.fail(stack);
        }

        if (world.isClient) ChargeMeter.startCharge(user, false);
        user.setCurrentHand(hand);
        return TypedActionResult.consume(stack);
    }

    @Override public UseAction getUseAction(ItemStack s) { return UseAction.BOW; }
    @Override public int getMaxUseTime(ItemStack s)      { return 72000; }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, net.minecraft.entity.LivingEntity entity, int remaining) {
        if (!world.isClient) return;
        if (!(entity instanceof PlayerEntity user)) return;

        ChargeMeter.State state = ChargeMeter.getState(user);
        if (state == null) return;
        long tick = world.getTime();

        if (state.isFizzled(tick)) {
            ChargeMeter.clearState(user);
            user.sendMessage(Text.literal("§7✗ Wrecking Ball crashes to the ground"), true);
            world.playSound(user, user.getX(), user.getY(), user.getZ(),
                SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.5f, 0.7f);
            return;
        }

        float accuracy = state.getAccuracy(tick);
        ChargeMeter.clearState(user);

        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeFloat(accuracy);
        buf.writeBoolean(false);
        ClientPlayNetworking.send(SpinBallsMod.THROW_PACKET, buf);
    }

    public static void serverThrow(ServerPlayerEntity player, float accuracy) {
        World world = player.getWorld();
        ItemStack stack = SteelBallItem.findStack(player, SpinBallsMod.WRECKING_BALL);
        if (stack == null) return;

        CooldownTracker.setCooldown(player.getUuid(), false, world.getTime());
        if (accuracy < 0) return;

        // Damage: perfect≈0 → 15dmg, worst≈1 → 4dmg
        float damage = 4f + (1f - accuracy) * 11f;

        // Heavy throw sound
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.PLAYERS, 1f, 0.6f);

        WreckingBallEntity ball = new WreckingBallEntity(world, player, damage, accuracy);
        ball.setVelocity(player, player.getPitch(), player.getYaw(), 0f, 2.0f, 0.4f);
        world.spawnEntity(ball);

        // The ball always returns to the owner's inventory on its own —
        // remove it from the hand for now so it isn't duplicated while in flight.
        if (!player.getAbilities().creativeMode) stack.decrement(1);

        String tier = accuracy < 0.15f ? "§a✦ PERFECT!" : accuracy < 0.4f ? "§e● Good" : "§c○ Off";
        player.sendMessage(Text.literal(tier + String.format(" §7%.0f dmg", damage)), true);
    }
}

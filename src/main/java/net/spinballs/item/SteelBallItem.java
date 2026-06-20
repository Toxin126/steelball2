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
import net.spinballs.entity.SteelBallEntity;
import net.spinballs.util.ChargeMeter;
import net.spinballs.util.CooldownTracker;

public class SteelBallItem extends Item {

    public SteelBallItem(Settings s) { super(s); }

    // ── Hold right-click → start charging ──────────────────────────────────
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        long tick = world.getTime();

        if (CooldownTracker.isOnCooldown(user.getUuid(), true, tick)) {
            if (world.isClient) {
                int rem = CooldownTracker.getRemainingTicks(user.getUuid(), true, tick);
                user.sendMessage(Text.literal("§c⏱ " + String.format("%.1f", rem / 20f) + "s"), true);
            }
            return TypedActionResult.fail(stack);
        }

        if (world.isClient) ChargeMeter.startCharge(user, true);
        user.setCurrentHand(hand);
        return TypedActionResult.consume(stack);
    }

    @Override public UseAction getUseAction(ItemStack s) { return UseAction.BOW; }
    @Override public int getMaxUseTime(ItemStack s)      { return 72000; }

    // ── Release → read meter, send packet ───────────────────────────────────
    @Override
    public void onStoppedUsing(ItemStack stack, World world, net.minecraft.entity.LivingEntity entity, int remaining) {
        if (!world.isClient) return;
        if (!(entity instanceof PlayerEntity user)) return;

        ChargeMeter.State state = ChargeMeter.getState(user);
        if (state == null) return;
        long tick = world.getTime();

        if (state.isFizzled(tick)) {
            ChargeMeter.clearState(user);
            user.sendMessage(Text.literal("§7✗ Spin lost — released too late"), true);
            world.playSound(user, user.getX(), user.getY(), user.getZ(),
                SoundEvents.BLOCK_WET_GRASS_PLACE, SoundCategory.PLAYERS, 0.5f, 0.5f);
            return;
        }

        float accuracy = state.getAccuracy(tick);
        ChargeMeter.clearState(user);

        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeFloat(accuracy);
        buf.writeBoolean(true);
        ClientPlayNetworking.send(SpinBallsMod.THROW_PACKET, buf);
    }

    // ── Server side ─────────────────────────────────────────────────────────
    public static void serverThrow(ServerPlayerEntity player, float accuracy) {
        World world = player.getWorld();
        ItemStack stack = findStack(player, SpinBallsMod.STEEL_BALL);
        if (stack == null) return;

        CooldownTracker.setCooldown(player.getUuid(), true, world.getTime());
        if (accuracy < 0) return; // fizzled client side

        // Damage: perfect≈0 → 10dmg, worst≈1 → 3dmg
        float damage = 3f + (1f - accuracy) * 7f;

        // Throw sound — pitch scales with accuracy (better = higher pitch)
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS,
            0.8f, 0.8f + (1f - accuracy) * 0.5f);

        SteelBallEntity ball = new SteelBallEntity(world, player, damage);
        ball.setVelocity(player, player.getPitch(), player.getYaw(), 0f, 1.8f, 0.5f);
        world.spawnEntity(ball);

        // The ball always returns to the owner's inventory on its own —
        // remove it from the hand for now so it isn't duplicated while in flight.
        if (!player.getAbilities().creativeMode) stack.decrement(1);

        String tier = accuracy < 0.15f ? "§a✦ PERFECT!" : accuracy < 0.4f ? "§e● Good" : "§c○ Off";
        player.sendMessage(Text.literal(tier + String.format(" §7%.0f dmg", damage)), true);
    }

    public static ItemStack findStack(PlayerEntity p, net.minecraft.item.Item item) {
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isOf(item)) return s;
        }
        return null;
    }
}

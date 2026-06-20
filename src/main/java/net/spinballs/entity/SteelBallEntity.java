package net.spinballs.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.spinballs.SpinBallsMod;

/**
 * Steel Ball projectile — always returns to its owner like a boomerang
 * (no enchantment required; vanilla Loyalty cannot be applied to custom
 * items in 1.20.1, so the return behavior is now built in by default).
 */
public class SteelBallEntity extends ThrownItemEntity {

    private float damage = 6f;
    private boolean returning        = false;
    private int     returnDelayTicks = 20; // brief pause before flying back after a hit
    private int     ticksAlive       = 0;
    private boolean hasHit           = false;

    private static final float  RETURN_SPEED = 0.85f;
    private static final double MAX_RANGE    = 24.0;

    public SteelBallEntity(EntityType<? extends SteelBallEntity> type, World world) {
        super(type, world);
    }

    public SteelBallEntity(World world, PlayerEntity owner, float damage) {
        super(SpinBallsMod.STEEL_BALL_ENTITY, owner, world);
        this.damage = damage;
    }

    @Override
    protected Item getDefaultItem() { return SpinBallsMod.STEEL_BALL; }

    @Override
    public void tick() {
        super.tick();
        ticksAlive++;

        if (getWorld().isClient) { spawnTrail(); return; }

        Entity owner = getOwner();
        if (!(owner instanceof PlayerEntity player) || !player.isAlive()) {
            // No valid owner to return to — let it sit, then despawn naturally
            if (ticksAlive > 200) discard();
            return;
        }

        double dist = getPos().distanceTo(player.getPos());

        if (!returning && (hasHit || dist > MAX_RANGE)) {
            returning = true;
        }

        if (returning) {
            if (returnDelayTicks > 0) {
                returnDelayTicks--;
                setVelocity(getVelocity().multiply(0.6));
            } else {
                flyToOwner(player, dist);
            }
        }
    }

    private void flyToOwner(PlayerEntity player, double dist) {
        if (dist < 1.2) {
            if (!player.isCreative())
                player.getInventory().insertStack(new ItemStack(SpinBallsMod.STEEL_BALL));
            getWorld().playSound(null, getX(), getY(), getZ(),
                SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.6f, 1.2f);
            discard();
            return;
        }
        Vec3d dir = player.getEyePos().subtract(getPos()).normalize().multiply(RETURN_SPEED);
        setVelocity(dir);
        setNoGravity(true);
    }

    private void spawnTrail() {
        double angle = (ticksAlive * 42.0) * Math.PI / 180.0;
        for (int i = 0; i < 2; i++) {
            double a = angle + i * Math.PI;
            getWorld().addParticle(ParticleTypes.CRIT,
                getX() + Math.cos(a) * 0.2, getY() + 0.1, getZ() + Math.sin(a) * 0.2,
                -Math.cos(a) * 0.05, 0, -Math.sin(a) * 0.05);
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        Entity target = hit.getEntity();
        if (target == getOwner()) return;

        if (target instanceof LivingEntity living) {
            living.damage(
                getWorld().getDamageSources().thrownProjectile(this,
                    getOwner() instanceof LivingEntity le ? le : null),
                damage);

            // Spin deflection: knockback is sideways, not just backward
            Vec3d spinKnock = getVelocity().normalize()
                .rotateY((float)(Math.PI / 2))
                .multiply(0.9)
                .add(0, 0.3, 0);
            living.addVelocity(spinKnock.x, spinKnock.y, spinKnock.z);
            living.velocityModified = true;

            getWorld().playSound(null, getX(), getY(), getZ(),
                SoundEvents.BLOCK_ANVIL_HIT, SoundCategory.PLAYERS, 1f, 1.4f);

            if (getWorld() instanceof ServerWorld sw)
                sw.spawnParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ(),
                    12, 0.3, 0.3, 0.3, 0.15);
        }

        hasHit = true;
        returnDelayTicks = 20;
        Vec3d v = getVelocity();
        setVelocity(-v.x * 0.4, v.y * 0.2 + 0.15, -v.z * 0.4);
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        getWorld().playSound(null, getX(), getY(), getZ(),
            SoundEvents.BLOCK_STONE_HIT, SoundCategory.PLAYERS, 0.7f, 1.6f);
        if (getWorld() instanceof ServerWorld sw)
            sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                getX(), getY(), getZ(), 5, 0.1, 0.1, 0.1, 0.05);

        hasHit = true;
        returnDelayTicks = 20;
        Vec3d v = getVelocity();
        switch (hit.getSide()) {
            case UP, DOWN     -> setVelocity(v.x * 0.6, -v.y * 0.5, v.z * 0.6);
            case NORTH, SOUTH -> setVelocity(v.x * 0.6,  v.y * 0.2, -v.z * 0.5);
            case EAST, WEST   -> setVelocity(-v.x * 0.5, v.y * 0.2,  v.z * 0.6);
        }
    }

    @Override
    public boolean isNoGravity() { return returning && returnDelayTicks == 0; }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat("SpinDmg", damage);
        nbt.putBoolean("Returning", returning);
        nbt.putInt("ReturnDelay", returnDelayTicks);
        nbt.putBoolean("HasHit", hasHit);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        damage           = nbt.getFloat("SpinDmg");
        returning        = nbt.getBoolean("Returning");
        returnDelayTicks = nbt.getInt("ReturnDelay");
        hasHit           = nbt.getBoolean("HasHit");
    }
}

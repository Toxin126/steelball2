package net.spinballs.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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
 * Wrecking Ball projectile — heavier and slower to return than the Steel
 * Ball, but hits much harder: blindness, turtle-master slowness, and
 * shield break on impact. Always returns (see SteelBallEntity for why
 * we don't rely on vanilla Loyalty here).
 */
public class WreckingBallEntity extends ThrownItemEntity {

    private float damage   = 8f;
    private float accuracy = 0.5f;
    private boolean returning        = false;
    private int     returnDelayTicks = 30; // heavier ball, longer pause before it flies back
    private int     ticksAlive       = 0;
    private boolean hasHit           = false;

    private static final float  RETURN_SPEED = 0.5f;  // slower than steel ball
    private static final double MAX_RANGE    = 20.0;

    public WreckingBallEntity(EntityType<? extends WreckingBallEntity> type, World world) {
        super(type, world);
    }

    public WreckingBallEntity(World world, PlayerEntity owner, float damage, float accuracy) {
        super(SpinBallsMod.WRECKING_BALL_ENTITY, owner, world);
        this.damage   = damage;
        this.accuracy = accuracy;
    }

    @Override
    protected Item getDefaultItem() { return SpinBallsMod.WRECKING_BALL; }

    @Override
    public void tick() {
        super.tick();
        ticksAlive++;

        if (getWorld().isClient) { spawnTrail(); return; }

        Entity owner = getOwner();
        if (!(owner instanceof PlayerEntity player) || !player.isAlive()) {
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
                setVelocity(getVelocity().multiply(0.55)); // heavier deceleration
            } else {
                flyToOwner(player, dist);
            }
        }
    }

    private void flyToOwner(PlayerEntity player, double dist) {
        if (dist < 1.5) {
            if (!player.isCreative())
                player.getInventory().insertStack(new ItemStack(SpinBallsMod.WRECKING_BALL));
            getWorld().playSound(null, getX(), getY(), getZ(),
                SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.5f, 1.5f);
            discard();
            return;
        }
        Vec3d dir = player.getEyePos().subtract(getPos()).normalize().multiply(RETURN_SPEED);
        setVelocity(dir);
        setNoGravity(true);
    }

    private void spawnTrail() {
        if (ticksAlive % 2 == 0) {
            Vec3d v = getVelocity();
            getWorld().addParticle(ParticleTypes.ELECTRIC_SPARK,
                getX(), getY() + 0.1, getZ(),
                -v.x * 0.3 + (getRandom().nextDouble() - 0.5) * 0.2,
                0.02, -v.z * 0.3 + (getRandom().nextDouble() - 0.5) * 0.2);
            getWorld().addParticle(ParticleTypes.SMOKE,
                getX(), getY(), getZ(), 0, 0.04, 0);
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

            // Shield break
            if (target instanceof PlayerEntity targetPlayer && targetPlayer.isBlocking()) {
                targetPlayer.getItemCooldownManager().set(Items.SHIELD, 100);
                targetPlayer.clearActiveItem();
                getWorld().playSound(null, targetPlayer.getX(), targetPlayer.getY(), targetPlayer.getZ(),
                    SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1f, 1f);
            }

            // Blindness 10s
            living.addStatusEffect(new StatusEffectInstance(
                StatusEffects.BLINDNESS, 200, 0, false, true));

            // Turtle master: Slowness VI + Resistance III, duration scales with accuracy
            int slowTicks = accuracy < 0.2f ? 80 : 60;
            living.addStatusEffect(new StatusEffectInstance(
                StatusEffects.SLOWNESS, slowTicks, 5, false, true));
            living.addStatusEffect(new StatusEffectInstance(
                StatusEffects.MINING_FATIGUE, slowTicks, 2, false, true));

            // Heavy knockback
            Vec3d knock = getVelocity().normalize().multiply(1.6).add(0, 0.5, 0);
            living.addVelocity(knock.x, knock.y, knock.z);
            living.velocityModified = true;

            getWorld().playSound(null, getX(), getY(), getZ(),
                SoundEvents.ENTITY_IRON_GOLEM_HURT, SoundCategory.PLAYERS, 1f, 0.6f);
            getWorld().playSound(null, getX(), getY(), getZ(),
                SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.8f, 0.8f);

            if (getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                    target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ(),
                    1, 0, 0, 0, 0);
                sw.spawnParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ(),
                    20, 0.5, 0.5, 0.5, 0.2);
            }
        }

        hasHit = true;
        returnDelayTicks = 30;
        Vec3d v = getVelocity();
        setVelocity(-v.x * 0.25, v.y * 0.1 + 0.1, -v.z * 0.25);
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        getWorld().playSound(null, getX(), getY(), getZ(),
            SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1f, 0.7f);
        if (getWorld() instanceof ServerWorld sw)
            sw.spawnParticles(ParticleTypes.EXPLOSION,
                getX(), getY(), getZ(), 1, 0.2, 0.2, 0.2, 0);

        hasHit = true;
        returnDelayTicks = 30;
        Vec3d v = getVelocity();
        switch (hit.getSide()) {
            case UP, DOWN     -> setVelocity( v.x * 0.4, -v.y * 0.3,  v.z * 0.4);
            case NORTH, SOUTH -> setVelocity( v.x * 0.4,  v.y * 0.1, -v.z * 0.3);
            case EAST, WEST   -> setVelocity(-v.x * 0.3,  v.y * 0.1,  v.z * 0.4);
        }
    }

    @Override
    public boolean isNoGravity() { return returning && returnDelayTicks == 0; }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat("WBDmg", damage);
        nbt.putFloat("WBAccuracy", accuracy);
        nbt.putBoolean("Returning", returning);
        nbt.putInt("ReturnDelay", returnDelayTicks);
        nbt.putBoolean("HasHit", hasHit);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        damage           = nbt.getFloat("WBDmg");
        accuracy         = nbt.getFloat("WBAccuracy");
        returning        = nbt.getBoolean("Returning");
        returnDelayTicks = nbt.getInt("ReturnDelay");
        hasHit           = nbt.getBoolean("HasHit");
    }
}

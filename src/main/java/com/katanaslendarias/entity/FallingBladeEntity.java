package com.katanaslendarias.entity;

import com.katanaslendarias.combat.KLEffects;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.registry.KLEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A summoned blade that flies (usually falls from a rune circle in the sky) and explodes in light on impact.
 * Small blades rain by the dozen; giant blades crash down like pillars.
 */
public class FallingBladeEntity extends Entity {
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(FallingBladeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> THEME = SynchedEntityData.defineId(FallingBladeEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerId;
    private float damage;
    private float radius;
    private int life;
    private int maxLife = 100;

    public FallingBladeEntity(EntityType<? extends FallingBladeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static FallingBladeEntity create(Level level, LivingEntity owner, Theme theme, Vec3 from, Vec3 velocity, float scale, float damage, float radius) {
        FallingBladeEntity blade = new FallingBladeEntity(KLEntities.FALLING_BLADE.get(), level);
        blade.ownerId = owner.getUUID();
        blade.setPos(from);
        blade.setDeltaMovement(velocity);
        blade.entityData.set(SCALE, scale);
        blade.entityData.set(THEME, theme.ordinal());
        blade.damage = damage;
        blade.radius = radius;
        return blade;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SCALE, 1.0F);
        builder.define(THEME, 0);
    }

    public float getScale() {
        return this.entityData.get(SCALE);
    }

    public Theme getTheme() {
        return Theme.byId(this.entityData.get(THEME));
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 pos = this.position();
        Vec3 vel = this.getDeltaMovement();
        Vec3 next = pos.add(vel);

        if (this.level().isClientSide) {
            com.katanaslendarias.client.fx.FxClient.bladeTrail(pos.subtract(vel.scale(2.5)), pos, this.getScale(), this.getTheme().ordinal());
            this.setPos(next);
            return;
        }

        if (++this.life > this.maxLife) {
            this.discard();
            return;
        }

        HitResult blockHit = this.level().clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            this.setPos(blockHit.getLocation());
            this.impact();
            return;
        }

        float s = this.getScale();
        AABB sweep = this.getBoundingBox().expandTowards(vel).inflate(0.4 + s * 0.15);
        for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, sweep, e -> e.isAlive() && !e.getUUID().equals(this.ownerId))) {
            if (KLEffects.isEnemy(this.getOwner(), target)) {
                this.setPos(target.position());
                this.impact();
                return;
            }
        }

        this.setPos(next);
    }

    @Nullable
    public LivingEntity getOwner() {
        if (this.ownerId != null && this.level() instanceof ServerLevel server && server.getEntity(this.ownerId) instanceof LivingEntity owner) {
            return owner;
        }
        return null;
    }

    private void impact() {
        if (this.level() instanceof ServerLevel server) {
            KLEffects.bladeImpact(server, this.getOwner(), this.getTheme(), this.position(), this.getScale(), this.damage, this.radius);
        }
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double d = 160.0 * Math.max(1.0F, this.getScale() * 0.2F);
        return distance < d * d;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}

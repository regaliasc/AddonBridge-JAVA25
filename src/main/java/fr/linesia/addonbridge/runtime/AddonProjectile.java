package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.script.ScriptRuntime;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.entity.custom.CustomEntity;
import org.powernukkitx.entity.projectile.EntityProjectile;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;

public abstract class AddonProjectile extends EntityProjectile implements CustomEntity {

    public AddonProjectile(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    public AddonProjectile(IChunk chunk, CompoundTag nbt, Entity shootingEntity) {
        super(chunk, nbt, shootingEntity);
    }

    @Override
    public float getWidth() {
        return 0.25f;
    }

    @Override
    public float getHeight() {
        return 0.25f;
    }

    @Override
    public float getGravity() {
        return 0.03f;
    }

    @Override
    protected float getDrag() {
        return 0.01f;
    }

    @Override
    public void onCollideWithEntity(Entity entity) {
        ScriptRuntime runtime = ScriptRuntime.active();
        if (runtime != null) {
            runtime.events().projectileHitEntity(this, entity);
        }
        float damage = damage();
        if (damage > 0 && entity instanceof EntityLiving) {
            EntityDamageEvent event = shootingEntity == null
                    ? new EntityDamageEvent(entity, EntityDamageEvent.DamageCause.PROJECTILE, damage)
                    : new EntityDamageByEntityEvent(shootingEntity, entity,
                            EntityDamageEvent.DamageCause.PROJECTILE, damage);
            entity.attack(event);
        }
        this.close();
    }

    @Override
    protected boolean onCollideWithBlock(Position position, Vector3 motion, Block collisionBlock) {
        ScriptRuntime runtime = ScriptRuntime.active();
        if (runtime != null) {
            runtime.events().projectileHitBlock(this, collisionBlock);
        }
        this.close();
        return true;
    }

    private float damage() {
        var spec = AddonRegistry.entity(getIdentifier());
        return spec == null ? 4f : spec.projectileDamage();
    }
}

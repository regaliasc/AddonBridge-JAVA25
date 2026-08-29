package fr.linesia.addonbridge.runtime;

import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.projectile.EntityProjectile;
import org.powernukkitx.event.entity.ProjectileLaunchEvent;
import org.powernukkitx.level.Location;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.registry.Registries;

public final class Projectiles {

    private Projectiles() {
    }

    public static boolean launch(Player player, String identifier, float power) {
        Location eye = player.getLocation();
        Vector3 direction = player.getDirectionVector();
        Vector3 origin = new Vector3(
                player.getX(),
                player.getY() + player.getEyeHeight() - 0.2,
                player.getZ());

        Entity spawned = Registries.ENTITY.provideEntity(identifier,
                player.getLevel().getChunk(origin.getChunkX(), origin.getChunkZ()),
                Entity.getDefaultNBT(origin, direction, (float) eye.getYaw(), (float) eye.getPitch()));
        if (spawned == null) {
            return false;
        }
        spawned.setMotion(new Vector3(
                direction.x * power,
                direction.y * power,
                direction.z * power));
        if (spawned instanceof EntityProjectile projectile) {
            projectile.shootingEntity = player;
            ProjectileLaunchEvent event = new ProjectileLaunchEvent(projectile, player);
            player.getServer().getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                projectile.close();
                return false;
            }
        }
        spawned.spawnToAll();
        return true;
    }
}

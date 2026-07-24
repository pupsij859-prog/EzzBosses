package qcloudoff.ezzbosses.listeners;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import qcloudoff.ezzbosses.boss.ActiveBoss;
import qcloudoff.ezzbosses.boss.BossManager;

public class BossListener implements Listener {

    private final BossManager bossManager;

    public BossListener(BossManager bossManager) {
        this.bossManager = bossManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        Entity damaged = event.getEntity();
        Entity damager = event.getDamager();

        if (bossManager.isBoss(damaged) && damaged instanceof LivingEntity) {
            ActiveBoss activeBoss = bossManager.getActiveBoss();
            if (activeBoss != null && activeBoss.getEntityUUID().equals(damaged.getUniqueId())) {
                LivingEntity bossEntity = (LivingEntity) damaged;

                Player player = null;
                if (damager instanceof Player) {
                    player = (Player) damager;
                } else if (damager instanceof Projectile) {
                    Projectile projectile = (Projectile) damager;
                    if (projectile.getShooter() instanceof Player) {
                        player = (Player) projectile.getShooter();
                    }
                }

                if (player != null) {
                    activeBoss.addDamage(player, event.getFinalDamage());
                }

                org.bukkit.Bukkit.getScheduler().runTask(
                        org.bukkit.Bukkit.getPluginManager().getPlugin("EzzBosses"),
                        () -> {
                            if (activeBoss.isAlive()) {
                                bossManager.updateBossBar(bossEntity.getHealth());
                            }
                        }
                );
            }
            return;
        }

        if (damaged instanceof Player && bossManager.isBoss(damager)) {
            ActiveBoss activeBoss = bossManager.getActiveBoss();
            if (activeBoss != null && activeBoss.getEntityUUID().equals(damager.getUniqueId())) {
                event.setDamage(activeBoss.getData().getDamage());
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();

        if (!bossManager.isBoss(entity)) return;

        ActiveBoss activeBoss = bossManager.getActiveBoss();
        if (activeBoss == null || !activeBoss.getEntityUUID().equals(entity.getUniqueId())) return;

        event.getDrops().clear();
        event.setDroppedExp(0);

        Player killer = entity.getKiller();

        if (killer == null) {
            EntityDamageEvent lastDamage = entity.getLastDamageCause();
            if (lastDamage instanceof EntityDamageByEntityEvent) {
                Entity lastDamager = ((EntityDamageByEntityEvent) lastDamage).getDamager();
                if (lastDamager instanceof Projectile) {
                    Projectile projectile = (Projectile) lastDamager;
                    if (projectile.getShooter() instanceof Player) {
                        killer = (Player) projectile.getShooter();
                    }
                }
            }
        }

        bossManager.handleBossDeath(killer);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityTarget(EntityTargetEvent event) {
        if (bossManager.isBoss(event.getEntity())) {
            if (event.getTarget() == null && event.getReason() == EntityTargetEvent.TargetReason.FORGOT_TARGET) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onChunkUnload(ChunkUnloadEvent event) {
        ActiveBoss activeBoss = bossManager.getActiveBoss();
        if (activeBoss == null || !activeBoss.isAlive()) return;

        LivingEntity bossEntity = activeBoss.getEntity();
        if (bossEntity == null) return;

        if (bossEntity.getLocation().getChunk().equals(event.getChunk())) {
            event.getChunk().setForceLoaded(true);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        bossManager.addPlayerToBossBar(event.getPlayer());
    }
}

package qcloudoff.ezzbosses.boss;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import qcloudoff.ezzbosses.utils.Utils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ActiveBoss {

    private final BossData data;
    private final UUID entityUUID;
    private final BossBar bossBar;
    private final Map<UUID, Double> damageDealt = new HashMap<>();
    private final Map<UUID, String> playerNames = new HashMap<>();

    public ActiveBoss(BossData data, LivingEntity entity, String bossBarTemplate, BarColor barColor, BarStyle barStyle) {
        this.data = data;
        this.entityUUID = entity.getUniqueId();

        String title = formatBossBarTitle(bossBarTemplate, entity.getHealth());
        this.bossBar = Bukkit.createBossBar(title, barColor, barStyle);
        this.bossBar.setVisible(true);

        for (Player player : Bukkit.getOnlinePlayers()) {
            bossBar.addPlayer(player);
        }
    }

    public void updateBossBar(String template, double currentHealth) {
        double maxHealth = data.getHealth();
        double clamped = Math.max(0, Math.min(currentHealth, maxHealth));

        bossBar.setTitle(formatBossBarTitle(template, clamped));
        bossBar.setProgress(clamped / maxHealth);
    }

    public void addPlayer(Player player) {
        bossBar.addPlayer(player);
    }

    public void remove() {
        bossBar.removeAll();
        bossBar.setVisible(false);

        LivingEntity entity = getEntity();
        if (entity != null && !entity.isDead()) {
            entity.remove();
        }
    }

    public boolean isAlive() {
        LivingEntity entity = getEntity();
        return entity != null && !entity.isDead() && entity.isValid();
    }

    public LivingEntity getEntity() {
        org.bukkit.entity.Entity entity = Bukkit.getEntity(entityUUID);
        if (entity instanceof LivingEntity) {
            return (LivingEntity) entity;
        }
        return null;
    }

    public BossData getData() {
        return data;
    }

    public UUID getEntityUUID() {
        return entityUUID;
    }

    public BossBar getBossBar() {
        return bossBar;
    }

    public void addDamage(Player player, double damage) {
        UUID uuid = player.getUniqueId();
        damageDealt.put(uuid, damageDealt.getOrDefault(uuid, 0.0) + damage);
        playerNames.put(uuid, player.getName());
    }

    public Map<UUID, Double> getDamageDealt() {
        return damageDealt;
    }

    public Map<UUID, String> getPlayerNames() {
        return playerNames;
    }

    private String formatBossBarTitle(String template, double health) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("bossname", Utils.color(data.getName()));
        placeholders.put("health", String.valueOf((int) health));
        return Utils.color(Utils.replacePlaceholders(template, placeholders));
    }
}

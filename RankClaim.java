package id.alstore.rankclaim;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RankClaim extends JavaPlugin implements Listener {

    // urutan: rank terendah -> tertinggi
    private final Map<String, Integer> ranks = new LinkedHashMap<>();
    private File dataFile;
    private YamlConfiguration data;
    private String message;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        loadSettings();

        getServer().getPluginManager().registerEvents(this, this);

        long interval = Math.max(5, getConfig().getInt("check-interval-seconds", 30)) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) check(p);
        }, 100L, interval);
    }

    private void loadSettings() {
        reloadConfig();
        ranks.clear();
        ConfigurationSection sec = getConfig().getConfigurationSection("ranks");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ranks.put(key.toLowerCase(), sec.getInt(key));
            }
        }
        message = getConfig().getString("message", "");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) check(p);
        }, 60L);
    }

    private String detectRank(Player p) {
        List<String> order = new ArrayList<>(ranks.keySet());
        for (int i = order.size() - 1; i >= 0; i--) {
            String perm = "group." + order.get(i);
            if (p.isPermissionSet(perm) && p.hasPermission(perm)) return order.get(i);
        }
        return null;
    }

    private void check(Player p) {
        String rank = detectRank(p);
        int target = rank == null ? 0 : ranks.getOrDefault(rank, 0);
        String path = "applied." + p.getUniqueId();
        int applied = data.getInt(path, 0);
        int delta = target - applied;
        if (delta == 0) return;

        boolean ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                "acb " + p.getName() + " " + delta);
        if (!ok) {
            getLogger().warning("Command acb gagal untuk " + p.getName() + ". GriefPrevention aktif?");
            return;
        }
        data.set(path, target);
        try {
            data.save(dataFile);
        } catch (IOException ex) {
            getLogger().warning("Gagal menyimpan data.yml: " + ex.getMessage());
        }
        getLogger().info(p.getName() + " rank=" + rank + " bonus claim block " + (delta > 0 ? "+" : "") + delta);
        if (message != null && !message.isEmpty()) {
            p.sendMessage(ChatColor.translateAlternateColorCodes('&', message
                    .replace("%rank%", rank == null ? "default" : rank)
                    .replace("%delta%", String.valueOf(delta))));
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
            loadSettings();
            s.sendMessage("RankClaim di-reload.");
            return true;
        }
        s.sendMessage("Pakai: /rankclaim reload");
        return true;
    }
}

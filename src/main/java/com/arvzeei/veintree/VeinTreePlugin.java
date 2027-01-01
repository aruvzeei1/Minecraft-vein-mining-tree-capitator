package com.arvzeei.veintree;

import org.bukkit.plugin.java.JavaPlugin;

public class VeinTreePlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(new VeinTreeListener(this), this);
        getLogger().info("VeinTreePlugin berhasil diaktifkan!");
    }
}
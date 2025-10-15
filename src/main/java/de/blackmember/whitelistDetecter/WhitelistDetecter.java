package de.blackmember.whitelistDetecter;

import de.blackmember.whitelistDetecter.utils.Init;
import org.bukkit.plugin.java.JavaPlugin;

public final class WhitelistDetecter extends JavaPlugin {

    private Init init;

    @Override
    public void onEnable() {
        init = new Init(this);
        init.initialize();
    }

    @Override
    public void onDisable() {
        if (init != null) {
            init.shutdown();
        }
    }
}

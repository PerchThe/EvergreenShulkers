package me.perch.shulkers;

import me.perch.shulkers.commands.CleanShulkersCommand;
import me.perch.shulkers.commands.OpenShulkerCommand;
import me.perch.shulkers.listener.ShulkerDupeListener;
import me.perch.shulkers.listener.ShulkerOpenCloseListener;
import me.perch.shulkers.listener.ShulkerReadOnlyListener;
import me.perch.shulkers.util.ShulkerActions;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.Optional;

public final class OpenShulker extends JavaPlugin {
    public boolean _allowInventoryOpen = true;
    public boolean _allowContainerOpen = true;
    public boolean _allowEnderChestOpen = true;
    public boolean _allowHandOpen = true;

    private ShulkerActions shulkerActions;

    @Override
    public void onEnable() {
        this.initializeConfig();
        this.shulkerActions = new ShulkerActions(this);

        Bukkit.getPluginManager().registerEvents(new ShulkerOpenCloseListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ShulkerDupeListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ShulkerReadOnlyListener(this), this);
        this.registerQuickShopHook();

        OpenShulkerCommand openShulkerCommand = new OpenShulkerCommand(this);
        PluginCommand openCommand = this.getCommand("openshulker");
        if (openCommand != null) {
            openCommand.setExecutor(openShulkerCommand);
            openCommand.setTabCompleter(openShulkerCommand);
        }

        PluginCommand cleanCommand = this.getCommand("cleanshulkers");
        if (cleanCommand != null) {
            cleanCommand.setExecutor(new CleanShulkersCommand(this));
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            this.shulkerActions.recoverPlayerInventories(player);
        }
    }

    @Override
    public void onDisable() {
        if (this.shulkerActions != null) {
            this.shulkerActions.finishAllSessions();
        }
    }

    public void InitializeConfig() {
        this.initializeConfig();
    }

    private void initializeConfig() {
        this.saveDefaultConfig();
        this.reloadConfig();

        validateSound("OpenSound", Sound.BLOCK_SHULKER_BOX_OPEN);
        validateSound("CloseSound", Sound.BLOCK_SHULKER_BOX_CLOSE);

        this._allowInventoryOpen = this.getConfig().getBoolean("OpenMethods.AllowInventoryOpen", true);
        this._allowContainerOpen = this.getConfig().getBoolean("OpenMethods.AllowContainerOpen", true);
        this._allowEnderChestOpen = this.getConfig().getBoolean("OpenMethods.AllowEnderChestOpen", true);
        this._allowHandOpen = this.getConfig().getBoolean("OpenMethods.AllowHandOpen", true);
    }

    private void registerQuickShopHook() {
        if (Bukkit.getPluginManager().getPlugin("QuickShop-Hikari") == null) return;
        Listener dummyListener = new Listener() {};
        try {
            Class<?> preCreateClass = Class.forName("com.ghostchu.quickshop.api.event.modification.ShopPreCreateEvent");
            if (Event.class.isAssignableFrom(preCreateClass)) {
                @SuppressWarnings("unchecked")
                Class<? extends Event> eventClass = (Class<? extends Event>) preCreateClass;
                EventExecutor executor = (listener, event) -> {
                    if (!preCreateClass.isInstance(event)) return;
                    try {
                        Location loc = (Location) preCreateClass.getMethod("getLocation").invoke(event);
                        if (loc == null || !loc.getBlock().getType().name().endsWith("SHULKER_BOX")) return;
                        Object creator = preCreateClass.getMethod("getCreator").invoke(event);
                        if (creator == null) return;
                        @SuppressWarnings("unchecked")
                        Optional<Player> optPlayer = (Optional<Player>) creator.getClass().getMethod("getBukkitPlayer").invoke(creator);
                        if (optPlayer == null || optPlayer.isEmpty()) return;
                        Player player = optPlayer.get();
                        ItemStack mainHand = player.getInventory().getItemInMainHand();
                        if (mainHand == null || !mainHand.getType().name().endsWith("SHULKER_BOX")) return;
                        cancelQuickShopEvent(preCreateClass, event, player);
                    } catch (Throwable ignored) {
                    }
                };
                Bukkit.getPluginManager().registerEvent(eventClass, dummyListener, EventPriority.LOWEST, executor, this, true);
            }
        } catch (ClassNotFoundException ignored) {
        }

        try {
            Class<?> createClass = Class.forName("com.ghostchu.quickshop.api.event.modification.ShopCreateEvent");
            if (Event.class.isAssignableFrom(createClass)) {
                @SuppressWarnings("unchecked")
                Class<? extends Event> eventClass = (Class<? extends Event>) createClass;
                EventExecutor executor = (listener, event) -> {
                    if (!createClass.isInstance(event)) return;
                    try {
                        Object shop = createClass.getMethod("getShop").invoke(event);
                        if (shop == null) return;
                        Location loc = (Location) shop.getClass().getMethod("getLocation").invoke(shop);
                        ItemStack item = (ItemStack) shop.getClass().getMethod("getItem").invoke(shop);
                        if (loc == null || !loc.getBlock().getType().name().endsWith("SHULKER_BOX")) return;
                        if (item == null || !item.getType().name().endsWith("SHULKER_BOX")) return;
                        Object creator = createClass.getMethod("getCreator").invoke(event);
                        Player player = null;
                        if (creator != null) {
                            @SuppressWarnings("unchecked")
                            Optional<Player> optPlayer = (Optional<Player>) creator.getClass().getMethod("getBukkitPlayer").invoke(creator);
                            if (optPlayer != null && optPlayer.isPresent()) player = optPlayer.get();
                        }
                        cancelQuickShopEvent(createClass, event, player);
                    } catch (Throwable ignored) {
                    }
                };
                Bukkit.getPluginManager().registerEvent(eventClass, dummyListener, EventPriority.LOWEST, executor, this, true);
            }
        } catch (ClassNotFoundException ignored) {
        }
    }

    private void cancelQuickShopEvent(Class<?> eventClass, Event event, Player player) throws Exception {
        Class<?> componentClass = Class.forName("net.kyori.adventure.text.Component");
        Object reason = componentClass.getMethod("text", String.class)
                .invoke(null, "You cannot create a shulker shop on a shulker box!");
        Method setCancelled = eventClass.getMethod("setCancelled", boolean.class, componentClass);
        setCancelled.invoke(event, true, reason);
        if (player != null) {
            player.sendMessage("§cYou cannot create a shulker shop on a shulker box!");
        }
    }

    private void validateSound(String path, Sound fallback) {
        String configured = this.getConfig().getString(path);
        if (configured == null) {
            this.getLogger().warning(path + " was not set; using " + fallback.getKey().getKey());
            this.getConfig().set(path, fallback.getKey().getKey());
            this.saveConfig();
            return;
        }

        if (ShulkerActions.resolveSound(configured, null) == null) {
            this.getLogger().warning("Unknown sound '" + configured + "' at " + path + "; using " + fallback.getKey().getKey());
        }
    }

    public ShulkerActions GetShulkerActions() {
        return this.shulkerActions;
    }
}

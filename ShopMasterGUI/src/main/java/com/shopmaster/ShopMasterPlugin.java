package com.shopmaster;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;

public final class ShopMasterPlugin extends JavaPlugin {
    private Economy economy;
    private ShopMenu shopMenu;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!setupEconomy()) {
            getLogger().severe("Vault economy provider not found. Install Vault and EssentialsX Economy (or another provider).");
        }
        shopMenu = new ShopMenu(this);
        Bukkit.getPluginManager().registerEvents(new ShopListener(this), this);
        getLogger().info("ShopMasterGUI enabled.");
    }

    private boolean setupEconomy() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> registration =
                Bukkit.getServicesManager().getRegistration(Economy.class);
        if (registration == null) return false;
        economy = registration.getProvider();
        return economy != null;
    }

    public Economy economy() { return economy; }
    public ShopMenu menu() { return shopMenu; }

    public String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    public String message(String path) {
        return color(getConfig().getString("messages." + path, "&cMessage not configured."));
    }

    public String money(double amount) {
        return getConfig().getString("settings.currency-symbol", "$") + String.format(Locale.US, "%.2f", amount);
    }

    public ConfigurationSection categories() {
        return getConfig().getConfigurationSection("categories");
    }

    public ItemStack configuredItem(String path, int amount) {
        Material material = Material.matchMaterial(getConfig().getString(path + ".material", "STONE"));
        if (material == null || !material.isItem()) material = Material.STONE;
        ItemStack stack = new ItemStack(material, Math.max(1, Math.min(amount, material.getMaxStackSize())));
        String name = getConfig().getString(path + ".name");
        if (name != null && !name.isBlank()) {
            var meta = stack.getItemMeta();
            meta.setDisplayName(color(name));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("shop")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("This command can only be used in-game.");
                return true;
            }
            if (!player.hasPermission("shopmaster.use")) {
                player.sendMessage(message("no-permission"));
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("search")) {
                if (args.length < 2) {
                    player.sendMessage(color("&eUsage: /shop search <text>"));
                    return true;
                }
                String query = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
                shopMenu.openSearch(player, query, 0);
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("sell")) {
                sellHand(player);
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("sellall")) {
                sellAll(player);
                return true;
            }
            shopMenu.openCategories(player);
            return true;
        }
        if (command.getName().equalsIgnoreCase("shopadmin")) {
            if (!sender.hasPermission("shopmaster.admin")) {
                sender.sendMessage(message("no-permission"));
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                setupEconomy();
                shopMenu = new ShopMenu(this);
                sender.sendMessage(message("reloaded"));
            } else {
                sender.sendMessage(color("&eUsage: /shopadmin reload"));
            }
            return true;
        }
        return false;
    }

    public void sellHand(Player player) {
        if (economy == null) { player.sendMessage(message("economy-unavailable")); return; }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) { player.sendMessage(message("invalid-item")); return; }
        double unit = findSellPrice(hand.getType());
        if (unit <= 0) { player.sendMessage(message("invalid-item")); return; }
        int amount = hand.getAmount();
        Material soldMaterial = hand.getType();
        double total = unit * amount;
        player.getInventory().setItemInMainHand(null);
        economy.depositPlayer(player, total);
        player.sendMessage(message("sold").replace("%amount%", String.valueOf(amount))
                .replace("%item%", soldMaterial.name()).replace("%price%", money(total)));
    }

    public void sellAll(Player player) {
        if (economy == null) { player.sendMessage(message("economy-unavailable")); return; }
        double total = 0;
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getStorageContents().length; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack == null || stack.getType().isAir()) continue;
            double price = findSellPrice(stack.getType());
            if (price <= 0) continue;
            count += stack.getAmount();
            total += price * stack.getAmount();
            player.getInventory().setItem(slot, null);
        }
        if (count == 0) { player.sendMessage(message("invalid-item")); return; }
        economy.depositPlayer(player, total);
        player.sendMessage(message("sold").replace("%amount%", String.valueOf(count))
                .replace("%item%", "items").replace("%price%", money(total)));
    }

    public double findSellPrice(Material material) {
        ConfigurationSection cats = categories();
        if (cats == null) return 0;
        for (String category : cats.getKeys(false)) {
            ConfigurationSection items = cats.getConfigurationSection(category + ".items");
            if (items == null) continue;
            for (String key : items.getKeys(false)) {
                if (Material.matchMaterial(getConfig().getString("categories." + category + ".items." + key + ".material", "")) == material) {
                    return getConfig().getDouble("categories." + category + ".items." + key + ".sell", 0);
                }
            }
        }
        return 0;
    }
}

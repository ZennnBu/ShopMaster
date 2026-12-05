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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ShopMasterPlugin extends JavaPlugin {
    private Economy economy;
    private ShopMenu shopMenu;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        setupEconomy();
        shopMenu = new ShopMenu(this);
        Bukkit.getPluginManager().registerEvents(new ShopListener(this), this);
        long restockMinutes = Math.max(1, getConfig().getLong("settings.restock-interval-minutes", 60));
        Bukkit.getScheduler().runTaskTimer(this, this::restock, restockMinutes * 1200L, restockMinutes * 1200L);
        getLogger().info("ShopMasterGUI enabled.");
    }

    private boolean setupEconomy() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        economy = registration == null ? null : registration.getProvider();
        if (economy == null) getLogger().severe("Vault economy provider not found. Install Vault and an economy provider.");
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

    public ConfigurationSection categories() { return getConfig().getConfigurationSection("categories"); }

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

    public double effectivePrice(Player player, String path, String action) {
        double base = getConfig().getDouble(path + "." + action, 0);
        double multiplier = getConfig().getDouble(path + ".dynamic.multiplier", 1.0);
        if (!Double.isFinite(multiplier) || multiplier <= 0) multiplier = 1.0;
        double discount = 0;
        ConfigurationSection discounts = getConfig().getConfigurationSection(path + ".discounts");
        if (discounts != null) {
            for (String permission : discounts.getKeys(false)) {
                if (player.hasPermission(permission)) {
                    discount = Math.max(discount, Math.min(90, Math.max(0, discounts.getDouble(permission))));
                }
            }
        }
        if (action.equals("buy")) base *= (1.0 - discount / 100.0);
        return Math.max(0, base * multiplier);
    }

    public int stock(String path) {
        return getConfig().getInt(path + ".stock", -1);
    }

    public void recordTransaction(Player player, String action, String item, int amount, double total) {
        if (!getConfig().getBoolean("settings.transaction-log", true)) return;
        try {
            Files.createDirectories(getDataFolder().toPath());
            String line = DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(LocalDateTime.now())
                    + " | " + player.getUniqueId() + " | " + player.getName()
                    + " | " + action + " | " + item + " | " + amount + " | " + String.format(Locale.US, "%.2f", total)
                    + System.lineSeparator();
            Files.writeString(getDataFolder().toPath().resolve("transactions.log"), line,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            getLogger().warning("Could not write transaction log: " + exception.getMessage());
        }
    }

    public void restock() {
        ConfigurationSection cats = categories();
        if (cats == null) return;
        for (String cat : cats.getKeys(false)) {
            ConfigurationSection items = cats.getConfigurationSection(cat + ".items");
            if (items == null) continue;
            for (String key : items.getKeys(false)) {
                String path = "categories." + cat + ".items." + key;
                int maximum = getConfig().getInt(path + ".max-stock", -1);
                if (maximum >= 0) getConfig().set(path + ".stock", maximum);
            }
        }
        saveConfig();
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
                shopMenu.openSearch(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)), 0);
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("sell")) { sellHand(player); return true; }
            if (args.length > 0 && args[0].equalsIgnoreCase("sellall")) { sellAll(player); return true; }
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
            } else if (args.length >= 1 && handleAdminCommand(sender, args)) {
                return true;
            } else if (sender instanceof Player player) {
                shopMenu.openAdminCategories(player);
            } else {
                sender.sendMessage(color("&eUsage: /shopadmin [reload|setbuy|setsell|setstock|seticon|setslot|setname|addcategory|additem|removeitem]"));
            }
            return true;
        }
        return false;
    }


    private boolean handleAdminCommand(CommandSender sender, String[] args) {
        try {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("setbuy") || sub.equals("setsell")) {
                if (args.length != 4) { sender.sendMessage(color("&e/shopadmin " + sub + " <category> <item> <price>")); return true; }
                double value = Double.parseDouble(args[3]);
                if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException();
                String field = sub.equals("setbuy") ? "buy" : "sell";
                getConfig().set("categories." + args[1] + ".items." + args[2] + "." + field, value);
            } else if (sub.equals("setstock")) {
                if (args.length != 4) { sender.sendMessage(color("&e/shopadmin setstock <category> <item> <-1|amount>")); return true; }
                int value = Integer.parseInt(args[3]);
                if (value < -1) throw new IllegalArgumentException();
                getConfig().set("categories." + args[1] + ".items." + args[2] + ".stock", value);
            } else if (sub.equals("seticon")) {
                if (args.length != 3) { sender.sendMessage(color("&e/shopadmin seticon <category> <MATERIAL>")); return true; }
                Material material = Material.matchMaterial(args[2]);
                if (material == null || !material.isItem()) throw new IllegalArgumentException();
                getConfig().set("categories." + args[1] + ".icon", material.name());
            } else if (sub.equals("setslot")) {
                if (args.length != 3) { sender.sendMessage(color("&e/shopadmin setslot <category> <0-44>")); return true; }
                int slot = Integer.parseInt(args[2]);
                if (slot < 0 || slot > 44) throw new IllegalArgumentException();
                getConfig().set("categories." + args[1] + ".slot", slot);
            } else if (sub.equals("setname")) {
                if (args.length < 4) { sender.sendMessage(color("&e/shopadmin setname <category> <item> <display name...>")); return true; }
                getConfig().set("categories." + args[1] + ".items." + args[2] + ".name",
                        String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length)));
            } else if (sub.equals("addcategory")) {
                if (args.length < 5) { sender.sendMessage(color("&e/shopadmin addcategory <key> <name...> <icon> <slot>")); return true; }
                String key = args[1];
                String iconName = args[args.length - 2];
                int slot = Integer.parseInt(args[args.length - 1]);
                Material icon = Material.matchMaterial(iconName);
                if (icon == null || !icon.isItem() || slot < 0 || slot > 44 || getConfig().contains("categories." + key)) throw new IllegalArgumentException();
                String name = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length - 2));
                getConfig().set("categories." + key + ".name", name);
                getConfig().set("categories." + key + ".icon", icon.name());
                getConfig().set("categories." + key + ".slot", slot);
                getConfig().set("categories." + key + ".items", new java.util.LinkedHashMap<String, Object>());
            } else if (sub.equals("additem")) {
                if (args.length != 6) { sender.sendMessage(color("&e/shopadmin additem <category> <key> <MATERIAL> <buy> <sell>")); return true; }
                Material material = Material.matchMaterial(args[3]);
                double buy = Double.parseDouble(args[4]);
                double sell = Double.parseDouble(args[5]);
                String path = "categories." + args[1] + ".items." + args[2];
                if (material == null || !material.isItem() || buy < 0 || sell < 0 || !Double.isFinite(buy) || !Double.isFinite(sell) || getConfig().contains(path)) throw new IllegalArgumentException();
                getConfig().set(path + ".material", material.name());
                getConfig().set(path + ".name", "&f" + args[2]);
                getConfig().set(path + ".buy", buy);
                getConfig().set(path + ".sell", sell);
                getConfig().set(path + ".stock", -1);
                getConfig().set(path + ".max-stock", -1);
                getConfig().set(path + ".dynamic.multiplier", 1.0);
            } else if (sub.equals("removeitem")) {
                if (args.length != 3) { sender.sendMessage(color("&e/shopadmin removeitem <category> <item>")); return true; }
                getConfig().set("categories." + args[1] + ".items." + args[2], null);
            } else {
                return false;
            }
            saveConfig();
            sender.sendMessage(color("&aShopMaster setting updated."));
            return true;
        } catch (RuntimeException exception) {
            sender.sendMessage(color("&cInvalid arguments, value or material. Check the command syntax."));
            return true;
        }
    }

    public void sellHand(Player player) {
        if (economy == null) { player.sendMessage(message("economy-unavailable")); return; }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) { player.sendMessage(message("invalid-item")); return; }
        double unit = findSellPrice(player, hand.getType());
        if (unit <= 0) { player.sendMessage(message("invalid-item")); return; }
        int amount = hand.getAmount();
        Material soldMaterial = hand.getType();
        double total = unit * amount;
        var deposit = economy.depositPlayer(player, total);
        if (!deposit.transactionSuccess()) { player.sendMessage(message("transaction-failed")); return; }
        player.getInventory().setItemInMainHand(null);
        recordTransaction(player, "SELL_HAND", soldMaterial.name(), amount, total);
        player.sendMessage(message("sold").replace("%amount%", String.valueOf(amount))
                .replace("%item%", soldMaterial.name()).replace("%price%", money(total)));
    }

    public void sellAll(Player player) {
        if (economy == null) { player.sendMessage(message("economy-unavailable")); return; }
        double total = 0;
        int count = 0;
        java.util.List<Integer> slots = new java.util.ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getStorageContents().length; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack == null || stack.getType().isAir()) continue;
            double price = findSellPrice(player, stack.getType());
            if (price <= 0) continue;
            count += stack.getAmount();
            total += price * stack.getAmount();
            slots.add(slot);
        }
        if (count == 0) { player.sendMessage(message("invalid-item")); return; }
        var deposit = economy.depositPlayer(player, total);
        if (!deposit.transactionSuccess()) { player.sendMessage(message("transaction-failed")); return; }
        for (int slot : slots) player.getInventory().setItem(slot, null);
        recordTransaction(player, "SELL_ALL", "multiple-items", count, total);
        player.sendMessage(message("sold").replace("%amount%", String.valueOf(count))
                .replace("%item%", "items").replace("%price%", money(total)));
    }

    public double findSellPrice(Player player, Material material) {
        ConfigurationSection cats = categories();
        if (cats == null) return 0;
        for (String category : cats.getKeys(false)) {
            ConfigurationSection items = cats.getConfigurationSection(category + ".items");
            if (items == null) continue;
            for (String key : items.getKeys(false)) {
                String path = "categories." + category + ".items." + key;
                if (Material.matchMaterial(getConfig().getString(path + ".material", "")) == material) {
                    return effectivePrice(player, path, "sell");
                }
            }
        }
        return 0;
    }
}

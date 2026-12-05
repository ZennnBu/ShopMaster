package com.shopmaster;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class ShopMenu {
    private static final int PAGE_SIZE = 45;
    private final ShopMasterPlugin plugin;

    public ShopMenu(ShopMasterPlugin plugin) {
        this.plugin = plugin;
    }

    public void openCategories(Player player) {
        String title = plugin.color(plugin.getConfig().getString("settings.title", "&8ShopMaster"));
        Inventory inventory = Bukkit.createInventory(new ShopHolder("categories", ""), 54, title);
        ConfigurationSection categories = plugin.categories();
        if (categories != null) {
            for (String key : categories.getKeys(false)) {
                String base = "categories." + key;
                Material icon = Material.matchMaterial(plugin.getConfig().getString(base + ".icon", "CHEST"));
                if (icon == null || !icon.isItem()) icon = Material.CHEST;
                ItemStack item = new ItemStack(icon);
                ItemMeta meta = item.getItemMeta();
                meta.setDisplayName(plugin.color(plugin.getConfig().getString(base + ".name", key)));
                meta.setLore(List.of(plugin.color("&7Click to browse this category"), plugin.color("&8ShopMasterGUI")));
                item.setItemMeta(meta);
                int slot = plugin.getConfig().getInt(base + ".slot", 20);
                if (slot >= 0 && slot < 45) inventory.setItem(slot, item);
            }
        }
        inventory.setItem(49, named(Material.COMPASS, "&b&lSearch", List.of("&7Use &f/shop search <text>", "&7to find items.")));
        player.openInventory(inventory);
    }

    public void openCategory(Player player, String category) {
        openCategory(player, category, 0);
    }

    public void openCategory(Player player, String category, int page) {
        openItemList(player, category, page, "");
    }

    public void openSearch(Player player, String query, int page) {
        openItemList(player, "*", page, query);
    }

    private void openItemList(Player player, String category, int page, String query) {
        ConfigurationSection categories = plugin.categories();
        if (categories == null) {
            openCategories(player);
            return;
        }

        List<String> entries = new ArrayList<>();
        for (String cat : categories.getKeys(false)) {
            if (!category.equals("*") && !cat.equalsIgnoreCase(category)) continue;
            ConfigurationSection items = categories.getConfigurationSection(cat + ".items");
            if (items == null) continue;
            for (String key : items.getKeys(false)) {
                String path = "categories." + cat + ".items." + key;
                String name = plugin.getConfig().getString(path + ".name", key);
                String material = plugin.getConfig().getString(path + ".material", "");
                String needle = query.toLowerCase(java.util.Locale.ROOT);
                if (!needle.isBlank() && !key.toLowerCase(java.util.Locale.ROOT).contains(needle)
                        && !name.toLowerCase(java.util.Locale.ROOT).contains(needle)
                        && !material.toLowerCase(java.util.Locale.ROOT).contains(needle)) continue;
                entries.add(cat + ":" + key);
            }
        }

        int maxPage = Math.max(0, (entries.size() - 1) / PAGE_SIZE);
        int currentPage = Math.max(0, Math.min(page, maxPage));
        String heading = category.equals("*") ? "&8Search: &f" + query
                : plugin.getConfig().getString("categories." + category + ".name", category);
        Inventory inventory = Bukkit.createInventory(
                new ShopHolder("items", category, currentPage, "", "", 1, query),
                54, plugin.color(heading + " &8(" + (currentPage + 1) + "/" + (maxPage + 1) + ")"));

        int start = currentPage * PAGE_SIZE;
        for (int index = start; index < Math.min(entries.size(), start + PAGE_SIZE); index++) {
            String[] parts = entries.get(index).split(":", 2);
            String cat = parts[0];
            String key = parts[1];
            String path = "categories." + cat + ".items." + key;
            ItemStack item = plugin.configuredItem(path, 1);
            ItemMeta meta = item.getItemMeta();
            List<String> lore = new ArrayList<>();
            lore.add(plugin.color("&8&m----------------"));
            lore.add(plugin.color("&aBuy: &f" + plugin.money(plugin.effectivePrice(player, path, "buy"))));
            lore.add(plugin.color("&cSell: &f" + plugin.money(plugin.effectivePrice(player, path, "sell"))));\n            int availableStock = plugin.stock(path);\n            lore.add(plugin.color("&eStock: &f" + (availableStock < 0 ? "Unlimited" : availableStock)));
            lore.add(plugin.color("&7Left-click: buy 1"));
            lore.add(plugin.color("&7Right-click: sell 1"));
            lore.add(plugin.color("&7Shift-click: trade 16"));
            if (category.equals("*")) lore.add(plugin.color("&8Category: " + cat));
            lore.add(plugin.color("&8&m----------------"));
            lore.add(plugin.color("&0SMKEY:" + cat + ":" + key));
            meta.setLore(lore);
            item.setItemMeta(meta);
            inventory.setItem(index - start, item);
        }

        if (currentPage > 0) inventory.setItem(45, named(Material.ARROW, "&ePrevious Page", List.of("&7Go to page " + currentPage)));
        inventory.setItem(49, named(Material.BARRIER, "&cBack", List.of("&7Return to categories")));
        if (currentPage < maxPage) inventory.setItem(53, named(Material.ARROW, "&eNext Page", List.of("&7Go to page " + (currentPage + 2))));
        player.openInventory(inventory);
    }

    public void openConfirmation(Player player, String category, String itemKey, String action, int amount, String search) {
        String path = "categories." + category + ".items." + itemKey;
        ItemStack display = plugin.configuredItem(path, 1);
        ItemMeta meta = display.getItemMeta();
        double unit = plugin.effectivePrice(player, path, action);
        meta.setLore(List.of(
                plugin.color("&7Action: &f" + action.toUpperCase(java.util.Locale.ROOT)),
                plugin.color("&7Quantity: &f" + amount),
                plugin.color("&7Total: &e" + plugin.money(unit * amount)),
                plugin.color("&8Confirm or cancel below.")));
        display.setItemMeta(meta);

        Inventory inventory = Bukkit.createInventory(
                new ShopHolder("confirm", category, 0, itemKey, action, amount, search),
                27, plugin.color("&8Confirm Transaction"));
        inventory.setItem(13, display);
        inventory.setItem(11, named(Material.LIME_CONCRETE, "&aConfirm", List.of("&7Complete this transaction")));
        inventory.setItem(15, named(Material.RED_CONCRETE, "&cCancel", List.of("&7Return without trading")));
        player.openInventory(inventory);
    }


    public void openAdminCategories(Player player) {
        Inventory inventory = Bukkit.createInventory(new ShopHolder("admin-categories", ""), 54,
                plugin.color("&8&lShop Editor &7» Categories"));
        ConfigurationSection categories = plugin.categories();
        if (categories != null) {
            int slot = 0;
            for (String key : categories.getKeys(false)) {
                if (slot >= 45) break;
                String path = "categories." + key;
                Material icon = Material.matchMaterial(plugin.getConfig().getString(path + ".icon", "CHEST"));
                if (icon == null || !icon.isItem()) icon = Material.CHEST;
                ItemStack item = new ItemStack(icon);
                ItemMeta meta = item.getItemMeta();
                meta.setDisplayName(plugin.color(plugin.getConfig().getString(path + ".name", key)));
                meta.setLore(List.of(plugin.color("&7Click to edit items"), plugin.color("&0SMCAT:" + key)));
                item.setItemMeta(meta);
                inventory.setItem(slot++, item);
            }
        }
        player.openInventory(inventory);
    }

    public void openAdminItems(Player player, String category) {
        ConfigurationSection items = plugin.getConfig().getConfigurationSection("categories." + category + ".items");
        Inventory inventory = Bukkit.createInventory(new ShopHolder("admin-items", category), 54,
                plugin.color("&8&lEdit Items: &f" + category));
        if (items != null) {
            int slot = 0;
            for (String key : items.getKeys(false)) {
                if (slot >= 45) break;
                String path = "categories." + category + ".items." + key;
                ItemStack item = plugin.configuredItem(path, 1);
                ItemMeta meta = item.getItemMeta();
                meta.setLore(List.of(plugin.color("&aBuy: &f" + plugin.money(plugin.getConfig().getDouble(path + ".buy"))),
                        plugin.color("&cSell: &f" + plugin.money(plugin.getConfig().getDouble(path + ".sell"))),
                        plugin.color("&eStock: &f" + plugin.getConfig().getInt(path + ".stock", -1)),
                        plugin.color("&7Click to edit prices and stock"),
                        plugin.color("&0SMITEM:" + key)));
                item.setItemMeta(meta);
                inventory.setItem(slot++, item);
            }
        }
        inventory.setItem(49, named(Material.ARROW, "&cBack", List.of("&7Categories")));
        player.openInventory(inventory);
    }

    public void openAdminItem(Player player, String category, String key) {
        String path = "categories." + category + ".items." + key;
        Inventory inventory = Bukkit.createInventory(new ShopHolder("admin-edit", category, 0, key, "", 1, ""),
                27, plugin.color("&8&lEdit: &f" + key));
        inventory.setItem(13, plugin.configuredItem(path, 1));
        inventory.setItem(10, named(Material.RED_CONCRETE, "&cBuy Price -", List.of("&7Decrease by 1")));
        inventory.setItem(11, named(Material.LIME_CONCRETE, "&aBuy Price +", List.of("&7Increase by 1")));
        inventory.setItem(12, named(Material.REDSTONE, "&cSell Price -", List.of("&7Decrease by 1")));
        inventory.setItem(14, named(Material.EMERALD, "&aSell Price +", List.of("&7Increase by 1")));
        inventory.setItem(15, named(Material.RED_DYE, "&cStock -", List.of("&7Decrease stock by 1")));
        inventory.setItem(16, named(Material.LIME_DYE, "&aStock +", List.of("&7Increase stock by 1")));
        inventory.setItem(22, named(Material.ARROW, "&eBack", List.of("&7Return to item list")));
        ItemMeta info = inventory.getItem(13).getItemMeta();
        info.setLore(List.of(plugin.color("&aBuy: &f" + plugin.money(plugin.getConfig().getDouble(path + ".buy"))),
                plugin.color("&cSell: &f" + plugin.money(plugin.getConfig().getDouble(path + ".sell"))),
                plugin.color("&eStock: &f" + plugin.getConfig().getInt(path + ".stock", -1)),
                plugin.color("&7Unlimited stock is -1")));
        inventory.getItem(13).setItemMeta(info);
        player.openInventory(inventory);
    }

    private ItemStack named(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.color(name));
        meta.setLore(lore.stream().map(plugin::color).toList());
        item.setItemMeta(meta);
        return item;
    }
}

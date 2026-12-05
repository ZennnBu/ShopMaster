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
                if (slot >= 0 && slot < inventory.getSize()) inventory.setItem(slot, item);
            }
        }
        player.openInventory(inventory);
    }

    public void openCategory(Player player, String category) {
        ConfigurationSection items = plugin.getConfig().getConfigurationSection("categories." + category + ".items");
        if (items == null) { openCategories(player); return; }
        String title = plugin.color(plugin.getConfig().getString("categories." + category + ".name", category));
        Inventory inventory = Bukkit.createInventory(new ShopHolder("items", category), 54, title);
        int slot = 0;
        for (String key : items.getKeys(false)) {
            if (slot >= 45) break;
            String path = "categories." + category + ".items." + key;
            ItemStack item = plugin.configuredItem(path, 1);
            ItemMeta meta = item.getItemMeta();
            List<String> lore = new ArrayList<>();
            lore.add(plugin.color("&8&m----------------"));
            lore.add(plugin.color("&aBuy: &f" + plugin.money(plugin.getConfig().getDouble(path + ".buy"))));
            lore.add(plugin.color("&cSell: &f" + plugin.money(plugin.getConfig().getDouble(path + ".sell"))));
            lore.add(plugin.color("&7Left-click: buy 1"));
            lore.add(plugin.color("&7Right-click: sell 1"));
            lore.add(plugin.color("&7Shift-click: trade 16"));
            lore.add(plugin.color("&8&m----------------"));
            meta.setLore(lore);
            item.setItemMeta(meta);
            inventory.setItem(slot++, item);
        }
        inventory.setItem(49, named(Material.ARROW, "&cBack"));
        player.openInventory(inventory);
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.color(name));
        item.setItemMeta(meta);
        return item;
    }
}

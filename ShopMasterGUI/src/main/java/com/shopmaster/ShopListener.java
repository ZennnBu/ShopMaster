package com.shopmaster;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public final class ShopListener implements Listener {
    private final ShopMasterPlugin plugin;

    public ShopListener(ShopMasterPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof ShopHolder holder)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) return;

        if (holder.view().equals("categories")) {
            if (slot == 49) {
                player.sendMessage(plugin.color("&eUse &f/shop search <text> &eto search the shop."));
                return;
            }
            var categories = plugin.categories();
            if (categories == null) return;
            for (String key : categories.getKeys(false)) {
                if (plugin.getConfig().getInt("categories." + key + ".slot", 20) == slot) {
                    plugin.menu().openCategory(player, key);
                    return;
                }
            }
            return;
        }

        if (holder.view().equals("confirm")) {
            if (slot == 15) {
                if (holder.category().equals("*")) plugin.menu().openSearch(player, holder.search(), 0);
                else plugin.menu().openCategory(player, holder.category());
                return;
            }
            if (slot == 11) {
                completeTrade(player, holder.category(), holder.itemKey(), holder.action(), holder.amount());
                if (holder.category().equals("*")) plugin.menu().openSearch(player, holder.search(), 0);
                else plugin.menu().openCategory(player, holder.category());
            }
            return;
        }

        if (!holder.view().equals("items")) return;
        if (slot == 49) {
            if (holder.category().equals("*")) plugin.menu().openCategories(player);
            else plugin.menu().openCategories(player);
            return;
        }
        if (slot == 45) {
            if (holder.category().equals("*")) plugin.menu().openSearch(player, holder.search(), holder.page() - 1);
            else plugin.menu().openCategory(player, holder.category(), holder.page() - 1);
            return;
        }
        if (slot == 53) {
            if (holder.category().equals("*")) plugin.menu().openSearch(player, holder.search(), holder.page() + 1);
            else plugin.menu().openCategory(player, holder.category(), holder.page() + 1);
            return;
        }
        if (slot < 0 || slot >= 45) return;

        String marker = findMarker(clicked);
        if (marker == null) return;
        String[] parts = marker.split(":", 2);
        if (parts.length != 2) return;
        String category = parts[0];
        String itemKey = parts[1];
        boolean buy = event.isLeftClick();
        String action = buy ? "buy" : "sell";
        int amount = event.isShiftClick() ? 16 : 1;
        if (event.isRightClick() && event.isShiftClick()) amount = 64;
        plugin.menu().openConfirmation(player, category, itemKey, action, amount, holder.search());
    }

    private String findMarker(ItemStack item) {
        if (!item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        List<String> lore = meta.getLore();
        if (lore == null) return null;
        for (String line : lore) {
            String plain = org.bukkit.ChatColor.stripColor(line);
            if (plain != null && plain.startsWith("SMKEY:")) return plain.substring(6);
        }
        return null;
    }

    private void completeTrade(Player player, String category, String itemKey, String action, int amount) {
        String path = "categories." + category + ".items." + itemKey;
        Material material = Material.matchMaterial(plugin.getConfig().getString(path + ".material", "STONE"));
        if (material == null || !material.isItem()) {
            player.sendMessage(plugin.message("invalid-item"));
            return;
        }
        double unit = plugin.getConfig().getDouble(path + "." + action, 0);
        double total = unit * amount;
        Economy economy = plugin.economy();
        if (economy == null || unit <= 0) {
            player.sendMessage(plugin.message("economy-unavailable"));
            return;
        }

        if (action.equals("buy")) {
            ItemStack purchase = plugin.configuredItem(path, amount);
            if (purchase.getAmount() != amount) {
                player.sendMessage(plugin.message("invalid-item"));
                return;
            }
            if (!economy.has(player, total)) {
                player.sendMessage(plugin.message("not-enough-money"));
                return;
            }
            if (!canFit(player, purchase)) {
                player.sendMessage(plugin.message("inventory-full"));
                return;
            }
            economy.withdrawPlayer(player, total);
            if (!player.getInventory().addItem(purchase).isEmpty()) {
                economy.depositPlayer(player, total);
                player.sendMessage(plugin.message("inventory-full"));
                return;
            }
            player.sendMessage(plugin.message("purchased").replace("%amount%", String.valueOf(amount))
                    .replace("%item%", material.name()).replace("%price%", plugin.money(total)));
        } else {
            int available = 0;
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && stack.getType() == material) available += stack.getAmount();
            }
            if (available < amount) {
                player.sendMessage(plugin.message("invalid-item"));
                return;
            }
            int remaining = amount;
            for (int i = 0; i < player.getInventory().getStorageContents().length && remaining > 0; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack == null || stack.getType() != material) continue;
                int take = Math.min(remaining, stack.getAmount());
                stack.setAmount(stack.getAmount() - take);
                remaining -= take;
                if (stack.getAmount() <= 0) player.getInventory().setItem(i, null);
            }
            economy.depositPlayer(player, total);
            player.sendMessage(plugin.message("sold").replace("%amount%", String.valueOf(amount))
                    .replace("%item%", material.name()).replace("%price%", plugin.money(total)));
        }
    }

    private boolean canFit(Player player, ItemStack item) {
        int remaining = item.getAmount();
        for (ItemStack content : player.getInventory().getStorageContents()) {
            if (content == null || content.getType().isAir()) {
                remaining -= item.getMaxStackSize();
            } else if (content.isSimilar(item)) {
                remaining -= Math.max(0, content.getMaxStackSize() - content.getAmount());
            }
            if (remaining <= 0) return true;
        }
        return remaining <= 0;
    }
}

package com.shopmaster;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.ChatColor;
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

    public ShopListener(ShopMasterPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof ShopHolder holder)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) return;

        switch (holder.view()) {
            case "categories" -> {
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
            }
            case "items" -> handleItems(player, event, holder, slot, clicked);
            case "confirm" -> {
                if (slot == 15) {
                    reopenItems(player, holder);
                } else if (slot == 11) {
                    completeTrade(player, holder.category(), holder.itemKey(), holder.action(), holder.amount());
                    reopenItems(player, holder);
                }
            }
            case "admin-categories" -> {
                String key = marker(clicked, "SMCAT:");
                if (key != null) plugin.menu().openAdminItems(player, key);
            }
            case "admin-items" -> {
                if (slot == 49) { plugin.menu().openAdminCategories(player); return; }
                String key = marker(clicked, "SMITEM:");
                if (key != null) plugin.menu().openAdminItem(player, holder.category(), key);
            }
            case "admin-edit" -> handleAdminEdit(player, holder, slot);
        }
    }

    private void handleItems(Player player, InventoryClickEvent event, ShopHolder holder, int slot, ItemStack clicked) {
        if (slot == 49) { plugin.menu().openCategories(player); return; }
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
        String value = marker(clicked, "SMKEY:");
        if (value == null) return;
        String[] parts = value.split(":", 2);
        if (parts.length != 2) return;
        boolean buy = event.isLeftClick();
        int amount = event.isShiftClick() ? (event.isRightClick() ? 64 : 16) : 1;
        plugin.menu().openConfirmation(player, parts[0], parts[1], buy ? "buy" : "sell", amount, holder.search());
    }

    private void handleAdminEdit(Player player, ShopHolder holder, int slot) {
        String path = "categories." + holder.category() + ".items." + holder.itemKey();
        switch (slot) {
            case 10 -> plugin.getConfig().set(path + ".buy", Math.max(0, plugin.getConfig().getDouble(path + ".buy") - 1));
            case 11 -> plugin.getConfig().set(path + ".buy", plugin.getConfig().getDouble(path + ".buy") + 1);
            case 12 -> plugin.getConfig().set(path + ".sell", Math.max(0, plugin.getConfig().getDouble(path + ".sell") - 1));
            case 14 -> plugin.getConfig().set(path + ".sell", plugin.getConfig().getDouble(path + ".sell") + 1);
            case 15 -> {
                int stock = plugin.getConfig().getInt(path + ".stock", -1);
                if (stock >= 0) plugin.getConfig().set(path + ".stock", Math.max(0, stock - 1));
            }
            case 16 -> {
                int stock = plugin.getConfig().getInt(path + ".stock", -1);
                if (stock >= 0) plugin.getConfig().set(path + ".stock", stock + 1);
            }
            case 22 -> { plugin.saveConfig(); plugin.menu().openAdminItems(player, holder.category()); return; }
            default -> { return; }
        }
        plugin.saveConfig();
        plugin.menu().openAdminItem(player, holder.category(), holder.itemKey());
    }

    private void reopenItems(Player player, ShopHolder holder) {
        if (holder.category().equals("*")) plugin.menu().openSearch(player, holder.search(), 0);
        else plugin.menu().openCategory(player, holder.category());
    }

    private String marker(ItemStack item, String prefix) {
        if (!item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        List<String> lore = meta.getLore();
        if (lore == null) return null;
        for (String line : lore) {
            String plain = ChatColor.stripColor(line);
            if (plain != null && plain.startsWith(prefix)) return plain.substring(prefix.length());
        }
        return null;
    }

    private void completeTrade(Player player, String category, String itemKey, String action, int amount) {
        String path = "categories." + category + ".items." + itemKey;
        Material material = Material.matchMaterial(plugin.getConfig().getString(path + ".material", "STONE"));
        if (material == null || !material.isItem()) { player.sendMessage(plugin.message("invalid-item")); return; }
        double unit = plugin.effectivePrice(player, path, action);
        double total = unit * amount;
        Economy economy = plugin.economy();
        if (economy == null || unit <= 0) { player.sendMessage(plugin.message("economy-unavailable")); return; }

        int stock = plugin.stock(path);
        if (action.equals("buy")) {
            if (stock >= 0 && stock < amount) {
                player.sendMessage(plugin.message("out-of-stock"));
                return;
            }
            ItemStack purchase = plugin.configuredItem(path, amount);
            if (purchase.getAmount() != amount) { player.sendMessage(plugin.message("invalid-item")); return; }
            if (!economy.has(player, total)) { player.sendMessage(plugin.message("not-enough-money")); return; }
            if (!canFit(player, purchase)) { player.sendMessage(plugin.message("inventory-full")); return; }
            var withdrawn = economy.withdrawPlayer(player, total);
            if (!withdrawn.transactionSuccess()) { player.sendMessage(plugin.message("transaction-failed")); return; }
            if (!player.getInventory().addItem(purchase).isEmpty()) {
                economy.depositPlayer(player, total);
                player.sendMessage(plugin.message("inventory-full"));
                return;
            }
            if (stock >= 0) plugin.getConfig().set(path + ".stock", stock - amount);
            updateDemand(path, true);
            plugin.saveConfig();
            plugin.recordTransaction(player, "BUY", material.name(), amount, total);
            player.sendMessage(plugin.message("purchased").replace("%amount%", String.valueOf(amount))
                    .replace("%item%", material.name()).replace("%price%", plugin.money(total)));
        } else {
            int available = 0;
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && stack.getType() == material) available += stack.getAmount();
            }
            if (available < amount) { player.sendMessage(plugin.message("invalid-item")); return; }
            var deposit = economy.depositPlayer(player, total);
            if (!deposit.transactionSuccess()) {
                player.sendMessage(plugin.message("transaction-failed"));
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
            if (stock >= 0) {
                int maximum = plugin.getConfig().getInt(path + ".max-stock", -1);
                plugin.getConfig().set(path + ".stock", maximum >= 0
                        ? Math.min(maximum, stock + amount) : stock + amount);
            }
            updateDemand(path, false);
            plugin.saveConfig();
            plugin.recordTransaction(player, "SELL", material.name(), amount, total);
            player.sendMessage(plugin.message("sold").replace("%amount%", String.valueOf(amount))
                    .replace("%item%", material.name()).replace("%price%", plugin.money(total)));
        }
    }

    private void updateDemand(String path, boolean bought) {
        if (!plugin.getConfig().getBoolean("settings.dynamic-pricing", true)) return;
        double current = plugin.getConfig().getDouble(path + ".dynamic.multiplier", 1.0);
        double step = plugin.getConfig().getDouble("settings.dynamic-price-step", 0.02);
        double min = plugin.getConfig().getDouble("settings.dynamic-price-min", 0.5);
        double max = plugin.getConfig().getDouble("settings.dynamic-price-max", 2.0);
        double next = current + (bought ? step : -step);
        plugin.getConfig().set(path + ".dynamic.multiplier", Math.max(min, Math.min(max, next)));
    }

    private boolean canFit(Player player, ItemStack item) {
        int remaining = item.getAmount();
        for (ItemStack content : player.getInventory().getStorageContents()) {
            if (content == null || content.getType().isAir()) remaining -= item.getMaxStackSize();
            else if (content.isSimilar(item)) remaining -= Math.max(0, content.getMaxStackSize() - content.getAmount());
            if (remaining <= 0) return true;
        }
        return remaining <= 0;
    }
}

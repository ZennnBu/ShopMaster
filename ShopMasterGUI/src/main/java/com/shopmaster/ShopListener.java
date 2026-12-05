package com.shopmaster;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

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

        if (holder.view().equals("categories")) {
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

        if (!holder.view().equals("items")) return;
        if (slot == 49) { plugin.menu().openCategories(player); return; }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) return;

        String matchedKey = null;
        var items = plugin.getConfig().getConfigurationSection("categories." + holder.category() + ".items");
        if (items == null) return;
        for (String key : items.getKeys(false)) {
            String materialName = plugin.getConfig().getString("categories." + holder.category() + ".items." + key + ".material", "STONE");
            Material material = Material.matchMaterial(materialName);
            if (material == clicked.getType()) { matchedKey = key; break; }
        }
        if (matchedKey == null) return;
        String path = "categories." + holder.category() + ".items." + matchedKey;
        boolean buy = event.isLeftClick();
        int amount = event.isShiftClick() ? 16 : 1;
        double unitPrice = plugin.getConfig().getDouble(path + (buy ? ".buy" : ".sell"), 0);
        if (unitPrice <= 0 || plugin.economy() == null) {
            player.sendMessage(plugin.message("economy-unavailable"));
            return;
        }
        Economy economy = plugin.economy();
        double total = unitPrice * amount;
        if (buy) {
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
            var leftovers = player.getInventory().addItem(purchase);
            if (!leftovers.isEmpty()) {
                economy.depositPlayer(player, total);
                player.sendMessage(plugin.message("inventory-full"));
                return;
            }
            player.sendMessage(plugin.message("purchased").replace("%amount%", String.valueOf(amount))
                    .replace("%item%", clicked.getType().name()).replace("%price%", plugin.money(total)));
        } else {
            int available = 0;
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && stack.getType() == clicked.getType()) available += stack.getAmount();
            }
            if (available < amount) {
                player.sendMessage(plugin.message("invalid-item"));
                return;
            }
            int remaining = amount;
            for (int i = 0; i < player.getInventory().getSize() && remaining > 0; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack == null || stack.getType() != clicked.getType()) continue;
                int take = Math.min(remaining, stack.getAmount());
                stack.setAmount(stack.getAmount() - take);
                remaining -= take;
                if (stack.getAmount() <= 0) player.getInventory().setItem(i, null);
            }
            economy.depositPlayer(player, total);
            player.sendMessage(plugin.message("sold").replace("%amount%", String.valueOf(amount))
                    .replace("%item%", clicked.getType().name()).replace("%price%", plugin.money(total)));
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


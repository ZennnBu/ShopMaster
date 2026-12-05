package com.shopmaster;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ShopHolder implements InventoryHolder {
    private final String view;
    private final String category;

    public ShopHolder(String view, String category) {
        this.view = view;
        this.category = category;
    }

    public String view() { return view; }
    public String category() { return category; }
    @Override public Inventory getInventory() { return null; }
}

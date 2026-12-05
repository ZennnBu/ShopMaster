package com.shopmaster;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ShopHolder implements InventoryHolder {
    private final String view;
    private final String category;
    private final int page;
    private final String itemKey;
    private final String action;
    private final int amount;
    private final String search;

    public ShopHolder(String view, String category) {
        this(view, category, 0, "", "", 1, "");
    }

    public ShopHolder(String view, String category, int page, String itemKey, String action, int amount, String search) {
        this.view = view;
        this.category = category == null ? "" : category;
        this.page = page;
        this.itemKey = itemKey == null ? "" : itemKey;
        this.action = action == null ? "" : action;
        this.amount = amount;
        this.search = search == null ? "" : search;
    }

    public String view() { return view; }
    public String category() { return category; }
    public int page() { return page; }
    public String itemKey() { return itemKey; }
    public String action() { return action; }
    public int amount() { return amount; }
    public String search() { return search; }

    @Override
    public Inventory getInventory() {
        return null;
    }
}

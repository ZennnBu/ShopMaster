# ShopMasterGUI

Classic Premium configurable shop plugin for Paper 1.21.11.

## Requirements
- Paper 1.21.11
- Java 21
- Vault
- An economy provider such as EssentialsX Economy

## Build
Run `gradle clean build` from this directory. The plugin JAR is created in `build/libs/`.

## Player commands
- `/shop` — open shop categories
- `/shop search <text>` — search configured shop items
- `/shop sell` — sell the configured item in your main hand
- `/shop sellall` — sell all configured sellable items

## Admin commands
- `/shopadmin` — open the in-game category/item editor
- `/shopadmin reload` — reload the configuration

## Permissions
- `shopmaster.use` — use the shop (default: true)
- `shopmaster.admin` — use the admin editor and reload (default: op)
- `shopmaster.discount.vip` — sample VIP discount permission (default: false)

## Features
- Classic Premium 54-slot category and item menus
- Search by item key, display name or material
- Pagination for long category/search results
- Buy and sell confirmation menu
- Buy 1 / buy 16 / sell 1 / sell 16 / sell 64
- Vault economy integration
- Per-item buy and sell prices
- Per-item stock, optional maximum stock and timed restocking
- Permission-based percentage discounts
- Demand-based dynamic price multiplier with configurable bounds
- Admin GUI for adjusting item buy/sell prices and finite stock
- Transaction audit log at `plugins/ShopMasterGUI/transactions.log`
- Configurable messages, currency symbol, categories and item metadata

## Configuration notes
Edit `plugins/ShopMasterGUI/config.yml`.

- Set `stock: -1` for unlimited stock.
- Set `stock` to a non-negative number to enable stock limits.
- Set `max-stock` to a non-negative number to refill an item during the configured restock interval.
- Set `max-stock: -1` to disable automatic restocking.
- Under an item's `discounts`, map a permission node to a discount percentage (0–90).
- Dynamic pricing changes the item's multiplier by the configured step after each shop purchase/sale, bounded by configured minimum and maximum values.
- The admin GUI changes prices in increments of 1 and changes finite stock in increments of 1. Unlimited stock remains unlimited until configured to a finite amount in config.yml.

## Economy setup
Install Vault and an economy provider such as EssentialsX Economy. ShopMasterGUI hooks into Vault and does not depend on EconomyShopGUI.

## Build artifacts
The GitHub Actions workflow builds the project in `ShopMasterGUI/` and publishes:
- `ShopMasterGUI-JAR`
- `ShopMasterGUI-Source` (complete project ZIP)

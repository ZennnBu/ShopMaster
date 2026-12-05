# ShopMasterGUI

A configurable Classic Premium shop plugin for Paper 1.21.11.

## Requirements
- Paper 1.21.11
- Java 21
- Vault
- An economy provider such as EssentialsX Economy

## Build
Run `gradle clean build`. The plugin JAR is created in `build/libs/`.

## Commands
- `/shop` — open the shop
- `/shop sell` — sell the item in your main hand
- `/shop sellall` — sell all configured sellable items
- `/shopadmin reload` — reload configuration (admin)

## Permissions
- `shopmaster.use` — use the shop (default: true)
- `shopmaster.admin` — reload configuration (default: op)

Prices and categories are configured in `plugins/ShopMasterGUI/config.yml`.

## Economy setup
Install Vault and an economy provider such as EssentialsX Economy. ShopMasterGUI hooks into Vault and does not require EconomyShopGUI.

## Development status
This repository rebuild is in progress. Advanced stock, dynamic pricing, discounts, editor GUI, transaction history, search and pagination are being added in subsequent implementation stages. Do not treat this initial foundation as the final feature-complete release.

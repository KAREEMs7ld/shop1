package me.shop;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Put items in, close the menu, get paid. */
public class SellMenu implements InventoryHolder {

    private final Inventory inventory = Bukkit.createInventory(this, 54, Component.text("sell"));

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}

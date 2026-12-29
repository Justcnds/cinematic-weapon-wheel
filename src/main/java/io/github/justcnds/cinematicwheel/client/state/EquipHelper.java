package io.github.justcnds.cinematicwheel.client.state;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;

/**
 * Equips the selected tool or weapon on wheel release.
 * Works on BOTH singleplayer AND pure vanilla multiplayer servers (zero server-side requirement).
 */
public final class EquipHelper {
    private EquipHelper() {}

    public static int getSelectedSlot(Inventory inv) {
        //? if >= 1.21.5 {
        return inv.getSelectedSlot();
        //?} else {
        /*return inv.selected;
        *///?}
    }

    public static void setSelectedSlot(Inventory inv, int slot) {
        //? if >= 1.21.5 {
        inv.setSelectedSlot(slot);
        //?} else {
        /*inv.selected = slot;
        *///?}
    }

    public static void equipSlot(Minecraft mc, int inventorySlot) {
        if (mc == null || mc.player == null || mc.gameMode == null) return;
        LocalPlayer player = mc.player;
        Inventory inv = player.getInventory();

        // Already in the hotbar (0..8)? Just select it instantly!
        if (inventorySlot >= 0 && inventorySlot < 9) {
            setSelectedSlot(inv, inventorySlot);
            return;
        }

        // Main inventory slot (9..35): swap with the currently selected hotbar slot using vanilla SWAP click
        if (inventorySlot >= 9 && inventorySlot < 36) {
            int hotbarIdx = getSelectedSlot(inv);
            // In InventoryMenu (containerId 0), main inventory slots map 1:1 to 9..35
            mc.gameMode.handleContainerInput(
                    player.inventoryMenu.containerId,
                    inventorySlot,
                    hotbarIdx,
                    ContainerInput.SWAP,
                    player
            );
        }
    }
}

package io.github.justcnds.cinematicwheel.client.state;

import io.github.justcnds.cinematicwheel.config.WheelConfig;
//? if >= 1.20.6 {
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
//?} else {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DiggerItem;
*///?}
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
//? if >= 1.20.6 {
import net.minecraft.world.item.MaceItem;
//?}
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TridentItem;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Context-aware inventory scanner (hotbar + main inventory 0..35).
 * - Holding a weapon -> Weapon Wheel (weapons only).
 * - Holding a tool   -> Tool Wheel (tools only).
 * - Empty hand / other item -> Combined fallback (all tools & weapons).
 */
public final class ToolScanner {
    public enum WheelMode {
        WEAPON,
        TOOL,
        ALL
    }

    private ToolScanner() {}

    public static WheelMode detectMode(Player player) {
        if (player == null) return WheelMode.ALL;
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return WheelMode.ALL;
        if (isTool(held)) return WheelMode.TOOL;
        if (isWeapon(held)) return WheelMode.WEAPON;
        return WheelMode.ALL;
    }

    public static List<WheelState.WheelEntry> scanForHeldItem(Player player) {
        return scan(player, detectMode(player));
    }

    /**
     * Context-aware preset resolution:
     * 1) If the currently held main-hand item belongs to a custom preset (1..4):
     *    - Prefer activeWheelPreset if the held item is already in it;
     *    - Otherwise auto-switch activeWheelPreset to the preset containing the held item!
     * 2) Otherwise use activeWheelPreset if it has pinned items in inventory;
     * 3) Finally fall back seamlessly to smart held-item weapon/tool scanning.
     */
    public static List<WheelState.WheelEntry> scanForActivePreset(Player player) {
        WheelConfig cfg = WheelConfig.get();
        cfg.ensurePresets();
        if (player != null) {
            ItemStack held = player.getMainHandItem();
            String heldId = getItemId(held);
            if (!heldId.isEmpty() && !cfg.isItemInPreset(cfg.activeWheelPreset, heldId)) {
                for (int i = 0; i < WheelConfig.PRESET_COUNT; i++) {
                    if (cfg.isItemInPreset(i, heldId)) {
                        cfg.activeWheelPreset = i;
                        break;
                    }
                }
            }
        }
        return scanPresetOrFallback(player, cfg.activeWheelPreset);
    }

    public static List<WheelState.WheelEntry> scanPresetOrFallback(Player player, int presetIdx) {
        List<WheelState.WheelEntry> custom = scanPreset(player, presetIdx);
        if (!custom.isEmpty()) {
            return custom;
        }
        return scanForHeldItem(player);
    }

    /**
     * Returns a stable item fingerprint: "namespace:item" for plain items, or
     * "namespace:item#<12-hex-hash>" when the item has custom DataComponents
     * (enchantments, custom name, potion contents, custom_data, etc.), while ignoring
     * volatile durability (DAMAGE) and anvil REPAIR_COST so normal use never breaks matching.
     */
    public static String getItemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        String baseId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        //? if >= 1.20.6 {
        DataComponentPatch stablePatch = stack.getComponentsPatch()
                .forget(type -> type == DataComponents.DAMAGE || type == DataComponents.REPAIR_COST);
        if (stablePatch.isEmpty()) {
            return baseId;
        }
        DataComponentPatch.SplitResult split = stablePatch.split();
        List<String> tokens = new ArrayList<>();
        for (TypedDataComponent<?> comp : split.added()) {
            tokens.add("+" + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(comp.type()) + "=" + comp.value());
        }
        for (DataComponentType<?> removed : split.removed()) {
            tokens.add("-" + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(removed));
        }
        tokens.sort(Comparator.naturalOrder());
        StringBuilder sb = new StringBuilder();
        for (String tok : tokens) {
            sb.append(tok).append(';');
        }
        return baseId + "#" + shortSha256(sb.toString());
        //?} else {
        /*CompoundTag tag = stack.getTag();
        if (tag == null || tag.isEmpty()) {
            return baseId;
        }
        CompoundTag stableTag = tag.copy();
        stableTag.remove("Damage");
        stableTag.remove("RepairCost");
        if (stableTag.isEmpty()) {
            return baseId;
        }
        return baseId + "#" + shortSha256(stableTag.toString());
        *///?}
    }

    public static String extractBaseItemId(String itemKey) {
        if (itemKey == null || itemKey.isEmpty()) return "";
        int hashIdx = itemKey.indexOf('#');
        return hashIdx >= 0 ? itemKey.substring(0, hashIdx) : itemKey;
    }

    private static String shortSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(12);
            for (int i = 0; i < 6; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    public static List<WheelState.WheelEntry> scanPreset(Player player, int presetIdx) {
        List<WheelState.WheelEntry> result = new ArrayList<>();
        if (player == null) return result;
        Inventory inv = player.getInventory();
        int size = Math.min(inv.getContainerSize(), 36);
        List<String> pinnedIds = WheelConfig.get().getPresetItems(presetIdx);
        boolean[] usedSlots = new boolean[size];
        for (String targetId : pinnedIds) {
            if (targetId == null || targetId.isBlank()) continue;
            for (int slot = 0; slot < size; slot++) {
                if (usedSlots[slot]) continue;
                ItemStack stack = inv.getItem(slot);
                if (stack.isEmpty()) continue;
                if (targetId.equals(getItemId(stack))) {
                    usedSlots[slot] = true;
                    result.add(new WheelState.WheelEntry(slot, stack.getHoverName().getString(), stack.copy()));
                    break;
                }
            }
        }
        return result;
    }

    public static boolean isUsingCustomPreset(Player player, int presetIdx) {
        return !scanPreset(player, presetIdx).isEmpty();
    }

    public static List<WheelState.WheelEntry> scanToolsAndWeapons(Player player) {
        return scan(player, WheelMode.ALL);
    }

    public static List<WheelState.WheelEntry> scan(Player player, WheelMode mode) {
        List<WheelState.WheelEntry> result = new ArrayList<>();
        if (player == null) return result;
        Inventory inv = player.getInventory();
        int size = inv.getContainerSize();
        for (int slot = 0; slot < Math.min(size, 36); slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty()) continue;
            boolean match = switch (mode) {
                case WEAPON -> isWeapon(stack);
                case TOOL -> isTool(stack);
                case ALL -> isWeapon(stack) || isTool(stack);
            };
            if (match) {
                result.add(new WheelState.WheelEntry(slot, stack.getHoverName().getString(), stack.copy()));
            }
        }
        return result;
    }

    public static int findIndexForSlot(List<WheelState.WheelEntry> entries, int inventorySlot) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).inventorySlot() == inventorySlot) {
                return i;
            }
        }
        return 0;
    }

    public static boolean isTool(ItemStack stack) {
        if (stack.isEmpty()) return false;
        // Standard harvesting / utility tools (axes stay in Tool Wheel so mining/woodcutting stays clean)
        if (stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES)) {
            return true;
        }
        var item = stack.getItem();
        if (item instanceof FishingRodItem
                || item instanceof ShearsItem
                || item instanceof FlintAndSteelItem) {
            return true;
        }
        // Modded or data-driven tools (exclude dedicated swords/weapons)
        //? if >= 1.20.6 {
        return stack.has(DataComponents.TOOL) && !stack.is(ItemTags.SWORDS);
        //?} else {
        /*return item instanceof DiggerItem;
        *///?}
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        // Exclude mining/harvesting tools from Weapon Wheel
        if (stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES)) {
            return false;
        }
        if (stack.is(ItemTags.SWORDS)) {
            return true;
        }
        var item = stack.getItem();
        if (item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof TridentItem
                //? if >= 1.20.6 {
                || item instanceof MaceItem
                //?}
                || item instanceof ShieldItem) {
            return true;
        }
        //? if >= 1.21.5 {
        return stack.has(DataComponents.WEAPON);
        //?} else {
        /*return item instanceof net.minecraft.world.item.SwordItem;
        *///?}
    }

    public static boolean isToolOrWeapon(ItemStack stack) {
        return isWeapon(stack) || isTool(stack);
    }
}

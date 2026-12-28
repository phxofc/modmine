package br.com.aurora;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

public final class Suit {
    public static final ResourceKey<EquipmentAsset> ASSET = ResourceKey.create(
            EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("aurora", "aurora"));
    /** Ordem da montagem: dos pés à cabeça. */
    public static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static final Item[] ITEMS = {
            Items.NETHERITE_BOOTS, Items.NETHERITE_LEGGINGS, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_HELMET};

    public static boolean isSuit(ItemStack stack) {
        Equippable e = stack.get(DataComponents.EQUIPPABLE);
        return e != null && e.assetId().equals(Optional.of(ASSET));
    }

    public static boolean wearingHelmet(Player p) {
        return isSuit(p.getItemBySlot(EquipmentSlot.HEAD));
    }

    public static void equip(ServerPlayer p, int i) {
        ItemStack s = new ItemStack(ITEMS[i]);
        s.set(DataComponents.EQUIPPABLE, Equippable.builder(SLOTS[i]).setAsset(ASSET).build());
        s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Nanotraje Aurora"));
        s.enchant(p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.BINDING_CURSE), 1);
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        p.setItemSlot(SLOTS[i], s);
    }

    /** Apaga peças do traje fora do lugar (ou todas, se keepWorn for falso). */
    public static boolean purge(ServerPlayer p, boolean keepWorn) {
        boolean removed = false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!isSuit(s)) continue;
            boolean worn = false;
            for (EquipmentSlot slot : SLOTS) if (p.getItemBySlot(slot) == s) worn = true;
            if (keepWorn && worn) continue;
            inv.setItem(i, ItemStack.EMPTY);
            removed = true;
        }
        for (EquipmentSlot slot : SLOTS) {
            if (!keepWorn && isSuit(p.getItemBySlot(slot))) {
                p.setItemSlot(slot, ItemStack.EMPTY);
                removed = true;
            }
        }
        if (isSuit(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        return removed;
    }
}

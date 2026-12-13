package dev.endlessnightmare.game;

import dev.endlessnightmare.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.SimpleContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;

import java.util.List;
import java.util.Locale;

public final class ResearchMenu extends ChestMenu {
    private final SimpleContainer researchInventory;
    private String category;

    public ResearchMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, data.readUtf(16));
    }

    public ResearchMenu(int containerId, Inventory inventory, String category) {
        this(containerId, inventory, new SimpleContainer(54), category);
    }

    private ResearchMenu(int containerId, Inventory inventory, SimpleContainer container, String category) {
        super(ModMenus.RESEARCH_MENU.get(), containerId, inventory, container, 6);
        this.researchInventory = container;
        this.category = validCategory(category) ? category : "weaponry";
        refresh(inventory.player);
    }

    private static boolean validCategory(String value) {
        return value.equals("weaponry") || value.equals("turrets") || value.equals("machines");
    }

    private void refresh(Player player) {
        researchInventory.clearContent();
        putButton(0, Items.IRON_SWORD, "Weaponry");
        putButton(1, Items.DISPENSER, "Turrets");
        putButton(2, Items.REDSTONE, "Power / Machines");
        double points = player instanceof ServerPlayer serverPlayer
                ? EndlessWorldData.get(serverPlayer.serverLevel()).getResearchPoints(player.getUUID()) : 0.0D;
        putButton(4, Items.KNOWLEDGE_BOOK, String.format(Locale.ROOT, "Research Points: %.1f RP", points));
        List<ResearchMenuService.Technology> entries = ResearchMenuService.TECHNOLOGIES.stream()
                .filter(technology -> technology.category().equals(category))
                .sorted(java.util.Comparator.comparingDouble(ResearchMenuService.Technology::cost)).toList();
        int slot = 9;
        for (ResearchMenuService.Technology technology : entries) {
            if (slot >= 54) break;
            EndlessWorldData data = player instanceof ServerPlayer serverPlayer
                    ? EndlessWorldData.get(serverPlayer.serverLevel()) : null;
            boolean unlocked = data != null && data.hasResearch(player.getUUID(), technology.key());
            boolean available = technology.prerequisite().isEmpty()
                    || data != null && data.hasResearch(player.getUUID(), technology.prerequisite());
            Item icon = switch (category) {
                case "weaponry" -> Items.CROSSBOW;
                case "turrets" -> Items.DISPENSER;
                default -> Items.REDSTONE_BLOCK;
            };
            ItemStack stack = new ItemStack(unlocked ? Items.LIME_DYE : available ? icon : Items.BARRIER);
            String status = unlocked ? " · UNLOCKED"
                    : available ? "" : " · REQUIRES " + technology.prerequisite().replace('_', ' ').toUpperCase(Locale.ROOT);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(String.format(Locale.ROOT, "%s · %.0f RP%s",
                    technology.name(), technology.cost(), status)));
            researchInventory.setItem(slot++, stack);
        }
    }

    private void putButton(int slot, Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        researchInventory.setItem(slot, stack);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < 54) {
            if (clickType != ClickType.PICKUP || button != 0) {
                return;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                if (slotId == 0) category = "weaponry";
                else if (slotId == 1) category = "turrets";
                else if (slotId == 2) category = "machines";
                else if (slotId >= 9) {
                    List<ResearchMenuService.Technology> entries = ResearchMenuService.TECHNOLOGIES.stream()
                            .filter(technology -> technology.category().equals(category))
                            .sorted(java.util.Comparator.comparingDouble(ResearchMenuService.Technology::cost)).toList();
                    int index = slotId - 9;
                    if (index >= 0 && index < entries.size()) {
                        ResearchMenuService.purchase(serverPlayer, entries.get(index).key());
                    }
                }
                refresh(player);
                broadcastChanges();
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }
}

package dev.arnav.civilizations.gui;

import dev.arnav.civilizations.model.Application;
import dev.arnav.civilizations.model.CivMember;
import dev.arnav.civilizations.model.Civilization;
import dev.arnav.civilizations.service.CivilizationService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public class GuiManager {
    private final CivilizationService civilizations;

    public GuiManager(CivilizationService civilizations) {
        this.civilizations = civilizations;
    }

    public Inventory createInfoMenu(Civilization civ) {
        Inventory inventory = Bukkit.createInventory(null, 27, "Civ Info: " + civ.getName());
        inventory.setItem(10, item(Material.GRASS_BLOCK, civ.getName(), List.of(
            "Created: " + new Date(civ.getCreatedAt()),
            "Members: " + civ.getMembers().size(),
            "Online Members: " + civilizations.getOnlineMemberCount(civ),
            "Power: " + civilizations.getPower(civ),
            "Claims: " + civilizations.getClaimSet(civ).size(),
            "HQ: " + civ.getHqChunks().size(),
            "Join Mode: " + civ.getJoinMode()
        )));
        inventory.setItem(12, item(Material.REDSTONE, "Faction Power", List.of(
            "Current Power: " + civilizations.getPower(civ),
            "Claim Capacity: " + civilizations.getMaxClaims(civ)
        )));
        inventory.setItem(14, item(Material.CLOCK, "Weekly Activity", List.of(String.format("%.2f hours", civilizations.getActivityHours(civ)))));
        inventory.setItem(16, item(Material.COMPASS, "Coup Status", List.of(civilizations.getCoupStatus(civ))));
        inventory.setItem(22, item(Material.PLAYER_HEAD, "View Members", List.of(
            "Click to open the member list",
            "Total Members: " + civ.getMembers().size(),
            "Online Members: " + civilizations.getOnlineMemberCount(civ)
        )));
        return inventory;
    }

    public Inventory createMembersMenu(Civilization civ) {
        Inventory inventory = Bukkit.createInventory(null, 54, "Members: " + civ.getName());
        List<CivMember> members = new ArrayList<>(civ.getMembers().values());
        members.sort(Comparator.comparing(CivMember::getRank).thenComparing(member -> name(member.getUuid())));
        int slot = 0;
        for (CivMember member : members) {
            if (slot >= inventory.getSize()) break;
            inventory.setItem(slot++, playerHead(member.getUuid(), name(member.getUuid()), List.of(
                "Rank: " + member.getRank(),
                String.format("Weekly Hours: %.2f", civilizations.getWeeklyHours(member)),
                "Power: " + civilizations.getPower(member)
            )));
        }
        return inventory;
    }

    public Inventory createApplicationsMenu(Civilization civ) {
        Inventory inventory = Bukkit.createInventory(null, 54, "Applications: " + civ.getName());
        int slot = 0;
        for (Application application : civ.getApplications().values()) {
            if (slot >= inventory.getSize()) break;
            inventory.setItem(slot++, item(Material.BOOK, name(application.getPlayerId()), List.of(
                "Applied At: " + application.getCreatedAt(),
                "Use /cv acceptapp " + name(application.getPlayerId()),
                "Use /cv denyapp " + name(application.getPlayerId())
            )));
        }
        return inventory;
    }

    private ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack playerHead(UUID uuid, String name, List<String> lore) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
        meta.setDisplayName(name);
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        stack.setItemMeta(meta);
        return stack;
    }

    private String name(java.util.UUID uuid) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        return player.getName() == null ? uuid.toString() : player.getName();
    }
}

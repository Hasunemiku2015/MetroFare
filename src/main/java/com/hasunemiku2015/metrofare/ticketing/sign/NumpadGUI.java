package com.hasunemiku2015.metrofare.ticketing.sign;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Dependency-free 3x9 chest inventory numpad GUI for numeric input.
 * <p>
 * Layout:
 * <pre>
 * [ ][ ][1][2][3][ ][✔][ ][ ]
 * [ ][ ][4][5][6][0][←][ ][ ]
 * [ ][ ][7][8][9][.][✖][ ][ ]
 * </pre>
 */
public class NumpadGUI implements Listener {
    private static final int INVENTORY_SIZE = 27;
    private static final int MAX_LENGTH = 10;
    private static final int MAX_DECIMALS = 3;

    private static final int SLOT_1 = 2;
    private static final int SLOT_2 = 3;
    private static final int SLOT_3 = 4;
    private static final int SLOT_CONFIRM = 6;

    private static final int SLOT_4 = 11;
    private static final int SLOT_5 = 12;
    private static final int SLOT_6 = 13;
    private static final int SLOT_0 = 14;
    private static final int SLOT_BACKSPACE = 15;

    private static final int SLOT_7 = 20;
    private static final int SLOT_8 = 21;
    private static final int SLOT_9 = 22;
    private static final int SLOT_DECIMAL = 23;
    private static final int SLOT_CANCEL = 24;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private static final ItemStack[] LAYOUT = buildLayout();

    private static ItemStack[] buildLayout() {
        ItemStack[] items = new ItemStack[INVENTORY_SIZE];
        items[SLOT_1] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "1");
        items[SLOT_2] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "2");
        items[SLOT_3] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "3");
        items[SLOT_4] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "4");
        items[SLOT_5] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "5");
        items[SLOT_6] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "6");
        items[SLOT_7] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "7");
        items[SLOT_8] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "8");
        items[SLOT_9] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "9");
        items[SLOT_0] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + "0");
        items[SLOT_DECIMAL] = button(Material.GRAY_TERRACOTTA, ChatColor.WHITE + ".");
        items[SLOT_BACKSPACE] = button(Material.LIGHT_GRAY_TERRACOTTA, ChatColor.WHITE + "← Backspace");
        // Light blue terracotta contrasts clearly against red terracotta for common CVD types.
        items[SLOT_CONFIRM] = button(Material.LIGHT_BLUE_TERRACOTTA, ChatColor.AQUA + "✔ Confirm");
        items[SLOT_CANCEL] = button(Material.RED_TERRACOTTA, ChatColor.RED + "✖ Cancel");
        return items;
    }

    private static ItemStack button(Material material, String name) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static void open(Player player, String title, BiConsumer<Player, String> onConfirm) {
        Session session = new Session(title, onConfirm);
        SESSIONS.put(player.getUniqueId(), session);
        render(player, session);
    }

    private static void render(Player player, Session session) {
        String display = session.input.length() == 0 ? "0" : session.input.toString();
        Inventory inv = Bukkit.createInventory(new NumpadHolder(), INVENTORY_SIZE, session.title + " (" + display + ")");
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            if (LAYOUT[i] != null) {
                inv.setItem(i, LAYOUT[i]);
            }
        }
        session.reopening = true;
        try {
            player.openInventory(inv);
        } finally {
            session.reopening = false;
        }
    }

    private static void appendDigit(Session session, char digit) {
        if (session.input.length() >= MAX_LENGTH) {
            return;
        }
        int dotIndex = session.input.indexOf(".");
        if (dotIndex != -1 && session.input.length() - dotIndex - 1 >= MAX_DECIMALS) {
            return;
        }
        if (session.input.length() == 1 && session.input.charAt(0) == '0') {
            if (digit == '0') {
                return;
            }
            session.input.setCharAt(0, digit);
            return;
        }
        session.input.append(digit);
    }

    private static void appendDecimal(Session session) {
        if (session.input.indexOf(".") != -1 || session.input.length() >= MAX_LENGTH - 1) {
            return;
        }
        if (session.input.length() == 0) {
            session.input.append("0.");
            return;
        }
        session.input.append('.');
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof NumpadHolder)) {
            return;
        }
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        Session session = SESSIONS.get(player.getUniqueId());
        if (session == null) {
            player.closeInventory();
            return;
        }

        int slot = event.getRawSlot();
        switch (slot) {
            case SLOT_0: appendDigit(session, '0'); break;
            case SLOT_1: appendDigit(session, '1'); break;
            case SLOT_2: appendDigit(session, '2'); break;
            case SLOT_3: appendDigit(session, '3'); break;
            case SLOT_4: appendDigit(session, '4'); break;
            case SLOT_5: appendDigit(session, '5'); break;
            case SLOT_6: appendDigit(session, '6'); break;
            case SLOT_7: appendDigit(session, '7'); break;
            case SLOT_8: appendDigit(session, '8'); break;
            case SLOT_9: appendDigit(session, '9'); break;
            case SLOT_DECIMAL:
                appendDecimal(session);
                break;
            case SLOT_BACKSPACE:
                if (session.input.length() > 0) {
                    session.input.deleteCharAt(session.input.length() - 1);
                }
                break;
            case SLOT_CONFIRM: {
                SESSIONS.remove(player.getUniqueId());
                String value = session.input.toString();
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
                player.closeInventory();
                session.onConfirm.accept(player, value);
                return;
            }
            case SLOT_CANCEL:
                SESSIONS.remove(player.getUniqueId());
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.8f);
                player.closeInventory();
                return;
            default:
                return;
        }

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.0f);
        render(player, session);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof NumpadHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof NumpadHolder)) {
            return;
        }
        Session session = SESSIONS.get(event.getPlayer().getUniqueId());
        if (session != null && !session.reopening) {
            // ESC or external close cancels the operation.
            SESSIONS.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        SESSIONS.remove(event.getPlayer().getUniqueId());
    }

    private static final class Session {
        final String title;
        final BiConsumer<Player, String> onConfirm;
        final StringBuilder input = new StringBuilder();
        boolean reopening;

        Session(String title, BiConsumer<Player, String> onConfirm) {
            this.title = title;
            this.onConfirm = onConfirm;
        }
    }

    private static final class NumpadHolder implements InventoryHolder {
        @Override
        public @NotNull Inventory getInventory() {
            throw new UnsupportedOperationException();
        }
    }
}

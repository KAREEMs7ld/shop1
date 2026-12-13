package me.shop;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

import java.io.File;

public class ShopPlugin extends JavaPlugin {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private Economy economy;
    private FileConfiguration shopConfig;
    private SellPrices sellPrices;
    private AuctionHouse auctionHouse;
    private CombatManager combat;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("shop.yml", false);
        saveResource("sell.yml", false);
        shopConfig = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "shop.yml"));
        economy = new Economy(this);
        sellPrices = new SellPrices(this);
        auctionHouse = new AuctionHouse(this);
        combat = new CombatManager(this);

        getServer().getPluginManager().registerEvents(new ShopListener(this), this);
        getServer().getPluginManager().registerEvents(new SellListener(this), this);
        getServer().getPluginManager().registerEvents(new AuctionListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        // hover tooltip with the sell price (needs PacketEvents)
        if (getConfig().getBoolean("sell-tooltip.enabled", true)) {
            if (getServer().getPluginManager().getPlugin("packetevents") != null) {
                new PriceTooltip(this).register();
                getLogger().info("PacketEvents found: sell prices will show on item tooltips.");
            } else {
                getLogger().warning("Install the PacketEvents plugin to show sell prices on item tooltips.");
            }
        }
        // PlaceholderAPI placeholders (%shop_money%, %shop_shards%) if PAPI is installed
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new ShopExpansion(this).register();
            getLogger().info("PlaceholderAPI found: registered %shop_money% and %shop_shards%.");
        }
        // autosave balances every 5 minutes
        Bukkit.getScheduler().runTaskTimer(this, economy::save, 6000L, 6000L);

        // shard reward for every online player
        if (getConfig().getBoolean("shard-reward.enabled", true)) {
            double amount = getConfig().getDouble("shard-reward.amount", 1);
            long ticks = Math.max(1, getConfig().getLong("shard-reward.interval-minutes", 3)) * 60L * 20L;
            Bukkit.getScheduler().runTaskTimer(this, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    economy.add(p.getUniqueId(), Economy.SHARDS, amount);
                    msg(p, "<light_purple>+" + economy.format(Economy.SHARDS, amount) + "<gray> for playing!");
                }
            }, ticks, ticks);
        }
    }

    @Override
    public void onDisable() {
        if (economy != null) economy.save();
    }

    public Economy economy() {
        return economy;
    }

    public SellPrices sellPrices() {
        return sellPrices;
    }

    public CombatManager combat() {
        return combat;
    }

    public AuctionHouse auctionHouse() {
        return auctionHouse;
    }

    public FileConfiguration shopConfig() {
        return shopConfig;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase()) {
            case "shop" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
                new ShopMenu(this, null).open(p);
            }
            case "balance" -> {
                OfflinePlayer target;
                if (args.length > 0) target = Bukkit.getOfflinePlayerIfCached(args[0]);
                else if (sender instanceof Player p) target = p;
                else { sender.sendMessage("Usage: /balance <player>"); return true; }
                if (target == null) { msg(sender, "<red>Player not found."); return true; }
                msg(sender, "<gray>" + target.getName() + ": <green>"
                        + economy.format(Economy.MONEY, economy.get(target.getUniqueId(), Economy.MONEY))
                        + "<gray> | <light_purple>"
                        + economy.format(Economy.SHARDS, economy.get(target.getUniqueId(), Economy.SHARDS)));
            }
            case "pay" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
                if (args.length < 2) { msg(p, "<red>Usage: /pay <player> <amount>"); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                Double amount = parse(args[1]);
                if (target == null) { msg(p, "<red>Player is not online."); return true; }
                if (amount == null || amount <= 0) { msg(p, "<red>Invalid amount."); return true; }
                if (target.equals(p)) { msg(p, "<red>You can't pay yourself."); return true; }
                if (!economy.withdraw(p.getUniqueId(), Economy.MONEY, amount)) { msg(p, "<red>Not enough money."); return true; }
                economy.add(target.getUniqueId(), Economy.MONEY, amount);
                msg(p, "<green>You paid <white>" + target.getName() + " " + economy.format(amount));
                msg(target, "<green>" + p.getName() + " paid you <white>" + economy.format(amount));
            }
            case "sell" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
                p.openInventory(new SellMenu().getInventory());
                msg(p, "<gray>Put items in and close the menu to sell them.");
            }
            case "ah" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
                if (args.length == 0) { new AuctionMenu(this, p, AuctionMenu.Mode.BROWSE, 0).open(); return true; }
                if (args[0].equalsIgnoreCase("mine")) { new AuctionMenu(this, p, AuctionMenu.Mode.MINE, 0).open(); return true; }
                if (!args[0].equalsIgnoreCase("sell")) { msg(p, "<red>Usage: /ah, /ah mine, /ah sell <price>"); return true; }
                if (args.length < 2) { msg(p, "<red>Usage: /ah sell <price>"); return true; }

                Double price = parse(args[1]);
                if (price == null || price <= 0 || price > 1_000_000_000_000d) { msg(p, "<red>Invalid price."); return true; }
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (hand.getType().isAir()) { msg(p, "<red>Hold the item you want to sell."); return true; }
                int max = getConfig().getInt("auction.max-listings", 10);
                if (auctionHouse.countBy(p.getUniqueId()) >= max) { msg(p, "<red>You already have " + max + " listings."); return true; }

                long now = System.currentTimeMillis();
                long hours = getConfig().getLong("auction.duration-hours", 48);
                auctionHouse.add(new AuctionHouse.Listing(UUID.randomUUID().toString(), p.getUniqueId(), p.getName(),
                        hand.clone(), price, now, now + hours * 3_600_000L));
                p.getInventory().setItemInMainHand(null);
                msg(p, "<green>Listed for <white>" + economy.format(price) + "<green>. It expires in " + hours + "h.");
            }
            case "giveshards" -> {
                if (!sender.hasPermission("shop.admin")) { msg(sender, "<red>No permission."); return true; }
                if (args.length < 1) { msg(sender, "<red>Usage: /giveshards <amount> [player]"); return true; }
                Double amount = parse(args[0]);
                if (amount == null || amount <= 0) { msg(sender, "<red>Invalid amount."); return true; }
                OfflinePlayer target;
                if (args.length > 1) target = Bukkit.getOfflinePlayerIfCached(args[1]);
                else if (sender instanceof Player p) target = p;
                else { msg(sender, "<red>Console must name a player: /giveshards <amount> <player>"); return true; }
                if (target == null) { msg(sender, "<red>Player not found."); return true; }
                UUID id = target.getUniqueId();
                economy.add(id, Economy.SHARDS, amount);
                msg(sender, "<green>Gave <light_purple>" + economy.format(Economy.SHARDS, amount)
                        + "<green> to <white>" + target.getName() + "<green>. Now: <light_purple>"
                        + economy.format(Economy.SHARDS, economy.get(id, Economy.SHARDS)));
            }
            case "eco" -> {
                if (args.length < 3) { msg(sender, "<red>Usage: /eco <give|take|set> <player> <amount> [money|shards]"); return true; }
                OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
                Double amount = parse(args[2]);
                String cur = args.length > 3 ? args[3].toLowerCase() : Economy.MONEY;
                if (target == null) { msg(sender, "<red>Player not found."); return true; }
                if (amount == null || amount < 0) { msg(sender, "<red>Invalid amount."); return true; }
                if (!Economy.isCurrency(cur)) { msg(sender, "<red>Currency must be money or shards."); return true; }
                UUID id = target.getUniqueId();
                switch (args[0].toLowerCase()) {
                    case "give" -> economy.add(id, cur, amount);
                    case "take" -> economy.set(id, cur, economy.get(id, cur) - amount);
                    case "set" -> economy.set(id, cur, amount);
                    default -> { msg(sender, "<red>Use give, take or set."); return true; }
                }
                msg(sender, "<green>" + target.getName() + " now has <white>" + economy.format(cur, economy.get(id, cur)));
            }
        }
        return true;
    }

    private Double parse(String s) {
        try {
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void msg(CommandSender to, String mini) {
        to.sendMessage(MM.deserialize(mini));
    }
}

package ua.magmaworld.cases;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class MagmaCases extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private File dataFile;
    private FileConfiguration dataConfig;
    private Location caseLocation;
    private boolean isOpening = false;

    public record Reward(String id, String displayName, Material material, double chance, String groupOrAmount, int weight) {}

    private final List<Reward> donateRewards = new ArrayList<>();
    private final List<Reward> magmustikiRewards = new ArrayList<>();
    private final int[] durations = {30, 60, 90};

    private static final Component MENU_TITLE = color("&#9D00FF&lМагические кейсы &8| &#FF5500MagmaWorld");

    @Override
    public void onEnable() {
        setupData();
        initRewards();
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("mcase")).setExecutor(this);
        Objects.requireNonNull(getCommand("mcase")).setTabCompleter(this);
        getLogger().info("MagmaCases успешно запущен!");
    }

    private void setupData() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try { dataFile.createNewFile(); } catch (IOException ignored) {}
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        if (dataConfig.contains("location")) {
            caseLocation = dataConfig.getLocation("location");
        }
    }

    private void saveData() {
        try { dataConfig.save(dataFile); } catch (IOException ignored) {}
    }
      private void initRewards() {
        donateRewards.clear();
        donateRewards.add(new Reward("spark", "&#9D00FF&l[&fSpark&#9D00FF&l]", Material.COAL_BLOCK, 35.0, "spark", 1));
        donateRewards.add(new Reward("ember", "&#9D00FF&l[&6Ember&#9D00FF&l]", Material.COPPER_BLOCK, 25.0, "ember", 2));
        donateRewards.add(new Reward("pyro", "&#9D00FF&l[&cPyro&#9D00FF&l]", Material.IRON_BLOCK, 16.0, "pyro", 3));
        donateRewards.add(new Reward("aether", "&#9D00FF&l[&bAether&#9D00FF&l]", Material.GOLD_BLOCK, 10.0, "aether", 4));
        donateRewards.add(new Reward("void", "&#9D00FF&l[&5Void&#9D00FF&l]", Material.LAPIS_BLOCK, 6.5, "void", 5));
        donateRewards.add(new Reward("chrono", "&#9D00FF&l[&aChrono&#9D00FF&l]", Material.EMERALD_BLOCK, 4.0, "chrono", 6));
        donateRewards.add(new Reward("inferno", "&#9D00FF&l[&4Inferno&#9D00FF&l]", Material.DIAMOND_BLOCK, 2.5, "inferno", 7));
        donateRewards.add(new Reward("magma", "&#9D00FF&l[&#FF2A1FMagma&#9D00FF&l]", Material.NETHERITE_BLOCK, 1.0, "magma", 8));

        magmustikiRewards.clear();
        magmustikiRewards.add(new Reward("m25", "&#FF5500&l25 Магмустиков", Material.MAGMA_CREAM, 25.0, "25", 0));
        magmustikiRewards.add(new Reward("m50", "&#FF5500&l50 Магмустиков", Material.MAGMA_CREAM, 22.0, "50", 0));
        magmustikiRewards.add(new Reward("m75", "&#FF5500&l75 Магмустиков", Material.MAGMA_CREAM, 18.0, "75", 0));
        magmustikiRewards.add(new Reward("m100", "&#FF5500&l100 Магмустиков", Material.BLAZE_POWDER, 14.0, "100", 0));
        magmustikiRewards.add(new Reward("m150", "&#FF5500&l150 Магмустиков", Material.BLAZE_POWDER, 9.0, "150", 0));
        magmustikiRewards.add(new Reward("m200", "&#FF5500&l200 Магмустиков", Material.FIRE_CHARGE, 5.5, "200", 0));
        magmustikiRewards.add(new Reward("m300", "&#FF5500&l300 Магмустиков", Material.FIRE_CHARGE, 3.5, "300", 0));
        magmustikiRewards.add(new Reward("m400", "&#9D00FF&l400 Магмустиков", Material.MAGMA_BLOCK, 2.0, "400", 0));
        magmustikiRewards.add(new Reward("m500", "&#9D00FF&l500 Магмустиков", Material.MAGMA_BLOCK, 1.0, "500", 0));
    }

    public int getKeys(UUID uuid, String type) {
        return dataConfig.getInt("players." + uuid + "." + type, 0);
    }

    public void addKeys(UUID uuid, String type, int amount) {
        int current = getKeys(uuid, type);
        dataConfig.set("players." + uuid + "." + type, Math.max(0, current + amount));
        saveData();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (caseLocation == null || e.getClickedBlock() == null) return;
        if (!e.getClickedBlock().getLocation().equals(caseLocation)) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.LEFT_CLICK_BLOCK) return;

        e.setCancelled(true);
        openCaseMenu(e.getPlayer());
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (caseLocation != null && e.getBlock().getLocation().equals(caseLocation)) {
            if (!e.getPlayer().hasPermission("magmacases.admin")) {
                e.setCancelled(true);
            }
        }
    }

    public void openCaseMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, MENU_TITLE);

        ItemStack glass = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta gm = glass.getItemMeta();
        gm.displayName(Component.empty());
        glass.setItemMeta(gm);
        for (int i = 0; i < 27; i++) inv.setItem(i, glass);

        int donKeys = getKeys(player.getUniqueId(), "donate");
        inv.setItem(11, createItem(Material.ENDER_CHEST, "&#9D00FF&lДонат-кейс", true, List.of(
                "",
                "&7Ваши ключи: &#FF5500" + donKeys + " шт.",
                "",
                "&fВозможные привилегии &7(на 30, 60 или 90 дней)&f:",
                " &8▪ &#9D00FF[&fSpark&#9D00FF]",
                " &8▪ &#9D00FF[&6Ember&#9D00FF]",
                " &8▪ &#9D00FF[&cPyro&#9D00FF]",
                " &8▪ &#9D00FF[&bAether&#9D00FF]",
                " &8▪ &#9D00FF[&5Void&#9D00FF]",
                " &8▪ &#9D00FF[&aChrono&#9D00FF]",
                " &8▪ &#9D00FF[&4Inferno&#9D00FF]",
                " &8▪ &#9D00FF[&#FF2A1FMagma&#9D00FF]",
                "",
                donKeys > 0 ? "&#FF5500▶ Нажмите, чтобы открыть кейс" : "&c✖ У вас нет ключей"
        )));

        int magmKeys = getKeys(player.getUniqueId(), "magmustiki");
        inv.setItem(15, createItem(Material.MAGMA_CREAM, "&#FF5500&lКейс с Магмустиками", true, List.of(
                "",
                "&7Ваши ключи: &#FF5500" + magmKeys + " шт.",
                "",
                "&fМожет выпасть валюта:",
                " &8▪ &#FF550025&7, &#FF550050&7, &#FF550075&7, &#FF5500100&7, &#FF5500150",
                " &8▪ &#FF5500200&7, &#FF5500300&7, &#FF5500400&7, &#FF5500500 &fМагмустиков",
                "",
                magmKeys > 0 ? "&#FF5500▶ Нажмите, чтобы открыть кейс" : "&c✖ У вас нет ключей"
        )));

        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!e.getView().title().equals(MENU_TITLE)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) return;

        int slot = e.getRawSlot();
        if (slot == 11) {
            startOpening(player, "donate");
        } else if (slot == 15) {
            startOpening(player, "magmustiki");
        }
    }
      private void startOpening(Player player, String type) {
        if (caseLocation == null) {
            player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &cБлок кейсов не установлен!"));
            return;
        }
        if (isOpening) {
            player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &eКейс уже открывается, подождите пару секунд!"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        int keys = getKeys(player.getUniqueId(), type);
        if (keys <= 0) {
            player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &cУ вас недостаточно ключей для этого кейса!"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        addKeys(player.getUniqueId(), type, -1);
        player.closeInventory();
        isOpening = true;

        List<Reward> pool = type.equals("donate") ? donateRewards : magmustikiRewards;
        Reward won = rollReward(pool);
        int days = type.equals("donate") ? durations[ThreadLocalRandom.current().nextInt(durations.length)] : 0;

        new CaseAnimation(this, caseLocation, pool, won, days, () -> {
            giveReward(player, type, won, days);
            isOpening = false;
        }).start();
    }

    private Reward rollReward(List<Reward> pool) {
        double total = pool.stream().mapToDouble(Reward::chance).sum();
        double r = ThreadLocalRandom.current().nextDouble(total);
        double current = 0;
        for (Reward reward : pool) {
            current += reward.chance();
            if (r <= current) return reward;
        }
        return pool.get(0);
    }

    private void giveReward(Player player, String type, Reward won, int days) {
        if (type.equals("donate")) {
            int currentWeight = getPlayerGroupWeight(player);
            if (won.weight() < currentWeight) {
                player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &fВам выпала привилегия " + won.displayName() + "&f, но у вас уже есть более высокий ранг!"));
                Bukkit.broadcast(color("&#9D00FF&lMagmaWorld &8» &fИгрок &#FF5500" + player.getName() + " &fвыбил " + won.displayName() + " &fна &#FF5500" + days + " дн."));
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + player.getName() + " parent addtemp " + won.groupOrAmount() + " " + days + "d");
                Bukkit.broadcast(color("&#9D00FF&lMagmaWorld &8» &fИгрок &#FF5500" + player.getName() + " &fвыбил привилегию " + won.displayName() + " &fна &#FF5500" + days + " дней&f!"));
            }
        } else {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "p give " + player.getName() + " " + won.groupOrAmount());
            player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &fВы выиграли " + won.displayName() + "&f!"));
            if (Integer.parseInt(won.groupOrAmount()) >= 150) {
                Bukkit.broadcast(color("&#9D00FF&lMagmaWorld &8» &fИгрок &#FF5500" + player.getName() + " &fвыбил " + won.displayName() + " &fиз кейса!"));
            }
        }
    }

    private int getPlayerGroupWeight(Player player) {
        try {
            LuckPerms lp = LuckPermsProvider.get();
            User user = lp.getUserManager().getUser(player.getUniqueId());
            if (user == null) return 0;
            String primary = user.getPrimaryGroup().toLowerCase();
            for (Reward r : donateRewards) {
                if (r.groupOrAmount().equalsIgnoreCase(primary)) return r.weight();
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private ItemStack createItem(Material mat, String name, boolean glow, List<String> loreLines) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(name));
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) lore.add(color(line));
        meta.lore(lore);
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        item.setItemMeta(meta);
        return item;
    }

    public static Component color(String text) {
        String formatted = text.replaceAll("&#([A-Fa-f0-9]{6})", "§x§$1")
                .replaceAll("(§x)§([A-Fa-f0-9])([A-Fa-f0-9])([A-Fa-f0-9])([A-Fa-f0-9])([A-Fa-f0-9])([A-Fa-f0-9])", "$1§$2§$3§$4§$5§$6§$7")
                .replace('&', '§');
        return LegacyComponentSerializer.legacySection().deserialize(formatted);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(color("&#9D00FF&lMagmaCases &8» &fКоманды: &#FF5500/mcase setblock&f, &#FF5500/mcase give <ник> <donate|magmustiki> <кол-во>"));
            return true;
        }

        if (args[0].equalsIgnoreCase("setblock") && sender instanceof Player player) {
            Block target = player.getTargetBlockExact(5);
            if (target == null) {
                player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &cНаведите прицел на блок (спаунер)!"));
                return true;
            }
            caseLocation = target.getLocation();
            dataConfig.set("location", caseLocation);
            saveData();
            player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &aБлок кейсов успешно установлен!"));
            return true;
        }

        if (args[0].equalsIgnoreCase("give") && args.length >= 4) {
            Player target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(color("&cИгрок не в сети!"));
                return true;
            }
            String type = args[2].toLowerCase();
            if (!type.equals("donate") && !type.equals("magmustiki")) {
                sender.sendMessage(color("&cТип кейса: donate или magmustiki"));
                return true;
            }
            int amount;
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException ex) {
                sender.sendMessage(color("&cУкажите число ключей!"));
                return true;
            }
            addKeys(target.getUniqueId(), type, amount);
            sender.sendMessage(color("&#9D00FF&lMagmaWorld &8» &aВыдано &e" + amount + " &aключей (" + type + ") игроку &e" + target.getName()));
            target.sendMessage(color("&#9D00FF&lMagmaWorld &8» &fВам выдали &#FF5500" + amount + " ключ(ей) &fот кейса!"));
            return true;
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("setblock", "give");
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) return null;
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) return List.of("donate", "magmustiki");
        if (args.length == 4 && args[0].equalsIgnoreCase("give")) return List.of("1", "3", "5", "10");
        return Collections.emptyList();
    }
}

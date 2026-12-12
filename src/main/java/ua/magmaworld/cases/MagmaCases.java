package ua.magmaworld.cases;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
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
    private String animationMode = "RANDOM";
    private boolean isOpening = false;

    public record Reward(String id, String displayName, Material material, double chance, String groupOrAmount, int weight) {}

    private final List<Reward> donateRewards = new ArrayList<>();
    private final List<Reward> magmustikiRewards = new ArrayList<>();
    private final int[] durations = {30, 60, 90};

    private static final Component MENU_TITLE = color("&#9D00FF&lКЕЙСЫ СЕРВЕРА &8| &#FF5500MagmaWorld");

    @Override
    public void onEnable() {
        setupData();
        initRewards();
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("mcase")).setExecutor(this);
        Objects.requireNonNull(getCommand("mcase")).setTabCompleter(this);
        if (getCommand("cases") != null) {
            getCommand("cases").setExecutor(this);
        }
        getLogger().info("MagmaCases 2.0 успешно запущен!");
    }

    private void setupData() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try { dataFile.createNewFile(); } catch (IOException ignored) {}
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        caseLocation = dataConfig.getLocation("location");
        animationMode = dataConfig.getString("animation", "RANDOM");
    }

    private void saveData() {
        try { dataConfig.save(dataFile); } catch (IOException ignored) {}
    }

    private void initRewards() {
        donateRewards.clear();
        donateRewards.add(new Reward("spark", "&#9D00FF&l[&fSpark&#9D00FF&l]", Material.COAL_BLOCK, 22.0, "spark", 1));
        donateRewards.add(new Reward("ember", "&#9D00FF&l[&6Ember&#9D00FF&l]", Material.COPPER_BLOCK, 20.0, "ember", 2));
        donateRewards.add(new Reward("pyro", "&#9D00FF&l[&cPyro&#9D00FF&l]", Material.IRON_BLOCK, 17.0, "pyro", 3));
        donateRewards.add(new Reward("aether", "&#9D00FF&l[&bAether&#9D00FF&l]", Material.GOLD_BLOCK, 14.0, "aether", 4));
        donateRewards.add(new Reward("void", "&#9D00FF&l[&5Void&#9D00FF&l]", Material.LAPIS_BLOCK, 10.0, "void", 5));
        donateRewards.add(new Reward("chrono", "&#9D00FF&l[&aChrono&#9D00FF&l]", Material.EMERALD_BLOCK, 7.5, "chrono", 6));
        donateRewards.add(new Reward("inferno", "&#9D00FF&l[&4Inferno&#9D00FF&l]", Material.DIAMOND_BLOCK, 5.5, "inferno", 7));
        donateRewards.add(new Reward("magma", "&#9D00FF&l[&#FF2A1FMagma&#9D00FF&l]", Material.NETHERITE_BLOCK, 4.0, "magma", 8));

        magmustikiRewards.clear();
        magmustikiRewards.add(new Reward("m25", "&#FF5500&l25 Магмустиков", Material.MAGMA_CREAM, 16.0, "25", 0));
        magmustikiRewards.add(new Reward("m50", "&#FF5500&l50 Магмустиков", Material.MAGMA_CREAM, 16.0, "50", 0));
        magmustikiRewards.add(new Reward("m75", "&#FF5500&l75 Магмустиков", Material.MAGMA_CREAM, 15.0, "75", 0));
        magmustikiRewards.add(new Reward("m100", "&#FF5500&l100 Магмустиков", Material.BLAZE_POWDER, 14.0, "100", 0));
        magmustikiRewards.add(new Reward("m150", "&#FF5500&l150 Магмустиков", Material.BLAZE_POWDER, 12.0, "150", 0));
        magmustikiRewards.add(new Reward("m200", "&#FF5500&l200 Магмустиков", Material.FIRE_CHARGE, 10.0, "200", 0));
        magmustikiRewards.add(new Reward("m300", "&#FF5500&l300 Магмустиков", Material.FIRE_CHARGE, 7.5, "300", 0));
        magmustikiRewards.add(new Reward("m400", "&#9D00FF&l400 Магмустиков", Material.MAGMA_BLOCK, 5.5, "400", 0));
        magmustikiRewards.add(new Reward("m500", "&#9D00FF&l500 Магмустиков", Material.MAGMA_BLOCK, 4.0, "500", 0));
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
            if (!e.getPlayer().hasPermission("magmacases.admin")) e.setCancelled(true);
        }
    }

    public void openCaseMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 45, MENU_TITLE);

        ItemStack blackGlass = createItem(Material.BLACK_STAINED_GLASS_PANE, " ", false, List.of());
        ItemStack purpleGlass = createItem(Material.PURPLE_STAINED_GLASS_PANE, " ", false, List.of());

        for (int i = 0; i < 45; i++) inv.setItem(i, blackGlass);
        int[] border = {0, 1, 7, 8, 9, 17, 27, 35, 36, 37, 43, 44};
        for (int slot : border) inv.setItem(slot, purpleGlass);

        int donKeys = getKeys(player.getUniqueId(), "donate");
        inv.setItem(20, createItem(Material.ENDER_CHEST, "&#9D00FF&lДонат-кейс", donKeys > 0, List.of(
                "&8Магический сундук привилегий",
                "",
                "&fВ наличии ключей: &#FF5500&l" + donKeys + " шт.",
                "",
                "&fСодержимое &7(срок 30, 60 или 90 дней)&f:",
                " &8▪ &#9D00FF[&fSpark&#9D00FF] &8— &722%",
                " &8▪ &#9D00FF[&6Ember&#9D00FF] &8— &720%",
                " &8▪ &#9D00FF[&cPyro&#9D00FF] &8— &717%",
                " &8▪ &#9D00FF[&bAether&#9D00FF] &8— &714%",
                " &8▪ &#9D00FF[&5Void&#9D00FF] &8— &710%",
                " &8▪ &#9D00FF[&aChrono&#9D00FF] &8— &77.5%",
                " &8▪ &#9D00FF[&4Inferno&#9D00FF] &8— &75.5%",
                " &8▪ &#9D00FF[&#FF2A1FMagma&#9D00FF] &8— &74%",
                "",
                donKeys > 0 ? "&#FF5500▶ Нажмите ЛКМ, чтобы открыть" : "&c✖ Недостаточно ключей"
        )));

        int magmKeys = getKeys(player.getUniqueId(), "magmustiki");
        inv.setItem(24, createItem(Material.MAGMA_CREAM, "&#FF5500&lКейс с Магмустиками", magmKeys > 0, List.of(
                "&8Сундук донат-валюты",
                "",
                "&fВ наличии ключей: &#FF5500&l" + magmKeys + " шт.",
                "",
                "&fВозможный выигрыш:",
                " &8▪ &#FF550025&7, &#FF550050&7, &#FF550075&7, &#FF5500100 &fМагмустиков",
                " &8▪ &#FF5500150&7, &#FF5500200&7, &#FF5500300 &fМагмустиков",
                " &8▪ &#9D00FF&l400 &7и &#9D00FF&l500 &fМагмустиков",
                "",
                magmKeys > 0 ? "&#FF5500▶ Нажмите ЛКМ, чтобы открыть" : "&c✖ Недостаточно ключей"
        )));

        inv.setItem(40, createItem(Material.BARRIER, "&c&lЗакрыть меню", false, List.of("&7Нажмите, чтобы выйти")));

        player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.8f, 1.2f);
        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!e.getView().title().equals(MENU_TITLE)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) return;

        int slot = e.getRawSlot();
        if (slot == 20) startOpening(player, "donate");
        else if (slot == 24) startOpening(player, "magmustiki");
        else if (slot == 40) player.closeInventory();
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

        CaseAnimation.Type chosenAnim;
        if (animationMode.equalsIgnoreCase("RANDOM")) {
            CaseAnimation.Type[] all = CaseAnimation.Type.values();
            chosenAnim = all[ThreadLocalRandom.current().nextInt(all.length)];
        } else {
            chosenAnim = CaseAnimation.Type.valueOf(animationMode.toUpperCase());
        }

        new CaseAnimation(this, caseLocation, pool, won, days, chosenAnim, () -> {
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
        return LegacyComponentSerializer.legacySection().deserialize(formatted)
                .decoration(TextDecoration.ITALIC, false);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("cases")) {
            if (sender instanceof Player player) openCaseMenu(player);
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(color("&#9D00FF&lMagmaCases &8» &fКоманды: &#FF5500setblock&f, &#FF5500give&f, &#FF5500take&f, &#FF5500anim&f, &#FF5500reload"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "setblock" -> {
                if (sender instanceof Player player) {
                    Block target = player.getTargetBlockExact(5);
                    if (target == null) {
                        player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &cНаведите прицел на блок!"));
                        return true;
                    }
                    caseLocation = target.getLocation();
                    dataConfig.set("location", caseLocation);
                    saveData();
                    player.sendMessage(color("&#9D00FF&lMagmaWorld &8» &aБлок кейсов установлен!"));
                }
            }
            case "reload" -> {
                setupData();
                initRewards();
                isOpening = false;
                sender.sendMessage(color("&#9D00FF&lMagmaWorld &8» &aКонфигурация MagmaCases перезагружена!"));
            }
            case "anim" -> {
                if (args.length < 2) {
                    sender.sendMessage(color("&#9D00FF&lMagmaWorld &8» &fРежимы: &#FF5500RANDOM, PLANET, SPIRAL, FERRIS, FOUNTAIN, ROULETTE"));
                    return true;
                }
                String mode = args[1].toUpperCase();
                if (!List.of("RANDOM", "PLANET", "SPIRAL", "FERRIS", "FOUNTAIN", "ROULETTE").contains(mode)) {
                    sender.sendMessage(color("&cНеизвестная анимация!"));
                    return true;
                }
                animationMode = mode;
                dataConfig.set("animation", animationMode);
                saveData();
                sender.sendMessage(color("&#9D00FF&lMagmaWorld &8» &aАнимация установлена на: &#FF5500" + animationMode));
            }
            case "give", "take" -> {
                if (args.length < 4) return true;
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
                try { amount = Integer.parseInt(args[3]); } catch (NumberFormatException ex) { return true; }
                int delta = args[0].equalsIgnoreCase("give") ? amount : -amount;
                addKeys(target.getUniqueId(), type, delta);
                sender.sendMessage(color("&#9D00FF&lMagmaWorld &8» &aБаланс ключей (" + type + ") игрока &e" + target.getName() + " &aобновлён!"));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("mcase")) return Collections.emptyList();
        if (args.length == 1) return List.of("setblock", "give", "take", "anim", "reload");
        if (args.length == 2 && args[0].equalsIgnoreCase("anim")) return List.of("RANDOM", "PLANET", "SPIRAL", "FERRIS", "FOUNTAIN", "ROULETTE");
        if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take"))) return null;
        if (args.length == 3 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take"))) return List.of("donate", "magmustiki");
        if (args.length == 4 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take"))) return List.of("1", "3", "5", "10");
        return Collections.emptyList();
    }
}


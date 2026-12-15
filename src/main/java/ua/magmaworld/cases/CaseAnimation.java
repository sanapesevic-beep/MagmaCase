package ua.magmaworld.cases;

import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.EulerAngle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class CaseAnimation {

    public enum Type {
        CIRCLE,   // Ровный хоровод вокруг сундука на уровне глаз
        CAROUSEL, // Плавная карусель с лёгким покачиванием вверх-вниз
        ROULETTE  // Чёткая смена наград по центру прямо над сундуком
    }

    private final MagmaCases plugin;
    private final Location center;
    private final List<MagmaCases.Reward> pool;
    private final MagmaCases.Reward won;
    private final int days;
    private final Type type;
    private final Runnable onFinish;
    private final List<ArmorStand> stands = new ArrayList<>();

    public CaseAnimation(MagmaCases plugin, Location blockLoc, List<MagmaCases.Reward> pool,
                         MagmaCases.Reward won, int days, Type type, Runnable onFinish) {
        this.plugin = plugin;
        this.center = blockLoc.clone().add(0.5, 0.0, 0.5);
        this.pool = pool;
        this.won = won;
        this.days = days;
        this.type = type;
        this.onFinish = onFinish;
    }

    public void start() {
        World world = center.getWorld();
        if (world == null || pool.isEmpty()) return;

        switch (type) {
            case CIRCLE -> startCircle(world, false);
            case CAROUSEL -> startCircle(world, true);
            case ROULETTE -> startRoulette(world);
        }
    }

    private ArmorStand spawnStand(World world, Location loc, MagmaCases.Reward r) {
        ArmorStand stand = (ArmorStand) world.spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setInvisible(true);
        stand.setGravity(false);
        stand.setMarker(true);
        stand.setSmall(true);
        stand.setBasePlate(false);
        if (stand.getEquipment() != null) {
            stand.getEquipment().setHelmet(new ItemStack(r.material()));
        }
        stand.customName(MagmaCases.color(r.displayName()));
        stand.setCustomNameVisible(true);
        stands.add(stand);
        return stand;
    }

    // Берём максимум 6 наград на круг, чтобы голограммы никогда не слипались друг с другом
    private List<MagmaCases.Reward> buildDisplayList() {
        List<MagmaCases.Reward> copy = new ArrayList<>(pool);
        Collections.shuffle(copy);
        List<MagmaCases.Reward> result = new ArrayList<>();
        result.add(won);
        for (MagmaCases.Reward r : copy) {
            if (result.size() >= 6) break;
            if (!r.equals(won)) {
                result.add(r);
            }
        }
        return result;
    }

    private void startCircle(World world, boolean wave) {
        List<MagmaCases.Reward> displayList = buildDisplayList();
        int count = displayList.size();
        // Динамический радиус: чем больше элементов, тем шире круг, чтобы текст не наезжал
        double radius = Math.max(1.85, count * 0.35);
        double baseHeight = 0.65;

        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI / count) * i;
            Location loc = center.clone().add(Math.cos(angle) * radius, baseHeight, Math.sin(angle) * radius);
            spawnStand(world, loc, displayList.get(i));
        }

        new BukkitRunnable() {
            int tick = 0;
            double angle = 0.0;
            double speed = 0.16;

            @Override
            public void run() {
                tick++;
                if (tick > 55) {
                    speed = Math.max(0.015, speed * 0.955);
                }
                angle += speed;

                for (int i = 0; i < stands.size(); i++) {
                    double a = angle + ((2 * Math.PI / stands.size()) * i);
                    double yOffset = wave ? Math.sin(a * 2 + tick * 0.1) * 0.22 : 0.0;
                    Location loc = center.clone().add(
                            Math.cos(a) * radius,
                            baseHeight + yOffset,
                            Math.sin(a) * radius
                    );
                    ArmorStand stand = stands.get(i);
                    stand.teleport(loc);
                    stand.setHeadPose(new EulerAngle(0, -a, 0));
                }

                if (tick % 4 == 0) {
                    world.spawnParticle(Particle.END_ROD, center.clone().add(0, 1.1, 0), 2, 0.25, 0.25, 0.25, 0.01);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.7f, (float) (0.9 + speed * 3));
                }

                if (tick >= 110) {
                    cancel();
                    showWinner(world);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void startRoulette(World world) {
        // Стоит ровно над центром сундука и плавно перебирает призы
        ArmorStand centerStand = spawnStand(world, center.clone().add(0, 0.75, 0), pool.get(0));

        new BukkitRunnable() {
            int tick = 0;
            int interval = 3;

            @Override
            public void run() {
                tick++;
                centerStand.setHeadPose(new EulerAngle(0, tick * 0.15, 0));

                if (tick > 50) interval = 5;
                if (tick > 75) interval = 8;
                if (tick > 90) interval = 12;

                if (tick % interval == 0) {
                    MagmaCases.Reward r = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    if (centerStand.getEquipment() != null) {
                        centerStand.getEquipment().setHelmet(new ItemStack(r.material()));
                    }
                    centerStand.customName(MagmaCases.color(r.displayName()));
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_PLING, 0.85f, 1.4f);
                }

                if (tick >= 105) {
                    cancel();
                    showWinner(world);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void showWinner(World world) {
        for (ArmorStand s : stands) {
            if (s.isValid()) s.remove();
        }
        stands.clear();

        // Победитель появляется ровно над центром сундука без скобок и лишнего текста
        Location winLoc = center.clone().add(0, 0.85, 0);
        ArmorStand winnerStand = (ArmorStand) world.spawnEntity(winLoc, EntityType.ARMOR_STAND);
        winnerStand.setInvisible(true);
        winnerStand.setGravity(false);
        winnerStand.setMarker(true);
        winnerStand.setSmall(false);
        if (winnerStand.getEquipment() != null) {
            winnerStand.getEquipment().setHelmet(new ItemStack(won.material()));
        }

        // Убраны скобки (days дн.) — показываем только чистое название награды
        winnerStand.customName(MagmaCases.color(won.displayName()));
        winnerStand.setCustomNameVisible(true);

        world.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        spawnFirework(center.clone().add(0, 1.4, 0));
        onFinish.run();

        new BukkitRunnable() {
            @Override
            public void run() {
                if (winnerStand.isValid()) winnerStand.remove();
            }
        }.runTaskLater(plugin, 50L);
    }

    private void spawnFirework(Location loc) {
        if (loc.getWorld() == null) return;
        Firework fw = (Firework) loc.getWorld().spawnEntity(loc, EntityType.FIREWORK_ROCKET);
        FireworkMeta meta = fw.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder()
                .withColor(Color.fromRGB(157, 0, 255), Color.fromRGB(255, 85, 0))
                .with(FireworkEffect.Type.BALL)
                .build());
        meta.setPower(0);
        fw.setFireworkMeta(meta);
        fw.detonate();
    }
}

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
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class CaseAnimation {

    public enum Type {
        PLANET, SPIRAL, FERRIS, FOUNTAIN, ROULETTE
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
        this.center = blockLoc.clone().add(0.5, 0.2, 0.5);
        this.pool = pool;
        this.won = won;
        this.days = days;
        this.type = type;
        this.onFinish = onFinish;
    }

    public void start() {
        World world = center.getWorld();
        if (world == null) return;

        switch (type) {
            case PLANET -> startPlanet(world);
            case SPIRAL -> startSpiral(world);
            case FERRIS -> startFerris(world);
            case FOUNTAIN -> startFountain(world);
            case ROULETTE -> startRoulette(world);
        }
    }

    private ArmorStand spawnStand(World world, Location loc, MagmaCases.Reward r, boolean small) {
        ArmorStand stand = (ArmorStand) world.spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setInvisible(true);
        stand.setGravity(false);
        stand.setMarker(true);
        stand.setSmall(small);
        stand.getEquipment().setHelmet(new ItemStack(r.material()));
        stand.customName(MagmaCases.color(r.displayName()));
        stand.setCustomNameVisible(true);
        stands.add(stand);
        return stand;
    }

    private void startPlanet(World world) {
        int count = pool.size();
        double radius = 1.65;
        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI / count) * i;
            spawnStand(world, center.clone().add(Math.cos(angle) * radius, -0.4, Math.sin(angle) * radius), pool.get(i), true);
        }

        new BukkitRunnable() {
            int tick = 0;
            double angle = 0, speed = 0.22;

            @Override
            public void run() {
                tick++;
                if (tick > 60) speed = Math.max(0.02, speed * 0.96);
                angle += speed;

                for (int i = 0; i < stands.size(); i++) {
                    double a = angle + ((2 * Math.PI / stands.size()) * i);
                    Location loc = center.clone().add(Math.cos(a) * radius, -0.4, Math.sin(a) * radius);
                    stands.get(i).teleport(loc);
                    stands.get(i).setHeadPose(new EulerAngle(0, a * 2, 0));
                }
                if (tick % 4 == 0) {
                    world.spawnParticle(Particle.FLAME, center.clone().add(0, 0.4, 0), 4, 0.4, 0.2, 0.4, 0.01);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, (float) (0.8 + speed * 4));
                }
                if (tick >= 115) { cancel(); showWinner(world); }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
        private void startSpiral(World world) {
        for (int i = 0; i < 6; i++) {
            spawnStand(world, center.clone(), pool.get(i % pool.size()), true);
        }

        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                tick++;
                double progress = tick / 100.0;
                double radius = 1.5 * (1.0 - progress * 0.7);
                double height = progress * 2.2 - 0.5;

                for (int i = 0; i < stands.size(); i++) {
                    double a = (tick * 0.25) + ((2 * Math.PI / stands.size()) * i);
                    Location loc = center.clone().add(Math.cos(a) * radius, height, Math.sin(a) * radius);
                    stands.get(i).teleport(loc);
                    stands.get(i).setHeadPose(new EulerAngle(0, a, 0));
                }
                if (tick % 2 == 0) {
                    world.spawnParticle(Particle.WITCH, center.clone().add(0, height + 0.8, 0), 5, 0.3, 0.1, 0.3, 0.01);
                }
                if (tick % 5 == 0) {
                    world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, (float) (0.7 + progress));
                }
                if (tick >= 100) { cancel(); showWinner(world); }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void startFerris(World world) {
        int count = Math.min(8, pool.size());
        double radius = 1.5;
        for (int i = 0; i < count; i++) {
            spawnStand(world, center.clone(), pool.get(i), true);
        }

        new BukkitRunnable() {
            int tick = 0;
            double angle = 0, speed = 0.18;

            @Override
            public void run() {
                tick++;
                if (tick > 55) speed = Math.max(0.02, speed * 0.96);
                angle += speed;

                for (int i = 0; i < stands.size(); i++) {
                    double a = angle + ((2 * Math.PI / stands.size()) * i);
                    Location loc = center.clone().add(Math.cos(a) * radius, Math.sin(a) * radius + 0.8, 0);
                    stands.get(i).teleport(loc);
                }
                if (tick % 4 == 0) {
                    world.playSound(center, Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
                }
                if (tick >= 110) { cancel(); showWinner(world); }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void startFountain(World world) {
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                tick++;
                if (tick % 10 == 0 && tick <= 80) {
                    MagmaCases.Reward r = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    ArmorStand s = spawnStand(world, center.clone().add(0, -0.3, 0), r, true);
                    double vx = ThreadLocalRandom.current().nextDouble(-0.18, 0.18);
                    double vz = ThreadLocalRandom.current().nextDouble(-0.18, 0.18);
                    world.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f, 1.3f);

                    new BukkitRunnable() {
                        int life = 0;
                        double vy = 0.35;

                        @Override
                        public void run() {
                            life++;
                            vy -= 0.03;
                            s.teleport(s.getLocation().add(vx, vy, vz));
                            if (life >= 22) { s.remove(); cancel(); }
                        }
                    }.runTaskTimer(plugin, 1L, 1L);
                }
                if (tick >= 100) { cancel(); showWinner(world); }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void startRoulette(World world) {
        ArmorStand cube = spawnStand(world, center.clone().add(0, 0.3, 0), pool.get(0), false);

        new BukkitRunnable() {
            int tick = 0;
            int step = 2;

            @Override
            public void run() {
                tick++;
                cube.setHeadPose(new EulerAngle(0, tick * 0.25, 0));
                if (tick > 60) step = 5;
                if (tick > 85) step = 10;

                if (tick % step == 0) {
                    MagmaCases.Reward r = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    cube.getEquipment().setHelmet(new ItemStack(r.material()));
                    cube.customName(MagmaCases.color(r.displayName()));
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.5f);
                }
                if (tick >= 105) { cancel(); showWinner(world); }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void showWinner(World world) {
        for (ArmorStand s : stands) {
            if (s.isValid()) s.remove();
        }
        stands.clear();

        Location winLoc = center.clone().add(0, 0.35, 0);
        ArmorStand winnerStand = (ArmorStand) world.spawnEntity(winLoc, EntityType.ARMOR_STAND);
        winnerStand.setInvisible(true);
        winnerStand.setGravity(false);
        winnerStand.setMarker(true);
        winnerStand.setSmall(false);
        winnerStand.getEquipment().setHelmet(new ItemStack(won.material()));

        String title = days > 0 ? won.displayName() + " &7(" + days + " дн.)" : won.displayName();
        winnerStand.customName(MagmaCases.color(title));
        winnerStand.setCustomNameVisible(true);

        world.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        spawnFirework(center.clone().add(0, 1.2, 0));
        onFinish.run();

        new BukkitRunnable() {
            @Override
            public void run() {
                if (winnerStand.isValid()) winnerStand.remove();
            }
        }.runTaskLater(plugin, 50L);
    }

    private void spawnFirework(Location loc) {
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

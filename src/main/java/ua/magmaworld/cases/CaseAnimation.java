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

public class CaseAnimation {

    private final MagmaCases plugin;
    private final Location center;
    private final List<MagmaCases.Reward> pool;
    private final MagmaCases.Reward won;
    private final int days;
    private final Runnable onFinish;
    private final List<ArmorStand> stands = new ArrayList<>();

    public CaseAnimation(MagmaCases plugin, Location blockLoc, List<MagmaCases.Reward> pool,
                         MagmaCases.Reward won, int days, Runnable onFinish) {
        this.plugin = plugin;
        this.center = blockLoc.clone().add(0.5, 0.2, 0.5);
        this.pool = pool;
        this.won = won;
        this.days = days;
        this.onFinish = onFinish;
    }

    public void start() {
        World world = center.getWorld();
        if (world == null) return;

        int count = pool.size();
        double radius = 1.65;

        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI / count) * i;
            Location spawnLoc = center.clone().add(Math.cos(angle) * radius, -0.4, Math.sin(angle) * radius);
            ArmorStand stand = (ArmorStand) world.spawnEntity(spawnLoc, EntityType.ARMOR_STAND);
            stand.setInvisible(true);
            stand.setGravity(false);
            stand.setMarker(true);
            stand.setSmall(true);
            stand.getEquipment().setHelmet(new ItemStack(pool.get(i).material()));
            stand.customName(MagmaCases.color(pool.get(i).displayName()));
            stand.setCustomNameVisible(true);
            stands.add(stand);
        }
              new BukkitRunnable() {
            int tick = 0;
            double currentAngle = 0;
            double speed = 0.22;

            @Override
            public void run() {
                tick++;

                if (tick > 60) {
                    speed = Math.max(0.02, speed * 0.96);
                }
                currentAngle += speed;

                for (int i = 0; i < stands.size(); i++) {
                    double angle = currentAngle + ((2 * Math.PI / stands.size()) * i);
                    Location nextLoc = center.clone().add(Math.cos(angle) * radius, -0.4, Math.sin(angle) * radius);
                    nextLoc.setYaw((float) Math.toDegrees(angle));
                    stands.get(i).teleport(nextLoc);
                    stands.get(i).setHeadPose(new EulerAngle(0, angle * 2, 0));
                }

                if (tick % 4 == 0) {
                    world.spawnParticle(Particle.FLAME, center.clone().add(0, 0.4, 0), 4, 0.4, 0.2, 0.4, 0.01);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, (float) (0.8 + (speed * 4)));
                }

                if (tick >= 115) {
                    cancel();
                    showWinner(world);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void showWinner(World world) {
        for (ArmorStand s : stands) s.remove();
        stands.clear();

        Location winLoc = center.clone().add(0, 0.3, 0);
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
                winnerStand.remove();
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

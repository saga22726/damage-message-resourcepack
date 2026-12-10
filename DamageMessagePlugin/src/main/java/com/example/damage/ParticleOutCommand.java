package com.example.damage;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Spawns a vanilla particle type on the surface of an ellipsoid. */
public final class ParticleOutCommand implements CommandExecutor, TabCompleter {
    private static final int DEFAULT_COUNT = 100;
    private static final int MAX_COUNT = 5000;
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!isValidArgumentCount(args.length)) {
            sendUsage(sender, command);
            return true;
        }

        Particle particle = parseParticle(args[0]);
        if (particle == null) {
            sender.sendMessage("無效的粒子名稱：" + args[0]);
            return true;
        }
        if (particle.getDataType() != Void.class) {
            sender.sendMessage("此粒子需要額外資料，目前不支援：" + args[0]);
            return true;
        }

        Location origin = getOrigin(sender);
        if (origin == null) {
            sender.sendMessage("請由玩家執行，或在主世界提供座標。");
            return true;
        }

        try {
            Location center = origin.clone();
            if (args.length >= 4) {
                center.setX(parseCoordinate(args[1], origin.getX()));
                center.setY(parseCoordinate(args[2], origin.getY()));
                center.setZ(parseCoordinate(args[3], origin.getZ()));
            }

            double radiusX = args.length >= 7 ? parseNonNegative(args[4], "dx") : 1.0;
            double radiusY = args.length >= 7 ? parseNonNegative(args[5], "dy") : 1.0;
            double radiusZ = args.length >= 7 ? parseNonNegative(args[6], "dz") : 1.0;
            double speed = args.length >= 8 ? parseNonNegative(args[7], "速度") : 0.0;
            int count = args.length >= 9 ? parseCount(args[8]) : DEFAULT_COUNT;
            boolean force = args.length == 10 && parseMode(args[9]);
            if (args.length == 10 && !force && !args[9].equalsIgnoreCase("normal")) {
                sender.sendMessage("模式必須是 force 或 normal。");
                return true;
            }

            spawnOnSurface(center, particle, radiusX, radiusY, radiusZ, speed, count, force);
            sender.sendMessage("已在球面外緣生成 " + count + " 個 " + particle.name().toLowerCase(Locale.ROOT) + " 粒子。");
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(exception.getMessage());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String input = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            boolean namespaced = input.startsWith("minecraft:");
            String prefix = namespaced ? input.substring("minecraft:".length()) : input;
            return java.util.Arrays.stream(Particle.values())
                    .filter(particle -> particle.getDataType() == Void.class)
                    .map(particle -> particle.name().toLowerCase(Locale.ROOT))
                    .filter(name -> name.startsWith(prefix))
                    .map(name -> namespaced ? "minecraft:" + name : name)
                    .collect(Collectors.toList());
        }
        if (args.length == 10) {
            return List.of("force", "normal").stream()
                    .filter(mode -> mode.startsWith(input))
                    .collect(Collectors.toList());
        }
        return new ArrayList<>();
    }

    private boolean isValidArgumentCount(int length) {
        return length == 1 || length == 4 || length == 7 || length == 8 || length == 9 || length == 10;
    }

    private Particle parseParticle(String name) {
        String normalized = name.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("minecraft:")) {
            normalized = normalized.substring("minecraft:".length());
        }
        try {
            return Particle.valueOf(normalized.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private Location getOrigin(CommandSender sender) {
        if (sender instanceof Player player) {
            return player.getLocation();
        }
        if (sender.getServer().getWorlds().isEmpty()) {
            return null;
        }
        return sender.getServer().getWorlds().get(0).getSpawnLocation();
    }

    private double parseCoordinate(String input, double origin) {
        try {
            if (input.startsWith("~")) {
                String offset = input.substring(1);
                return origin + (offset.isEmpty() ? 0.0 : Double.parseDouble(offset));
            }
            return Double.parseDouble(input);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("座標格式無效：" + input);
        }
    }

    private double parseNonNegative(String input, String name) {
        final double value;
        try {
            value = Double.parseDouble(input);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " 必須是數字。");
        }
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " 必須是大於或等於 0 的有限數字。");
        }
        return value;
    }

    private int parseCount(String input) {
        final int count;
        try {
            count = Integer.parseInt(input);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("數量必須是整數。");
        }
        if (count < 1 || count > MAX_COUNT) {
            throw new IllegalArgumentException("數量必須介於 1 到 " + MAX_COUNT + " 之間。");
        }
        return count;
    }

    private boolean parseMode(String input) {
        if (input.equalsIgnoreCase("force")) return true;
        if (input.equalsIgnoreCase("normal")) return false;
        return false;
    }

    private void spawnOnSurface(
            Location center,
            Particle particle,
            double radiusX,
            double radiusY,
            double radiusZ,
            double speed,
            int count,
            boolean force
    ) {
        World world = center.getWorld();
        for (int i = 0; i < count; i++) {
            double y = 1.0 - 2.0 * (i + 0.5) / count;
            double horizontalRadius = Math.sqrt(1.0 - y * y);
            double angle = GOLDEN_ANGLE * i;
            double x = horizontalRadius * Math.cos(angle);
            double z = horizontalRadius * Math.sin(angle);

            Location point = new Location(
                    world,
                    center.getX() + x * radiusX,
                    center.getY() + y * radiusY,
                    center.getZ() + z * radiusZ
            );
            world.spawnParticle(particle, point, 1, 0.0, 0.0, 0.0, speed, null, force);
        }
    }

    private void sendUsage(CommandSender sender, Command command) {
        sender.sendMessage("用法：" + command.getUsage());
    }
}

package com.arvzeei.veintree;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class VeinTreeListener implements Listener {
    private static final int MAX_BLOCKS = 64;
    private final Set<Block> processingBlocks = new HashSet<>();

    private final JavaPlugin plugin;
    public VeinTreeListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block start = event.getBlock();
        if (processingBlocks.contains(start)) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.isSneaking()) {
            return;
        }

        ItemStack tool = player.getInventory().getItemInMainHand();
        String toolName = tool.getType().name();
        Material type = start.getType();

        boolean isAxe = toolName.endsWith("_AXE");
        boolean isPickaxe = toolName.endsWith("_PICKAXE");

        boolean isOre = isOre(type) && isPickaxe;
        boolean isLog = (Tag.LOGS.isTagged(type) || type.name().endsWith("_LOG") || type.name().endsWith("_STEM")) && isAxe;

        if (!isOre && !isLog) {
            return;
        }

        List<Block> edge = findConnectedBlocks(start, type, isLog);
        boolean hasSilkTouch = tool.containsEnchantment(Enchantment.SILK_TOUCH);
        int totalBonusXp = 0;

        for (Block b : edge) {
            if (b.equals(start)) {
                continue;
            }

            if (tool.getType() == Material.AIR || tool.getAmount() <= 0) {
                break;
            }

            if (player.getGameMode() != GameMode.CREATIVE) {
                if (tool.getItemMeta() instanceof Damageable meta) {
                    int maxDurability = tool.getType().getMaxDurability();
                    if (meta.getDamage() + 1 >= maxDurability) {
                        break;
                    }
                }
            }

            Material currBlockType = b.getType();

            processingBlocks.add(b);
            b.breakNaturally(tool);
            processingBlocks.remove(b);

            if (isOre && !hasSilkTouch && player.getGameMode() != GameMode.CREATIVE) {
                totalBonusXp += getOreXp(currBlockType);
            }

            if (player.getGameMode() != GameMode.CREATIVE) {
                player.damageItemStack(tool, 1);
            }
        }

        if (isLog) {
            decayLeaves(edge);
        }

        if (totalBonusXp > 0) {
            int finalXp = totalBonusXp;
            start.getWorld().spawn(start.getLocation().add(0.5, 0.5, 0.5), ExperienceOrb.class, orb -> {
                orb.setExperience(finalXp);
            });
        }
    }

    private int getOreXp(Material material) {
        String name = material.name().replace("DEEPSLATE_", "");
        ThreadLocalRandom random = ThreadLocalRandom.current();

        return switch (name) {
            case "COAL_ORE" -> random.nextInt(0, 3);
            case "NETHER_GOLD_ORE" -> random.nextInt(0, 2);
            case "LAPIS_ORE", "NETHER_QUARTZ_ORE" -> random.nextInt(2, 6);
            case "REDSTONE_ORE" -> random.nextInt(1, 6);
            case "DIAMOND_ORE", "EMERALD_ORE" -> random.nextInt(3, 8);
            default -> 0;
        };
    }

    private List<Block> findConnectedBlocks(Block start, Material targetType, boolean isTree) {
        List<Block> result = new ArrayList<>();
        Queue<Block> queue = new LinkedList<>();
        Set<Block> visited = new HashSet<>();

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && result.size() <= MAX_BLOCKS) {
            Block curr = queue.poll();
            result.add(curr);

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }

                        Block edge = curr.getRelative(dx, dy, dz);
                        if (visited.contains(edge)) {
                            continue;
                        }

                        if (isSameGroup(edge.getType(), targetType, isTree)) {
                            visited.add(edge);
                            queue.add(edge);
                        }
                    }
                }
            }
        }

        return result;
    }

    private boolean hasNearbyLog(Block leaf, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block edge = leaf.getRelative(dx, dy, dz);

                    if (Tag.LOGS.isTagged(edge.getType())) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private void decayLeaves(List<Block> brokenLogs) {
        Set <Block> leavesToDecay = new HashSet<>();

        for (Block log : brokenLogs) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        Block block = log.getRelative(dx, dy, dz);
                        if (Tag.LEAVES.isTagged(block.getType())) {
                            if (block.getBlockData() instanceof Leaves leavesData && !leavesData.isPersistent()) {
                                leavesToDecay.add(block);
                            }
                        }
                    }
                }
            }
        }

        for (Block leaf : leavesToDecay) {
            long delay = ThreadLocalRandom.current().nextLong(5, 26);

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (Tag.LEAVES.isTagged(leaf.getType()) && !hasNearbyLog(leaf, 3)) {
                    leaf.breakNaturally();
                }
            }, delay);
        }
    }

    private boolean isSameGroup(Material material, Material target, boolean isTree) {
        if (isTree) {
            return Tag.LOGS.isTagged(material) || material.name().endsWith("_LOG") || material.name().endsWith("_STEM");
        }

        String cleanMaterial = material.name().replace("DEEPSLATE_", "");
        String cleanTarget = target.name().replace("DEEPSLATE_", "");

        return cleanMaterial.equals(cleanTarget);
    }

    private boolean isOre(Material material) {
        return material.name().endsWith("_ORE") || material == Material.ANCIENT_DEBRIS;
    }
}
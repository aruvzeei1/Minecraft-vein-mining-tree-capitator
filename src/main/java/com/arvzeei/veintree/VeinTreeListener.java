package com.arvzeei.veintree;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class VeinTreeListener implements Listener {
    private static final int MAX_BLOCKS = 64;

    private final Set<Block> processingBlocks = new HashSet<>();

    @EventHandler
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
        Material type = start.getType();

        boolean isOre = isOre(type) && Tag.ITEMS_PICKAXES.isTagged(tool.getType());
        boolean isLog = Tag.LOGS.isTagged(type) && Tag.ITEMS_AXES.isTagged(tool.getType());

        if (!isOre && !isLog) {
            return;
        }

        List<Block> edge = findConnectedBlocks(start, type, isLog);

        for (Block b : edge) {
            if (b.equals(start)) {
                continue;
            }

            processingBlocks.add(b);
            b.breakNaturally(tool);
            processingBlocks.remove(b);
        }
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

    private boolean isSameGroup(Material material, Material target, boolean isTree) {
        if (isTree) {
            return Tag.LOGS.isTagged(material);
        }

        String cleanMaterial = material.name().replace("DEEPSLATE_", "");
        String cleanTarget = target.name().replace("DEEPSLATE_", "");

        return cleanMaterial.equals(cleanTarget);
    }

    private boolean isOre(Material material) {
        return material.name().endsWith("_ORE") || material == Material.ANCIENT_DEBRIS;
    }
}
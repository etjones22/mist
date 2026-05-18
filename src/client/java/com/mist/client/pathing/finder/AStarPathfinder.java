package com.mist.client.pathing.finder;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.LinkedHashSet;
import java.util.Set;

public final class AStarPathfinder {
    private static final int MAX_VISITED_NODES = 12_000;
    private static final int MAX_START_DISTANCE = 192;
    private static final int MAX_SAFE_DROP = 3;
    private static final Direction[] CARDINAL_DIRECTIONS = {
            Direction.NORTH,
            Direction.SOUTH,
            Direction.EAST,
            Direction.WEST
    };

    private final Walkability walkability = new Walkability();

    public PathResult findPath(ClientWorld world, BlockPos start, BlockPos requestedTarget) {
        BlockPos normalizedStart = normalizeStart(world, start);
        BlockPos target = findNearestWalkableTarget(world, requestedTarget);

        if (target == null) {
            return PathResult.failed("No walkable block found near target " + format(requestedTarget) + ".");
        }

        if (normalizedStart.getManhattanDistance(target) > MAX_START_DISTANCE) {
            return PathResult.failed("Target is too far for the first pathfinder pass. Keep it within "
                    + MAX_START_DISTANCE + " blocks.");
        }

        PriorityQueue<Node> openSet = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, Double> bestCost = new HashMap<>();
        Set<BlockPos> closedSet = new HashSet<>();

        bestCost.put(normalizedStart, 0.0D);
        openSet.add(new Node(normalizedStart, 0.0D, heuristic(normalizedStart, target)));

        int visitedNodes = 0;
        while (!openSet.isEmpty() && visitedNodes < MAX_VISITED_NODES) {
            Node current = openSet.poll();
            if (!closedSet.add(current.position())) {
                continue;
            }

            visitedNodes++;
            if (current.position().equals(target)) {
                List<BlockPos> path = reconstructPath(cameFrom, current.position());
                return PathResult.success(new PathPlan(path, visitedNodes), visitedNodes);
            }

            for (BlockPos neighbor : neighbors(world, current.position())) {
                if (closedSet.contains(neighbor)) {
                    continue;
                }

                double newCost = bestCost.get(current.position()) + moveCost(world, current.position(), neighbor);
                if (newCost >= bestCost.getOrDefault(neighbor, Double.MAX_VALUE)) {
                    continue;
                }

                cameFrom.put(neighbor, current.position());
                bestCost.put(neighbor, newCost);
                openSet.add(new Node(neighbor, newCost, heuristic(neighbor, target)));
            }
        }

        return PathResult.failed("No path found after checking " + visitedNodes + " blocks.");
    }

    private BlockPos normalizeStart(ClientWorld world, BlockPos start) {
        if (walkability.isWalkable(world, start)) {
            return start;
        }

        BlockPos down = start.down();
        if (walkability.isWalkable(world, down)) {
            return down;
        }

        BlockPos up = start.up();
        if (walkability.isWalkable(world, up)) {
            return up;
        }

        return start;
    }

    private BlockPos findNearestWalkableTarget(ClientWorld world, BlockPos target) {
        if (walkability.isWalkable(world, target)) {
            return target;
        }

        for (int radius = 1; radius <= 4; radius++) {
            BlockPos best = null;
            int bestDistance = Integer.MAX_VALUE;

            for (BlockPos candidate : BlockPos.iterateOutwards(target, radius, 2, radius)) {
                if (!walkability.isWalkable(world, candidate)) {
                    continue;
                }

                int distance = candidate.getManhattanDistance(target);
                if (distance < bestDistance) {
                    best = candidate.toImmutable();
                    bestDistance = distance;
                }
            }

            if (best != null) {
                return best;
            }
        }

        return null;
    }

    private List<BlockPos> neighbors(ClientWorld world, BlockPos current) {
        Set<BlockPos> neighbors = new LinkedHashSet<>();
        for (Direction direction : CARDINAL_DIRECTIONS) {
            BlockPos flat = current.offset(direction);
            addIfWalkable(world, neighbors, flat);
            addIfWalkable(world, neighbors, flat.up());
            addSafeDropNeighbors(world, neighbors, flat);
        }

        if (walkability.isClimbable(world, current) || walkability.isClimbable(world, current.up())) {
            addIfWalkable(world, neighbors, current.up());
            addIfWalkable(world, neighbors, current.down());
        }

        if (walkability.isWater(world, current)) {
            addIfWalkable(world, neighbors, current.up());
            addIfWalkable(world, neighbors, current.down());
        }

        return new ArrayList<>(neighbors);
    }

    private void addIfWalkable(ClientWorld world, Set<BlockPos> neighbors, BlockPos candidate) {
        if (walkability.isWalkable(world, candidate)) {
            neighbors.add(candidate);
        }
    }

    private void addSafeDropNeighbors(ClientWorld world, Set<BlockPos> neighbors, BlockPos flat) {
        for (int drop = 1; drop <= MAX_SAFE_DROP; drop++) {
            BlockPos candidate = flat.down(drop);
            if (walkability.isWalkable(world, candidate)) {
                neighbors.add(candidate);
                return;
            }
        }
    }

    private List<BlockPos> reconstructPath(Map<BlockPos, BlockPos> cameFrom, BlockPos target) {
        List<BlockPos> path = new ArrayList<>();
        BlockPos current = target;
        path.add(current);

        while (cameFrom.containsKey(current)) {
            current = cameFrom.get(current);
            path.add(current);
        }

        return path.reversed();
    }

    private double moveCost(ClientWorld world, BlockPos from, BlockPos to) {
        int yDelta = Math.abs(to.getY() - from.getY());
        double terrainCost = walkability.terrainAt(world, to).map(PathTerrain::cost).orElse(12.0D);
        double verticalCost = to.getY() > from.getY() ? 1.25D : yDelta * 0.4D;
        return terrainCost + verticalCost;
    }

    private double heuristic(BlockPos position, BlockPos target) {
        return position.getManhattanDistance(target);
    }

    private String format(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private record Node(BlockPos position, double cost, double heuristic) {
        double score() {
            return cost + heuristic;
        }
    }
}

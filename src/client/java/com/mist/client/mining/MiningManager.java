package com.mist.client.mining;

import com.mist.client.pathing.PathingManager;
import com.mist.client.pathing.api.PathTarget;
import com.mist.client.pathing.finder.PathResult;
import com.mist.client.pathing.finder.Walkability;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class MiningManager {
    private static final int SCAN_HORIZONTAL_RADIUS = 48;
    private static final int SCAN_VERTICAL_RADIUS = 24;
    private static final int MAX_SKIPPED_TARGETS = 256;
    private static final int MAX_ACCESS_BLOCKS_PER_ORE = 24;
    private static final double MINE_REACH_SQUARED = 4.65D * 4.65D;
    private static final Direction[] ACCESS_DIRECTIONS = {
            Direction.NORTH,
            Direction.SOUTH,
            Direction.EAST,
            Direction.WEST,
            Direction.UP
    };

    private final PathingManager pathingManager;
    private final Walkability walkability = new Walkability();
    private final Set<BlockPos> skippedTargets = new HashSet<>();
    private final Set<BlockPos> minedAccessBlocksForCurrentOre = new HashSet<>();

    private MiningState state = MiningState.IDLE;
    private Identifier targetId;
    private Block targetBlock;
    private BlockPos oreTarget;
    private MiningTarget activeMiningTarget;
    private int minedTargets;
    private int minedAccessBlocks;
    private String lastMessage = "Mining idle";

    public MiningManager(PathingManager pathingManager) {
        this.pathingManager = pathingManager;
    }

    public boolean start(MinecraftClient client, Identifier targetId) {
        Block block = Registries.BLOCK.get(targetId);
        if (!Registries.BLOCK.getId(block).equals(targetId)) {
            lastMessage = "Unknown block id: " + targetId;
            return false;
        }

        if (client.world == null || client.player == null) {
            lastMessage = "Join a world before using ?mine.";
            return false;
        }

        stop(client);
        this.targetId = targetId;
        this.targetBlock = block;
        this.state = MiningState.SCANNING;
        this.lastMessage = "Scanning for " + targetId + ".";
        return selectNextOre(client);
    }

    public void tick(MinecraftClient client) {
        if (state == MiningState.IDLE) {
            return;
        }

        if (client.world == null || client.player == null || targetBlock == null) {
            stop(client);
            return;
        }

        if (state == MiningState.PATHING_TO_TARGET || state == MiningState.PATHING_TO_ACCESS_BLOCK) {
            if (pathingManager.isActive()) {
                return;
            }

            if (activeMiningTarget == null) {
                selectNextOre(client);
                return;
            }

            state = activeMiningTarget.accessBlock() ? MiningState.MINING_ACCESS_BLOCK : MiningState.MINING_TARGET;
        }

        if (state == MiningState.MINING_TARGET || state == MiningState.MINING_ACCESS_BLOCK) {
            mineActiveTarget(client);
        }
    }

    public void stop(MinecraftClient client) {
        if (client != null && client.interactionManager != null) {
            client.interactionManager.cancelBlockBreaking();
        }

        if (client != null) {
            pathingManager.stop(client);
        }

        targetId = null;
        targetBlock = null;
        oreTarget = null;
        activeMiningTarget = null;
        minedTargets = 0;
        minedAccessBlocks = 0;
        skippedTargets.clear();
        minedAccessBlocksForCurrentOre.clear();
        state = MiningState.IDLE;
        lastMessage = "Mining stopped.";
    }

    public MiningState state() {
        return state;
    }

    public String lastMessage() {
        return lastMessage;
    }

    public int minedTargets() {
        return minedTargets;
    }

    public int minedAccessBlocks() {
        return minedAccessBlocks;
    }

    public Optional<Identifier> targetId() {
        return Optional.ofNullable(targetId);
    }

    private boolean selectNextOre(MinecraftClient client) {
        if (client.world == null || client.player == null || targetBlock == null) {
            lastMessage = "Cannot scan without a world and target block.";
            return false;
        }

        state = MiningState.SCANNING;
        activeMiningTarget = null;
        oreTarget = null;
        minedAccessBlocksForCurrentOre.clear();

        List<BlockPos> ores = scanTargets(client.world, client.player.getBlockPos());
        for (BlockPos ore : ores) {
            Optional<MiningTarget> directTarget = findReachableMiningTarget(client, ore, false);
            if (directTarget.isPresent()) {
                oreTarget = ore;
                return pathToMiningTarget(client, directTarget.get(), MiningState.PATHING_TO_TARGET);
            }

            Optional<MiningTarget> accessTarget = findAccessBlockTarget(client, ore);
            if (accessTarget.isPresent()) {
                oreTarget = ore;
                return pathToMiningTarget(client, accessTarget.get(), MiningState.PATHING_TO_ACCESS_BLOCK);
            }

            skippedTargets.add(ore);
            if (skippedTargets.size() > MAX_SKIPPED_TARGETS) {
                skippedTargets.clear();
            }
        }

        state = MiningState.IDLE;
        lastMessage = "No reachable " + targetId + " found nearby.";
        return false;
    }

    private List<BlockPos> scanTargets(ClientWorld world, BlockPos origin) {
        List<BlockPos> results = new ArrayList<>();
        for (BlockPos pos : BlockPos.iterateOutwards(origin, SCAN_HORIZONTAL_RADIUS, SCAN_VERTICAL_RADIUS, SCAN_HORIZONTAL_RADIUS)) {
            BlockPos immutable = pos.toImmutable();
            if (skippedTargets.contains(immutable) || !world.isInBuildLimit(immutable)) {
                continue;
            }

            if (!world.isChunkLoaded(immutable.getX() >> 4, immutable.getZ() >> 4)) {
                continue;
            }

            if (world.getBlockState(immutable).isOf(targetBlock)) {
                results.add(immutable);
            }
        }

        results.sort(Comparator.comparingInt(pos -> pos.getManhattanDistance(origin)));
        return results;
    }

    private Optional<MiningTarget> findReachableMiningTarget(MinecraftClient client, BlockPos blockPos, boolean accessBlock) {
        List<BlockPos> accessPositions = miningAccessPositions(blockPos);
        accessPositions.sort(Comparator.comparingInt(pos -> pos.getManhattanDistance(client.player.getBlockPos())));

        for (BlockPos accessPos : accessPositions) {
            if (!walkability.isWalkable(client.world, accessPos)) {
                continue;
            }

            PathResult result = pathingManager.startPathing(client, PathTarget.from(accessPos));
            if (result.success()) {
                return Optional.of(new MiningTarget(blockPos, accessPos, accessBlock));
            }
        }

        return Optional.empty();
    }

    private Optional<MiningTarget> findAccessBlockTarget(MinecraftClient client, BlockPos ore) {
        if (minedAccessBlocksForCurrentOre.size() >= MAX_ACCESS_BLOCKS_PER_ORE) {
            return Optional.empty();
        }

        for (BlockPos accessPos : miningAccessPositions(ore)) {
            BlockPos[] blockers = {accessPos, accessPos.up()};
            for (BlockPos blocker : blockers) {
                if (blocker.equals(ore) || minedAccessBlocksForCurrentOre.contains(blocker) || isPassable(client.world, blocker)) {
                    continue;
                }

                Optional<MiningTarget> target = findReachableMiningTarget(client, blocker, true);
                if (target.isPresent()) {
                    return target;
                }
            }
        }

        return Optional.empty();
    }

    private boolean pathToMiningTarget(MinecraftClient client, MiningTarget target, MiningState pathingState) {
        activeMiningTarget = target;
        state = pathingState;
        lastMessage = "Pathing to " + (target.accessBlock() ? "access block " : targetId + " ") + format(target.blockPos()) + ".";

        if (pathingManager.isActive()) {
            return true;
        }

        PathResult result = pathingManager.startPathing(client, PathTarget.from(target.accessPos()));
        if (!result.success()) {
            lastMessage = result.message();
            return false;
        }

        return true;
    }

    private void mineActiveTarget(MinecraftClient client) {
        if (activeMiningTarget == null || client.world == null || client.player == null || client.interactionManager == null) {
            selectNextOre(client);
            return;
        }

        BlockPos blockPos = activeMiningTarget.blockPos();
        BlockState stateAtTarget = client.world.getBlockState(blockPos);
        boolean targetGone = activeMiningTarget.accessBlock()
                ? isPassable(client.world, blockPos)
                : !stateAtTarget.isOf(targetBlock);

        if (targetGone) {
            client.interactionManager.cancelBlockBreaking();
            if (activeMiningTarget.accessBlock()) {
                minedAccessBlocks++;
                minedAccessBlocksForCurrentOre.add(blockPos);
                lastMessage = "Cleared access block " + format(blockPos) + ".";
                retryCurrentOre(client);
            } else {
                minedTargets++;
                skippedTargets.add(blockPos);
                lastMessage = "Mined " + targetId + " at " + format(blockPos) + ".";
                selectNextOre(client);
            }
            return;
        }

        if (!isInMiningReach(client.player, blockPos)) {
            client.interactionManager.cancelBlockBreaking();
            PathResult result = pathingManager.startPathing(client, PathTarget.from(activeMiningTarget.accessPos()));
            if (!result.success()) {
                skippedTargets.add(blockPos);
                selectNextOre(client);
            } else {
                state = activeMiningTarget.accessBlock() ? MiningState.PATHING_TO_ACCESS_BLOCK : MiningState.PATHING_TO_TARGET;
            }
            return;
        }

        rotateToward(client.player, blockPos);
        Direction side = miningSide(client.player, blockPos);
        client.interactionManager.attackBlock(blockPos, side);
        client.interactionManager.updateBlockBreakingProgress(blockPos, side);
        client.player.swingHand(Hand.MAIN_HAND);
    }

    private void retryCurrentOre(MinecraftClient client) {
        if (oreTarget == null || client.world == null || !client.world.getBlockState(oreTarget).isOf(targetBlock)) {
            selectNextOre(client);
            return;
        }

        Optional<MiningTarget> directTarget = findReachableMiningTarget(client, oreTarget, false);
        if (directTarget.isPresent()) {
            pathToMiningTarget(client, directTarget.get(), MiningState.PATHING_TO_TARGET);
            return;
        }

        Optional<MiningTarget> accessTarget = findAccessBlockTarget(client, oreTarget);
        if (accessTarget.isPresent()) {
            pathToMiningTarget(client, accessTarget.get(), MiningState.PATHING_TO_ACCESS_BLOCK);
            return;
        }

        skippedTargets.add(oreTarget);
        selectNextOre(client);
    }

    private List<BlockPos> miningAccessPositions(BlockPos blockPos) {
        List<BlockPos> positions = new ArrayList<>();
        for (Direction direction : ACCESS_DIRECTIONS) {
            BlockPos base = blockPos.offset(direction);
            positions.add(base);
            positions.add(base.down());
            positions.add(base.up());
        }

        return positions;
    }

    private boolean isPassable(ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private boolean isInMiningReach(ClientPlayerEntity player, BlockPos blockPos) {
        return player.squaredDistanceTo(Vec3d.ofCenter(blockPos)) <= MINE_REACH_SQUARED;
    }

    private Direction miningSide(ClientPlayerEntity player, BlockPos blockPos) {
        Vec3d center = Vec3d.ofCenter(blockPos);
        return Direction.getFacing(player.getX() - center.x, player.getEyePos().y - center.y, player.getZ() - center.z);
    }

    private void rotateToward(ClientPlayerEntity player, BlockPos blockPos) {
        Vec3d center = Vec3d.ofCenter(blockPos);
        double dx = center.x - player.getX();
        double dy = center.y - player.getEyePos().y;
        double dz = center.z - player.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (MathHelper.atan2(dz, dx) * MathHelper.DEGREES_PER_RADIAN) - 90.0F;
        float pitch = (float) -(MathHelper.atan2(dy, horizontal) * MathHelper.DEGREES_PER_RADIAN);
        player.setYaw(yaw);
        player.setPitch(MathHelper.clamp(pitch, -89.0F, 89.0F));
    }

    private String format(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}

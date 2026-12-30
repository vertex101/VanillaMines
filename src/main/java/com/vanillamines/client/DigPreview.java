package com.vanillamines.client;

import com.vanillamines.VanillaMines;
import com.vanillamines.item.KitItem;
import com.vanillamines.mine.Excavation;
import com.vanillamines.mine.Excavation.Line;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/** While the player holds a kit, outlines what it would dig, also behind blocks. Red means it can't. */
@EventBusSubscriber(modid = VanillaMines.MOD_ID, value = Dist.CLIENT)
public final class DigPreview {
    private static final int COLOR = 0xC0FFE680;
    private static final int PROBLEM_COLOR = 0xC0FF5050;
    private static final float WIDTH = 2.5F;
    /** Ticks after which it is worked out again even if the player keeps still, in case the blocks changed. */
    private static final int REFRESH = 10;

    /** One edge of a block: the unit line from the position's lowest corner along the axis. */
    private record Edge(BlockPos pos, Direction.Axis axis) {}

    /** Everything the outline depends on. */
    private record Target(KitItem kit, BlockPos clicked, Direction face, Direction looking, BlockPos player, long time) {}

    private static @Nullable Target target;
    private static List<Line> lines = List.of();
    private static int color;

    private DigPreview() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        KitItem kit = player == null || !player.mayBuild() || !ClientConfig.SHOW_PREVIEW.get() ? null : heldKit(player);
        if (kit == null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            target = null;
            return;
        }

        Target now = new Target(kit, hit.getBlockPos(), hit.getDirection(), player.getDirection(), player.blockPosition(),
                player.level().getGameTime() / REFRESH);
        if (!now.equals(target)) {
            target = now;
            Excavation excavation = kit.plan(player.level(), player, now.clicked, now.face);
            lines = excavation == null || excavation.length() == 0 ? List.of()
                    : excavation.outline().isEmpty() ? outline(excavation.dugBlocks()) : excavation.outline();
            color = excavation == null || excavation.problem() == null ? COLOR : PROBLEM_COLOR;
        }
        try (Gizmos.TemporaryCollection ignored = minecraft.collectPerTickGizmos()) {
            for (Line line : lines) {
                Gizmos.line(line.from(), line.to(), color, WIDTH).setAlwaysOnTop();
            }
        }
    }

    private static @Nullable KitItem heldKit(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof KitItem main ? main
                : player.getOffhandItem().getItem() instanceof KitItem off ? off : null;
    }

    /** The edges of the whole shape, without the lines between blocks on a flat side. */
    public static List<Line> outline(Set<BlockPos> blocks) {
        Set<Edge> edges = new HashSet<>();
        for (BlockPos block : blocks) {
            for (Direction.Axis axis : Direction.Axis.values()) {
                Direction a = Direction.get(Direction.AxisDirection.POSITIVE, axis == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X);
                Direction b = Direction.get(Direction.AxisDirection.POSITIVE, axis == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z);
                for (BlockPos pos : List.of(block, block.relative(a), block.relative(b), block.relative(a).relative(b))) {
                    if (isCorner(blocks, pos, a, b)) {
                        edges.add(new Edge(pos, axis));
                    }
                }
            }
        }

        // Join edges in a row into one line.
        List<Line> joined = new ArrayList<>();
        for (Edge edge : edges) {
            if (edges.contains(new Edge(edge.pos.relative(edge.axis, -1), edge.axis))) {
                continue;
            }
            BlockPos end = edge.pos;
            while (edges.contains(new Edge(end, edge.axis))) {
                end = end.relative(edge.axis, 1);
            }
            joined.add(new Line(Vec3.atLowerCornerOf(edge.pos), Vec3.atLowerCornerOf(end)));
        }
        return joined;
    }

    /** Whether the outside bends at this edge, judging by the four blocks around it. */
    private static boolean isCorner(Set<BlockPos> blocks, BlockPos pos, Direction a, Direction b) {
        boolean here = blocks.contains(pos);
        boolean besideA = blocks.contains(pos.relative(a, -1));
        boolean besideB = blocks.contains(pos.relative(b, -1));
        boolean diagonal = blocks.contains(pos.relative(a, -1).relative(b, -1));
        // It is flat, or not on the outside at all, if the blocks match across either side.
        return !(here == besideA && besideB == diagonal) && !(here == besideB && besideA == diagonal);
    }
}

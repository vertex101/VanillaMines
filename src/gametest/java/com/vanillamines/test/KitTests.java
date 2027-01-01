package com.vanillamines.test;

import com.vanillamines.VanillaMines;
import com.vanillamines.client.DigPreview;
import com.vanillamines.mine.Excavation;
import com.vanillamines.mine.MineRoom;
import com.vanillamines.mine.MinecartShaft;
import com.vanillamines.mine.Staircase;
import com.vanillamines.mine.Tunnel;
import com.vanillamines.registry.ModItems;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = VanillaMines.MOD_ID)
public final class KitTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    /** Bedrock is this far below the surface in the ground the tests make, so there is room for this many steps. */
    private static final int DEPTH = 12;
    private static final int SURFACE = 100;

    static {
        TESTS.put("digs_to_bedrock_every_way", KitTests::digsToBedrockEveryWay);
        TESTS.put("keeps_water_and_lava_out", helper -> staysOpen(helper, 1000, Blocks.WATER, Blocks.LAVA));
        TESTS.put("holds_back_sand_and_gravel", helper -> staysOpen(helper, 2000, Blocks.SAND, Blocks.GRAVEL));
        TESTS.put("chests_drop_contents", KitTests::chestsDropContents);
        TESTS.put("only_ores_drop", KitTests::onlyOresDrop);
        TESTS.put("torches_need_a_wall", KitTests::torchesNeedAWall);
        TESTS.put("item_is_used_up", KitTests::itemIsUsedUp);
        TESTS.put("bedrock_wastes_nothing", KitTests::bedrockWastesNothing);
        TESTS.put("recipe_crafts", KitTests::recipeCrafts);
        TESTS.put("tunnel_through_stone", helper -> tunnel(helper, 9000, Blocks.STONE));
        TESTS.put("tunnel_bridges_caves", helper -> tunnel(helper, 9200, Blocks.AIR));
        TESTS.put("tunnel_keeps_lava_out", helper -> tunnel(helper, 9400, Blocks.LAVA));
        TESTS.put("tunnel_holds_back_gravel", helper -> tunnel(helper, 9600, Blocks.GRAVEL));
        TESTS.put("room_in_stone", helper -> room(helper, 10000, Blocks.STONE));
        TESTS.put("room_closes_cave_walls", helper -> room(helper, 10200, Blocks.AIR));
        TESTS.put("room_keeps_water_out", helper -> room(helper, 10400, Blocks.WATER));
        TESTS.put("shaft_ride_in_stone", helper -> shaftRide(helper, 12000, Blocks.STONE, Direction.SOUTH));
        TESTS.put("shaft_ride_from_bumpy_bedrock", helper -> shaftRide(helper, 12800, Blocks.BEDROCK, Direction.SOUTH));
        TESTS.put("shaft_ride_through_cave", helper -> shaftRide(helper, 12200, Blocks.AIR, Direction.NORTH));
        TESTS.put("shaft_ride_through_lava", helper -> shaftRide(helper, 12400, Blocks.LAVA, Direction.EAST));
        TESTS.put("shaft_ride_through_gravel", helper -> shaftRide(helper, 12600, Blocks.GRAVEL, Direction.WEST));
        TESTS.put("wall_kits_need_a_wall", KitTests::wallKitsNeedAWall);
        TESTS.put("wall_kits_stop_at_bedrock", KitTests::wallKitsStopAtBedrock);
        TESTS.put("entrance_continues_from_stairs", KitTests::entranceContinuesFromStairs);
        TESTS.put("budding_amethyst_needs_silk_touch", KitTests::buddingAmethystNeedsSilkTouch);
        TESTS.put("amethyst_block_gives_shards_back", KitTests::amethystBlockGivesShardsBack);
        TESTS.put("preview_outlines", KitTests::previewOutlines);
    }

    private KitTests() {}

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        TESTS.forEach((name, test) -> event.register(Registries.TEST_FUNCTION, id(name), () -> test));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"));
        TESTS.keySet().forEach(name -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(environment, id("test_area"), 700, 1, true))));
    }

    private static void digsToBedrockEveryWay(GameTestHelper helper) {
        int x = 3000;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos start = ground(helper, x += 100, Blocks.STONE, Blocks.STONE);
            Excavation staircase = Staircase.plan(helper.getLevel(), start, direction);
            helper.assertValueEqual(staircase.length(), DEPTH, "steps");
            staircase.dig(Vec3.atCenterOf(start.above()));
            check(helper, start, direction);
        }
        helper.succeed();
    }

    /** Fills the ground with something that flows or falls, and checks the staircase again after it had time to. */
    private static void staysOpen(GameTestHelper helper, int x, Block first, Block second) {
        BlockPos start = ground(helper, x, first, second);
        // Loaded and ticking, so that blocks really flow and fall.
        helper.getLevel().setChunkForced(start.getX() >> 4, start.getZ() >> 4, true);
        helper.getLevel().setChunkForced(start.getX() >> 4, (start.getZ() >> 4) + 1, true);
        Staircase.plan(helper.getLevel(), start, Direction.SOUTH).dig(Vec3.atCenterOf(start.above()));
        helper.runAfterDelay(120, () -> {
            check(helper, start, Direction.SOUTH);
            helper.succeed();
        });
    }

    private static void chestsDropContents(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = ground(helper, 4000, Blocks.STONE, Blocks.STONE);
        BlockPos chest = start.south(4).below(3);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 5));
        // Keeps its contents inside when it drops.
        BlockPos shulkerBox = start.south(7).below(7);
        level.setBlockAndUpdate(shulkerBox, Blocks.SHULKER_BOX.defaultBlockState());
        ((ShulkerBoxBlockEntity) level.getBlockEntity(shulkerBox)).setItem(0, new ItemStack(Items.EMERALD, 3));
        Staircase.plan(level, start, Direction.SOUTH).dig(Vec3.atCenterOf(start.above()));
        List<ItemStack> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(start.above()).inflate(1)).stream().map(ItemEntity::getItem).toList();
        helper.assertValueEqual(drops.size(), 3, "stacks dropped at the start");
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.CHEST)), "chest dropped");
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.DIAMOND) && stack.getCount() == 5), "contents dropped");
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.SHULKER_BOX)
                && stack.get(DataComponents.CONTAINER).nonEmptyItemCopyStream().anyMatch(inside -> inside.is(Items.EMERALD) && inside.getCount() == 3)),
                "shulker box dropped with its contents");
        helper.succeed();
    }

    private static void onlyOresDrop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = ground(helper, 7000, Blocks.STONE, Blocks.STONE);
        // Dropped at the start, not where the ores were. One where a stair goes and one in the headroom.
        level.setBlockAndUpdate(start.south(5).below(5), Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(start.south(8).below(6), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState());
        Staircase.plan(level, start, Direction.SOUTH).dig(Vec3.atCenterOf(start.above()));
        List<ItemStack> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(start.above()).inflate(1)).stream().map(ItemEntity::getItem).toList();
        helper.assertValueEqual(drops.size(), 2, "dropped stacks");
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.DIAMOND)), "diamond dropped");
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.RAW_IRON)), "raw iron dropped");
        helper.succeed();
    }

    private static void torchesNeedAWall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = ground(helper, 8000, Blocks.STONE, Blocks.STONE);
        // The first torches belong on step 4. Going south, east is one of the walls: open it up there.
        BlockPos torch = start.south(4).below(4).above(Staircase.TORCH_HEIGHT);
        level.setBlockAndUpdate(torch.east(2), Blocks.AIR.defaultBlockState());
        Staircase.plan(level, start, Direction.SOUTH).dig(Vec3.atCenterOf(start.above()));
        helper.assertTrue(level.getBlockState(torch.west()).is(Blocks.WALL_TORCH), "torch on the whole wall");
        helper.assertTrue(level.getBlockState(torch.east()).isAir(), "no torch without a wall");
        helper.assertTrue(level.getBlockState(torch.east().south().below()).is(Blocks.WALL_TORCH), "torch on the next step instead");
        check(helper, start, Direction.SOUTH);
        helper.succeed();
    }

    private static void itemIsUsedUp(GameTestHelper helper) {
        // Clicking a plant starts in the ground below it.
        BlockPos start = ground(helper, 5000, Blocks.DIRT, Blocks.DIRT);
        helper.getLevel().setBlockAndUpdate(start.above(), Blocks.SHORT_GRASS.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        use(player, start.above());
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "kits left in survival");
        check(helper, start, Direction.SOUTH);

        start = ground(helper, 5100, Blocks.DIRT, Blocks.DIRT);
        player = helper.makeMockPlayer(GameType.CREATIVE);
        // The mock player does not get its abilities from the game mode.
        GameType.CREATIVE.updatePlayerAbilities(player.getAbilities());
        use(player, start);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "kits left in creative");
        check(helper, start, Direction.SOUTH);
        helper.succeed();
    }

    private static void bedrockWastesNothing(GameTestHelper helper) {
        BlockPos start = ground(helper, 6000, Blocks.STONE, Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        use(player, start.below(DEPTH));
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "kits left");
        helper.succeed();
    }

    /** A block of the material in the air, with a stone front that is one block thick. Returns the middle of the front, with a floor before it. */
    private static BlockPos wall(GameTestHelper helper, int x, Block material, int depth) {
        ServerLevel level = helper.getLevel();
        BlockPos front = new BlockPos(x, SURFACE, 8);
        for (BlockPos pos : BlockPos.betweenClosed(front.offset(-8, -4, -4), front.offset(8, 9, depth + 3))) {
            int z = pos.getZ() - front.getZ();
            boolean rim = z == 0 || z == depth + 3 || Math.abs(pos.getX() - x) == 8 || pos.getY() == SURFACE - 4 || pos.getY() == SURFACE + 9;
            Block block = z < 0 ? (pos.getY() < SURFACE ? Blocks.STONE : Blocks.AIR) : rim ? Blocks.STONE : material;
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return front;
    }

    private static Player playerBefore(GameTestHelper helper, BlockPos front, Item kit) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(front.getX() + 0.5, front.getY(), front.getZ() - 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(kit, 2));
        return player;
    }

    private static void click(Player player, BlockPos pos, Direction face) {
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false)));
    }

    private static void tunnel(GameTestHelper helper, int x, Block material) {
        ServerLevel level = helper.getLevel();
        BlockPos front = wall(helper, x, material, Tunnel.LENGTH);
        for (int chunk = front.getZ() >> 4; chunk <= front.getZ() + Tunnel.LENGTH >> 4; chunk++) {
            level.setChunkForced(x >> 4, chunk, true);
        }
        level.setBlockAndUpdate(front.south(5).above(), Blocks.DIAMOND_ORE.defaultBlockState());
        Player player = playerBefore(helper, front, ModItems.TUNNEL_KIT.get());
        // At eye level: the floor must still be level with the player's.
        click(player, front.above(), Direction.NORTH);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "kits left");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1)).stream()
                .anyMatch(item -> item.getItem().is(Items.DIAMOND)), "diamond at the player's feet");
        helper.runAfterDelay(100, () -> {
            int torches = 0;
            for (int step = 0; step < Tunnel.LENGTH; step++) {
                for (int side = -1; side <= 1; side++) {
                    BlockPos bottom = front.offset(side, 0, step);
                    helper.assertTrue(level.getBlockState(bottom.below()).isCollisionShapeFullBlock(level, bottom.below()), "floor at " + step);
                    for (int up = 0; up < Tunnel.HEIGHT; up++) {
                        BlockState state = level.getBlockState(bottom.above(up));
                        torches += state.is(Blocks.WALL_TORCH) ? 1 : 0;
                        helper.assertTrue(state.isAir() || state.is(Blocks.WALL_TORCH), "open at " + step + ", found " + state);
                    }
                }
            }
            // In open air there is only the front wall, and nothing to hold torches further on.
            helper.assertTrue(material == Blocks.AIR || torches == 18, "torches, found " + torches);
            helper.assertTrue(!level.getBlockState(front.south(Tunnel.LENGTH)).is(Blocks.WALL_TORCH), "ends in time");
            helper.succeed();
        });
    }

    private static void room(GameTestHelper helper, int x, Block material) {
        ServerLevel level = helper.getLevel();
        BlockPos front = wall(helper, x, material, MineRoom.SIZE + 2);
        level.setChunkForced(x >> 4, 0, true);
        level.setChunkForced(x >> 4, 1, true);
        level.setChunkForced((x >> 4) - 1, 0, true);
        level.setChunkForced((x >> 4) - 1, 1, true);
        Player player = playerBefore(helper, front, ModItems.ROOM_KIT.get());
        click(player, front.above(2), Direction.NORTH);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "kits left");
        helper.runAfterDelay(100, () -> {
            int torches = 0;
            for (BlockPos pos : BlockPos.betweenClosed(front.offset(-5, -1, 1), front.offset(5, 4, 10))) {
                int side = Math.abs(pos.getX() - x);
                int up = pos.getY() - SURFACE;
                int step = pos.getZ() - front.getZ();
                BlockState state = level.getBlockState(pos);
                int outside = (side == 5 ? 1 : 0) + (up == -1 || up == 4 ? 1 : 0) + (step == 10 ? 1 : 0);
                if (outside == 0) {
                    torches += state.is(Blocks.WALL_TORCH) ? 1 : 0;
                    helper.assertTrue(state.isAir() || state.is(Blocks.WALL_TORCH), "open inside, found " + state);
                } else if (outside == 1) {
                    helper.assertTrue(state.isCollisionShapeFullBlock(level, pos), "closed all around, found " + state);
                }
            }
            helper.assertValueEqual(torches, 8, "torches");
            for (int up = 0; up < MineRoom.DOOR_HEIGHT; up++) {
                helper.assertTrue(level.getBlockState(front.offset(1, up, 0)).isAir() && level.getBlockState(front.offset(0, up, -1)).isAir(), "open doorway");
            }
            helper.succeed();
        });
    }

    /** Rides down and back up with nothing but the buttons, through ground of stone and the given material. */
    private static void shaftRide(GameTestHelper helper, int x, Block material, Direction direction) {
        ServerLevel level = helper.getLevel();
        int depth = 30;
        BlockPos start = new BlockPos(x, SURFACE, 8);
        BlockPos end = start.relative(direction, depth + 14).below(depth);
        for (BlockPos pos : BlockPos.betweenClosed(start.relative(direction, -3).relative(direction.getClockWise(), -4), end.relative(direction.getClockWise(), 4))) {
            int deep = SURFACE - pos.getY();
            int along = Math.abs(pos.get(direction.getAxis()) - start.get(direction.getAxis()));
            int across = Math.abs(pos.get(direction.getClockWise().getAxis()) - start.get(direction.getClockWise().getAxis()));
            boolean rim = deep == 0 || across == 4 || along == depth + 14;
            // Like vanilla's, thinning out over the five lowest layers.
            boolean bump = material == Blocks.BEDROCK && depth - deep < 1 + Math.floorMod(Mth.getSeed(pos.getX(), 0, pos.getZ()) >> 8, 5);
            Block block = deep == depth || bump ? Blocks.BEDROCK : rim || material == Blocks.BEDROCK || deep / 4 % 2 == 0 ? Blocks.STONE : material;
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (int cx = Math.min(start.getX(), end.getX()) - 8 >> 4; cx <= Math.max(start.getX(), end.getX()) + 8 >> 4; cx++) {
            for (int cz = Math.min(start.getZ(), end.getZ()) - 8 >> 4; cz <= Math.max(start.getZ(), end.getZ()) + 8 >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }

        // Old rails where a side stair goes, below one, and at the side of the station.
        BlockPos side = start.relative(direction, MinecartShaft.TOP_STATION).relative(direction.getClockWise());
        for (BlockPos rail : List.of(side.relative(direction, 5).below(5), side.relative(direction, 11).below(12), side.relative(direction, -1).above())) {
            level.setBlock(rail.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(rail, Blocks.RAIL.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
        }

        Excavation shaft = MinecartShaft.plan(level, start, direction);
        // The rail on the last step is right above the bedrock.
        int slope = shaft.length();
        helper.assertTrue(material == Blocks.BEDROCK ? slope >= depth - 5 : slope == depth, "slope, is " + slope);
        shaft.dig(Vec3.atCenterOf(start.above(2)));
        BlockPos top = start.relative(direction).above();
        BlockPos bottom = start.relative(direction, MinecartShaft.TOP_STATION + slope + 3).below(slope - 1);
        Minecart[] cart = new Minecart[1];
        var cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    cart[0] = level.getEntitiesOfClass(Minecart.class, new AABB(top)).getFirst();
                    var rider = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
                    rider.setPos(cart[0].position());
                    level.addFreshEntity(rider);
                    helper.assertTrue(rider.startRiding(cart[0], true, true), "rider gets in");
                    // Blocks the first try.
                    cow.setPos(Vec3.atBottomCenterOf(start.relative(direction, MinecartShaft.TOP_STATION)).add(0, 0.6, 0));
                    cow.setNoAi(true);
                    level.addFreshEntity(cow);
                    press(helper, top.relative(direction, -1).above());
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(cart[0].position().distanceTo(Vec3.atCenterOf(top)) < 1.5, "cow in the way");
                    cow.discard();
                    press(helper, top.relative(direction, -1).above());
                })
                .thenWaitUntil(() -> arrived(helper, cart[0], bottom))
                .thenIdle(30)
                .thenExecute(() -> {
                    arrived(helper, cart[0], bottom);
                    press(helper, bottom.relative(direction).above());
                })
                .thenWaitUntil(() -> arrived(helper, cart[0], top))
                .thenExecute(() -> {
                    helper.assertTrue(cart[0].isVehicle(), "rider is still in");
                    int rails = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(top, bottom)) {
                        rails += level.getBlockState(pos).getBlock() instanceof BaseRailBlock ? 1 : 0;
                    }
                    helper.assertValueEqual(rails, slope + 5, "rails");
                })
                .thenSucceed();
    }

    private static void press(GameTestHelper helper, BlockPos button) {
        BlockState state = helper.getLevel().getBlockState(button);
        helper.assertTrue(state.is(Blocks.STONE_BUTTON), "button at the station, found " + state);
        ((ButtonBlock) state.getBlock()).press(state, helper.getLevel(), button, null);
    }

    private static void arrived(GameTestHelper helper, Minecart cart, BlockPos station) {
        helper.assertTrue(cart.blockPosition().equals(station) && cart.getDeltaMovement().horizontalDistance() < 0.001,
                "cart at " + station + ", is at " + cart.blockPosition() + " moving " + cart.getDeltaMovement());
    }

    private static void wallKitsNeedAWall(GameTestHelper helper) {
        BlockPos front = wall(helper, 11000, Blocks.STONE, 12);
        for (Item kit : List.of(ModItems.TUNNEL_KIT.get(), ModItems.ROOM_KIT.get())) {
            Player player = playerBefore(helper, front, kit);
            click(player, front.north().below(), Direction.UP);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "kits left");
        }
        helper.assertTrue(helper.getLevel().getBlockState(front.north().below()).is(Blocks.STONE), "floor is whole");
        helper.succeed();
    }

    private static void wallKitsStopAtBedrock(GameTestHelper helper) {
        BlockPos front = wall(helper, 11200, Blocks.STONE, 12);
        helper.getLevel().setBlockAndUpdate(front.south(3), Blocks.BEDROCK.defaultBlockState());
        for (Item kit : List.of(ModItems.TUNNEL_KIT.get(), ModItems.ROOM_KIT.get())) {
            Player player = playerBefore(helper, front, kit);
            click(player, front, Direction.NORTH);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "kits left");
        }
        helper.assertTrue(helper.getLevel().getBlockState(front).is(Blocks.STONE), "wall is whole");
        helper.succeed();
    }

    /** From the high half of the last stair the tunnel must start level with the stair, not one block up. */
    private static void entranceContinuesFromStairs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos front = wall(helper, 11400, Blocks.STONE, 12);
        BlockPos stair = front.north();
        level.setBlockAndUpdate(stair, Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        for (double height : new double[] {0.5, 1}) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(stair.getX() + 0.5, stair.getY() + height, stair.getZ() + (height == 1 ? 0.2 : 0.8));
            Excavation plan = ModItems.TUNNEL_KIT.get().plan(level, player, front.above(), Direction.NORTH);
            helper.assertTrue(plan.dugBlocks().contains(front) && !plan.dugBlocks().contains(front.above(3)), "level with the stair from height " + height);
        }
        helper.succeed();
    }

    private static void previewOutlines(GameTestHelper helper) {
        // A box has 12 edges, however long it is. An L has 18.
        Set<BlockPos> box = new HashSet<>();
        BlockPos.betweenClosed(0, 0, 0, 2, 2, 63).forEach(pos -> box.add(pos.immutable()));
        helper.assertValueEqual(DigPreview.outline(box).size(), 12, "lines of a box");
        Set<BlockPos> corner = Set.of(BlockPos.ZERO, BlockPos.ZERO.east(), BlockPos.ZERO.above());
        helper.assertValueEqual(DigPreview.outline(corner).size(), 18, "lines of an L");
        helper.succeed();
    }

    private static void buddingAmethystNeedsSilkTouch(GameTestHelper helper) {
        List<ItemStack> drops = buddingAmethystDrops(helper, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Items.BUDDING_AMETHYST) && drops.getFirst().getCount() == 1,
                "silk touch drops one budding amethyst, not " + drops);
        helper.assertTrue(buddingAmethystDrops(helper, Items.IRON_PICKAXE, Enchantments.FORTUNE).isEmpty(), "fortune drops nothing");
        helper.assertTrue(buddingAmethystDrops(helper, Items.IRON_PICKAXE, null).isEmpty(), "a plain pickaxe drops nothing");
        helper.assertTrue(buddingAmethystDrops(helper, Items.AIR, null).isEmpty(), "a bare hand drops nothing");
        helper.succeed();
    }

    private static List<ItemStack> buddingAmethystDrops(GameTestHelper helper, Item item, ResourceKey<Enchantment> enchantment) {
        ServerLevel level = helper.getLevel();
        ItemStack tool = new ItemStack(item);
        if (enchantment != null) {
            tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), 1);
        }
        return Block.getDrops(Blocks.BUDDING_AMETHYST.defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO), null, null, tool);
    }

    private static void amethystBlockGivesShardsBack(GameTestHelper helper) {
        ItemStack shard = new ItemStack(Items.AMETHYST_SHARD);
        ItemStack block = craft(helper, CraftingInput.of(2, 2, List.of(shard, shard, shard, shard)));
        helper.assertTrue(block.is(Items.AMETHYST_BLOCK) && block.getCount() == 1, "4 shards make one block, not " + block);
        ItemStack shards = craft(helper, CraftingInput.of(1, 1, List.of(block)));
        helper.assertTrue(shards.is(Items.AMETHYST_SHARD) && shards.getCount() == 4, "a block gives 4 shards back, not " + shards);
        helper.succeed();
    }

    private static void recipeCrafts(GameTestHelper helper) {
        ItemStack torch = new ItemStack(Items.TORCH);
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        // A worn pickaxe is fine too.
        ItemStack pickaxe = new ItemStack(Items.STONE_PICKAXE);
        pickaxe.setDamageValue(50);
        crafts(helper, ModItems.STAIRCASE_KIT.get(), torch, pickaxe, torch, stone, stone, stone, stone, stone, stone);
        crafts(helper, ModItems.TUNNEL_KIT.get(), stone, stone, stone, torch, pickaxe, torch, stone, stone, stone);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        crafts(helper, ModItems.SHAFT_KIT.get(), iron, pickaxe, iron, gold, new ItemStack(Items.MINECART), gold, redstone, stone, redstone);
        crafts(helper, ModItems.ROOM_KIT.get(), torch, stone, torch, stone, pickaxe, stone, torch, stone, torch);
        helper.succeed();
    }

    private static void crafts(GameTestHelper helper, Item result, ItemStack... grid) {
        helper.assertTrue(craft(helper, CraftingInput.of(3, 3, List.of(grid))).is(result), "recipe makes " + result);
    }

    /** What the crafting grid makes, or an empty stack. */
    private static ItemStack craft(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    /** Uses one of two kits on the top of a block, looking south. */
    private static void use(Player player, BlockPos pos) {
        player.setYRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAIRCASE_KIT.get(), 2));
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    /** Makes ground of alternating layers on bedrock, far away from the other tests. Returns its middle surface block. */
    private static BlockPos ground(GameTestHelper helper, int x, Block first, Block second) {
        BlockPos middle = new BlockPos(x, SURFACE, 8);
        int size = DEPTH + 3;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-size, -DEPTH, -size), middle.offset(size, 0, size))) {
            int depth = SURFACE - pos.getY();
            // A solid surface and rim, so the liquids stay in.
            boolean solid = depth == 0 || Math.abs(pos.getX() - x) == size || Math.abs(pos.getZ() - 8) == size;
            Block block = depth == DEPTH ? Blocks.BEDROCK : solid ? Blocks.STONE : depth / 3 % 2 == 0 ? first : second;
            helper.getLevel().setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return middle;
    }

    /** Every step must be 3 stairs wide, with 4 open blocks above each stair. Only torches on the walls may be in there. */
    private static void check(GameTestHelper helper, BlockPos start, Direction direction) {
        for (int step = 0; step < DEPTH; step++) {
            for (int side = -1; side <= 1; side++) {
                BlockPos pos = start.relative(direction, step).below(step).relative(direction.getClockWise(), side);
                BlockState stair = helper.getLevel().getBlockState(pos);
                helper.assertTrue(stair.is(Blocks.COBBLESTONE_STAIRS) && stair.getValue(StairBlock.FACING) == direction.getOpposite(),
                        "stairs going " + direction + " at step " + step + ", found " + stair);
                for (int up = 1; up <= 4; up++) {
                    BlockState above = helper.getLevel().getBlockState(pos.above(up));
                    boolean torch = side != 0 && up == Staircase.TORCH_HEIGHT && above.is(Blocks.WALL_TORCH);
                    helper.assertTrue(above.isAir() || torch, "air " + up + " above step " + step + ", found " + above);
                }
            }
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VanillaMines.MOD_ID, path);
    }
}

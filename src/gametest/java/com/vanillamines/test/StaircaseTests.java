package com.vanillamines.test;

import com.vanillamines.VanillaMines;
import com.vanillamines.mine.Staircase;
import com.vanillamines.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
public final class StaircaseTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    /** Bedrock is this far below the surface in the ground the tests make, so there is room for this many steps. */
    private static final int DEPTH = 12;
    private static final int SURFACE = 100;

    static {
        TESTS.put("digs_to_bedrock_every_way", StaircaseTests::digsToBedrockEveryWay);
        TESTS.put("keeps_water_and_lava_out", helper -> staysOpen(helper, 1000, Blocks.WATER, Blocks.LAVA));
        TESTS.put("holds_back_sand_and_gravel", helper -> staysOpen(helper, 2000, Blocks.SAND, Blocks.GRAVEL));
        TESTS.put("chests_drop_contents", StaircaseTests::chestsDropContents);
        TESTS.put("only_ores_drop", StaircaseTests::onlyOresDrop);
        TESTS.put("torches_need_a_wall", StaircaseTests::torchesNeedAWall);
        TESTS.put("item_is_used_up", StaircaseTests::itemIsUsedUp);
        TESTS.put("bedrock_wastes_nothing", StaircaseTests::bedrockWastesNothing);
        TESTS.put("recipe_crafts", StaircaseTests::recipeCrafts);
    }

    private StaircaseTests() {}

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        TESTS.forEach((name, test) -> event.register(Registries.TEST_FUNCTION, id(name), () -> test));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"));
        TESTS.keySet().forEach(name -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(environment, id("test_area"), 200, 1, true))));
    }

    private static void digsToBedrockEveryWay(GameTestHelper helper) {
        int x = 3000;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos start = ground(helper, x += 100, Blocks.STONE, Blocks.STONE);
            Staircase staircase = Staircase.plan(helper.getLevel(), start, direction);
            helper.assertValueEqual(staircase.steps(), DEPTH, "steps");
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

    private static void recipeCrafts(GameTestHelper helper) {
        ItemStack torch = new ItemStack(Items.TORCH);
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        // A worn pickaxe is fine too.
        ItemStack pickaxe = new ItemStack(Items.STONE_PICKAXE);
        pickaxe.setDamageValue(50);
        var input = CraftingInput.of(3, 3, List.of(
                torch, pickaxe, torch,
                stone, stone, stone,
                stone, stone, stone));
        var recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(ModItems.STAIRCASE_KIT.get()), "recipe makes a kit");
        helper.succeed();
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

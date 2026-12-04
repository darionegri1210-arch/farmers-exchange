package it.g4l1le07.farmersexchange.gametest;

import it.g4l1le07.farmersexchange.FarmersExchange;
import it.g4l1le07.farmersexchange.config.FarmersExchangeConfig;
import it.g4l1le07.farmersexchange.season.OutOfSeasonGrowth;
import it.g4l1le07.farmersexchange.season.SereneSeasonsFertility;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bone meal used without a player, through {@code BoneMealItem.growCrop} as the vanilla dispenser
 * does (deprecated by NeoForge, kept on purpose), on carrots, against the real
 * Serene Seasons. Carrots are spring and autumn crops in its default tags: out of season in summer.
 * The season and Serene Seasons' crop behavior are global and the tests of one batch run together,
 * so each test has a batch of its own (batches run one after the other); each puts back behavior 0
 * (the dev default) and the guard switch.
 */
@GameTestHolder(FarmersExchange.MOD_ID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("deprecation")
public final class GrowthGuardGameTests {
    private static final String BATCH = "growth_guard";
    private static final BlockPos CROP = new BlockPos(1, 2, 1);

    private GrowthGuardGameTests() {
    }

    @GameTest(template = "empty", batch = BATCH + "_1", timeoutTicks = 200)
    public static void ruleOfSereneSeasonsIsFound(GameTestHelper helper) {
        helper.assertTrue(SereneSeasonsFertility.problem() == null, "rule not found: " + SereneSeasonsFertility.problem());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_2", timeoutTicks = 200)
    public static void outOfSeasonBoneMealIsRefused(GameTestHelper helper) {
        setUp(helper, "mid_summer", 1);
        ItemStack boneMeal = new ItemStack(Items.BONE_MEAL, 4);
        boolean used = BoneMealItem.growCrop(boneMeal, helper.getLevel(), helper.absolutePos(CROP));
        int age = age(helper);
        int left = boneMeal.getCount();
        tearDown();
        helper.assertTrue(!used, "bone meal reported as used on carrots out of season");
        helper.assertTrue(age == 0, "carrots out of season grew to age " + age);
        helper.assertTrue(left == 4, "bone meal used up: " + left + " left");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_3", timeoutTicks = 200)
    public static void mixinRuleRefusesOutOfSeason(GameTestHelper helper) {
        setUp(helper, "mid_summer", 1);
        boolean may = OutOfSeasonGrowth.mayGrow(helper.getLevel(), helper.absolutePos(CROP), cropState(helper));
        tearDown();
        helper.assertTrue(!may, "the rule used by the mod hooks lets carrots grow in summer");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_4", timeoutTicks = 200)
    public static void inSeasonBoneMealGrows(GameTestHelper helper) {
        setUp(helper, "mid_spring", 1);
        boolean used = BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL, 4), helper.getLevel(), helper.absolutePos(CROP));
        int age = age(helper);
        tearDown();
        helper.assertTrue(used && age > 0, "carrots in season did not grow: used " + used + ", age " + age);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_5", timeoutTicks = 200)
    public static void greenhouseGlassLetsItGrow(GameTestHelper helper) {
        setUp(helper, "mid_summer", 1);
        helper.setBlock(CROP.above(3), Blocks.GLASS);
        boolean used = BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL, 4), helper.getLevel(), helper.absolutePos(CROP));
        int age = age(helper);
        tearDown();
        helper.assertTrue(used && age > 0, "carrots under glass did not grow: used " + used + ", age " + age);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_6", timeoutTicks = 200)
    public static void untaggedPlantIsNotTouched(GameTestHelper helper) {
        setUp(helper, "mid_summer", 1);
        helper.setBlock(CROP, Blocks.SHORT_GRASS);
        boolean used = BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL, 4), helper.getLevel(), helper.absolutePos(CROP));
        BlockState after = helper.getBlockState(CROP);
        tearDown();
        helper.assertTrue(used && after.is(Blocks.TALL_GRASS), "short grass (no season tag) did not grow: " + after);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_7", timeoutTicks = 200)
    public static void otherBehaviorsAreLeftToSereneSeasons(GameTestHelper helper) {
        setUp(helper, "mid_summer", 0);
        boolean used = BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL, 4), helper.getLevel(), helper.absolutePos(CROP));
        int age = age(helper);
        tearDown();
        helper.assertTrue(used && age > 0, "with behavior 0 the guard must stay out: used " + used + ", age " + age);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH + "_8", timeoutTicks = 200)
    public static void configSwitchTurnsItOff(GameTestHelper helper) {
        setUp(helper, "mid_summer", 1);
        FarmersExchangeConfig.setOutOfSeasonGrowthGuard(false);
        boolean used = BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL, 4), helper.getLevel(), helper.absolutePos(CROP));
        int age = age(helper);
        tearDown();
        helper.assertTrue(used && age > 0, "with the guard off carrots must grow: used " + used + ", age " + age);
        helper.succeed();
    }

    /** Season, Serene Seasons behavior, and young carrots on farmland under the open sky. */
    private static void setUp(GameTestHelper helper, String subSeason, int behavior) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), "season set " + subSeason);
        setBehavior(behavior);
        FarmersExchangeConfig.setOutOfSeasonGrowthGuard(true);
        helper.setBlock(CROP.below(), Blocks.FARMLAND);
        helper.setBlock(CROP, Blocks.CARROTS.defaultBlockState());
    }

    private static void tearDown() {
        setBehavior(0);
        FarmersExchangeConfig.setOutOfSeasonGrowthGuard(true);
    }

    private static BlockState cropState(GameTestHelper helper) {
        return helper.getBlockState(CROP);
    }

    private static int age(GameTestHelper helper) {
        BlockState state = helper.getBlockState(CROP);
        return state.getBlock() instanceof CropBlock crop ? crop.getAge(state) : -1;
    }

    /** Serene Seasons' out_of_season_crop_behavior for the running game (not written to the file). */
    private static void setBehavior(int behavior) {
        try {
            Class<?> config = Class.forName("sereneseasons.init.ModConfig");
            Object fertility = config.getField("fertility").get(null);
            fertility.getClass().getField("outOfSeasonCropBehavior").setInt(fertility, behavior);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot set Serene Seasons crop behavior", e);
        }
    }
}

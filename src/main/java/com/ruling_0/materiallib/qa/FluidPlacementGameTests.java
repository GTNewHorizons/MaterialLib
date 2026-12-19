package com.ruling_0.materiallib.qa;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.fluids.FluidContainerRegistry;

import com.gtnewhorizons.horizonqa.api.GameTestHelper;
import com.gtnewhorizons.horizonqa.api.TestPos;
import com.gtnewhorizons.horizonqa.api.annotation.GameTest;
import com.gtnewhorizons.horizonqa.api.annotation.GameTestHolder;
import com.ruling_0.materiallib.Config;
import com.ruling_0.materiallib.MaterialLib;
import com.ruling_0.materiallib.api.FluidBehavior;
import com.ruling_0.materiallib.api.StackResolver;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.ReflectionHelper;

/// In-world checks of placeable material fluids, run on the fluids registered by
/// [com.ruling_0.materiallib.examples.ExampleContent]. Every test is skipped unless `registerExamples` is on.
@GameTestHolder(MaterialLib.MODID)
public class FluidPlacementGameTests {

    private static final String BATCH = "materiallib.fluids";
    private static final int CELL_SIZE = 5;
    private static final float LOOK_DOWN = 90, LOOK_EAST = -90;
    private static final int FACING_NORTH = 2;

    /// Clears the test cell of liquids and dropped items when the test ends.
    private static void setUp(GameTestHelper helper) {
        helper.assumeTrue(Config.registerExamples, "registerExamples is off");
        helper.afterTest(() -> removeLeftovers(helper));
    }

    /// A survival fake player with an empty inventory.
    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer player = helper.spawnFakePlayer(name);
        player.inventory.clearInventory(null, -1);
        player.capabilities.isCreativeMode = false;
        return player;
    }

    private static void removeLeftovers(GameTestHelper helper) {
        for (EntityItem item : helper.getEntities(EntityItem.class, 0, 0, 0, CELL_SIZE, CELL_SIZE, CELL_SIZE)) {
            item.setDead();
        }
        for (int x = 0; x < CELL_SIZE; x++) {
            for (int y = 0; y < CELL_SIZE; y++) {
                for (int z = 0; z < CELL_SIZE; z++) {
                    TestPos pos = helper.absolute(x, y, z);
                    if (helper.getWorld().getBlock(pos.x(), pos.y(), pos.z()).getMaterial().isLiquid()) {
                        helper.destroyBlock(x, y, z);
                    }
                }
            }
        }
    }

    private static ItemStack stack(GameTestHelper helper, String material, String shape, int amount) {
        ItemStack stack = StackResolver.getStack(material, shape, amount);
        helper.assertNotNull(stack, material + ":" + shape + " does not resolve");
        return stack;
    }

    private static Block fluidBlock(ItemStack filled) {
        return FluidContainerRegistry.getFluidForFilledItem(filled).getFluid().getBlock();
    }

    /// Right-clicks `held` with the player's eye at the test-local position (`x`, `y`, `z`), looking along `yaw` and
    /// `pitch`. Returns the stack left in hand.
    private static ItemStack use(GameTestHelper helper, FakePlayer player, ItemStack held, double x, double y, double z,
                                 float yaw, float pitch) {
        player.setLocationAndAngles(helper.getOriginX() + x, helper.getOriginY() + y - player.getEyeHeight(),
            helper.getOriginZ() + z, yaw, pitch);
        player.inventory.mainInventory[player.inventory.currentItem] = held;
        return held.getItem().onItemRightClick(held, helper.getWorld(), player);
    }

    /// Right-clicks `held` looking down at the floor block at test-local (`x`, 0, `z`), so a placed fluid lands at
    /// (`x`, 1, `z`).
    private static ItemStack placeOnFloor(GameTestHelper helper, FakePlayer player, ItemStack held, int x, int z) {
        return use(helper, player, held, x + 0.5, 3.5, z + 0.5, 0, LOOK_DOWN);
    }

    /// Posts a vanilla bucket's [FillBucketEvent] at the test-local position, carrying `earlier` as the result an
    /// earlier handler set.
    private static FillBucketEvent fillVanillaBucket(GameTestHelper helper, FakePlayer player, int x, int y, int z,
                                                     Event.Result earlier) {
        int ax = helper.getOriginX() + x, ay = helper.getOriginY() + y, az = helper.getOriginZ() + z;
        MovingObjectPosition target = new MovingObjectPosition(ax, ay, az, 1,
            Vec3.createVectorHelper(ax + 0.5, ay + 1, az + 0.5));
        FillBucketEvent event = new FillBucketEvent(player, new ItemStack(Items.bucket), helper.getWorld(), target);
        event.setResult(earlier);
        MinecraftForge.EVENT_BUS.post(event);
        return event;
    }

    @GameTest(batch = BATCH)
    public static void aBucketPlacesASourceAndReturnsTheEmptyBucket(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-place");
        Block iron = fluidBlock(stack(helper, "TestIron", "testBucket", 1));
        helper.setBlock(1, 0, 1, Blocks.stone);
        ItemStack left = placeOnFloor(helper, player, stack(helper, "TestIron", "testBucket", 1), 1, 1);
        helper.assertBlockPresent(iron, 0, 1, 1, 1);
        helper.assertItemEqual(new ItemStack(Items.bucket), left, "hand after placing");

        helper.setBlock(1, 0, 3, Blocks.stone);
        left = placeOnFloor(helper, player, stack(helper, "TestIron", "testBucket", 3), 1, 3);
        helper.assertItemEqual(stack(helper, "TestIron", "testBucket", 2), left, "hand after placing from a stack");
        helper.assertTrue(player.inventory.hasItem(Items.bucket), "the emptied bucket is not in the inventory");

        player.capabilities.isCreativeMode = true;
        helper.setBlock(3, 0, 1, Blocks.stone);
        left = placeOnFloor(helper, player, stack(helper, "TestIron", "testBucket", 1), 3, 1);
        helper.assertBlockPresent(iron, 0, 3, 1, 1);
        helper.assertItemEqual(stack(helper, "TestIron", "testBucket", 1), left, "creative hand after placing");
        helper.succeed();
    }

    @GameTest(batch = BATCH)
    public static void aVanillaBucketPicksUpOnlyASource(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-pickup");
        Block iron = fluidBlock(stack(helper, "TestIron", "testBucket", 1));
        helper.setBlock(1, 1, 1, iron, 1);
        FillBucketEvent flowing = fillVanillaBucket(helper, player, 1, 1, 1, Event.Result.DEFAULT);
        helper.assertEquals(Event.Result.DEFAULT, flowing.getResult(), "bucket event at a flowing block");

        helper.setBlock(3, 1, 1, iron, 0);
        FillBucketEvent source = fillVanillaBucket(helper, player, 3, 1, 1, Event.Result.DEFAULT);
        helper.assertEquals(Event.Result.ALLOW, source.getResult(), "bucket event at a source block");
        helper.assertItemEqual(stack(helper, "TestIron", "testBucket", 1), source.result, "filled bucket");
        helper.assertBlockPresent(Blocks.air, 3, 1, 1);
        helper.succeed();
    }

    /// The block of `material`'s `shape` fluid, checked to have `behavior`.
    private static Block fluidBlock(GameTestHelper helper, String material, String shape, FluidBehavior behavior) {
        Block block = fluidBlock(stack(helper, material, shape, 1));
        helper.assertSame(behavior, FluidBehavior.of(block), material + ":" + shape + " behavior");
        return block;
    }

    /// The block of TestGold's testGas: water, with no vanilla bucket form.
    private static Block waterGas(GameTestHelper helper) {
        return fluidBlock(helper, "TestGold", "testCanister", FluidBehavior.WATER);
    }

    /// Ticks the placed fluid at the test-local position. Hodgepodge skips a Forge fluid's tick unless every chunk
    /// within 6 blocks is loaded, so those chunks load first.
    private static void tickFluid(GameTestHelper helper, int x, int y, int z) {
        TestPos pos = helper.absolute(x, y, z);
        WorldServer world = helper.getWorld();
        for (int dx = -6; dx <= 6; dx += 12) {
            for (int dz = -6; dz <= 6; dz += 12) {
                world.theChunkProviderServer.loadChunk((pos.x() + dx) >> 4, (pos.z() + dz) >> 4);
            }
        }
        world.getBlock(pos.x(), pos.y(), pos.z()).updateTick(world, pos.x(), pos.y(), pos.z(), world.rand);
    }

    /// Spawns `entity` at the test-local position, removed when the test ends.
    private static <T extends Entity> T spawn(GameTestHelper helper, T entity, double x, double y, double z) {
        T spawned = helper.spawnEntity(entity, x, y, z);
        helper.afterTest(spawned::setDead);
        return spawned;
    }

    /// A glass bottle used on a liquid source stays empty, while a pig in it swims and loses air without getting wet.
    @GameTest(batch = BATCH)
    public static void aLiquidSourceIsNotWaterButEntitiesSwimInIt(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-bottle");
        Block liquid = fluidBlock(helper, "TestIron", "testBucket", FluidBehavior.LIQUID);
        helper.setBlock(1, 1, 1, liquid, 0);
        ItemStack left = use(helper, player, new ItemStack(Items.glass_bottle), 1.5, 3.5, 1.5, 0, LOOK_DOWN);
        helper.assertItemEqual(new ItemStack(Items.glass_bottle), left, "bottle after use on a liquid source");
        EntityPig pig = spawn(helper, new EntityPig(helper.getWorld()), 1.5, 1, 1.5);
        int air = pig.getAir();
        pig.onEntityUpdate();
        helper.assertTrue(pig.isInWater(), "a pig in a liquid source is not swimming");
        helper.assertFalse(pig.isWet(), "a pig in a liquid source is wet");
        helper.assertTrue(pig.getAir() < air, "a pig under a liquid source loses no air");
        helper.succeed();
    }

    /// TestGold's testGas is water: bottles fill from it, and farmland beside it is hydrated where it dried out
    /// without it.
    @GameTest(batch = BATCH)
    public static void aWaterSourceFillsBottlesAndHydratesFarmland(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-water");
        helper.setBlock(1, 1, 1, waterGas(helper), 0);
        ItemStack left = use(helper, player, new ItemStack(Items.glass_bottle), 1.5, 3.5, 1.5, 0, LOOK_DOWN);
        helper.assertItemEqual(new ItemStack(Items.potionitem), left, "bottle after use on a water source");

        World world = helper.getWorld();
        world.getWorldInfo().setRaining(false);
        helper.setBlock(1, 1, 1, Blocks.air);
        helper.setBlock(2, 1, 1, Blocks.farmland, 7);
        TestPos farmland = helper.absolute(2, 1, 1);
        Blocks.farmland.updateTick(world, farmland.x(), farmland.y(), farmland.z(), world.rand);
        helper.assertEquals(6, world.getBlockMetadata(farmland.x(), farmland.y(), farmland.z()),
            "farmland moisture with no water near");
        helper.setBlock(1, 1, 1, waterGas(helper), 0);
        Blocks.farmland.updateTick(world, farmland.x(), farmland.y(), farmland.z(), world.rand);
        helper.assertEquals(7, world.getBlockMetadata(farmland.x(), farmland.y(), farmland.z()), "farmland moisture");
        helper.succeed();
    }

    /// A pig falling far into a one-deep liquid pool lands unhurt, as in vanilla water: the pool takes the fall in the
    /// tick the pig enters it.
    @GameTest(batch = BATCH)
    public static void aShallowLiquidPoolBreaksAFall(GameTestHelper helper) {
        setUp(helper);
        helper.setBlock(1, 0, 1, Blocks.stone);
        helper.setBlock(1, 1, 1, fluidBlock(helper, "TestIron", "testBucket", FluidBehavior.LIQUID), 0);
        EntityPig pig = spawn(helper, new EntityPig(helper.getWorld()), 1.5, 2.05, 1.5);
        pig.fallDistance = 20;
        pig.moveEntity(0, -1.2, 0);
        helper.assertTrue(pig.onGround, "the pig did not land on the pool floor");
        helper.assertEquals(pig.getMaxHealth(), pig.getHealth(), "health of a pig landing in a liquid pool");
        helper.succeed();
    }

    /// A liquid takes as much light as vanilla water, while a molten fluid and a gas take none, as vanilla lava.
    @GameTest(batch = BATCH)
    public static void aLiquidDimsLightButMoltenAndGasDoNot(GameTestHelper helper) {
        setUp(helper);
        helper.setBlock(1, 1, 1, fluidBlock(helper, "TestIron", "testBucket", FluidBehavior.LIQUID), 0);
        helper.setBlock(2, 1, 1, fluidBlock(helper, "TestGold", "testBucket", FluidBehavior.MOLTEN), 0);
        helper.setBlock(3, 1, 1, fluidBlock(helper, "TestIron", "testCanister", FluidBehavior.GAS), 0);
        World world = helper.getWorld();
        TestPos liquid = helper.absolute(1, 1, 1), molten = helper.absolute(2, 1, 1), gas = helper.absolute(3, 1, 1);
        helper.assertEquals(Blocks.water.getLightOpacity(), world.getBlockLightOpacity(liquid.x(), liquid.y(),
            liquid.z()), "light opacity of a liquid");
        helper.assertEquals(0, world.getBlockLightOpacity(molten.x(), molten.y(), molten.z()),
            "light opacity of a molten fluid");
        helper.assertEquals(0, world.getBlockLightOpacity(gas.x(), gas.y(), gas.z()), "light opacity of a gas");
        helper.succeed();
    }

    /// TestGold's test fluid is molten: a pig in it catches fire and keeps its air, and mobs path around it as lava.
    @GameTest(batch = BATCH)
    public static void aMoltenSourceBurnsAndDoesNotDrown(GameTestHelper helper) {
        setUp(helper);
        helper.setBlock(1, 1, 1, fluidBlock(helper, "TestGold", "testBucket", FluidBehavior.MOLTEN), 0);
        EntityPig pig = spawn(helper, new EntityPig(helper.getWorld()), 1.5, 1, 1.5);
        int air = pig.getAir();
        pig.onEntityUpdate();
        helper.assertTrue(pig.isBurning(), "a pig in a molten source is not burning");
        helper.assertEquals(air, pig.getAir(), "air of a pig under a molten source");
        TestPos molten = helper.absolute(1, 1, 1);
        EntityPig walker = spawn(helper, new EntityPig(helper.getWorld()), 3.5, 1, 3.5);
        helper.assertEquals(-2,
            PathFinder.func_82565_a(walker, molten.x(), molten.y(), molten.z(), new PathPoint(1, 1, 1),
                false, false, true),
            "path cost of a molten block");
        helper.succeed();
    }

    /// A mob following a path takes a stone floor as safe to stand on, and a molten floor as unsafe, as lava.
    @GameTest(batch = BATCH)
    public static void aMobWillNotStandOnAMoltenFloor(GameTestHelper helper) throws Exception {
        setUp(helper);
        helper.setBlock(1, 1, 1, Blocks.stone);
        helper.setBlock(3, 1, 1, fluidBlock(helper, "TestGold", "testBucket", FluidBehavior.MOLTEN), 0);
        EntityPig pig = spawn(helper, new EntityPig(helper.getWorld()), 2.5, 2, 1.5);
        Method safe = ReflectionHelper.findMethod(PathNavigate.class, pig.getNavigator(),
            new String[] { "isSafeToStandAt", "func_75483_a" }, int.class, int.class, int.class, int.class, int.class,
            int.class, Vec3.class, double.class, double.class);
        TestPos stone = helper.absolute(1, 2, 1), molten = helper.absolute(3, 2, 1);
        helper.assertTrue((Boolean) safe.invoke(pig.getNavigator(), stone.x(), stone.y(), stone.z(), 1, 1, 1,
            Vec3.createVectorHelper(stone.x() + 0.5, stone.y(), stone.z() + 0.5), 1.0, 0.0),
            "a stone floor is not safe to stand on");
        helper.assertFalse((Boolean) safe.invoke(pig.getNavigator(), molten.x(), molten.y(), molten.z(), 1, 1, 1,
            Vec3.createVectorHelper(molten.x() + 0.5, molten.y(), molten.z() + 0.5), 1.0, 0.0),
            "a molten floor is safe to stand on");
        helper.succeed();
    }

    /// A vanilla boat in a water source is lifted, and one in a liquid source is not. The boats are updated without
    /// joining the world, since Et Futurum replaces vanilla boats that join it.
    @GameTest(batch = BATCH)
    public static void aBoatFloatsOnlyWhereTheBehaviorSupportsBoating(GameTestHelper helper) {
        setUp(helper);
        helper.setBlock(1, 1, 1, waterGas(helper), 0);
        helper.setBlock(3, 1, 3, fluidBlock(helper, "TestIron", "testBucket", FluidBehavior.LIQUID), 0);
        EntityBoat floating = boat(helper, 1.5, 1.3, 1.5);
        floating.onUpdate();
        helper.assertTrue(floating.motionY > 0, "a boat in a water source is not lifted");
        EntityBoat sunk = boat(helper, 3.5, 1.3, 3.5);
        sunk.onUpdate();
        helper.assertTrue(sunk.motionY <= 0, "a boat in a liquid source is lifted");
        helper.succeed();
    }

    private static EntityBoat boat(GameTestHelper helper, double x, double y, double z) {
        return new EntityBoat(helper.getWorld(), helper.getOriginX() + x, helper.getOriginY() + y,
            helper.getOriginZ() + z);
    }

    /// Et Futurum's boat counts itself in water on a water source, and not on a liquid source.
    @GameTest(batch = BATCH)
    public static void anEtFuturumBoatFloatsOnlyWhereTheBehaviorSupportsBoating(GameTestHelper helper) throws Exception {
        setUp(helper);
        helper.assumeTrue(Loader.isModLoaded("etfuturum"), "Et Futurum is absent");
        helper.setBlock(1, 1, 1, waterGas(helper), 0);
        helper.setBlock(3, 1, 3, fluidBlock(helper, "TestIron", "testBucket", FluidBehavior.LIQUID), 0);
        Class<?> type = Class.forName("ganymedes01.etfuturum.entities.EntityNewBoat");
        Method inWater = type.getDeclaredMethod("checkInWater");
        inWater.setAccessible(true);
        Constructor<?> create = type.getConstructor(World.class, double.class, double.class, double.class);
        World world = helper.getWorld();
        Object floating = create.newInstance(world, helper.getOriginX() + 1.5, helper.getOriginY() + 1.3,
            helper.getOriginZ() + 1.5);
        helper.assertTrue((Boolean) inWater.invoke(floating), "an Et Futurum boat on a water source is not in water");
        Object sunk = create.newInstance(world, helper.getOriginX() + 3.5, helper.getOriginY() + 1.3,
            helper.getOriginZ() + 3.5);
        helper.assertFalse((Boolean) inWater.invoke(sunk), "an Et Futurum boat on a liquid source is in water");
        helper.succeed();
    }

    /// Vanilla liquids and placed fluids flow into each other by Forge's density rule, with vanilla water at 1000 and
    /// lava at 3000. Walled-in water leaves the denser test fluid alone, which flows into the water but not into lava.
    /// The rising gas stops at water, which flows down into it.
    @GameTest(batch = BATCH)
    public static void placedFluidsAndVanillaLiquidsFlowByDensity(GameTestHelper helper) {
        setUp(helper);
        Block liquid = fluidBlock(helper, "TestIron", "testBucket", FluidBehavior.LIQUID);
        helper.setBlock(1, 0, 2, Blocks.stone);
        helper.setBlock(2, 0, 2, Blocks.stone);
        helper.setBlock(3, 1, 2, Blocks.stone);
        helper.setBlock(2, 1, 1, Blocks.stone);
        helper.setBlock(2, 1, 3, Blocks.stone);
        helper.setBlock(1, 1, 2, liquid, 0);
        helper.setBlock(2, 1, 2, Blocks.flowing_water, 0);
        World world = helper.getWorld();
        TestPos water = helper.absolute(2, 1, 2);
        Blocks.flowing_water.updateTick(world, water.x(), water.y(), water.z(), world.rand);
        helper.assertBlockPresent(liquid, 0, 1, 1, 2);

        helper.setBlock(1, 1, 1, Blocks.stone);
        helper.setBlock(1, 1, 3, Blocks.stone);
        helper.setBlock(0, 1, 2, Blocks.lava, 0);
        tickFluid(helper, 1, 1, 2);
        helper.assertBlockPresent(liquid, 2, 1, 2);
        assertSource(helper, Material.lava, 0, 1, 2);

        Block gas = fluidBlock(helper, "TestIron", "testCanister", FluidBehavior.GAS);
        helper.setBlock(1, 1, 4, gas, 0);
        helper.setBlock(1, 2, 4, Blocks.flowing_water, 0);
        TestPos rising = helper.absolute(1, 1, 4);
        tickFluid(helper, 1, 1, 4);
        assertSource(helper, Material.water, 1, 2, 4);
        TestPos above = helper.absolute(1, 2, 4);
        Blocks.flowing_water.updateTick(world, above.x(), above.y(), above.z(), world.rand);
        helper.assertSame(Material.water, world.getBlock(rising.x(), rising.y(), rising.z()).getMaterial(),
            "material below water poured onto the gas");
        helper.succeed();
    }

    private static void assertSource(GameTestHelper helper, Material material, int x, int y, int z) {
        TestPos pos = helper.absolute(x, y, z);
        World world = helper.getWorld();
        helper.assertSame(material, world.getBlock(pos.x(), pos.y(), pos.z()).getMaterial(),
            "material at " + x + "," + y + "," + z);
        helper.assertEquals(0, world.getBlockMetadata(pos.x(), pos.y(), pos.z()),
            "metadata at " + x + "," + y + "," + z);
    }

    /// A molten fluid touching water hardens as lava does: a source into obsidian, and a flowing block into
    /// cobblestone. A placed water fluid hardens the vanilla lava it touches.
    @GameTest(batch = BATCH)
    public static void aMoltenFluidHardensAgainstWaterAsLavaDoes(GameTestHelper helper) {
        setUp(helper);
        Block molten = fluidBlock(helper, "TestGold", "testBucket", FluidBehavior.MOLTEN);
        helper.setBlock(1, 1, 1, molten, 0);
        helper.setBlock(2, 1, 1, Blocks.water, 0);
        helper.assertBlockPresent(Blocks.obsidian, 1, 1, 1);
        helper.setBlock(1, 1, 3, molten, 2);
        helper.setBlock(2, 1, 3, Blocks.water, 0);
        helper.assertBlockPresent(Blocks.cobblestone, 1, 1, 3);
        helper.setBlock(4, 1, 1, Blocks.lava, 0);
        helper.setBlock(4, 1, 2, waterGas(helper), 0);
        helper.assertBlockPresent(Blocks.obsidian, 4, 1, 1);
        helper.succeed();
    }

    @GameTest(batch = BATCH)
    public static void aVanillaBucketLeavesAWaterSourceAlone(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-vanilla");
        Block gold = waterGas(helper);
        helper.setBlock(1, 1, 1, gold, 0);
        ItemStack left = use(helper, player, new ItemStack(Items.bucket), 1.5, 3.5, 1.5, 0, LOOK_DOWN);
        helper.assertBlockPresent(gold, 0, 1, 1, 1);
        helper.assertItemEqual(new ItemStack(Items.bucket), left, "hand after using a bucket on the source");
        FillBucketEvent denied = fillVanillaBucket(helper, player, 1, 1, 1, Event.Result.DENY);
        helper.assertTrue(denied.isCanceled(), "a bucket event denied by an earlier handler was not canceled");
        helper.succeed();
    }

    /// Fires `held` once from a dispenser at test-local (1, 1, 2), facing (1, 1, 1). Returns the dispenser.
    private static TileEntityDispenser dispense(GameTestHelper helper, ItemStack held) {
        World world = helper.getWorld();
        TestPos pos = helper.absolute(1, 1, 2);
        helper.setBlock(1, 1, 2, Blocks.dispenser);
        world.setBlockMetadataWithNotify(pos.x(), pos.y(), pos.z(), FACING_NORTH, 2);
        TileEntityDispenser dispenser = (TileEntityDispenser) world.getTileEntity(pos.x(), pos.y(), pos.z());
        for (int slot = 0; slot < dispenser.getSizeInventory(); slot++) dispenser.setInventorySlotContents(slot, null);
        dispenser.setInventorySlotContents(0, held);
        Blocks.dispenser.updateTick(world, pos.x(), pos.y(), pos.z(), world.rand);
        return dispenser;
    }

    @GameTest(batch = BATCH)
    public static void aDispenserPlacesFromAStackAndKeepsTheEmpty(GameTestHelper helper) {
        setUp(helper);
        Block iron = fluidBlock(stack(helper, "TestIron", "testBucket", 1));
        TileEntityDispenser dispenser = dispense(helper, stack(helper, "TestIron", "testBucket", 2));
        helper.assertBlockPresent(iron, 0, 1, 1, 1);
        helper.assertItemEqual(stack(helper, "TestIron", "testBucket", 1), dispenser.getStackInSlot(0),
            "dispenser slot after placing from a stack");
        helper.assertItemEqual(new ItemStack(Items.bucket), dispenser.getStackInSlot(1), "emptied bucket");
        helper.succeed();
    }

    @GameTest(batch = BATCH)
    public static void aDispenserPicksUpIntoTheContainersAPlayerFills(GameTestHelper helper) {
        setUp(helper);
        helper.setBlock(1, 1, 1, fluidBlock(stack(helper, "TestIron", "testBucket", 1)), 0);
        TileEntityDispenser dispenser = dispense(helper, new ItemStack(Items.bucket));
        helper.assertBlockPresent(Blocks.air, 1, 1, 1);
        helper.assertItemEqual(stack(helper, "TestIron", "testBucket", 1), dispenser.getStackInSlot(0),
            "dispensed vanilla bucket");

        helper.setBlock(1, 1, 1, fluidBlock(stack(helper, "TestIron", "testCanister", 1)), 0);
        dispenser = dispense(helper, new ItemStack(GameRegistry.findItem(MaterialLib.MODID, "testCanisterEmpty")));
        helper.assertBlockPresent(Blocks.air, 1, 1, 1);
        helper.assertItemEqual(stack(helper, "TestIron", "testCanister", 1), dispenser.getStackInSlot(0),
            "dispensed empty canister");
        helper.succeed();
    }

    /// A dispenser never takes a placed water block for vanilla water: a bucket with no form of the fluid is dropped
    /// instead.
    @GameTest(batch = BATCH)
    public static void aDispenserDropsABucketAtAWaterSource(GameTestHelper helper) {
        setUp(helper);
        Block gold = waterGas(helper);
        helper.setBlock(1, 1, 1, gold, 0);
        TileEntityDispenser dispenser = dispense(helper, new ItemStack(Items.bucket));
        helper.assertBlockPresent(gold, 0, 1, 1, 1);
        helper.assertNull(dispenser.getStackInSlot(0), "dispenser slot after dispensing at the source");
        boolean dropped = false;
        for (EntityItem item : helper.getEntities(EntityItem.class, 0, 0, 0, CELL_SIZE, CELL_SIZE, CELL_SIZE)) {
            dropped |= item.getEntityItem().getItem() == Items.bucket;
        }
        helper.assertTrue(dropped, "the dispenser dropped no empty bucket");
        helper.succeed();
    }

    /// Cobweb is solid but has no collision box, so the aim reaches the floor and the placement targets the cobweb's
    /// space.
    @GameTest(batch = BATCH)
    public static void placementReplacesGrassButNotCobweb(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-replace");
        Block iron = fluidBlock(stack(helper, "TestIron", "testBucket", 1));
        helper.setBlock(1, 0, 1, Blocks.grass);
        helper.setBlock(1, 1, 1, Blocks.tallgrass, 1);
        placeOnFloor(helper, player, stack(helper, "TestIron", "testBucket", 1), 1, 1);
        helper.assertBlockPresent(iron, 0, 1, 1, 1);

        helper.setBlock(3, 0, 1, Blocks.stone);
        helper.setBlock(3, 1, 1, Blocks.web);
        ItemStack left = placeOnFloor(helper, player, stack(helper, "TestIron", "testBucket", 1), 3, 1);
        helper.assertBlockPresent(Blocks.web, 3, 1, 1);
        helper.assertItemEqual(stack(helper, "TestIron", "testBucket", 1), left, "hand after a refused placement");
        helper.succeed();
    }

    /// The canister places sideways against a stone block, so the gas has air both above and below it.
    @GameTest(batch = BATCH)
    public static void testGasRisesAndTheCanisterPicksItBackUp(GameTestHelper helper) {
        setUp(helper);
        FakePlayer player = player(helper, "qa-fluids-gas");
        Block gas = fluidBlock(stack(helper, "TestIron", "testCanister", 1));
        helper.setBlock(3, 2, 1, Blocks.stone);
        ItemStack left = use(helper, player, stack(helper, "TestIron", "testCanister", 1), 0.5, 2.5, 1.5, LOOK_EAST, 0);
        helper.assertBlockPresent(gas, 0, 2, 2, 1);
        helper.assertItemEqual(new ItemStack(GameRegistry.findItem(MaterialLib.MODID, "testCanisterEmpty")), left,
            "hand after placing holds the canister's own empty, not a bucket");

        tickFluid(helper, 2, 2, 1);
        helper.assertBlockPresent(gas, 2, 3, 1);
        helper.assertBlockPresent(Blocks.air, 2, 1, 1);

        ItemStack filled = use(helper, player, left, 0.5, 2.5, 1.5, LOOK_EAST, 0);
        helper.assertItemEqual(stack(helper, "TestIron", "testCanister", 1), filled, "canister after pickup");
        helper.assertBlockPresent(Blocks.air, 2, 2, 1);
        helper.succeed();
    }

    /// TestGold's testGas gilds an iron block beneath it from a tick callback.
    @GameTest(batch = BATCH)
    public static void aTickCallbackThatActsLeavesTheFluidFlowing(GameTestHelper helper) {
        setUp(helper);
        Block gas = waterGas(helper);
        helper.setBlock(1, 1, 1, Blocks.iron_block);
        helper.setBlock(1, 2, 1, gas, 0);
        tickFluid(helper, 1, 2, 1);
        helper.assertBlockPresent(Blocks.gold_block, 1, 1, 1);
        helper.assertBlockPresent(gas, 1, 3, 1);
        helper.succeed();
    }

    /// Moves the pig with vanilla entity movement, which runs the contact callback as in play.
    @GameTest(batch = BATCH)
    public static void touchingTestGoldHurts(GameTestHelper helper) {
        setUp(helper);
        helper.setBlock(1, 1, 1, fluidBlock(stack(helper, "TestGold", "testBucket", 1)), 0);
        EntityPig pig = helper.spawnEntity(new EntityPig(helper.getWorld()), 1.5, 1, 1.5);
        helper.afterTest(pig::setDead);
        float health = pig.getHealth();
        pig.moveEntity(0, -0.01, 0);
        helper.assertTrue(pig.getHealth() < health, "a pig moving in TestGold's fluid took no damage");
        helper.succeed();
    }

    @GameTest(batch = BATCH)
    public static void placeableBlocksAreRegisteredUnderTheirFluidNames(GameTestHelper helper) {
        setUp(helper);
        helper.assertSame(fluidBlock(stack(helper, "TestIron", "testBucket", 1)),
            Block.blockRegistry.getObject("materiallib:fluid.test.testiron"),
            "block registered as materiallib:fluid.test.testiron");
        helper.assertFalse(Block.blockRegistry.containsKey("materiallib:fluid.test.testpalette"),
            "non-placeable TestPalette has a registered fluid block");
        helper.succeed();
    }
}

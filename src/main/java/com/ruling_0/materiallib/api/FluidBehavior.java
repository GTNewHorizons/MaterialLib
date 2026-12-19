package com.ruling_0.materiallib.api;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import net.minecraftforge.fluids.Fluid;

import com.ruling_0.materiallib.EntityFluidState;
import com.ruling_0.materiallib.FluidTally;

/// How a placed material fluid acts on entities, on the world around it, and on the player's view.
///
/// Each [ShapeFluidBlock] has one behavior, chosen per material by the fluid shape's
/// [StandardProperties#FLUID_BEHAVIOR]. Vanilla treats a placed fluid as water or lava only where its behavior says so.
/// To check whether a block counts as water, a mod calls `FluidBehavior.of(world, x, y, z)` and [#isWater], which also
/// answer for vanilla's own liquids.
///
/// Built with [#builder], which sets the value each getter returns. A subclass overrides a getter to vary a property
/// per entity or position. Density, viscosity, temperature, luminosity, gaseous, and rarity stay on the Forge [Fluid].
public class FluidBehavior {

    private static final String UNDERWATER_OVERLAY = "textures/misc/underwater.png";

    /// Vanilla water: entities swim, drown, and are put out, and the world treats it as water.
    public static final FluidBehavior WATER = builder("water").water().hydrates().extinguishes().fallDistanceModifier(0)
        .supportsBoating().convertsToSource().vaporizedInNether().sound(Sound.VAPORIZE, "random.fizz")
        .fog(0x050533, 0.1F).overlay(UNDERWATER_OVERLAY).build();

    /// Vanilla lava: entities swim slowly and burn.
    public static final FluidBehavior LAVA = builder("lava").pushes(false).drag(0.5).drowns(false).burns()
        .pathType(PathType.LAVA).swimSounds(false).fog(0x991900, 2.0F).lightOpacity(0)
        .reactsWith(FluidBehavior::isWater, Blocks.obsidian, Blocks.cobblestone).build();

    /// Moves entities like water, but does not count as water; see [#isWater].
    public static final FluidBehavior LIQUID = builder("liquid").fallDistanceModifier(0).fogDensity(0.1F)
        .overlay(UNDERWATER_OVERLAY).build();

    /// Moves entities like lava and burns them.
    public static final FluidBehavior MOLTEN = builder("molten").pushes(false).drag(0.5).drowns(false).burns()
        .pathType(PathType.LAVA).swimSounds(false).fogDensity(2.0F).lightOpacity(0)
        .reactsWith(FluidBehavior::isWater, Blocks.obsidian, Blocks.cobblestone).build();

    /// Does not touch entities.
    public static final FluidBehavior GAS = builder("gas").swims(false).pushes(false).drowns(false)
        .fallDistanceModifier(1).pathType(PathType.OPEN).swimSounds(false).lightOpacity(0).build();

    /// How mob pathfinding treats a placed fluid.
    public enum PathType {
        /// As vanilla water.
        WATER,
        /// As vanilla lava: mobs do not stand on it.
        LAVA,
        /// As open space.
        OPEN
    }

    /// A sound a placed fluid plays outside entity movement.
    public enum Sound {
        BUCKET_FILL,
        BUCKET_EMPTY,
        VAPORIZE
    }

    private final String name;
    private final boolean water;
    private final boolean hydrates;
    private final boolean swims;
    private final boolean pushes;
    private final double motionScale;
    private final double drag;
    private final boolean drowns;
    private final boolean extinguishes;
    private final boolean burns;
    private final float fallDistanceModifier;
    private final boolean boating;
    private final PathType pathType;
    private final boolean convertsToSource;
    private final boolean vaporizedInNether;
    private final boolean swimSounds;
    private final Map<Sound, String> sounds;
    private final int fogColor;
    private final float fogDensity;
    private final String overlay;
    private final int lightOpacity;
    private final List<Reaction> reactions;

    protected FluidBehavior(Builder builder) {
        name = builder.name;
        water = builder.water;
        hydrates = builder.hydrates;
        swims = builder.swims;
        pushes = builder.pushes;
        motionScale = builder.motionScale;
        drag = builder.drag;
        drowns = builder.drowns;
        extinguishes = builder.extinguishes;
        burns = builder.burns;
        fallDistanceModifier = builder.fallDistanceModifier;
        boating = builder.boating;
        pathType = builder.pathType;
        convertsToSource = builder.convertsToSource;
        vaporizedInNether = builder.vaporizedInNether;
        swimSounds = builder.swimSounds;
        sounds = new EnumMap<>(builder.sounds);
        fogColor = builder.fogColor;
        fogDensity = builder.fogDensity;
        overlay = builder.overlay;
        lightOpacity = builder.lightOpacity;
        reactions = List.copyOf(builder.reactions);
    }

    /// Starts a behavior with the defaults listed on [Builder].
    public static Builder builder(String name) {
        return new Builder(name);
    }

    /// The behavior of `block`: a placed material fluid's own, [#WATER] for vanilla water, [#LAVA] for vanilla lava,
    /// and null for anything else.
    public static FluidBehavior of(Block block) {
        if (block instanceof ShapeFluidBlock fluid) return fluid.getBehavior();
        if (block == Blocks.water || block == Blocks.flowing_water) return WATER;
        if (block == Blocks.lava || block == Blocks.flowing_lava) return LAVA;
        return null;
    }

    /// As [#of(Block)], for the block at the given position.
    public static FluidBehavior of(IBlockAccess world, int x, int y, int z) {
        return of(world.getBlock(x, y, z));
    }

    /// The behavior of the placed material fluid around `entity`'s body as of its last water check. Null when no placed
    /// fluid touches the body, or when vanilla water also does. When several placed fluids touch the entity, the one
    /// filling the most of its body wins.
    public static FluidBehavior around(Entity entity) {
        FluidTally tally = ((EntityFluidState) entity).materiallib$tally();
        return tally == null ? null : tally.body();
    }

    /// The behavior of the placed material fluid at `entity`'s eyes, or null.
    public static FluidBehavior atEyes(Entity entity) {
        double eyeY = entity.posY + entity.getEyeHeight();
        int x = MathHelper.floor_double(entity.posX);
        int y = MathHelper.floor_double(eyeY);
        int z = MathHelper.floor_double(entity.posZ);
        if (!(entity.worldObj.getBlock(x, y, z) instanceof ShapeFluidBlock block)) return null;
        float filled = block.filledFraction(entity.worldObj.getBlockMetadata(x, y, z));
        boolean inside = filled >= 0 ? eyeY < y + filled : eyeY > y + 1 + filled;
        return inside ? block.getBehavior() : null;
    }

    public String getName() { return name; }

    /// Whether vanilla and other mods treat the fluid as water: glass bottles fill, lily pads sit on it, water plants
    /// grow by it, fishing works, and wet-sensitive mobs take damage.
    public boolean isWater() { return water; }

    /// Whether the fluid hydrates the farmland at the given position.
    public boolean canHydrate(World world, int x, int y, int z) {
        return hydrates;
    }

    /// Whether `entity` moves through the fluid as through vanilla liquid: drag, swimming up, AI swimming, and swim
    /// sounds.
    public boolean canSwim(Entity entity) {
        return swims;
    }

    public boolean canPushEntity(Entity entity) {
        return pushes;
    }

    /// The strength of the flow's push on `entity`.
    public double motionScale(Entity entity) {
        return motionScale;
    }

    /// The multiplier on `entity`'s motion per tick while it swims in the fluid.
    public double drag(EntityLivingBase entity) {
        return drag;
    }

    /// Moves `entity` swimming in the fluid in place of vanilla's movement step for the tick, and returns true. Returns
    /// false to leave the step to vanilla, as the default does.
    public boolean move(EntityLivingBase entity, float strafe, float forward) {
        return false;
    }

    /// Whether `entity` loses air with its eyes in the fluid.
    public boolean canDrown(EntityLivingBase entity) {
        return drowns;
    }

    public boolean canExtinguish(Entity entity) {
        return extinguishes;
    }

    /// Whether the fluid sets `entity` on fire as lava does, with lava's damage.
    public boolean burnsEntities(Entity entity) {
        return burns;
    }

    /// The multiplier on `entity`'s fall distance per tick in the fluid.
    public float getFallDistanceModifier(Entity entity) {
        return fallDistanceModifier;
    }

    /// Whether `boat` floats on the fluid. Covers vanilla boats and Et Futurum's.
    public boolean supportsBoating(Entity boat) {
        return boating;
    }

    public PathType getPathType(Entity entity) {
        return pathType;
    }

    /// Whether two adjacent sources make a source at the given position, as vanilla water does.
    public boolean canConvertToSource(World world, int x, int y, int z) {
        return convertsToSource;
    }

    /// Whether placing the fluid from a container at the given position only plays the vaporize effect.
    public boolean isVaporizedOnPlacement(World world, int x, int y, int z) {
        return vaporizedInNether && world.provider.isHellWorld;
    }

    /// Whether `entity` makes its own splash and swim sounds in the fluid.
    public boolean hasSwimSounds(Entity entity) {
        return swimSounds;
    }

    /// The sound played for `sound`, or null for none.
    public String getSound(Sound sound) {
        return sounds.get(sound);
    }

    /// The exponential fog density with `viewer`'s eyes in the fluid, or a negative value for no fog.
    public float getFogDensity(EntityLivingBase viewer) {
        return fogDensity;
    }

    /// The RGB fog color with the eyes in `fluid`.
    public int getFogColor(Fluid fluid) {
        return fogColor >= 0 ? fogColor : fluid.getColor() & 0xFFFFFF;
    }

    /// The texture drawn over the screen with the eyes in the fluid, or null for none.
    public String getOverlayTexture() { return overlay; }

    /// The light levels lost by light passing through the fluid's block. Read once, when the block is created.
    public int getLightOpacity() { return lightOpacity; }

    /// The block the fluid turns into where it touches a fluid of behavior `other`: as a source block when `source` is
    /// true, and as a flowing block otherwise. Null when it does not react.
    ///
    /// A placed fluid applies the reactions of its own behavior and of each fluid touching it, so vanilla lava touching
    /// a placed water fluid hardens as it does against vanilla water.
    public Block getReaction(FluidBehavior other, boolean source) {
        for (Reaction reaction : reactions) {
            if (reaction.other().test(other)) return source ? reaction.source() : reaction.flowing();
        }
        return null;
    }

    @Override
    public String toString() {
        return "FluidBehavior[" + name + "]";
    }

    private record Reaction(Predicate<FluidBehavior> other, Block source, Block flowing) {}

    /// Builds a [FluidBehavior]. The defaults describe a plain liquid that does not count as water. Entities swim in
    /// it, are pushed by its flow, and drown in it, and it dims light as water does.
    public static class Builder {

        private final String name;
        private boolean water;
        private boolean hydrates;
        private boolean swims = true;
        private boolean pushes = true;
        private double motionScale = 0.014;
        private double drag = 0.8;
        private boolean drowns = true;
        private boolean extinguishes;
        private boolean burns;
        private float fallDistanceModifier = 0.5F;
        private boolean boating;
        private PathType pathType = PathType.WATER;
        private boolean convertsToSource;
        private boolean vaporizedInNether;
        private boolean swimSounds = true;
        private final Map<Sound, String> sounds = new EnumMap<>(Sound.class);
        private int fogColor = -1;
        private float fogDensity = -1;
        private String overlay;
        private int lightOpacity = 3;
        private final List<Reaction> reactions = new ArrayList<>();

        protected Builder(String name) {
            this.name = Objects.requireNonNull(name, "name must not be null");
        }

        /// See [FluidBehavior#isWater].
        public Builder water() {
            water = true;
            return this;
        }

        public Builder hydrates() {
            hydrates = true;
            return this;
        }

        public Builder swims(boolean swims) {
            this.swims = swims;
            return this;
        }

        public Builder pushes(boolean pushes) {
            this.pushes = pushes;
            return this;
        }

        public Builder motionScale(double motionScale) {
            this.motionScale = motionScale;
            return this;
        }

        public Builder drag(double drag) {
            this.drag = drag;
            return this;
        }

        public Builder drowns(boolean drowns) {
            this.drowns = drowns;
            return this;
        }

        public Builder extinguishes() {
            extinguishes = true;
            return this;
        }

        public Builder burns() {
            burns = true;
            return this;
        }

        public Builder fallDistanceModifier(float modifier) {
            fallDistanceModifier = modifier;
            return this;
        }

        public Builder supportsBoating() {
            boating = true;
            return this;
        }

        public Builder pathType(PathType pathType) {
            this.pathType = Objects.requireNonNull(pathType, "pathType must not be null");
            return this;
        }

        public Builder convertsToSource() {
            convertsToSource = true;
            return this;
        }

        /// Makes placing the fluid in the Nether only play the vaporize effect.
        public Builder vaporizedInNether() {
            vaporizedInNether = true;
            return this;
        }

        public Builder swimSounds(boolean swimSounds) {
            this.swimSounds = swimSounds;
            return this;
        }

        public Builder sound(Sound sound, String name) {
            sounds.put(Objects.requireNonNull(sound, "sound must not be null"), name);
            return this;
        }

        /// Sets the fog with the eyes in the fluid: an RGB color and an exponential density.
        public Builder fog(int color, float density) {
            fogColor = color & 0xFFFFFF;
            fogDensity = density;
            return this;
        }

        /// Sets an exponential fog density with the eyes in the fluid, colored like the fluid.
        public Builder fogDensity(float density) {
            fogDensity = density;
            return this;
        }

        /// Sets the texture drawn over the screen with the eyes in the fluid, such as
        /// `textures/misc/underwater.png`.
        public Builder overlay(String texture) {
            overlay = texture;
            return this;
        }

        /// Sets the light levels lost by light passing through the fluid. Vanilla water takes 3, and lava 0.
        public Builder lightOpacity(int opacity) {
            lightOpacity = opacity;
            return this;
        }

        /// Makes the fluid turn into `source` as a source block, and into `flowing` as a flowing block, where it
        /// touches a fluid whose behavior passes `other`. A null block leaves that form unchanged. The first reaction
        /// added that matches applies.
        public Builder reactsWith(Predicate<FluidBehavior> other, Block source, Block flowing) {
            reactions.add(new Reaction(Objects.requireNonNull(other, "other must not be null"), source, flowing));
            return this;
        }

        public FluidBehavior build() {
            return new FluidBehavior(this);
        }
    }
}

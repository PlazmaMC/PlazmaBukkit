package org.plazmamc.plazma.configuration;

import io.papermc.paper.configuration.Configuration;
import io.papermc.paper.configuration.ConfigurationPart;
import io.papermc.paper.configuration.constraint.Constraints;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.plazmamc.plazma.configuration.type.annotations.DefaultKey;
import org.spongepowered.configurate.objectmapping.meta.PostProcess;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static org.plazmamc.plazma.configuration.PlazmaConfigurations.LOGGER;

@NullMarked
@SuppressWarnings({"CanBeFinal", "NotNullFieldNotInitialized", "FieldCanBeLocal", "FieldMayBeFinal", "InnerClassMayBeStatic", "RedundantSuppression"})
public class WorldConfiguration extends ConfigurationPart {
    static final int CURRENT_VERSION = 2; // (when you change the version, change the comment, so it conflicts on rebases): rewrite

    @Nullable
    static WorldConfiguration DEFAULTS_INSTANCE;

    private final transient Identifier worldKey;

    WorldConfiguration(final Identifier worldKey) {
        this.worldKey = worldKey;
    }

    public boolean isDefault() {
        return this.worldKey.equals(PlazmaConfigurations.WORLD_DEFAULTS_KEY);
    }

    @Contract(pure = true)
    public static WorldConfiguration getDefaults() {
        assert DEFAULTS_INSTANCE != null;
        return DEFAULTS_INSTANCE;
    }

    @Setting(Configuration.VERSION_FIELD)
    public int version = CURRENT_VERSION;

    public Miscellaneous misc;
    public class Miscellaneous extends ConfigurationPart {
        public boolean optimizeShapelessBukkitRecipes = true;
        public boolean optimizeLightningCheck = true;
    }

    public Item item;
    public class Item extends ConfigurationPart {
        public EndCrystal endCrystal;
        public class EndCrystal extends ConfigurationPart {
            public boolean allowEnderDragonRespawn = true;
        }
    }

    public Entity entity;
    public class Entity extends ConfigurationPart {
        public Phantom phantom;
        public class Phantom extends ConfigurationPart {
            public boolean loadChunksToSpawn = true;
        }
    }

    public Entities entities;
    public class Entities extends ConfigurationPart {
        public boolean skipPathfindingForUnloadedChunks = true;

        @ApiStatus.AvailableSince("2")
        public OptimizeSuffocation optimizeSuffocation;
        public class OptimizeSuffocation extends ConfigurationPart {
            public boolean enabled = true;
            public boolean evenForWither = false;
        }

        public SpawnerDeadlockTimer spawnerDeadlockTimer;
        public class SpawnerDeadlockTimer extends ConfigurationPart {
            public boolean enabled = true;
            @Constraints.Min(0)
            public int timeout = 24000;
        }

        public WakeUpDurationVariance wakeUpDurationVariance;
        public class WakeUpDurationVariance extends ConfigurationPart {
            @Constraints.Min(0)
            public double animal = 0.0;
            @Constraints.Min(0)
            public double monster = 0.0;
            @Constraints.Min(0)
            public double flying = 0.0;
            @Constraints.Min(0)
            public double villager = 0.0;
        }

        @Setting("ticking")
        Map<@DefaultKey @Nullable EntityType<?>, Ticking> tickingConfiguration =
            Util.make(new HashMap<>(), map -> map.put(null, new Ticking()));
        public transient WorldEntityConfiguration<Ticking> ticking;
        public class Ticking extends ConfigurationPart {
            public int sensing = 1;
        }

        @Setting("dab")
        Map<@DefaultKey @Nullable EntityType<?>, DynamicActivationOfTheBrains> dynamicActivationOfTheBrains =
            Util.make(new HashMap<>(), map -> map.put(null, new DynamicActivationOfTheBrains()));
        public transient WorldEntityConfiguration<DynamicActivationOfTheBrains> dab;
        public class DynamicActivationOfTheBrains extends ConfigurationPart {
            public boolean enabled = true;
            public boolean disableInWater = true;
            public byte startDistance = 12;
            public byte maxTickFrequency = 20;
            public byte distanceModifier = 8;

            public transient short startDistanceSquared;

            @PostProcess
            private void postProcess() {
                this.startDistanceSquared = (short) (this.startDistance * this.startDistance);
            }
        }

        @PostProcess
        private void postProcess() {
            this.ticking = new WorldEntityConfiguration<>(this.tickingConfiguration, WorldConfiguration.this.isDefault() ? null : getDefaults().entities.ticking);

            this.dynamicActivationOfTheBrains.keySet().forEach((type) -> {
                if (type != null && !Mob.class.isAssignableFrom(type.entityClass)) {
                    LOGGER.warn("Entity type {} is not a Mob, but has a DAB configuration. Ignoring.", type.entityClass.getSimpleName());
                }
            });
            this.dab = new WorldEntityConfiguration<>(this.dynamicActivationOfTheBrains, WorldConfiguration.this.isDefault() ? null : getDefaults().entities.dab);

            if (WorldConfiguration.this.isDefault()) {
                net.minecraft.world.entity.Mob.DEFAULT_ACTIVATED_PRIORITY = this.dab.get(null).maxTickFrequency;
            }
        }
    }
}

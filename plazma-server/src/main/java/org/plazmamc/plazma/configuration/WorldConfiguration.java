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

        @Setting("ticking")
        Map<@DefaultKey @Nullable EntityType<?>, Ticking> tickingConfiguration =
            Util.make(new HashMap<>(), map -> map.put(null, new Ticking()));
        public transient WorldEntityConfiguration<Ticking> ticking;
        public static final class Ticking extends ConfigurationPart {
            public int sensing = 1;
        }

        @Setting("dab")
        Map<@DefaultKey @Nullable EntityType<?>, DynamicActivationOfTheBrains> dynamicActivationOfTheBrains =
            Util.make(new HashMap<>(), map -> map.put(null, new DynamicActivationOfTheBrains()));
        public transient WorldEntityConfiguration<DynamicActivationOfTheBrains> dab;
        public static final class DynamicActivationOfTheBrains extends ConfigurationPart {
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

        @WorldPostProcess
        private void postProcess(final WorldConfiguration config) {
            this.ticking = new WorldEntityConfiguration<>(this.tickingConfiguration, config.isDefault() ? null : getDefaults().entities.ticking);

            this.dynamicActivationOfTheBrains.keySet().forEach((type) -> {
                if (type != null && !Mob.class.isAssignableFrom(type.entityClass)) {
                    LOGGER.warn("Entity type {} is not a Mob, but has a DAB configuration. Ignoring.", type.entityClass.getSimpleName());
                }
            });
            this.dab = new WorldEntityConfiguration<>(this.dynamicActivationOfTheBrains, config.isDefault() ? null : getDefaults().entities.dab);

            if (config.isDefault()) {
                net.minecraft.world.entity.Mob.DEFAULT_ACTIVATED_PRIORITY = this.dab.get(null).maxTickFrequency;
            }
        }
    }

    private static final Map<Method, Function<WorldConfiguration, ?>> POST_PROCESSES =
        collectAnnotated(WorldPostProcess.class);
    private static final Map<Method, Function<WorldConfiguration, ?>> POST_PROCESSES_DEFAULT_ONLY =
        collectAnnotated(WorldPostProcess.DefaultOnly.class);

    @PostProcess
    private void postProcess() {
        POST_PROCESSES.forEach((method, supplier) -> {
            try {
                method.invoke(supplier.apply(this), this);
            } catch (final ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
        if (this.isDefault()) POST_PROCESSES_DEFAULT_ONLY.forEach((method, supplier) -> {
            try {
                method.invoke(supplier.apply(this), this);
            } catch (final ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
    }

    // <editor-fold defaultstate="collapsed" desc="Context-aware post-processing">
    @Contract("_ -> new")
    private static Map<Method, Function<WorldConfiguration, ?>> collectAnnotated(
        final Class<? extends java.lang.annotation.Annotation> annotation
    ) {
        return collectAnnotated(new HashMap<>(), annotation, WorldConfiguration.class, config -> config);
    }

    @Contract("_, _, _, _ -> param1")
    private static Map<Method, Function<WorldConfiguration, ?>> collectAnnotated(
        final Map<Method, Function<WorldConfiguration, ?>> map,
        final Class<? extends java.lang.annotation.Annotation> annotation,
        final Class<?> part,
        final Function<WorldConfiguration, ?> supplier
    ) {
        for (final Field field : part.getDeclaredFields()) {
            // 136 == Modifier.STATIC | Modifier.TRANSIENT
            if ((field.getModifiers() & 136) == 0 && ConfigurationPart.class.isAssignableFrom(field.getType())) {
                collectAnnotated(map, annotation, field.getType(), config -> {
                    try {
                        return field.get(supplier.apply(config));
                    } catch (final IllegalAccessException e) {
                        throw new RuntimeException(e);
                    }
                });
            }
        }

        for (final Method method : part.getDeclaredMethods()) {
            if (method.isAnnotationPresent(annotation)) {
                map.put(method, supplier);
            }
        }
        return map;
    }
    // </editor-fold>
}

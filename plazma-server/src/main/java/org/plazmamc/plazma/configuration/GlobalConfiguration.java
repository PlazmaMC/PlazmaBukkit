package org.plazmamc.plazma.configuration;

import io.papermc.paper.configuration.Configuration;
import io.papermc.paper.configuration.ConfigurationPart;
import io.papermc.paper.configuration.constraint.Constraints;
import io.papermc.paper.configuration.type.time.Duration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.objectmapping.meta.PostProcess;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@NullMarked
@SuppressWarnings({"CanBeFinal", "NotNullFieldNotInitialized", "FieldCanBeLocal", "FieldMayBeFinal", "InnerClassMayBeStatic", "RedundantSuppression"})
public class GlobalConfiguration extends ConfigurationPart {
    static final int CURRENT_VERSION = 2; // (when you change the version, change the comment, so it conflicts on rebases): rewrite

    @Nullable
    private static GlobalConfiguration INSTANCE;

    @Contract(pure = true)
    public static GlobalConfiguration get() {
        assert INSTANCE != null;
        return INSTANCE;
    }

    static void set(final GlobalConfiguration instance) {
        INSTANCE = instance;
    }

    @Setting(Configuration.VERSION_FIELD)
    public int version = CURRENT_VERSION;

    public Miscellaneous misc;
    public class Miscellaneous extends ConfigurationPart {
        public boolean disableMetricsProfiler = true;
        public Duration specialDatesRefreshRate = Duration.of("1d"); // 1 day

        @PostProcess
        private void postProcess() {
            net.minecraft.util.SpecialDates.plazma$refreshConfiguration((int) this.specialDatesRefreshRate.ticks());
        }
    }

    public Books books;
    public class Books extends ConfigurationPart {
        public boolean permissionToEdit = false;
        public boolean invertPermissionCheck = false;
        public String permission = "plazma.books";
    }

    public Entities entities;
    public class Entities extends ConfigurationPart {
        public Projectile projectile;
        public class Projectile extends ConfigurationPart {
            public LimitChunkLoading limitChunkLoading;
            public class LimitChunkLoading extends ConfigurationPart {
                public boolean enabled = true;
                @Constraints.Min(0)
                public byte maxChunkLoadsPerTick = 10;
                @Constraints.Min(0)
                public byte maxChunkLoadsPerProjectile = 10;
            }
        }
    }

    public Player player;
    public class Player extends ConfigurationPart {
        public MovedToQuickly movedToQuickly;
        public class MovedToQuickly extends ConfigurationPart {
            public boolean skipSpectator = false;
            public boolean useBypassPermission = false;
            public String bypassPermission = "plazma.bypass-moved-to-quickly";
        }
    }

    public Structure structure;
    public class Structure extends ConfigurationPart {
        public NetherPortal netherPortal;
        public class NetherPortal extends ConfigurationPart {
            byte minWidth = 2;
            byte maxWidth = 21;
            byte minHeight = 3;
            byte maxHeight = 21;

            @PostProcess
            private void postProcess() {
                net.minecraft.world.level.portal.PortalShape.MIN_WIDTH = Math.max(this.minWidth, 1);
                net.minecraft.world.level.portal.PortalShape.MAX_WIDTH = Math.max(this.maxWidth, net.minecraft.world.level.portal.PortalShape.MIN_WIDTH);
                net.minecraft.world.level.portal.PortalShape.MIN_HEIGHT = Math.max(this.minHeight, 1);
                net.minecraft.world.level.portal.PortalShape.MAX_HEIGHT = Math.max(this.maxHeight, net.minecraft.world.level.portal.PortalShape.MIN_HEIGHT);
            }
        }
    }

    public Server server;
    public class Server extends ConfigurationPart {
        private static boolean initialized = false;

        public Async async;
        public class Async extends ConfigurationPart {
            public boolean mobSpawning = true;

            void postProcess() {
                net.minecraft.server.level.ServerChunkCache.asyncMobSpawning = this.mobSpawning;
            }
        }

        public WorldGeneration worldGeneration;
        public class WorldGeneration extends ConfigurationPart {
            public short lavaSeaLevel = -54;
            public Block lavaSeaBlock = Blocks.LAVA;
        }

        @PostProcess
        private void postProcess() {
            if (initialized) return;
            this.async.postProcess();
            initialized = true;
        }
    }
}

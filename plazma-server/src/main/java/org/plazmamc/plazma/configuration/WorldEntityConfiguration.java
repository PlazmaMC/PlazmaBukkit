package org.plazmamc.plazma.configuration;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.*;

@NullMarked
public final class WorldEntityConfiguration<T> {

    private final T defaultValue;
    private final @Nullable T[] values;

    @Contract(" -> new")
    @SuppressWarnings("unchecked")
    private static <T> T[] createArray() {
        return (T[]) new Object[BuiltInRegistries.ENTITY_TYPE.size()];
    }

    @Contract(pure = true)
    WorldEntityConfiguration(final Map<@Nullable EntityType<?>, T> map, final @Nullable WorldEntityConfiguration<T> worldDefaults) {
        final Set<@Nullable EntityType<?>> remains = new HashSet<>(map.keySet());
        this.defaultValue = worldDefaults == null ? map.get(null) : Objects.requireNonNullElseGet(map.get(null), () -> worldDefaults.defaultValue);
        remains.remove(null);

        final T[] values = createArray();
        if (worldDefaults != null) {
            System.arraycopy(worldDefaults.values, 0, values, 0, worldDefaults.values.length);
        }
        for (final EntityType<?> entityType : BuiltInRegistries.ENTITY_TYPE) {
            if (remains.remove(entityType)) {
                values[entityType.getId()] = map.get(entityType);
            }
        }
        this.values = values;
    }

    public T get(final @Nullable EntityType<?> entityType) {
        if (entityType == null) return this.defaultValue;
        final T value = this.values[entityType.getId()];
        return value != null ? value : this.defaultValue;
    }

    static {
        try {
            final Field entityClass = EntityType.class.getDeclaredField("entityClass");
            entityClass.setAccessible(true);

            for (final Field entityType : EntityTypes.class.getDeclaredFields()) {
                if (entityType.getType() == EntityType.class) {
                    final Object instance = entityType.get(null);
                    assert entityClass.get(instance) == null : "EntityType " + entityType.getName() + " already has an entityClass set";
                    entityClass.set(instance, ((ParameterizedType) entityType.getGenericType()).getActualTypeArguments()[0]);
                }
            }
        } catch (final ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

}

package org.plazmamc.plazma;

import io.papermc.paper.annotation.DoNotUse;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;
import org.plazmamc.plazma.configuration.GlobalConfiguration;

import static java.lang.Boolean.getBoolean;
import static java.lang.Integer.getInteger;

@NullMarked
public final class Options {

    public static final boolean ENABLE_SIMD = getBoolean("plazma.enableSIMD");
    public static final int MAX_STACK_SIZE = getInteger("plazma.maxStackSize", 99);

    @Contract(pure = true)
    public static GlobalConfiguration global() {
        return GlobalConfiguration.get();
    }

    @Contract(" -> fail")
    @Deprecated(forRemoval = true)
    @DoNotUse
    private Options() {
        throw new UnsupportedOperationException("This class cannot be instantiated");
    }

}

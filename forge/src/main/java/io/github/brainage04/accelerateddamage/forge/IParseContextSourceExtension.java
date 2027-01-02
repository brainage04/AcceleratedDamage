package io.github.brainage04.accelerateddamage.forge;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

public interface IParseContextSourceExtension {
    @Nullable
    CommandSourceStack accelerateddamage$commandSource();

    void accelerateddamage$setCommandSource(@Nullable CommandSourceStack source);

    @Nullable
    ServerPlayer accelerateddamage$player();

    void accelerateddamage$setPlayer(@Nullable ServerPlayer player);
}

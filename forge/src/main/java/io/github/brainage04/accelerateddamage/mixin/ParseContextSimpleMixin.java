package io.github.brainage04.accelerateddamage.mixin;

import io.github.brainage04.accelerateddamage.forge.IParseContextSourceExtension;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ParseContext.Simple.class)
public abstract class ParseContextSimpleMixin implements IParseContextSourceExtension {
    @Unique private @Nullable CommandSourceStack accelerateddamage$commandSource;
    @Unique private @Nullable ServerPlayer accelerateddamage$player;

    @Override
    public @Nullable CommandSourceStack accelerateddamage$commandSource() {
        return this.accelerateddamage$commandSource;
    }

    @Override
    public void accelerateddamage$setCommandSource(final @Nullable CommandSourceStack source) {
        this.accelerateddamage$commandSource = source;
    }

    @Override
    public @Nullable ServerPlayer accelerateddamage$player() {
        return this.accelerateddamage$player;
    }

    @Override
    public void accelerateddamage$setPlayer(final @Nullable ServerPlayer player) {
        this.accelerateddamage$player = player;
    }
}

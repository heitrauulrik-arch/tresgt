package de.obsidian.autortp.mixin;

import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Zugriff auf "Pause bei Fokusverlust" (F3+P). */
@Mixin(GameOptions.class)
public interface GameOptionsAccessor {
    @Accessor("pauseOnLostFocus")
    boolean autortp$getPauseOnLostFocus();

    @Accessor("pauseOnLostFocus")
    void autortp$setPauseOnLostFocus(boolean value);
}

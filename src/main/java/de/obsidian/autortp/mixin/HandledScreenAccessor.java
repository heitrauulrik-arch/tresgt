package de.obsidian.autortp.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Zugriff auf Menü-Position und den Slot unter dem Mauszeiger. */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x")
    int autortp$getX();

    @Accessor("y")
    int autortp$getY();

    @Accessor("focusedSlot")
    Slot autortp$getFocusedSlot();
}

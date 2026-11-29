package de.obsidian.autortp.mixin;

import de.obsidian.autortp.BaseAlarm;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fallback: Meldungen über der Hotbar. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "setOverlayMessage", at = @At("HEAD"))
    private void autortp$onOverlay(Text message, boolean tinted, CallbackInfo ci) {
        if (message != null) BaseAlarm.checkText(message.getString());
    }
}

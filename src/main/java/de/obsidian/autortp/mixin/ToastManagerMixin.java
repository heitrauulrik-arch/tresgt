package de.obsidian.autortp.mixin;

import de.obsidian.autortp.BaseAlarm;
import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fängt jede Meldung oben rechts (Toast) ab, auch eigene Toast-Klassen anderer Mods. */
@Mixin(ToastManager.class)
public class ToastManagerMixin {
    @Inject(method = "add", at = @At("HEAD"))
    private void autortp$onToast(Toast toast, CallbackInfo ci) {
        BaseAlarm.checkToast(toast);
    }
}

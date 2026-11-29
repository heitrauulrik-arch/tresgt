package de.obsidian.autortp.mixin;

import de.obsidian.autortp.BaseAlarm;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fallback: falls der Activity Inspector die Meldung zusätzlich in den Chat schreibt. */
@Mixin(ChatHud.class)
public class ChatHudMixin {
    @Inject(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"))
    private void autortp$onChat(Text message, CallbackInfo ci) {
        BaseAlarm.checkText(message.getString());
    }
}

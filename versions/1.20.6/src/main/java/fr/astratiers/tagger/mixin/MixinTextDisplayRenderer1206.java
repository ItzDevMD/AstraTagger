package fr.astratiers.tagger.mixin;

import fr.astratiers.tagger.TierTagger;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public class MixinTextDisplayRenderer1206 {
    @Inject(method = "getSubState", at = @At("RETURN"), cancellable = true)
    private void addTier(Display.TextDisplay entity,
                         CallbackInfoReturnable<Display.TextDisplay.TextRenderState> cir) {
        if (!TierTagger.getManager().getConfig().isEnabled()) return;
        if (!(entity.getVehicle() instanceof Player)) return;

        Player player = (Player) entity.getVehicle();
        Display.TextDisplay.TextRenderState state = cir.getReturnValue();
        Component modified = TierTagger.appendTier(player.getScoreboardName(), state.text());
        if (modified == state.text()) return;

        cir.setReturnValue(new Display.TextDisplay.TextRenderState(
                modified,
                state.lineWidth(),
                state.textOpacity(),
                state.backgroundColor(),
                state.flags()));
    }
}

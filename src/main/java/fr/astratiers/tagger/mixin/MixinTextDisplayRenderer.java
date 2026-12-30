package fr.astratiers.tagger.mixin;

import fr.astratiers.tagger.TierTagger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public class MixinTextDisplayRenderer {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Display$TextDisplay;Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;F)V",
            at = @At("RETURN"))
    private void astratiers$addTier(Display.TextDisplay entity, TextDisplayEntityRenderState renderState, float partialTick, CallbackInfo ci) {
        if (!TierTagger.getManager().getConfig().isEnabled() || !TierTagger.getManager().getConfig().isShowTextDisplays()) return;
        if (renderState.cachedInfo == null) return;
        if (!(entity.getVehicle() instanceof Player player)) return;

        List<Display.TextDisplay.CachedLine> lines = renderState.cachedInfo.lines();
        for (int i = 0; i < lines.size(); i++) {
            Display.TextDisplay.CachedLine line = lines.get(i);
            Component lineText = TierTagger.styledText(line.contents());
            String lineString = lineText.getString();
            if (lineString.isBlank() || !lineString.contains(player.getScoreboardName())) continue;

            Component modified = TierTagger.appendTier(player.getScoreboardName(), lineText);
            if (modified == lineText) return;

            FormattedCharSequence modifiedSeq = modified.getVisualOrderText();
            int newLineWidth = Minecraft.getInstance().font.width(modified);

            List<Display.TextDisplay.CachedLine> newLines = new ArrayList<>(lines);
            newLines.set(i, new Display.TextDisplay.CachedLine(modifiedSeq, newLineWidth));

            int newMaxWidth = newLines.stream()
                    .mapToInt(Display.TextDisplay.CachedLine::width)
                    .max().orElse(renderState.cachedInfo.width());

            renderState.cachedInfo = new Display.TextDisplay.CachedInfo(newLines, newMaxWidth);
            return;
        }
    }
}
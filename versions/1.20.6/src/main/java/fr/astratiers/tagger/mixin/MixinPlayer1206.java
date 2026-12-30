package fr.astratiers.tagger.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.config.TierTaggerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class MixinPlayer1206 {
    @ModifyReturnValue(method = "getDisplayName", at = @At("RETURN"))
    private Component astratiers$hologramTier(Component original) {
        TierTaggerConfig cfg = TierTagger.getManager().getConfig();
        if (!cfg.isEnabled() || !cfg.isShowNameplate()) return original;
        Player self = (Player) (Object) this;
        return TierTagger.appendTier(self.getScoreboardName(), original);
    }
}
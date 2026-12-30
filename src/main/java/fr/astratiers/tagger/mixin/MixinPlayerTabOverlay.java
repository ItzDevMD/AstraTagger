package fr.astratiers.tagger.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.config.TierTaggerConfig;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerTabOverlay.class)
public class MixinPlayerTabOverlay {
    @ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
    @Nullable
    public Component astratiers$tabTier(Component original, PlayerInfo entry) {
        TierTaggerConfig cfg = TierTagger.getManager().getConfig();
        if (!cfg.isEnabled() || !cfg.isPlayerList()) return original;

        String name = Compat.playerName(entry.getProfile());
        return TierTagger.appendTier(name, original);
    }
}
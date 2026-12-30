package fr.astratiers.tagger.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.config.TierTaggerConfig;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatType.Bound.class)
public class MixinChatTypeBound {
    @ModifyReturnValue(method = "name", at = @At("RETURN"), require = 0)
    private Component astratiers$chatTier(Component original) {
        TierTaggerConfig cfg = TierTagger.getManager().getConfig();
        if (!cfg.isEnabled() || !cfg.isShowChat()) return original;
        return TierTagger.appendTier(original.getString(), original);
    }
}
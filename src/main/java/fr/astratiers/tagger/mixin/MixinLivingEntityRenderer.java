package fr.astratiers.tagger.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.config.TierTaggerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {
    @ModifyReturnValue(method = "shouldShowName", at = @At("RETURN"), require = 0)
    private boolean astratiers$showOwnNameplate(boolean original, LivingEntity entity) {
        if (original) return true;

        Minecraft mc = Minecraft.getInstance();
        if (entity != mc.player || mc.player == null) return false;

        TierTaggerConfig cfg = TierTagger.getManager().getConfig();
        if (!cfg.isEnabled() || !cfg.isShowNameplate() || !cfg.isShowOwnTier()) return false;
        if (mc.options.getCameraType().isFirstPerson() || !Compat.renderNames()) return false;

        return TierTagger.getPlayerTier(mc.player.getScoreboardName()).isPresent();
    }
}
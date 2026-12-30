package fr.astratiers.tagger;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import java.net.URI;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Compat {
    public record SkinHandle(PlayerSkin raw) {}
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(TierTagger.MOD_ID, "key"));
    private Compat() {}

    public static String playerName(GameProfile profile) { return profile.name(); }
    public static ClickEvent openUrl(String url) { return new ClickEvent.OpenUrl(URI.create(url)); }

    private static KeyMapping openKey;

    public static Component openKeyName() { return openKey.getTranslatedKeyMessage(); }

    public static void setOpenKey(KeyEvent event) {
        openKey.setKey(InputConstants.getKey(event));
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    public static void registerKey(String translationKey, Consumer<Minecraft> action) {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(translationKey, translationKey.equals("astratiers.keybind.open") ? InputConstants.KEY_RSHIFT : InputConstants.UNKNOWN.getValue(), CATEGORY));
        if (translationKey.equals("astratiers.keybind.open")) openKey = key;
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { while (key.consumeClick()) action.accept(mc); });
    }

    public static void sendOverlay(Minecraft mc, Component message) { if (mc.player != null) mc.player.sendOverlayMessage(message); }
    public static void setScreen(Screen screen) { Minecraft.getInstance().gui.setScreen(screen); }
    public static Screen currentScreen() { return Minecraft.getInstance().gui.screen(); }
    public static boolean renderNames() { return !Minecraft.getInstance().gui.hud.isHidden(); }

    public static Supplier<SkinHandle> fetchSkin(String username) {
        Minecraft mc = Minecraft.getInstance();
        GameProfile profile = mc.services().profileResolver().fetchByName(username)
                .orElseGet(() -> new GameProfile(UUID.randomUUID(), username));
        Supplier<PlayerSkin> sup = mc.getSkinManager().createLookup(profile, true);
        return () -> new SkinHandle(sup.get());
    }

    public static PlayerSkinWidget createSkinWidget(Screen parent, String username) {
        Minecraft mc = Minecraft.getInstance();
        Supplier<SkinHandle> sup = fetchSkin(username);
        PlayerSkinWidget widget = new PlayerSkinWidget(60, 144, mc.getEntityModels(), () -> sup.get().raw());
        widget.setPosition(parent.width / 2 - 65, (parent.height - 144) / 2);
        return widget;
    }
}

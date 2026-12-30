package fr.astratiers.tagger;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Compat {
    public record SkinHandle(PlayerSkin raw) {}
    private Compat() {}

    public static String playerName(GameProfile profile) { return profile.getName(); }
    public static ClickEvent openUrl(String url) { return new ClickEvent(ClickEvent.Action.OPEN_URL, url); }

    private static KeyMapping openKey;

    public static Component openKeyName() { return openKey.getTranslatedKeyMessage(); }

    public static void setOpenKey(int key, int scan) {
        openKey.setKey(InputConstants.getKey(key, scan));
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    public static void registerKey(String translationKey, Consumer<Minecraft> action) {
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(translationKey, translationKey.equals("astratiers.keybind.open") ? GLFW.GLFW_KEY_RIGHT_SHIFT : GLFW.GLFW_KEY_UNKNOWN, "key.category.astratiers.key"));
        if (translationKey.equals("astratiers.keybind.open")) openKey = key;
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { while (key.consumeClick()) action.accept(mc); });
    }

    public static void sendOverlay(Minecraft mc, Component message) { if (mc.player != null) mc.player.displayClientMessage(message, true); }
    public static void setScreen(Screen screen) { Minecraft.getInstance().setScreen(screen); }
    public static Screen currentScreen() { return Minecraft.getInstance().screen; }
    public static boolean renderNames() { return Minecraft.renderNames(); }

    public static Supplier<SkinHandle> fetchSkin(String username) {
        Minecraft mc = Minecraft.getInstance();
        UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
        Supplier<PlayerSkin> sup = mc.getSkinManager().lookupInsecure(new GameProfile(offlineId, username));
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
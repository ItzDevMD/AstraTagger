$ErrorActionPreference = 'Stop'
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)

function Write-Utf8File([string]$relPath, [string]$content) {
    $full = Join-Path $PWD $relPath
    $dir = Split-Path -Parent $full
    if ($dir -and !(Test-Path $dir)) {
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
    }
    [System.IO.File]::WriteAllText($full, $content.Replace("`r`n", "`n"), $utf8NoBom)
}

function Remove-IfExists([string]$relPath) {
    $full = Join-Path $PWD $relPath
    if (Test-Path $full) {
        Remove-Item $full -Recurse -Force
    }
}

# ------------------------------------------------------------------
# 1. Shared UI & Cache
# ------------------------------------------------------------------
Write-Utf8File 'src/main/java/fr/astratiers/tagger/TierTaggerFabric.java' @'
package fr.astratiers.tagger;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;

public class TierTaggerFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TierTagger.onInitialize(FabricLoader.getInstance().getConfigDir(), Compat::registerKey);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(TierTaggerCommand.build(
                        TierTagger.MOD_ID,
                        (source, message) -> source.sendFeedback(message),
                        (source, message) -> source.sendError(message)
                ))
        );
    }
}
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/tierlist/HeadCache.java' @'
package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.Compat;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public final class HeadCache {
    private static final Map<String, Supplier<Compat.SkinHandle>> SKINS = new ConcurrentHashMap<>();
    private static final Set<String> REQUESTED = ConcurrentHashMap.newKeySet();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "AstraTiers-skins");
        t.setDaemon(true);
        return t;
    });

    private HeadCache() {}

    @Nullable
    public static Supplier<Compat.SkinHandle> get(String name) {
        if (name == null || name.isEmpty()) return null;
        Supplier<Compat.SkinHandle> skin = SKINS.get(name);
        if (skin != null) return skin;

        if (REQUESTED.add(name)) {
            POOL.execute(() -> {
                try {
                    SKINS.put(name, Compat.fetchSkin(name));
                } catch (Exception ignored) {
                }
            });
        }
        return null;
    }
}
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/tierlist/TabBar.java' @'
package fr.astratiers.tagger.tierlist;

import fr.astratiers.tagger.Compat;
import fr.astratiers.tagger.Gfx;
import fr.astratiers.tagger.TierTagger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class TabBar {
    public static final int RANKING = 0;
    public static final int GENERAL = 1;
    public static final int DISPLAY = 2;
    public static final int TAB_LIST = 3;
    public static final int COLORS = 4;

    private static final int TAB_W = 72;
    private static final int TAB_H = 22;
    private static final int GAP = 2;

    private TabBar() {}

    private static String[] names() {
        return new String[]{
                TierTagger.tr("Classement", "Ranking"),
                TierTagger.tr("Général", "General"),
                TierTagger.tr("Affichage", "Display"),
                "TAB",
                TierTagger.tr("Couleurs", "Colors")
        };
    }

    private static int tabWidth(Screen screen) {
        return Math.min(TAB_W, (screen.width - 16) / 5);
    }

    private static int left(Screen screen, int w) {
        return (screen.width - (5 * w + 4 * GAP)) / 2;
    }

    public static void add(Screen screen, Consumer<Button> adder, int active, @Nullable Screen root) {
        int w = tabWidth(screen);
        int x = left(screen, w);

        for (int i = 0; i < 5; i++) {
            final int tab = i;
            Button b = Button.builder(Component.empty(), btn -> Compat.setScreen(create(tab, root)))
                    .bounds(x + i * (w + GAP), 0, w, TAB_H)
                    .build();
            b.setAlpha(0f);
            b.active = i != active;
            adder.accept(b);
        }
    }

    public static void render(Screen screen, Gfx g, int mouseX, int mouseY, int active) {
        Minecraft mc = Minecraft.getInstance();
        String[] names = names();
        int w = tabWidth(screen);
        int x = left(screen, w);

        for (int i = 0; i < 5; i++) {
            int tx = x + i * (w + GAP);
            boolean sel = i == active;
            boolean hover = mouseX >= tx && mouseX < tx + w && mouseY >= 0 && mouseY < TAB_H;

            if (sel) {
                g.fill(tx, 0, tx + w, TAB_H, 0x40000000);
                g.fill(tx + 2, TAB_H - 2, tx + w - 2, TAB_H, 0xFFFFFFFF);
            } else {
                g.fill(tx, 0, tx + w, TAB_H, hover ? 0xFF202020 : 0xFF000000);
            }

            int color = sel ? 0xFFFFFFFF : (hover ? 0xFFFFFFFF : 0xFFA0A0A0);
            g.text(mc.font, names[i], tx + (w - mc.font.width(names[i])) / 2, 7, color);
        }
    }

    private static Screen create(int tab, @Nullable Screen root) {
        return tab == RANKING ? new RankingScreen(root) : new SettingsScreen(root, tab);
    }
}
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/tierlist/AstraTiersScreen.java' @'
package fr.astratiers.tagger.tierlist;

import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

public class AstraTiersScreen extends SettingsScreen {
    public AstraTiersScreen(@Nullable Screen parent) {
        super(parent, TabBar.GENERAL);
    }
}
'@

Remove-IfExists 'src/main/java/fr/astratiers/tagger/config/TTConfigScreen.java'
Remove-IfExists 'src/main/java/fr/astratiers/tagger/config/UkulibIntegration.java'
Remove-IfExists 'src/main/java/fr/astratiers/tagger/mixin/MixinPlayer.java'

# ------------------------------------------------------------------
# 2. Shared Mixins (FranceRanked hologram logic + TAB + TextDisplay + Chat)
# ------------------------------------------------------------------
Write-Utf8File 'src/main/java/fr/astratiers/tagger/mixin/MixinEntityRenderer.java' @'
package fr.astratiers.tagger.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.astratiers.tagger.TierTagger;
import fr.astratiers.tagger.config.TierTaggerConfig;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {
    @ModifyReturnValue(method = "getNameTag", at = @At("RETURN"), require = 0)
    private Component astratiers$hologramTier(Component original, Entity entity) {
        if (original == null || !(entity instanceof Player player)) return original;

        TierTaggerConfig cfg = TierTagger.getManager().getConfig();
        if (!cfg.isEnabled() || !cfg.isShowNameplate()) return original;

        return TierTagger.appendTier(player.getScoreboardName(), original);
    }
}
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/mixin/MixinLivingEntityRenderer.java' @'
package fr.astratiers.tagger.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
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
        if (mc.options.getCameraType().isFirstPerson() || !Minecraft.renderNames()) return false;

        return TierTagger.getPlayerTier(mc.player.getScoreboardName()).isPresent();
    }
}
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/mixin/MixinPlayerTabOverlay.java' @'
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
        Component updated = cfg.isTabAllTiers()
                ? TierTagger.appendAllTiers(name, original)
                : TierTagger.appendTier(name, original);
        return TierTagger.appendExtra(name, updated);
    }
}
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/mixin/MixinChatTypeBound.java' @'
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
'@

Write-Utf8File 'src/main/java/fr/astratiers/tagger/mixin/MixinTextDisplayRenderer.java' @'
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
'@

Write-Utf8File 'src/main/resources/astratiers.mixins.json' @'
{
  "required": true,
  "minVersion": "0.8",
  "package": "fr.astratiers.tagger.mixin",
  "compatibilityLevel": "JAVA_21",
  "client": [
    "MixinChatTypeBound",
    "MixinEntityRenderer",
    "MixinLivingEntityRenderer",
    "MixinPlayerTabOverlay",
    "MixinTextDisplayRenderer"
  ],
  "injectors": {
    "defaultRequire": 1
  }
}
'@

foreach ($v in @('1.20.6', '1.21.11', '26.1', '26.2', '26.3')) {
    Remove-IfExists "versions/$v/src/main/java/fr/astratiers/tagger/tierlist"
}

# ------------------------------------------------------------------
# 3. Per-version: 1.20.6
# ------------------------------------------------------------------
Write-Utf8File 'versions/1.20.6/build.gradle.kts' @'
plugins {
    id("net.fabricmc.fabric-loom-remap")
    id("io.freefair.lombok")
}

val mc = property("minecraft_version") as String
version = "${property("mod_version")}+mc$mc"
group = property("maven_group") as String
base.archivesName.set("AstraTiers")

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")

    modImplementation(fabricApi.module("fabric-command-api-v2", property("fabric_api_version") as String))
    modImplementation(fabricApi.module("fabric-key-binding-api-v1", property("fabric_api_version") as String))
    modImplementation(fabricApi.module("fabric-lifecycle-events-v1", property("fabric_api_version") as String))
}

sourceSets["main"].java.srcDir(rootProject.file("src/main/java"))
sourceSets["main"].java.exclude(
    "fr/astratiers/tagger/mixin/MixinEntityRenderer.java",
    "fr/astratiers/tagger/mixin/MixinTextDisplayRenderer.java"
)
sourceSets["main"].resources.srcDir(rootProject.file("src/main/resources"))

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set((project.property("java_version") as String).toInt())
}

tasks.processResources {
    inputs.property("version", project.version)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.jar {
    from(rootProject.file("LICENSE")) { rename { "${it}_AstraTiers" } }
}
'@

Write-Utf8File 'versions/1.20.6/src/main/java/fr/astratiers/tagger/Compat.java' @'
package fr.astratiers.tagger;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Compat {
    public record SkinHandle(PlayerSkin raw) {}

    private Compat() {}

    public static String playerName(GameProfile profile) {
        return profile.getName();
    }

    public static int unknownKey() {
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    public static void registerKey(KeyMapping key, Consumer<Minecraft> action) {
        KeyBindingHelper.registerKeyBinding(key);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) action.accept(mc);
        });
    }

    public static void sendOverlay(Minecraft mc, Component message) {
        if (mc.player != null) mc.player.displayClientMessage(message, true);
    }

    public static void setScreen(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    public static Screen currentScreen() {
        return Minecraft.getInstance().screen;
    }

    public static Supplier<SkinHandle> fetchSkin(String username) {
        Minecraft mc = Minecraft.getInstance();
        UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(offlineId, username);
        Supplier<PlayerSkin> sup = mc.getSkinManager().lookupInsecure(profile);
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
'@

Write-Utf8File 'versions/1.20.6/src/main/java/fr/astratiers/tagger/mixin/MixinPlayer1206.java' @'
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
'@

Write-Utf8File 'versions/1.20.6/src/main/resources/astratiers-1.20.6.mixins.json' @'
{
  "required": true,
  "minVersion": "0.8",
  "package": "fr.astratiers.tagger.mixin",
  "compatibilityLevel": "JAVA_21",
  "mixins": [
    "MixinPlayer1206"
  ],
  "client": [
    "MixinChatTypeBound",
    "MixinLivingEntityRenderer",
    "MixinPlayerTabOverlay",
    "MixinTextDisplayRenderer1206"
  ],
  "injectors": {
    "defaultRequire": 1
  }
}
'@

# ------------------------------------------------------------------
# 4. Gfx & AScreen
# ------------------------------------------------------------------
$gfxLegacy = @'
package fr.astratiers.tagger;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;

public record Gfx(GuiGraphics raw) {
    public void fill(int x1, int y1, int x2, int y2, int color) {
        raw.fill(x1, y1, x2, y2, color);
    }

    public void text(Font font, String text, int x, int y, int color) {
        raw.drawString(font, text, x, y, color);
    }

    public void text(Font font, Component text, int x, int y, int color) {
        raw.drawString(font, text, x, y, color);
    }

    public void centeredText(Font font, String text, int cx, int y, int color) {
        raw.drawCenteredString(font, text, cx, y, color);
    }

    public void face(Compat.SkinHandle skin, int x, int y, int size) {
        PlayerFaceRenderer.draw(raw, skin.raw(), x, y, size);
    }
}
'@

$ascreenLegacy = @'
package fr.astratiers.tagger;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

public abstract class AScreen extends Screen {
    protected AScreen(Component title) {
        super(title);
    }

    protected void beforeRender() {}

    protected abstract void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta);

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.beforeRender();
        super.render(graphics, mouseX, mouseY, delta);
        this.draw(new Gfx(graphics), mouseX, mouseY, delta);
    }
}
'@

$gfx26x = @'
package fr.astratiers.tagger;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.network.chat.Component;

public record Gfx(GuiGraphicsExtractor raw) {
    public void fill(int x1, int y1, int x2, int y2, int color) {
        raw.fill(x1, y1, x2, y2, color);
    }

    public void text(Font font, String text, int x, int y, int color) {
        raw.text(font, text, x, y, color);
    }

    public void text(Font font, Component text, int x, int y, int color) {
        raw.text(font, text, x, y, color);
    }

    public void centeredText(Font font, String text, int cx, int y, int color) {
        raw.centeredText(font, text, cx, y, color);
    }

    public void face(Compat.SkinHandle skin, int x, int y, int size) {
        PlayerFaceExtractor.extractRenderState(raw, skin.raw(), x, y, size);
    }
}
'@

$ascreen26x = @'
package fr.astratiers.tagger;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

public abstract class AScreen extends Screen {
    protected AScreen(Component title) {
        super(title);
    }

    protected void beforeRender() {}

    protected abstract void draw(@NotNull Gfx g, int mouseX, int mouseY, float delta);

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        this.beforeRender();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        this.draw(new Gfx(graphics), mouseX, mouseY, delta);
    }
}
'@

foreach ($v in @('1.20.6', '1.21.11')) {
    Write-Utf8File "versions/$v/src/main/java/fr/astratiers/tagger/Gfx.java" $gfxLegacy
    Write-Utf8File "versions/$v/src/main/java/fr/astratiers/tagger/AScreen.java" $ascreenLegacy
}
foreach ($v in @('26.1', '26.2', '26.3')) {
    Write-Utf8File "versions/$v/src/main/java/fr/astratiers/tagger/Gfx.java" $gfx26x
    Write-Utf8File "versions/$v/src/main/java/fr/astratiers/tagger/AScreen.java" $ascreen26x
}

Write-Utf8File 'versions/1.21.11/src/main/java/fr/astratiers/tagger/Compat.java' @'
package fr.astratiers.tagger;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Compat {
    public record SkinHandle(PlayerSkin raw) {}

    private Compat() {}

    public static String playerName(GameProfile profile) {
        return profile.name();
    }

    public static int unknownKey() {
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    public static void registerKey(KeyMapping key, Consumer<Minecraft> action) {
        KeyBindingHelper.registerKeyBinding(key);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) action.accept(mc);
        });
    }

    public static void sendOverlay(Minecraft mc, Component message) {
        if (mc.player != null) mc.player.displayClientMessage(message, true);
    }

    public static void setScreen(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    public static Screen currentScreen() {
        return Minecraft.getInstance().screen;
    }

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
'@

$compat26Template = @'
package fr.astratiers.tagger;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Compat {
    public record SkinHandle(PlayerSkin raw) {}

    private Compat() {}

    public static String playerName(GameProfile profile) {
        return profile.name();
    }

    public static int unknownKey() {
        return InputConstants.UNKNOWN.getValue();
    }

    public static void registerKey(KeyMapping key, Consumer<Minecraft> action) {
        KeyMappingHelper.registerKeyMapping(key);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) action.accept(mc);
        });
    }

    public static void sendOverlay(Minecraft mc, Component message) {
        if (mc.player != null) mc.player.sendOverlayMessage(message);
    }

    public static void setScreen(Screen screen) {
        __SET_SCREEN__
    }

    public static Screen currentScreen() {
        return Minecraft.getInstance().screen;
    }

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
'@

Write-Utf8File 'versions/26.1/src/main/java/fr/astratiers/tagger/Compat.java' ($compat26Template.Replace('__SET_SCREEN__', 'Minecraft.getInstance().setScreen(screen);'))
Write-Utf8File 'versions/26.2/src/main/java/fr/astratiers/tagger/Compat.java' ($compat26Template.Replace('__SET_SCREEN__', 'Minecraft.getInstance().gui.setScreen(screen);'))
Write-Utf8File 'versions/26.3/src/main/java/fr/astratiers/tagger/Compat.java' ($compat26Template.Replace('__SET_SCREEN__', 'Minecraft.getInstance().gui.setScreen(screen);'))

# ------------------------------------------------------------------
# 5. Update build.gradle.kts & fabric.mod.json (no ukulib)
# ------------------------------------------------------------------
Write-Utf8File 'versions/1.21.11/build.gradle.kts' @'
plugins {
    id("net.fabricmc.fabric-loom-remap")
    id("io.freefair.lombok")
}

val mc = property("minecraft_version") as String
version = "${property("mod_version")}+mc$mc"
group = property("maven_group") as String
base.archivesName.set("AstraTiers")

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")

    modImplementation(fabricApi.module("fabric-command-api-v2", property("fabric_api_version") as String))
    modImplementation(fabricApi.module("fabric-key-binding-api-v1", property("fabric_api_version") as String))
    modImplementation(fabricApi.module("fabric-lifecycle-events-v1", property("fabric_api_version") as String))
}

sourceSets["main"].java.srcDir(rootProject.file("src/main/java"))
sourceSets["main"].resources.srcDir(rootProject.file("src/main/resources"))

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set((project.property("java_version") as String).toInt())
}

tasks.processResources {
    inputs.property("version", project.version)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.jar {
    from(rootProject.file("LICENSE")) { rename { "${it}_AstraTiers" } }
}
'@

$gradle26 = @'
plugins {
    id("net.fabricmc.fabric-loom")
    id("io.freefair.lombok")
}

val mc = property("minecraft_version") as String
version = "${property("mod_version")}+mc$mc"
group = property("maven_group") as String
base.archivesName.set("AstraTiers")

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")

    implementation(fabricApi.module("fabric-command-api-v2", property("fabric_api_version") as String))
    implementation(fabricApi.module("fabric-key-binding-api-v1", property("fabric_api_version") as String))
    implementation(fabricApi.module("fabric-lifecycle-events-v1", property("fabric_api_version") as String))
}

sourceSets["main"].java.srcDir(rootProject.file("src/main/java"))
sourceSets["main"].resources.srcDir(rootProject.file("src/main/resources"))

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set((project.property("java_version") as String).toInt())
}

tasks.processResources {
    inputs.property("version", project.version)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.jar {
    from(rootProject.file("LICENSE")) { rename { "${it}_AstraTiers" } }
}
'@

foreach ($v in @('26.1', '26.2', '26.3')) {
    Write-Utf8File "versions/$v/build.gradle.kts" $gradle26
}

$modJsonTemplate = @'
{
  "schemaVersion": 1,
  "id": "astratiers",
  "version": "${version}",
  "name": "AstraTiers",
  "description": "Display players' AstraTiers PvP tiers in their nametag, holograms, chat, and tab list.",
  "authors": [
    "AstraTiers contributors",
    "uku (TierTagger)",
    "netiyiy (TierTagger original creator)"
  ],
  "contact": {
    "sources": "https://github.com/mctiers-dev/TierTagger.git"
  },
  "license": "MPL-2.0",
  "icon": "assets/astratiers/icon.png",
  "environment": "client",
  "entrypoints": {
    "client": [
      "fr.astratiers.tagger.TierTaggerFabric"
    ]
  },
  "mixins": [
    "__MIXIN__"
  ],
  "depends": {
    "fabricloader": "__LOADER__",
    "minecraft": "~__MC__",
    "fabric-api": "*"
  }
}
'@

foreach ($v in @('1.20.6', '1.21.11', '26.1', '26.2', '26.3')) {
    $loader = if ($v -eq '1.20.6') { '>=0.15' } elseif ($v -eq '1.21.11') { '>=0.17' } else { '>=0.19' }
    $mixin  = if ($v -eq '1.20.6') { 'astratiers-1.20.6.mixins.json' } else { 'astratiers.mixins.json' }
    $json = $modJsonTemplate.Replace('__MIXIN__', $mixin).Replace('__LOADER__', $loader).Replace('__MC__', $v)
    Write-Utf8File "versions/$v/src/main/resources/fabric.mod.json" $json
}

# ------------------------------------------------------------------
# 6. Create AstraTiers.zip (excluding build, .gradle, .git)
# ------------------------------------------------------------------
$zipOut = Join-Path $PWD 'AstraTiers.zip'
if (Test-Path $zipOut) { Remove-Item $zipOut -Force }

$stage = Join-Path ([System.IO.Path]::GetTempPath()) ("astratiers_stage_" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $stage -Force | Out-Null

try {
    $rootLen = $PWD.Path.Length + 1
    Get-ChildItem -Path $PWD -Recurse -File | Where-Object {
        $rel = $_.FullName.Substring($rootLen)
        $rel -notmatch '(^|\\)(build|\.gradle|\.git)(\\|$)' -and $rel -ne 'AstraTiers.zip'
    } | ForEach-Object {
        $rel = $_.FullName.Substring($rootLen)
        $dest = Join-Path $stage $rel
        $destDir = Split-Path -Parent $dest
        if (!(Test-Path $destDir)) { New-Item -ItemType Directory -Path $destDir -Force | Out-Null }
        [System.IO.File]::Copy($_.FullName, $dest, $true)
    }

    Compress-Archive -Path (Join-Path $stage '*') -DestinationPath $zipOut -Force
    Write-Host "Done! Created AstraTiers.zip" -ForegroundColor Green
} finally {
    if (Test-Path $stage) { Remove-Item $stage -Recurse -Force }
}
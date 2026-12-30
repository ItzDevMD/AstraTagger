package fr.astratiers.tagger;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import fr.astratiers.tagger.tierlist.PlayerInfoScreen;
import fr.astratiers.tagger.tierlist.RankingScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

public final class TierTaggerCommand {
    private static final String DISCORD_URL = "https://discord.gg/astratiers";

    private TierTaggerCommand() {}

    /** Opened on a later frame, otherwise closing the chat would close the profile too. */
    private static void openProfile(String pseudo) {
        Minecraft mc = Minecraft.getInstance();
        CompletableFuture.runAsync(() -> mc.execute(() ->
                PlayerInfoScreen.open(new RankingScreen(null), pseudo, () -> Compat.sendOverlay(mc,
                        Component.literal("Joueur inconnu : " + pseudo).withStyle(ChatFormatting.RED)))));
    }

    public static <S> LiteralArgumentBuilder<S> build(String name, BiConsumer<S, Component> feedback) {
        return LiteralArgumentBuilder.<S>literal(name)
                .then(LiteralArgumentBuilder.<S>literal("discord").executes(ctx -> {
                    feedback.accept(ctx.getSource(), Component.literal("Discord AstraTiers" + TierTagger.tr(" : ", ": "))
                            .withStyle(ChatFormatting.GOLD)
                            .append(Component.literal(DISCORD_URL).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                                    .withUnderlined(true).withClickEvent(Compat.openUrl(DISCORD_URL)))));
                    return 1;
                }))
                .then(LiteralArgumentBuilder.<S>literal("profil")
                        .then(RequiredArgumentBuilder.<S, String>argument("pseudo", StringArgumentType.word()).executes(ctx -> {
                            openProfile(StringArgumentType.getString(ctx, "pseudo"));
                            return 1;
                        })));
    }
}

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
                        (source, message) -> source.sendFeedback(message)
                ))
        );
    }
}
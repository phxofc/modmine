package br.com.aurora;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class AuroraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("aurora", "main"));
        String[] names = {"toggle", "pulse", "beam", "missiles", "scan"};
        int[] codes = {InputConstants.KEY_G, InputConstants.KEY_R, InputConstants.KEY_V,
                InputConstants.KEY_B, InputConstants.KEY_Z};
        KeyMapping[] keys = new KeyMapping[names.length];
        for (int i = 0; i < names.length; i++) {
            keys[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                    "key.aurora." + names[i], InputConstants.Type.KEYBOARD, codes[i], category));
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < keys.length; i++) {
                while (keys[i].consumeClick()) {
                    if (client.player != null) ClientPlayNetworking.send(new ActionPayload(i));
                }
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("aurora", "iris"), new IrisHud());
    }
}

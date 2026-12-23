package dev.jgj52.capey.util;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.IOException;

public class Texture {
    private static final Minecraft mc = Minecraft.getInstance();

    public static NativeImage getDefaultElytraTexture() {
        Identifier id = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/equipment/wings/elytra.png");

        try {
            return NativeImage.read(mc.getResourceManager().getResource(id).orElseThrow().open());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}

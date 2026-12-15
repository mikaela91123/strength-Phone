package com.strenthphone.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

public final class LinearDynamicTexture extends NativeImageBackedTexture {
    public LinearDynamicTexture(String name, int width, int height) {
        super(() -> name, new NativeImage(width, height, false));
        this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
    }
}

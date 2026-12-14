package com.strenthphone.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;

public final class LinearDynamicTexture extends DynamicTexture {
    public LinearDynamicTexture(String name, int width, int height) {
        super(() -> name, new NativeImage(width, height, false));
        this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }
}

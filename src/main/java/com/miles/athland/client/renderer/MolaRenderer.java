package com.miles.athland.client.renderer;

import com.miles.athland.client.model.MolaMesh;
import com.miles.athland.client.model.MolaModel;
import com.miles.athland.entity.Mola;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * 莫拉·角铃的渲染器。
 *
 * <p>直接用原版 {@link HumanoidMobRenderer}——莫拉的网格部件名与原版 humanoid 一致，
 * 手持物渲染（{@code ItemInHandLayer}）与头颅渲染（{@code CustomHeadLayer}）都能直接复用。
 */
public class MolaRenderer extends HumanoidMobRenderer<Mola, MolaModel> {
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath("athland", "textures/entity/mola.png");

    public MolaRenderer(EntityRendererProvider.Context context) {
        super(context, new MolaModel(MolaMesh.createLayer().bakeRoot()), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Mola entity) {
        return TEXTURE;
    }
}

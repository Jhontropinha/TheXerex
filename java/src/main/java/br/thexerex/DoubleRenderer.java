package br.thexerex;

import java.util.WeakHashMap;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

// Only use a skin that the game has already drawn. Never request a profile for an imitation.
final class DoubleRenderer extends MobRenderer<Visitor,PlayerModel<Visitor>> {
    record Look(ResourceLocation texture,boolean slim) {}
    private static final WeakHashMap<AbstractClientPlayer,Look> skins=new WeakHashMap<>();

    static void remember(AbstractClientPlayer player) {
        if (player.isInvisible()) return;
        var texture=player.getSkinTextureLocation();
        var known=skins.get(player);
        if (known==null || !known.texture().equals(texture))
            skins.put(player,new Look(texture,"slim".equals(player.getModelName())));
    }

    static Look look(Visitor v) {
        return v.level().getEntity(v.copyId()) instanceof AbstractClientPlayer p ? skins.get(p) : null;
    }

    DoubleRenderer(EntityRendererProvider.Context ctx,boolean slim) {
        super(ctx,new PlayerModel<>(ctx.bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim),.5f);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(ctx.bakeLayer(slim?ModelLayers.PLAYER_SLIM_INNER_ARMOR:ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(slim?ModelLayers.PLAYER_SLIM_OUTER_ARMOR:ModelLayers.PLAYER_OUTER_ARMOR)),
                ctx.getModelManager()));
        addLayer(new ItemInHandLayer<>(this,ctx.getItemInHandRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(Visitor v) {
        Look look=look(v);
        return look==null ? DefaultPlayerSkin.getDefaultSkin() : look.texture();
    }
}

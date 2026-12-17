package com.spicecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.spicecraft.SpiceCraft;
import com.spicecraft.rack.SpiceRackBlock;
import com.spicecraft.rack.SpiceRackEntity;
import com.spicecraft.rack.SpiceRackRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

@Mod.EventBusSubscriber(modid = SpiceCraft.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpiceRackRenderer implements BlockEntityRenderer<SpiceRackEntity> {
    private static final int VIEW_DISTANCE = 32;
    // Indexed by Direction.get2DDataValue(): 0=SOUTH(180), 1=WEST(90), 2=NORTH(0), 3=EAST(-90)
    private static final Quaternionf[] FACING_ROTATIONS = {
            Axis.YP.rotationDegrees(180),
            Axis.YP.rotationDegrees(90),
            Axis.YP.rotationDegrees(0),
            Axis.YP.rotationDegrees(-90)
    };
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SpiceRackRegistry.ENTITY.get(), context -> new SpiceRackRenderer());
    }
    @Override public void render(SpiceRackEntity rack, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var renderer = Minecraft.getInstance().getItemRenderer();
        var level = rack.getLevel();
        int baseSeed = (int) rack.getBlockPos().asLong();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(FACING_ROTATIONS[rack.getBlockState().getValue(SpiceRackBlock.FACING).get2DDataValue()]);
        pose.translate(-.5, 0, -.5);
        for (int slot = 0; slot < SpiceRackEntity.SLOTS; slot++) {
            var bottle = rack.bottleForRender(slot);
            if (bottle.isEmpty()) continue;
            pose.pushPose();
            // Item models are centered on (8,8,8); align their bottom with the shelf top.
            pose.translate((4.625 + (slot % 4) * 2.25) / 16, (2.5 + (slot / 4) * 4) / 16, 14.0 / 16);
            pose.scale(.25F, .25F, .25F);
            renderer.renderStatic(bottle, ItemDisplayContext.NONE, light, overlay,
                    pose, buffers, level, baseSeed + slot);
            pose.popPose();
        }
        pose.popPose();
    }
    @Override public int getViewDistance() { return VIEW_DISTANCE; }
}

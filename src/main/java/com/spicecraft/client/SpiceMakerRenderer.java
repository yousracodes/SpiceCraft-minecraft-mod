package com.spicecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.spicecraft.SpiceCraft;
import com.spicecraft.machine.MachineRegistry;
import com.spicecraft.machine.SpiceMakerBlock;
import com.spicecraft.machine.SpiceMakerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

@Mod.EventBusSubscriber(modid = SpiceCraft.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpiceMakerRenderer implements BlockEntityRenderer<SpiceMakerEntity> {
    // The compact bay keeps the bottle readable without letting it dominate the machine frame.
    private static final float BOTTLE_SCALE = 0.6F;
    private static final float MACHINE_CENTER = 0.5F;
    private static final float TRAY_TOP_Y = 1.2F;
    private static final float FOOD_Y = 15.6F;
    private static final int VIEW_DISTANCE = 32;
    private static final Quaternionf FOOD_TILT = Axis.XP.rotationDegrees(65);
    private static final Quaternionf[] FACING_ROTATIONS = {
            Axis.YP.rotationDegrees(-Direction.SOUTH.toYRot()),
            Axis.YP.rotationDegrees(-Direction.WEST.toYRot()),
            Axis.YP.rotationDegrees(-Direction.NORTH.toYRot()),
            Axis.YP.rotationDegrees(-Direction.EAST.toYRot())
    };

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MachineRegistry.ENTITY.get(), context -> new SpiceMakerRenderer());
    }

    @Override
    public void render(SpiceMakerEntity machine, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        var bottle = machine.displayBottleForRender();
        var food = machine.displayFoodForRender();
        if (bottle.isEmpty() && food.isEmpty()) return;

        ItemRenderer renderer = Minecraft.getInstance().getItemRenderer();
        var level = machine.getLevel();
        int seed = (int) machine.getBlockPos().asLong();

        if (!bottle.isEmpty()) {
            pose.pushPose();
            // Item rendering centers the model at (8,8,8); compensate to rest its base on the tray.
            pose.translate(MACHINE_CENTER, TRAY_TOP_Y / 16.0 + BOTTLE_SCALE / 2.0, MACHINE_CENTER);
            pose.mulPose(FACING_ROTATIONS[machine.getBlockState().getValue(SpiceMakerBlock.FACING).get2DDataValue()]);
            pose.scale(BOTTLE_SCALE, BOTTLE_SCALE, BOTTLE_SCALE);
            renderer.renderStatic(bottle, ItemDisplayContext.NONE, light, overlay, pose, buffers, level, seed);
            pose.popPose();
        }

        if (food.isEmpty()) return;
        BakedModel foodModel = renderer.getModel(food, level, null, seed);
        boolean solidModel = foodModel.isGui3d();
        pose.pushPose();
        // Center on the hopper mouth. Tilt flat food sprites so they are visible from above.
        pose.translate(MACHINE_CENTER, FOOD_Y / 16.0, 0.5);
        if (!solidModel) pose.mulPose(FOOD_TILT);
        float foodScale = solidModel ? 0.24F : 0.30F;
        pose.scale(foodScale, foodScale, foodScale);
        renderer.render(food, ItemDisplayContext.NONE, false, pose, buffers, light, overlay, foodModel);
        pose.popPose();
    }

    @Override public int getViewDistance() { return VIEW_DISTANCE; }
}

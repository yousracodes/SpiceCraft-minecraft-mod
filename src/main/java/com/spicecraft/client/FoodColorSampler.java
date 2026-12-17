package com.spicecraft.client;

import com.spicecraft.SpiceCraft;
import com.spicecraft.color.PowderColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid = SpiceCraft.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FoodColorSampler {
    private static final int MAX_QUADS = 256;
    private static final int MAX_TEXTURE_VARIANTS = 16;
    private static final int PIXEL_BUDGET_PER_QUAD = 1024;
    private record CacheKey(net.minecraft.world.item.Item item, CompoundTag tag) {
        static CacheKey copyOf(ItemStack stack) {
            return new CacheKey(stack.getItem(), stack.hasTag() ? stack.getTag().copy() : null);
        }
    }
    private record SpriteKey(ResourceLocation name, int tint) {}
    private static final Map<CacheKey, Integer> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<CacheKey, Integer> entry) { return size() > 512; }
    };
    private static int generation;
    public static int generation() { return generation; }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) FoodColorSampler::clear);
    }
    private static void clear(ResourceManager manager) { CACHE.clear(); generation++; }
    public static int color(ItemStack food) {
        Integer cached = CACHE.get(new CacheKey(food.getItem(), food.getTag()));
        if (cached != null) return cached;
        int sampled = sample(food);
        CACHE.put(CacheKey.copyOf(food), sampled);
        return sampled;
    }
    private static int sample(ItemStack food) {
        try {
            var minecraft = Minecraft.getInstance();
            var model = minecraft.getItemRenderer().getModel(food, minecraft.level, minecraft.player, 0);
            if (model.isCustomRenderer()) return -1;
            List<BakedQuad> quads = new ArrayList<>(model.getQuads(null, null, RandomSource.create(42)));
            for (Direction face : Direction.values()) quads.addAll(model.getQuads(null, face, RandomSource.create(42)));
            if (quads.isEmpty() || quads.size() > MAX_QUADS) return -1;
            Map<SpriteKey, BitSet> sampled = new HashMap<>();
            PowderColors colors = new PowderColors();
            double[] u = new double[4], v = new double[4];
            for (BakedQuad quad : quads) {
                var sprite = quad.getSprite();
                var contents = sprite.contents();
                ResourceLocation name = contents.name();
                if ((name.getNamespace().equals("minecraft") && name.getPath().equals("missingno"))
                        || contents.getUniqueFrames().limit(2).count() > 1) return -1;
                float uSpan = sprite.getU1() - sprite.getU0();
                float vSpan = sprite.getV1() - sprite.getV0();
                if (Math.abs(uSpan) < 1e-7F || Math.abs(vSpan) < 1e-7F) continue;
                int tint = quad.isTinted() ? minecraft.getItemColors().getColor(food, quad.getTintIndex()) : 0xFFFFFF;
                BitSet pixels = sampled.computeIfAbsent(new SpriteKey(name, tint), ignored -> new BitSet());
                if (sampled.size() > MAX_TEXTURE_VARIANTS) return -1;
                int[] vertices = quad.getVertices();
                int vertexSize = vertices.length / 4;
                double minU = 1.0, maxU = 0.0, minV = 1.0, maxV = 0.0;
                for (int i = 0; i < 4; i++) {
                    u[i] = (Float.intBitsToFloat(vertices[i * vertexSize + 4]) - sprite.getU0()) / uSpan;
                    v[i] = (Float.intBitsToFloat(vertices[i * vertexSize + 5]) - sprite.getV0()) / vSpan;
                    if (u[i] < minU) minU = u[i];
                    if (u[i] > maxU) maxU = u[i];
                    if (v[i] < minV) minV = v[i];
                    if (v[i] > maxV) maxV = v[i];
                }
                int width = contents.width();
                int height = contents.height();
                int minX = Math.max(0, (int) Math.floor(minU * width));
                int maxX = Math.min(width - 1, (int) Math.floor(maxU * width));
                int minY = Math.max(0, (int) Math.floor(minV * height));
                int maxY = Math.min(height - 1, (int) Math.floor(maxV * height));
                if (minX > maxX || minY > maxY) continue;
                int boxW = maxX - minX + 1;
                int boxH = maxY - minY + 1;
                int stride = Math.max(1, (int) Math.ceil(Math.sqrt((double) boxW * boxH / PIXEL_BUDGET_PER_QUAD)));
                for (int y = minY; y <= maxY; y += stride) {
                    double py = (y + 0.5) / height;
                    int row = y * width;
                    for (int x = minX; x <= maxX; x += stride) {
                        int pixel = row + x;
                        if (pixels.get(pixel) || !covered((x + 0.5) / width, py, u, v)) continue;
                        pixels.set(pixel);
                        int abgr = sprite.getPixelRGBA(0, x, y);
                        int r = (abgr & 255) * (tint >> 16 & 255) / 255;
                        int g = (abgr >> 8 & 255) * (tint >> 8 & 255) / 255;
                        int b = (abgr >> 16 & 255) * (tint & 255) / 255;
                        colors.add(abgr & 0xFF000000 | r << 16 | g << 8 | b);
                    }
                }
            }
            return colors.color();
        } catch (RuntimeException exception) {
            // Custom models can lack readable sprites. A failed sample never blocks conversion.
            return -1;
        }
    }
    private static boolean covered(double x, double y, double[] u, double[] v) {
        return triangle(x, y, u, v, 0, 1, 2) || triangle(x, y, u, v, 0, 2, 3);
    }
    private static boolean triangle(double x, double y, double[] u, double[] v, int a, int b, int c) {
        double area = (u[b] - u[a]) * (v[c] - v[a]) - (v[b] - v[a]) * (u[c] - u[a]);
        if (Math.abs(area) < 1e-10) return false;
        double p = ((x - u[a]) * (v[c] - v[a]) - (y - v[a]) * (u[c] - u[a])) / area;
        double q = ((u[b] - u[a]) * (y - v[a]) - (v[b] - v[a]) * (x - u[a])) / area;
        return p >= -1e-6 && q >= -1e-6 && p + q <= 1.000001;
    }
    private FoodColorSampler() {}
}

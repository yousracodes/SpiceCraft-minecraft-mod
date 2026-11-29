package com.spicecraft.gametest;

import com.mojang.authlib.GameProfile;
import com.spicecraft.SpiceCraft;
import com.spicecraft.machine.MachineRegistry;
import com.spicecraft.rack.SpiceRackRegistry;
import com.spicecraft.registry.ModItems;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SpiceCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CraftingRecipeTests {
    private static CraftingMenu menu(GameTestHelper helper) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "SpiceCraftRecipeTest"));
        var menu = new CraftingMenu(1, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
        player.containerMenu = menu;
        return menu;
    }

    private static void set(CraftingMenu menu, int row, int column, Item item) {
        menu.getSlot(1 + row * 3 + column).set(item.getDefaultInstance());
    }

    private static void clear(CraftingMenu menu) {
        for (int slot = 1; slot <= 9; slot++) menu.getSlot(slot).set(ItemStack.EMPTY);
    }

    @GameTest(template = "empty")
    public static void vanillaAndSpiceCraftRecipesProduceResults(GameTestHelper helper) {
        var menu = menu(helper);

        set(menu, 0, 0, Items.OAK_PLANKS);
        set(menu, 1, 0, Items.OAK_PLANKS);
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.STICK),
                "SpiceCraft's crafting hook must not break vanilla recipes");

        clear(menu);
        set(menu, 0, 1, Items.COPPER_INGOT);
        set(menu, 1, 0, Items.GLASS);
        set(menu, 1, 1, Items.GLASS);
        set(menu, 2, 1, Items.GLASS);
        helper.assertTrue(menu.getSlot(0).getItem().is(ModItems.SPICE_BOTTLE.get()),
                "The spice bottle recipe must produce a bottle");

        clear(menu);
        for (int column = 0; column < 3; column++) {
            set(menu, 0, column, Items.OAK_PLANKS);
            set(menu, 1, column, Items.OAK_SLAB);
            set(menu, 2, column, Items.OAK_PLANKS);
        }
        helper.assertTrue(menu.getSlot(0).getItem().is(SpiceRackRegistry.ITEM.get()),
                "The spice rack recipe must accept wooden plank and slab tags");

        clear(menu);
        set(menu, 0, 0, Items.SMOOTH_STONE);
        set(menu, 0, 1, Items.GLASS_BOTTLE);
        set(menu, 0, 2, Items.SMOOTH_STONE);
        set(menu, 1, 0, Items.SMOOTH_STONE);
        set(menu, 1, 1, Items.HOPPER);
        set(menu, 1, 2, Items.SMOOTH_STONE);
        set(menu, 2, 0, Items.SMOOTH_STONE);
        set(menu, 2, 1, Items.CAULDRON);
        set(menu, 2, 2, Items.SMOOTH_STONE);
        helper.assertTrue(menu.getSlot(0).getItem().is(MachineRegistry.ITEM.get()),
                "The spice maker recipe must produce a machine");
        helper.succeed();
    }
}

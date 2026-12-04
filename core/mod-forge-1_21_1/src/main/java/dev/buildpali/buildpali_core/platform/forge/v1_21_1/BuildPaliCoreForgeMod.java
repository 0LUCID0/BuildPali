package dev.buildpali.buildpali_core.platform.forge.v1_21_1;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
/**
 * Forge entry point of the core mod, still the Forge template: it registers empty block/item registers and the config only.
 */
@Mod(BuildPaliCoreForgeMod.MODID)
public class BuildPaliCoreForgeMod {

    // Define mod id in a common place for everything to reference
    public static final String MODID = "buildpali_core";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();
    // Singleton reference used to avoid 'this' escape when registering lifecycle listeners
    private static volatile BuildPaliCoreForgeMod INSTANCE;
    // Create a Deferred Register to hold Blocks which will all be registered under the "buildpali_core" namespace
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "buildpali_core" namespace
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    // NOTE: Example registrations removed to avoid unused/example warnings in production build.

    public BuildPaliCoreForgeMod(FMLJavaModLoadingContext context) {
        // Publish instance early for lifecycle listener lambdas (avoid method-ref 'this' escape)
        INSTANCE = this;
        IEventBus modEventBus = context.getModEventBus();

        // Register the commonSetup method for modloading
        modEventBus.addListener((FMLCommonSetupEvent e) -> BuildPaliCoreForgeMod.INSTANCE.commonSetup(e));

        // Register the Deferred Register to the mod event bus so blocks and items get registered
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);

        // Register our mod's ForgeConfigSpec so that Forge can create and load the config file for us
        context.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

     private void commonSetup(final FMLCommonSetupEvent event) {
        // Safe time to register to event bus - object fully constructed
        MinecraftForge.EVENT_BUS.register(this);
         // Some common setup code
        LOGGER.debug("HELLO FROM COMMON SETUP");
        LOGGER.debug("DIRT BLOCK >> {}", ForgeRegistries.BLOCKS.getKey(Blocks.DIRT));

        if (Config.logDirtBlock)
            LOGGER.debug("DIRT BLOCK >> {}", ForgeRegistries.BLOCKS.getKey(Blocks.DIRT));

        LOGGER.debug(Config.magicNumberIntroduction + Config.magicNumber);

        Config.items.forEach((item) -> LOGGER.debug("ITEM >> {}", item.toString()));

        // Use the event parameter to schedule any lightweight common work (prevents 'unused parameter' warning)
        event.enqueueWork(() -> {
            // no-op work - keeps the event referenced and provides a safe hook for future work
        });
    }

    // Example registrations removed — no creative-tab wiring required.
    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.debug("HELLO from server starting");
    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event)
        {
            // Some client setup code
            LOGGER.debug("HELLO FROM CLIENT SETUP");
            LOGGER.debug("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        }
    }
}

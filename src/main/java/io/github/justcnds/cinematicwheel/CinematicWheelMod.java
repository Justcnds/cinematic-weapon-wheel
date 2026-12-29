package io.github.justcnds.cinematicwheel;

import io.github.justcnds.cinematicwheel.config.WheelConfig;
import io.github.justcnds.cinematicwheel.network.WheelNetworkPayloads;
//? if fabric {
import net.fabricmc.api.ModInitializer;
//?} elif neoforge {
/*import io.github.justcnds.cinematicwheel.client.CinematicWheelClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
*///?} elif forge {
/*import io.github.justcnds.cinematicwheel.client.CinematicWheelClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
*///?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

//? if fabric {
public class CinematicWheelMod implements ModInitializer {
//?} else {
/*@Mod(CinematicWheelMod.MOD_ID)
public class CinematicWheelMod {
*///?}
    public static final String MOD_ID = "cinematicwheel";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    //? if fabric {
    @Override
    public void onInitialize() {
        WheelConfig.get().save();
        WheelNetworkPayloads.registerCommon();
        LOGGER.info("Cinematic Weapon Wheel initialized (common).");
    }
    //?} elif neoforge {
    /*public CinematicWheelMod(IEventBus modBus) {
        WheelConfig.get().save();
        WheelNetworkPayloads.registerCommon(modBus);
        LOGGER.info("Cinematic Weapon Wheel initialized (common, NeoForge).");
        //? if >= 1.21.10 {
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
        //?} else {
        if (FMLEnvironment.dist == Dist.CLIENT) {
        //?}
            CinematicWheelClient.init(modBus);
        }
    }
    *///?} elif forge {
    /*@SuppressWarnings("removal")
    public CinematicWheelMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        WheelConfig.get().save();
        WheelNetworkPayloads.registerCommon();
        LOGGER.info("Cinematic Weapon Wheel initialized (common, Forge).");
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CinematicWheelClient.init(modBus);
        }
    }
    *///?}
}

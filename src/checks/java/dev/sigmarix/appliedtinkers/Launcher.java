package dev.sigmarix.appliedtinkers;

import java.io.File;
import java.nio.file.*;
import cpw.mods.fml.server.FMLServerHandler;
import net.minecraft.init.Bootstrap;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraftforge.common.config.Configuration;
public class Launcher {
    public static void main(String[] args) {
        try {
            Thread.currentThread().setName("Server thread");
            Configuration ae = new Configuration(new File("config/AppliedEnergistics2/CustomRecipes.cfg"));
            ae.load();
            ae.get("general", "exportItemNames", false).set(false);
            ae.save();
            Bootstrap.func_151354_b();
            FMLServerHandler.instance().beginServerLoading(new DedicatedServer(new File(".")));
            FMLServerHandler.instance().finishServerLoading();
            Checks.verify();
            Files.write(Paths.get("passed.txt"), "OK".getBytes("UTF-8"));
            cpw.mods.fml.common.FMLCommonHandler.instance().exitJava(0,false);
        } catch (Throwable problem) {
            problem.printStackTrace();
            cpw.mods.fml.common.FMLCommonHandler.instance().exitJava(1,false);
        }
    }
}

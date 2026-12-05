package com.deadreckoning.command;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.role.RoleCommand;
import com.deadreckoning.sonar.FlareCommand;
import com.deadreckoning.wall.VoidWallCommand;
import com.deadreckoning.world.GameStartCommand;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CommandRegistrationHandler {
    private CommandRegistrationHandler() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        RoleCommand.register(event.getDispatcher());
        VoidWallCommand.register(event.getDispatcher());
        FlareCommand.register(event.getDispatcher());
        GameStartCommand.register(event.getDispatcher());
    }
}

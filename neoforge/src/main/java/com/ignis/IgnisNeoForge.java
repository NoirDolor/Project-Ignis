package com.ignis;

import com.ignis.command.IgnisCommands;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod("ignis")
public class IgnisNeoForge {
    public IgnisNeoForge(IEventBus modEventBus) {
        NeoForge.EVENT_BUS.addListener(IgnisNeoForge::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        IgnisCommands.registerAll(event.getDispatcher());
    }
}
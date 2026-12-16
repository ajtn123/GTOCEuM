// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.menu;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.level.storage.LevelResource;

import dev.gtoceum.core.GtoceumCore;

final class LastSession {
    private LastSession() {}

    private static Path file(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve("gtoceum-last-session.txt");
    }

    static void record(Minecraft mc) {
        var local = mc.getSingleplayerServer();
        var remote = mc.getCurrentServer();
        try {
            if (local != null) {
                var id = local.getWorldPath(LevelResource.ROOT).normalize().getFileName();
                Files.writeString(file(mc), "world:" + id);
            } else if (remote != null && !remote.isLan() && !remote.isRealm()) {
                Files.writeString(file(mc), "server:" + remote.ip);
            } else {
                Files.deleteIfExists(file(mc));
            }
        } catch (IOException ex) {
            GtoceumCore.LOGGER.warn("Cannot save last session", ex);
        }
    }

    // Only open direct children of saves or entries still present in Minecraft's server list.
    static Runnable resume(Minecraft mc, Screen parent) {
        var path = file(mc);
        if (!Files.isRegularFile(path)) return null;
        try {
            String entry = Files.readString(path);
            if (entry.startsWith("world:")) {
                String id = entry.substring(6);
                var base = mc.getLevelSource().getBaseDir().toAbsolutePath().normalize();
                if (base.equals(base.resolve(id).normalize().getParent()) && Path.of(id).getNameCount() == 1
                        && !Path.of(id).isAbsolute() && mc.getLevelSource().levelExists(id)) {
                    return () -> mc.createWorldOpenFlows().openWorld(id, () -> mc.setScreen(parent));
                }
            } else if (entry.startsWith("server:") && mc.allowsMultiplayer()) {
                var servers = new ServerList(mc);
                servers.load();
                var server = servers.get(entry.substring(7));
                if (server != null) return () -> ConnectScreen.startConnecting(parent, mc,
                        ServerAddress.parseString(server.ip), server, false, null);
            }
        } catch (IOException | IllegalArgumentException ex) {
            GtoceumCore.LOGGER.warn("Cannot read last session", ex);
        }
        return null;
    }
}

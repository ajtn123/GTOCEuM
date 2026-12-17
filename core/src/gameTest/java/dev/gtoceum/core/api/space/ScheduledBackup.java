// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

/** The normal FTB timer must take the snapshot after all persistence fixtures have been populated. */
final class ScheduledBackup {
    private static final String MARKER = "gtoceum-factory-ready.txt";

    static void await(MinecraftServer server) {
        if (!Boolean.getBoolean("gtoceum.verify.backup")) return;
        server.submit(() -> server.saveEverything(true, true, true)).join();
        var folder = Path.of("ftbbackups3");
        try {
            Files.writeString(server.getWorldPath(LevelResource.ROOT).resolve(MARKER), "ready");
            long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(3);
            while (server.isRunning() && System.nanoTime() < deadline) {
                if (Files.isDirectory(folder)) {
                    try (var files = Files.list(folder)) {
                        var done = files.filter(path -> path.toString().endsWith(".zip"))
                                .filter(ScheduledBackup::includesCheckpoint).findFirst();
                        if (done.isPresent()) {
                            GtoceumCore.LOGGER.info("Scheduled factory backup {}", done.get().getFileName());
                            return;
                        }
                    }
                }
                Thread.sleep(1000);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot inspect the scheduled factory backup", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for backup", ex);
        }
        throw new IllegalStateException("No FTB backup included the complete factory");
    }

    private static boolean includesCheckpoint(Path file) {
        try (var archive = new ZipFile(file.toFile())) {
            return archive.stream().anyMatch(entry -> entry.getName().replace('\\', '/').equals("world/" + MARKER));
        } catch (IOException stillWriting) {
            return false;
        }
    }
}

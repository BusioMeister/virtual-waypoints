package de.flyingfinger.glyphwork.pack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledWaypointPackTest {
    @Test
    void bundledPackIsPresentAndCanBeMerged(@TempDir Path temp) throws IOException {
        Path bundled = temp.resolve("bundled-waypoints-pack.zip");
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("bundled-waypoints-pack.zip")) {
            assertNotNull(input, "Plugin resource pack must be packaged in the JAR");
            Files.copy(input, bundled);
        }

        PackFiles generated = new PackFiles();
        generated.put("pack.mcmeta", "{\"pack\":{\"description\":\"Generated GUI pack\"}}");
        try (ZipFile source = new ZipFile(bundled.toFile())) {
            IncludedPack.Result result = IncludedPack.include(generated, source, Logger.getLogger("pack-test"));
            assertTrue(result.files() > 0);
        }

        assertTrue(generated.has("assets/minecraft/textures/gui/sprites/widget/button.png"));
        assertTrue(generated.has("assets/virtualwaypoints/font/ui.json"));
        assertTrue(generated.has("pack.mcmeta"));
    }
}

package com.ruling_0.materiallib.api;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.zip.ZipFile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.FallbackResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.util.ResourceLocation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

/// Tracks which resource domains carry override textures (see [ShapeIcons#overridePath]) in any pack serving them,
/// so the per-material override lookups can be skipped in a domain where none does. A pack that is neither a folder
/// nor a readable zip file is assumed to carry some. A domain's packs are scanned again whenever the resource manager
/// rebuilds them.
@SideOnly(Side.CLIENT)
final class OverrideTextures {

    private static final Map<String, Scan> SCANS = new Object2ObjectOpenHashMap<>();

    private OverrideTextures() {}

    /// Whether the override texture for icon `path` may exist on the item atlas, or the block atlas when `isItem` is
    /// false.
    static boolean mayExist(String path, boolean isItem) {
        IResourceManager manager = Minecraft.getMinecraft().getResourceManager();
        if (!(manager instanceof SimpleReloadableResourceManager simple)) return true;
        String domain = new ResourceLocation(path).getResourceDomain();
        if (!(simple.domainResourceManagers.get(domain) instanceof FallbackResourceManager packs)) return true;
        Scan scan = SCANS.get(domain);
        if (scan == null || scan.packs != packs) {
            scan = new Scan(packs, domain);
            SCANS.put(domain, scan);
        }
        return isItem ? scan.items : scan.blocks;
    }

    /// Whether any of one domain's packs carries item or block override textures.
    private static final class Scan {

        private final FallbackResourceManager packs;
        private final String itemsDir;
        private final String blocksDir;
        private boolean items;
        private boolean blocks;

        Scan(FallbackResourceManager packs, String domain) {
            this.packs = packs;
            itemsDir = "assets/" + domain + "/textures/items/" + ShapeIcons.OVERRIDE_DIR;
            blocksDir = "assets/" + domain + "/textures/blocks/" + ShapeIcons.OVERRIDE_DIR;
            for (Object pack : packs.resourcePacks) {
                File file = pack instanceof AbstractResourcePack abstractPack ? abstractPack.resourcePackFile : null;
                if (file == null) {
                    items = true;
                    blocks = true;
                }
                else if (file.isDirectory()) {
                    items |= new File(file, itemsDir).isDirectory();
                    blocks |= new File(file, blocksDir).isDirectory();
                }
                else {
                    scanZip(file);
                }
            }
        }

        private void scanZip(File file) {
            try (ZipFile zip = new ZipFile(file)) {
                zip.stream()
                    .forEach(entry -> {
                        items |= entry.getName().startsWith(itemsDir);
                        blocks |= entry.getName().startsWith(blocksDir);
                    });
            }
            catch (IOException e) {
                items = true;
                blocks = true;
            }
        }
    }
}

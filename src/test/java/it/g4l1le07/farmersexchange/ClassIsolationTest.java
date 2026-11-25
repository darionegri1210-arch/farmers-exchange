package it.g4l1le07.farmersexchange;

import static org.junit.jupiter.api.Assertions.assertTrue;

import it.g4l1le07.farmersexchange.market.MarketState;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Reads the compiled classes of the mod and checks who may mention whom. A class that names a
 * client-only class crashes a dedicated server when it loads; a class that names an optional mod
 * crashes the game when that mod is missing. These rules keep such names in the packages that
 * only load when it is safe.
 */
class ClassIsolationTest {
    private static final String MOD = "it/g4l1le07/farmersexchange/";

    /** Every class of the mod: internal name to the names in its constant pool. */
    private static final Map<String, Set<String>> CLASSES = new TreeMap<>();

    @BeforeAll
    static void readCompiledClasses() throws Exception {
        Path root = Path.of(MarketState.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String name = root.relativize(file).toString().replace('\\', '/').replace(".class", "");
                CLASSES.put(name, constantPoolStrings(Files.readAllBytes(file)));
            }
        }
        assertTrue(CLASSES.size() > 20, "compiled classes not found under " + root);
    }

    @Test
    void theCheckSeesRealReferencesAndIgnoresStringLiterals() {
        // otherwise the rules below could pass without looking at anything
        assertTrue(CLASSES.get(MOD + "client/PriceTooltip").stream().anyMatch(text -> text.contains("net/minecraft/client/")));
        assertTrue(CLASSES.get(MOD + "compat/sellingbin/SellingBinCompat").stream().anyMatch(text -> text.contains("com/wdiscute/")));
        assertTrue(CLASSES.get(MOD + "compat/ffb/FfbCompat").stream().anyMatch(text -> text.contains("net/blay09/")));
        assertTrue(CLASSES.get(MOD + "compat/ffb/client/MarketLockOverlay").stream()
                .anyMatch(text -> text.contains("net/blay09/mods/farmingforblockheads/client/")));
        // the plugin only holds class names and descriptors as strings, to look for them in bytecode
        assertTrue(CLASSES.get(MOD + "bootstrap/FarmersExchangeMixinPlugin").stream().noneMatch(text -> text.contains("com/wdiscute/")));
        assertTrue(CLASSES.get(MOD + "bootstrap/FarmersExchangeMixinPlugin").stream().noneMatch(text -> text.contains("net/minecraft/")));
    }

    @Test
    void clientOnlyClassesAreNamedOnlyInTheClientPackages() {
        assertOnlyIn(List.of("net/minecraft/client/", "com/mojang/blaze3d/", "net/neoforged/neoforge/client/",
                        "net/blay09/mods/farmingforblockheads/client/", "net/blay09/mods/balm/client/", "net/blay09/mods/balm/api/client/"),
                List.of(MOD + "client/", MOD + "compat/ffb/client/"));
    }

    @Test
    void farmingForBlockheadsIsNamedOnlyByItsCompatibilityCode() {
        assertOnlyIn(List.of("net/blay09/"), List.of(MOD + "compat/ffb/", MOD + "mixin/ffb/"));
    }

    @Test
    void sellingBinIsNamedOnlyByItsCompatibilityCode() {
        assertOnlyIn(List.of("com/wdiscute/", "net/nikdo53/"),
                List.of(MOD + "compat/sellingbin/", MOD + "mixin/sellingbin/"));
    }

    @Test
    void sereneSeasonsIsNamedOnlyByTheBridge() {
        assertOnlyIn(List.of("sereneseasons/", "glitchcore/"), List.of(MOD + "season/SereneSeasonsBridge"));
    }

    @Test
    void vineryIsNeverNamed() {
        // Read by reflection only: a Vinery update that moves a class must not stop the game from starting.
        assertOnlyIn(List.of("net/satisfy/"), List.of());
    }

    @Test
    void mixinPluginStaysFreeOfGameClasses() {
        // It runs before Minecraft is loaded.
        List<String> offenders = new ArrayList<>();
        CLASSES.forEach((name, strings) -> {
            if (name.startsWith(MOD + "bootstrap/")) {
                strings.stream().filter(text -> text.contains("net/minecraft/")).forEach(text -> offenders.add(name + " -> " + text));
            }
        });
        assertTrue(offenders.isEmpty(), "the mixin plugin names game classes:\n" + String.join("\n", offenders));
    }

    private static void assertOnlyIn(List<String> forbidden, List<String> allowedPrefixes) {
        List<String> offenders = new ArrayList<>();
        CLASSES.forEach((name, strings) -> {
            if (allowedPrefixes.stream().anyMatch(name::startsWith)) {
                return;
            }
            for (String text : strings) {
                for (String prefix : forbidden) {
                    if (text.contains(prefix)) {
                        offenders.add(name + " -> " + text);
                    }
                }
            }
        });
        assertTrue(offenders.isEmpty(), "classes outside " + allowedPrefixes + " name " + forbidden + ":\n" + String.join("\n", offenders));
    }

    /**
     * The names a class file really refers to: the UTF-8 entries of its constant pool (class
     * names, descriptors, signatures) minus plain string literals. A string such as the class name
     * the mixin plugin looks for in bytecode never loads that class, so it does not count.
     */
    private static Set<String> constantPoolStrings(byte[] bytes) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        in.readInt(); // magic
        in.readUnsignedShort(); // minor version
        in.readUnsignedShort(); // major version
        int count = in.readUnsignedShort();
        String[] utf8 = new String[count];
        Set<Integer> literals = new HashSet<>();
        Set<Integer> classNames = new HashSet<>();
        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> utf8[i] = in.readUTF();
                case 7 -> classNames.add(in.readUnsignedShort());
                case 8 -> literals.add(in.readUnsignedShort());
                case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipNBytes(4);
                case 5, 6 -> {
                    in.skipNBytes(8);
                    i++; // longs and doubles take two slots
                }
                case 16, 19, 20 -> in.skipNBytes(2);
                case 15 -> in.skipNBytes(3);
                default -> throw new IOException("unknown constant pool tag " + tag);
            }
        }
        Set<String> names = new HashSet<>();
        for (int i = 1; i < count; i++) {
            boolean onlyALiteral = literals.contains(i) && !classNames.contains(i);
            if (utf8[i] != null && !onlyALiteral) {
                names.add(utf8[i]);
            }
        }
        return names;
    }
}

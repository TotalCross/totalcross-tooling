// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.sdk;

import java.io.*;
import java.lang.reflect.*;
import com.totalcross.tooling.compatibility.JavaCompatibilityPolicy;
import com.totalcross.tooling.deploy.DeployPlatform;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/**
 * Inspects SDK files without initialization. Mirrors the Preview 12 contract. Never put project entries
 * on the probe JVM classpath or follow a manifest Class-Path during inspection.
 */
public final class SdkInspector extends ClassLoader {
    private static final String MAVEN = "META-INF/maven/com.totalcross/totalcross-sdk/pom.";
    private static final List<String> MARKERS = List.of("tc/preview/PreviewBootstrap.class",
        "tc/preview/PreviewSession.class", "totalcross/ui/MainWindow.class", "totalcross/ui/Control.class");
    private static final Pattern VERSION = Pattern.compile(
        "(0|[1-9][0-9]*)[.](0|[1-9][0-9]*)[.](0|[1-9][0-9]*)(?:[-+][A-Za-z0-9][A-Za-z0-9.+_-]*)?");
    private final JarFile jar;

    private SdkInspector(JarFile jar) {
        super(getPlatformClassLoader());
        this.jar = jar;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private static JarFile open(Path p) throws IOException {
        return new JarFile(p.toFile(), true, JarFile.OPEN_READ, Runtime.version());
    }

    private static Path discover(Collection<Path> paths) throws IOException {
        Path found = null;
        Set<Path> seen = new HashSet<>();
        for (Path p : paths) {
            if (Files.isDirectory(p)) {
                for (String marker : MARKERS) require(!Files.isRegularFile(p.resolve(marker)),
                    "SDK classes in " + p.getFileName() + " shadow the SDK. Remove duplicate classes and use one SDK JAR.");
                continue;
            }
            if (!Files.isRegularFile(p)) {
                require(!p.toString().toLowerCase(Locale.ROOT).endsWith(".jar"),
                    "Missing runtime JAR " + p.getFileName() + ". Restore dependencies and refresh Java.");
                continue; // Java output directories may not exist until the first build.
            }
            if (!p.toString().toLowerCase(Locale.ROOT).endsWith(".jar") && !p.toString().endsWith(".zip")) continue;
            if (!seen.add(p.toRealPath())) continue;
            try (JarFile file = open(p)) {
                if (file.getEntry(MAVEN + "xml") == null && file.getEntry(MAVEN + "properties") == null
                        && MARKERS.stream().noneMatch(m -> file.getEntry(m) != null)) continue;
            } catch (IOException e) {
                throw new IOException("Unreadable runtime JAR " + p.getFileName() + ". Restore or rebuild it.", e);
            }
            if (found != null) throw new IllegalArgumentException(
                "Conflicting TotalCross SDK entries " + found.getFileName() + " and " + p.getFileName() + ". Keep only one SDK on the runtime path.");
            found = p;
        }
        return found;
    }

    private byte[] bytes(String name, int limit) throws IOException {
        var entry = jar.getJarEntry(name);
        if (entry == null) throw new FileNotFoundException(name);
        require(entry.getSize() >= 0 && entry.getSize() <= limit, "Invalid SDK entry size for " + name);
        try (InputStream in = jar.getInputStream(entry)) {
            return in.readNBytes(limit + 1);
        }
    }

    // A truncated payload can still have a readable central directory. Check
    // the selected archive once, including resources not loaded by reflection.
    private void checkArchive() throws IOException {
        Set<String> names = new HashSet<>();
        var entries = jar.entries();
        long remaining = 256L * 1024 * 1024;
        byte[] buffer = new byte[32768];
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            require(names.add(entry.getName()), "Duplicate SDK entry. Rebuild the SDK JAR.");
            var crc = new CRC32();
            try (InputStream in = jar.getInputStream(entry)) {
                for (int n; (n = in.read(buffer)) >= 0;) {
                    remaining -= n;
                    require(remaining >= 0, "SDK exceeds the 256 MiB inspection limit.");
                    crc.update(buffer, 0, n);
                }
            }
            require(crc.getValue() == entry.getCrc(), "Corrupt SDK entry. Restore or rebuild the JAR.");
        }
    }

    private static String child(Element project, String key) {
        String value = null;
        for (var n = project.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!key.equals(n.getNodeName())) continue;
            require(value == null, "Ambiguous SDK POM " + key);
            value = n.getTextContent().trim();
        }
        return value;
    }

    private static String coordinate(String group, String artifact, String version) {
        require("com.totalcross".equals(group) && "totalcross-sdk".equals(artifact) && version != null,
            "Expected com.totalcross:totalcross-sdk with a concrete version. Check the embedded Maven metadata.");
        return version;
    }

    private String version(String hint) throws Exception {
        Set<String> versions = new HashSet<>();
        if (jar.getEntry(MAVEN + "properties") != null) {
            Properties p = new Properties();
            p.load(new ByteArrayInputStream(bytes(MAVEN + "properties", 65536)));
            versions.add(coordinate(p.getProperty("groupId"), p.getProperty("artifactId"), p.getProperty("version")));
        }
        if (jar.getEntry(MAVEN + "xml") != null) {
            var factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var project = factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes(MAVEN + "xml", 1048576)))
                .getDocumentElement();
            require(project.getNodeName().equals("project"), "Invalid SDK POM. Rebuild the SDK.");
            versions.add(coordinate(child(project, "groupId"), child(project, "artifactId"), child(project, "version")));
        }
        if (jar.getManifest() != null) {
            var attributes = jar.getManifest().getMainAttributes();
            String title = attributes.getValue("Implementation-Title");
            String version = attributes.getValue("Implementation-Version");
            if (("TotalCross SDK".equals(title) || "totalcross-sdk".equals(title)) && version != null) versions.add(version);
        }
        if (versions.isEmpty() && hint != null) versions.add(hint);
        require(versions.size() == 1, "Missing or conflicting SDK metadata. Rebuild with a versioned embedded Maven POM.");
        String value = versions.iterator().next();
        var parts = VERSION.matcher(value);
        require(value.length() <= 128 && parts.matches(), "Invalid SDK version. Use a numeric release with an optional qualifier.");
        if (hint != null && !hint.equals(value)) {
            System.getLogger(SdkInspector.class.getName()).log(System.Logger.Level.WARNING,
                "SDK metadata differs from the requested version. Using embedded SDK " + value);
        }
        return value;
    }

    @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
        try {
            byte[] data = bytes(name.replace('.', '/') + ".class", 8388608);
            return defineClass(name, data, 0, data.length);
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
    }

    private static void method(Class<?> owner, String name, boolean isStatic, Class<?> result, Class<?>... args)
            throws ReflectiveOperationException {
        Method m = owner.getMethod(name, args);
        require(Modifier.isPublic(owner.getModifiers()) && Modifier.isStatic(m.getModifiers()) == isStatic
            && result == m.getReturnType(), "Incompatible signature for " + owner.getName() + "." + name);
    }

    private void contract() throws ReflectiveOperationException {
        Class<?> session = loadClass("tc.preview.PreviewSession");
        Class<?> sink = loadClass("tc.preview.PreviewFrameSink");
        Class<?> frame = loadClass("tc.preview.PreviewFrame");
        require(sink.isInterface(), "PreviewFrameSink must be an interface");
        method(loadClass("tc.preview.PreviewBootstrap"), "start", true, session, String.class, String[].class, ClassLoader.class, sink);
        method(sink, "present", false, void.class, frame);
        method(session, "resize", false, void.class, int.class, int.class, double.class);
        method(session, "pointer", false, void.class, int.class, int.class, int.class, boolean.class);
        method(session, "key", false, void.class, int.class, boolean.class, int.class);
        method(session, "close", false, void.class);
        for (String name : List.of("getWidth", "getHeight", "getStride")) method(frame, name, false, int.class);
        method(frame, "getDensity", false, double.class);
        method(frame, "copyPixels", false, int[].class);
        Class<?> window = loadClass("totalcross.ui.MainWindow");
        method(window, "getMainWindow", true, window);
        method(loadClass("totalcross.ui.Window"), "repaintActiveWindows", true, void.class);
        loadClass("totalcross.ui.Control");
        loadClass("totalcross.ui.Container");
        // The worker chooses show(String) or the launcher adapter from the actual
        // session instance. Its private fields cannot be inferred from the interface.
    }

    public record Selection(Path jar, String version) {}

    /** Absence is permitted for a project model without a configured SDK. */
    public static Optional<Selection> find(Collection<Path> classpath, String versionHint) throws IOException {
        Path selected = discover(classpath);
        if (selected == null) return Optional.empty();
        return Optional.of(inspect(selected, versionHint));
    }

    public static Selection select(Collection<Path> classpath, String versionHint) throws IOException {
        return find(classpath, versionHint).orElseThrow(() -> new IOException(
                "No TotalCross SDK found. Add com.totalcross:totalcross-sdk or one local SDK JAR."));
    }

    private static Selection inspect(Path path, String hint) throws IOException {
        try (JarFile file = open(path)) {
            SdkInspector probe = new SdkInspector(file);
            probe.checkArchive();
            String version = probe.version(hint);
            // Only link types after reading the identity. Do not initialize SDK code.
            for (String name : List.of("totalcross.ui.MainWindow", "totalcross.ui.Control")) {
                require(Modifier.isPublic(probe.loadClass(name).getModifiers()), "Incompatible SDK type " + name);
            }
            return new Selection(path, version);
        } catch (Exception | LinkageError e) {
            throw new IOException("Invalid TotalCross SDK " + path.getFileName()
                    + ". Check the JAR, its version and required classes: " + e.getMessage(), e);
        }
    }

    public static void validatePreview(Selection sdk) throws IOException {
        if (JavaCompatibilityPolicy.usesJdk11(sdk.version())) {
            throw new IOException("Live Preview requires TotalCross SDK 7.3.0 or later.");
        }
        try (JarFile file = open(sdk.jar())) {
            new SdkInspector(file).contract();
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException e) {
            throw new IOException("Missing or incompatible Live Preview API in SDK "
                    + sdk.version() + ": " + e.getMessage(), e);
        }
    }

    private static void compatible(Selection selected, Selection other, boolean explicit) throws IOException {
        String a = selected.version(), b = other.version();
        boolean sameGeneration = a.substring(0, a.indexOf('.')).equals(b.substring(0, b.indexOf('.')))
                && JavaCompatibilityPolicy.usesJdk11(a) == JavaCompatibilityPolicy.usesJdk11(b);
        if (!sameGeneration || (!explicit && !a.equals(b))) {
            throw new IOException("SDK " + a + " cannot use distribution " + b
                    + ". Set totalcrossHome to a compatible distribution.");
        }
        try (JarFile left = open(selected.jar()); JarFile right = open(other.jar())) {
            for (String key : List.of("TotalCross-Runtime-ABI", "TotalCross-Converter-ABI", "TotalCross-TCZ-Format")) {
                String x = attribute(left, key), y = attribute(right, key);
                if (x != null && y != null && !x.equals(y)) {
                    throw new IOException("Incompatible " + key + " between SDKs " + a + " and " + b
                            + ". Use matching Java and native artifacts.");
                }
            }
        }
        if (!a.equals(b) || Files.mismatch(selected.jar(), other.jar()) != -1) {
            System.getLogger(SdkInspector.class.getName()).log(System.Logger.Level.WARNING,
                    "Mixing different SDK builds: project " + a + ", distribution or explicit deployer " + b
                    + ". Verify the native resources for this development build.");
        }
    }

    private static String attribute(JarFile file, String key) throws IOException {
        return file.getManifest() == null ? null : file.getManifest().getMainAttributes().getValue(key);
    }

    private static void checkResources(Path home, Collection<DeployPlatform> platforms) throws IOException {
        if (platforms.isEmpty()) return;
        Path vm = home.resolve("dist/vm");
        List<String> required = new ArrayList<>(List.of("TCUI.tcz", "TCFont.tcz",
                "tc.base.lang.tcz", "tc.base.misc.tcz", "tc.base.util.tcz"));
        for (DeployPlatform platform : platforms) {
            switch (platform) {
                case LINUX_ARM -> required.addAll(List.of("linux_arm/libtcvm.so", "linux_arm64/libtcvm.so"));
                case LINUX -> required.add("linux/libtcvm.so");
                case MACOS -> required.add("macos/libtcvm.dylib");
                case WIN32 -> required.add("win32/tcvm.dll");
                case ANDROID -> required.add("android/TotalCross.aab");
                case IOS -> required.add("ios/TotalCross.ipa");
            }
        }
        for (String name : required) {
            if (!Files.isRegularFile(vm.resolve(name)) || Files.size(vm.resolve(name)) == 0) {
                throw new IOException("Missing native SDK resource dist/vm/" + name
                        + ". Point totalcrossHome at a complete SDK distribution.");
            }
        }
    }

    /** Deployer first, then support JARs. Callers append the app and non-SDK dependencies. */
    public static List<Path> deployClasspath(Selection sdk, Path home, Path deploySdkJar,
            boolean explicitHome, Collection<DeployPlatform> platforms) throws IOException {
        Path dist = home.resolve("dist");
        Path installed = dist.resolve("totalcross-sdk.jar");
        if (!Files.isRegularFile(installed)) {
            throw new IOException("Missing dist/totalcross-sdk.jar. Set totalcrossHome to a complete distribution.");
        }
        Selection nativeSdk = inspect(installed, explicitHome ? sdk.version() : null);
        compatible(sdk, nativeSdk, explicitHome);
        Selection deployer = deploySdkJar == null ? sdk : inspect(deploySdkJar, sdk.version());
        if (deploySdkJar != null) {
            compatible(sdk, deployer, true);
            compatible(deployer, nativeSdk, true);
        }
        try (JarFile file = open(deployer.jar())) {
            method(new SdkInspector(file).loadClass("tc.Deploy"), "main", true, void.class, String[].class);
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException e) {
            throw new IOException("Missing tc.Deploy.main(String[]). Select a compatible deploySdkJar.", e);
        }
        try (JarFile file = open(deployer.jar())) {
            if (file.getEntry("tc/tools/provenance/BuildIdentity.class") != null) {
                for (String key : List.of("TotalCross-Build-Identity-Version", "TotalCross-Build-ID",
                        "TotalCross-Source-Tree", "TotalCross-TCZ-Format", "TotalCross-Converter-ABI",
                        "TotalCross-Runtime-ABI")) {
                    String value = attribute(file, key);
                    if (value == null || value.isBlank()) {
                        throw new IOException("SDK converter requires " + key
                                + " for TCZ generation. Build the complete SDK JAR or configure deploySdkJar.");
                    }
                }
            }
        }
        if (!JavaCompatibilityPolicy.usesJdk11(sdk.version())) checkResources(home, platforms);
        List<Path> result = new ArrayList<>();
        result.add(deployer.jar());
        Path libs = dist.resolve("libs");
        if (Files.isDirectory(libs)) {
            try (var files = Files.list(libs)) {
                for (Path lib : files.sorted().toList()) {
                    String name = lib.getFileName().toString();
                    if (!name.endsWith(".jar") || name.equals("totalcross-runtime-java.jar")) continue;
                    if (discover(List.of(lib)) != null) {
                        throw new IOException("Duplicate SDK in dist/libs: " + name);
                    }
                    result.add(lib);
                }
            }
        }
        return List.copyOf(result);
    }
}

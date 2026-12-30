// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/**
 * Extension-only preflight for the resolved runtime. Never put project entries
 * on the probe JVM classpath or follow a manifest Class-Path during inspection.
 */
public final class PreviewSdkProbe extends ClassLoader {
    private static final String MAVEN = "META-INF/maven/com.totalcross/totalcross-sdk/pom.";
    private static final List<String> MARKERS = List.of("tc/preview/PreviewBootstrap.class",
        "tc/preview/PreviewSession.class", "totalcross/ui/MainWindow.class", "totalcross/ui/Control.class");
    private static final Pattern VERSION = Pattern.compile(
        "(0|[1-9][0-9]*)[.](0|[1-9][0-9]*)[.](0|[1-9][0-9]*)(?:[-+][A-Za-z0-9][A-Za-z0-9.+_-]*)?");
    private final JarFile jar;

    private PreviewSdkProbe(JarFile jar) {
        super(getPlatformClassLoader());
        this.jar = jar;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private static JarFile open(Path p) throws IOException {
        return new JarFile(p.toFile(), true, JarFile.OPEN_READ, Runtime.version());
    }

    private static Path discover(String[] paths) throws IOException {
        Path found = null;
        Set<Path> seen = new HashSet<>();
        for (String entry : paths) {
            Path p = Path.of(entry);
            if (Files.isDirectory(p)) {
                for (String marker : MARKERS) require(!Files.isRegularFile(p.resolve(marker)),
                    "SDK classes in " + p + " shadow the SDK. Remove duplicate classes and use one SDK JAR.");
                continue;
            }
            if (!Files.isRegularFile(p)) {
                require(!entry.toLowerCase(Locale.ROOT).endsWith(".jar"),
                    "Missing runtime JAR " + p.getFileName() + ". Restore dependencies and refresh Java.");
                continue; // Java output directories may not exist until the first build.
            }
            if (!seen.add(p.toRealPath())) continue;
            try (JarFile file = open(p)) {
                if (file.getEntry(MAVEN + "xml") == null && file.getEntry(MAVEN + "properties") == null
                        && MARKERS.stream().noneMatch(m -> file.getEntry(m) != null)) continue;
            } catch (IOException e) {
                throw new IOException("Unreadable runtime JAR " + p.getFileName() + ". Restore or rebuild it.", e);
            }
            if (found != null) throw new IllegalArgumentException(
                "Conflicting TotalCross SDK entries " + found + " and " + p + ". Keep only one SDK on the runtime path.");
            found = p;
        }
        require(found != null, "No TotalCross SDK found. Add com.totalcross:totalcross-sdk 7.3.0 or later and refresh Java.");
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

    private String version() throws Exception {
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
        require(versions.size() == 1, "Missing or conflicting SDK metadata. Rebuild with a versioned embedded Maven POM.");
        String value = versions.iterator().next();
        var parts = VERSION.matcher(value);
        require(value.length() <= 128 && parts.matches(), "Invalid SDK version. Use a numeric release with an optional qualifier.");
        int major = Integer.parseInt(parts.group(1));
        require(major > 7 || major == 7 && Integer.parseInt(parts.group(2)) >= 3,
            "TotalCross SDK " + value + " is too old. Upgrade to 7.3.0 or later.");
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

    public static void main(String[] args) {
        try {
            String input = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
            Path path = discover(input.split("\\x00"));
            try (JarFile sdk = open(path)) {
                var probe = new PreviewSdkProbe(sdk);
                probe.checkArchive();
                String version = probe.version();
                probe.contract();
                System.out.write((version + "\n" + path).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception | LinkageError e) {
            String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (e instanceof ReflectiveOperationException || e instanceof LinkageError) {
                detail = "Missing or incompatible SDK API " + detail;
            }
            detail = detail.replaceAll("[\\p{Cntrl}]+", " ").strip();
            if (!detail.endsWith(".")) detail += ".";
            System.err.println("Live Preview SDK check failed: " + detail +
                " Check the runtime classpath and use a compatible SDK (7.3.0+).");
            System.exit(1);
        }
    }
}

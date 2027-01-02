import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.jar.*;
import javax.tools.*;

/** Build both projects from source using JDK 21. All outputs stay in build/. */
public class Build {
    static final Path OUT = Path.of("build").toAbsolutePath();
    static final Path CACHE = Path.of(".spree-deps").toAbsolutePath();
    static final String SERVER = "https://api.purpurmc.org/v2/purpur/1.21.11/2568/download";
    static final String SERVER_HASH = "ee199511bf0a970ee8459fe3a351703fec37293f00bc2de1c5cb746c7e4acc34";
    static final String VANILLA = "https://piston-data.mojang.com/v1/objects/64bb6d763bed0a9f1d632ec347938594144943ed/server.jar";
    static final String VANILLA_HASH = "f83b8e093865806f931c7e34aae41b177d4c076335263dd124c75d6d65dd1726";
    static final String MAPPED_HASH = "34ad0d95aa1210df89def3b344bd57d09a2fe497156876772103baea96d8df21";

    static String sha(Path path) throws Exception {
        var md = MessageDigest.getInstance("SHA-256");
        try (var stream = new DigestInputStream(Files.newInputStream(path), md)) {
            stream.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(md.digest());
    }

    static void fetch(String address, String expected, Path file) throws Exception {
        if (!Files.exists(file)) {
            Files.createDirectories(file.getParent());
            var tmp = Files.createTempFile(file.getParent(), "fetch", ".tmp");
            try {
                System.out.println("Downloading " + address);
                var connection = URI.create(address).toURL().openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(90000);
                connection.setRequestProperty("User-Agent", "SpreeRecoveryBuild/1.0");
                try (var stream = connection.getInputStream()) {
                    Files.copy(stream, tmp, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    System.err.println("Java download failed. Trying curl for the same URL.");
                    int exit = new ProcessBuilder("curl", "--fail","--location","--silent","--show-error",
                        "--max-time","240","--output", tmp.toString(),address).inheritIO().start().waitFor();
                    if (exit != 0) throw e;
                }
                if (!expected.equals(sha(tmp))) throw new IOException("Checksum mismatch for " + address);
                Files.move(tmp, file);
            } finally { Files.deleteIfExists(tmp); }
        }
        if (!expected.equals(sha(file))) throw new IOException("Check or remove mismatched cache file " + file);
    }

    static Path prepare() throws Exception {
        fetch(SERVER, SERVER_HASH, CACHE.resolve("purpur.jar"));
        fetch(VANILLA, VANILLA_HASH, CACHE.resolve("cache/mojang_1.21.11.jar"));
        Path mapped = CACHE.resolve("versions/1.21.11/purpur-1.21.11.jar");
        if (!Files.isRegularFile(mapped) || !Files.isDirectory(CACHE.resolve("libraries"))) {
            String exe = File.separatorChar == '\\' ? "java.exe" : "java";
            var java = Path.of(System.getProperty("java.home"), "bin", exe);
            int exit = new ProcessBuilder(java.toString(), "-Dpaperclip.patchonly=true","-jar","purpur.jar")
                .directory(CACHE.toFile()).inheritIO().start().waitFor();
            if (exit != 0) throw new IOException("Purpur dependency preparation failed");
        }
        if (!MAPPED_HASH.equals(sha(mapped))) throw new IOException("Unexpected mapped server JAR");
        return CACHE;
    }

    static List<Path> files(Path root, String suffix) throws IOException {
        try(var entries = Files.walk(root)) {
            return entries.filter(Files::isRegularFile).filter(p->p.toString().endsWith(suffix)).sorted().toList();
        }
    }

    static Path compile(Path dir, Path src, List<Path> deps) throws Exception {
        var output = Files.createTempDirectory(dir, "classes-");
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IOException("Use a full JDK 21 installation");
        try(var fm = compiler.getStandardFileManager(null,null,java.nio.charset.StandardCharsets.UTF_8)){
            fm.setLocationFromPaths(StandardLocation.CLASS_PATH, deps);
            fm.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(output));
            var inputs = fm.getJavaFileObjectsFromPaths(files(src,".java"));
            var options = List.of("-source","21","-target","21","-g","-proc:none","-encoding","UTF-8");
            if (!compiler.getTask(null, fm, null, options, null, inputs).call())
                throw new IOException("Failed to compile " + src);
        }
        return output;
    }

    static void pack(Path jar, Path classes, Path resources) throws Exception {
        var archive = Files.createTempFile(OUT,"pack-", ".tmp");
        try (var out = new JarOutputStream(Files.newOutputStream(archive))) {
            for (Path root:List.of(resources,classes)) {
                for (Path file : files(root,"")) {
                    String name=root.relativize(file).toString().replace(File.separatorChar,'/');
                    var entry=new JarEntry(name);
                    entry.setTime(0);
                    out.putNextEntry(entry);
                    Files.copy(file,out);
                    out.closeEntry();
                }
            }
        }
        Files.move(archive,jar,StandardCopyOption.REPLACE_EXISTING);
        System.out.println("Built " + jar);
    }

    static void test(Path classes, Path jar, List<Path> deps, String main) throws Exception {
        var cp = new ArrayList<>(List.of(classes,jar));
        cp.addAll(deps);
        var urls = new ArrayList<URL>();
        for (var entry : cp) urls.add(entry.toUri().toURL());
        try(var loader = new URLClassLoader(urls.toArray(URL[]::new),ClassLoader.getPlatformClassLoader())){
            loader.loadClass(main).getMethod("main",String[].class).invoke(null,(Object)new String[0]);
        }
    }

    static void build(String name, String version, String check, List<Path> deps, boolean tests) throws Exception {
        Path module = Path.of(name,"src");
        Path work = Files.createTempDirectory(OUT, name+"-");
        try {
            var classes = compile(work,module.resolve("main/java"),deps);
            var jar = OUT.resolve(name+"-"+version+"-recovered.jar");
            pack(jar,classes,module.resolve("main/resources"));
            if (tests) {
                var testDeps = new ArrayList<>(deps);
                testDeps.add(jar);
                var checks = compile(work,module.resolve("test/java"),testDeps);
                test(checks,jar,deps,check);
            }
        } finally {
            try(var paths=Files.walk(work)) {
                for(Path p:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (Runtime.version().feature()!=21) throw new IOException("Please select JDK 21");
        if (!Files.isRegularFile(Path.of("SpreeCore/src/main/resources/plugin.yml")))
            throw new IOException("Run from the extracted directory containing Build.java");
        boolean tests=false;
        Path server=null;
        for(int i=0;i<args.length;i++) {
            if ("--test".equals(args[i])) tests=true;
            else if ("--server".equals(args[i]) && i+1<args.length) server=Path.of(args[++i]).toAbsolutePath();
            else throw new IllegalArgumentException("Usage: java Build.java [--test] [--server <directory>]");
        }
        if (server==null) server=prepare();
        var deps = new ArrayList<>(files(server.resolve("libraries"),".jar"));
        deps.addAll(files(server.resolve("versions/1.21.11"),".jar"));
        Files.createDirectories(OUT);
        build("SpreeCore","3.115","dev.howluma.spreecore.CoreChecks",deps,tests);
    }
}

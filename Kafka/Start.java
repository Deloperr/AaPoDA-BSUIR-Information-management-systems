import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;

class Start {
    private static final Path RUNTIME = Path.of(".runtime").toAbsolutePath();
    private static final String JAVA = ProcessHandle.current().info().command()
            .orElseThrow(() -> new IllegalStateException("Cannot locate Java executable"));

    public static void main(String[] args) throws Exception {
        if (Runtime.version().feature() < 19) throw new IllegalArgumentException("Use JDK 19 or newer");
        if (args.length == 0) {
            System.out.print("Enter: local demo. 1/2/3: network broker number. ");
            String choice = new Scanner(System.in).nextLine().strip();
            args = new String[]{choice.isEmpty() ? "demo" : choice};
        }
        if (args.length == 4 && args[0].equals("init")) {
            for (int i = 1; i < args.length; i++) {
                if (!args[i].matches("[a-zA-Z0-9][a-zA-Z0-9.-]*")) throw new IllegalArgumentException("Invalid host: " + args[i]);
            }
            if (Set.copyOf(Arrays.asList(args).subList(1, 4)).size() != 3) {
                throw new IllegalArgumentException("Enter three distinct broker hosts");
            }
            Path config = Path.of("cluster.properties");
            List<String> hosts = Arrays.asList(args).subList(1, 4);
            try {
                writeConfig(config, String.join(",", hosts));
                System.out.println("Created cluster.properties.");
            } catch (FileAlreadyExistsException exists) {
                var existing = new Properties();
                try (var reader = Files.newBufferedReader(config)) {
                    existing.load(reader);
                }
                List<String> existingHosts = Arrays.stream(existing.getProperty("hosts", "").split(",", -1))
                        .map(String::strip).toList();
                if (!hosts.equals(existingHosts)) {
                    System.err.println("cluster.properties already exists with different hosts. Check the hosts entry on broker 1 before copying the file.");
                    System.exit(1);
                }
                if (!existing.getProperty("cluster.id", "").matches("[A-Za-z0-9_-]{22}")
                        || !existing.getProperty("token", "").matches("[a-f0-9]{48}")) {
                    System.err.println("cluster.properties has an invalid cluster ID or token. Restore the configuration from broker 1.");
                    System.exit(1);
                }
                System.out.println("Reusing cluster.properties with the same broker addresses.");
            }
            System.out.println("Copy cluster.properties to all three broker computers. Keep the token with the operators.");
            return;
        }
        boolean prepare = args.length == 1 && args[0].equals("prepare");
        boolean demo = args.length == 1 && args[0].equals("demo");
        if (!prepare && !demo && (args.length != 1 || !args[0].matches("[1-3]"))) {
            throw new IllegalArgumentException("java Start.java demo|1|2|3|prepare or java Start.java init IP1 IP2 IP3");
        }
        if (!prepare && !demo && !Files.isRegularFile(Path.of("cluster.properties"))) {
            System.err.println("Local demo: java Start.java demo\nNetwork setup: java Start.java init IP1 IP2 IP3 on computer 1");
            System.exit(1);
        }

        Path maven = maven();
        run(List.of(JAVA, "-Dmaven.home=" + maven, "-Dclassworlds.conf=" + maven.resolve("bin/m2.conf"),
                "-Dmaven.multiModuleProjectDirectory=" + Path.of("").toAbsolutePath(), "-cp", jars(maven.resolve("boot")),
                "org.codehaus.plexus.classworlds.launcher.Launcher", "-B", "-ntp", "-C",
                "-Dmaven.repo.local=" + RUNTIME.resolve("maven-cache"), "clean", "compile",
                "dependency:copy-dependencies", "-DincludeScope=runtime"));
        if (prepare) return;
        String classpath = Path.of("target/classes").toAbsolutePath() + File.pathSeparator
                + jars(Path.of("target/dependency"));
        if (demo) {
            demo(classpath);
        } else {
            run(List.of(JAVA, "-cp", classpath, "KafkaLab", args[0]));
        }
    }

    private static void writeConfig(Path path, String hosts) throws IOException {
        var random = new SecureRandom();
        byte[] secret = new byte[24];
        byte[] cluster = new byte[16];
        random.nextBytes(secret);
        random.nextBytes(cluster);
        Files.writeString(path, "hosts=" + hosts
                + "\ncluster.id=" + Base64.getUrlEncoder().withoutPadding().encodeToString(cluster)
                + "\ntoken=" + HexFormat.of().formatHex(secret) + "\n", StandardOpenOption.CREATE_NEW);
    }

    private static void demo(String classpath) throws Exception {
        Path directory = RUNTIME.resolve("demo");
        Files.createDirectories(directory);
        try (var lockFile = FileChannel.open(directory.resolve("run.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = lockFile.tryLock()) {
            if (lock == null) throw new IOException("The local demo is already running on http://127.0.0.1:18080/");
            Path config = directory.resolve("cluster.properties");
            if (Files.notExists(config)) writeConfig(config, "127.0.0.1,127.0.0.1,127.0.0.1");
            System.out.println("Local panel: http://127.0.0.1:18080/");
            var children = new ArrayList<Process>();
            Thread stop = new Thread(() -> stopDemo(children));
            Runtime.getRuntime().addShutdownHook(stop);
            try {
                for (int id = 1; id <= 3; id++) {
                    var command = List.of(JAVA, "-cp", classpath, "KafkaLab", Integer.toString(id), "demo");
                    synchronized (children) {
                        children.add(new ProcessBuilder(command).directory(directory.toFile())
                                .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                                .redirectError(ProcessBuilder.Redirect.INHERIT).start());
                    }
                }
                Process first = (Process) CompletableFuture.anyOf(children.stream().map(Process::onExit)
                        .toArray(CompletableFuture[]::new)).get();
                throw new IOException("Demo process exited with status " + first.exitValue() + ". Check the output above.");
            } finally {
                stopDemo(children);
                Runtime.getRuntime().removeShutdownHook(stop);
            }
        }
    }

    private static void stopDemo(List<Process> children) {
        synchronized (children) {
            for (Process child : children) {
                try { child.getOutputStream().close(); }
                catch (IOException ignored) { }
            }
            try {
                CompletableFuture.allOf(children.stream().map(Process::onExit)
                        .toArray(CompletableFuture[]::new)).get(20, TimeUnit.SECONDS);
            } catch (Exception error) {
                children.stream().filter(Process::isAlive).forEach(Process::destroyForcibly);
            }
        }
    }

    private static Path maven() throws Exception {
        Path home = RUNTIME.resolve("apache-maven-3.9.11");
        if (Files.exists(home.resolve("bin/m2.conf"))) return home;
        Files.createDirectories(RUNTIME);
        Path zip = Files.createTempFile(RUNTIME, "maven-", ".zip");
        String url = "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip";
        try {
            downloadMaven(URI.create(url), zip);
            String expected = "03e2d65d4483a3396980629f260e25cac0d8b6f7f2791e4dc20bc83f9514db8d0f05b0479e699a5f34679250c49c8e52e961262ded468a20de0be254d8207076";
            String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(Files.readAllBytes(zip)));
            if (!actual.equals(expected)) throw new IOException("Maven SHA-512 mismatch");
            try (var stream = new ZipInputStream(Files.newInputStream(zip))) {
                for (var entry = stream.getNextEntry(); entry != null; entry = stream.getNextEntry()) {
                    Path target = RUNTIME.resolve(entry.getName()).normalize();
                    if (!target.startsWith(home)) throw new IOException("Unexpected Maven archive entry");
                    if (entry.isDirectory()) Files.createDirectories(target);
                    else {
                        Files.createDirectories(target.getParent());
                        Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            return home;
        } finally {
            Files.deleteIfExists(zip);
        }
    }

    private static void downloadMaven(URI uri, Path zip) throws IOException, InterruptedException {
        var client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(15)).build();
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(2)).build();
        for (int attempt = 1; ; attempt++) {
            try {
                var response = client.send(request, HttpResponse.BodyHandlers.ofFile(zip,
                        StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));
                if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
                return;
            } catch (IOException error) {
                if (attempt == 3) {
                    throw new IOException("Could not download Maven from " + uri
                            + ". Check internet access and retry with java Start.java prepare.", error);
                }
                System.err.println("Maven download failed (" + error.getMessage() + "). Retrying...");
                TimeUnit.SECONDS.sleep(attempt);
            }
        }
    }

    private static String jars(Path directory) throws IOException {
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".jar"))
                    .sorted().map(p -> p.toAbsolutePath().toString()).collect(Collectors.joining(File.pathSeparator));
        }
    }

    private static void run(List<String> cmd) throws Exception {
        Process child = new ProcessBuilder(cmd).inheritIO().start();
        Thread hook = new Thread(child::destroy);
        Runtime.getRuntime().addShutdownHook(hook);
        int status = child.waitFor();
        Runtime.getRuntime().removeShutdownHook(hook);
        if (status != 0) System.exit(status);
    }
}

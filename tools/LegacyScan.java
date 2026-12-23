import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Counts textual markers of the Java 8 / Spring Boot 2.1 stack that the migration must remove or
// replace. The kind depends on the target, 3.5 (default, protocol v2) or 4.2 (protocol v3):
//   quebra    the code fails to build, start or pass the tests while the marker remains;
//   compat    only for 4.2: survives only with a dependency or version that Boot does not bring by default;
//   obsoleto  still works, but is deprecated or replaced by the idiom of the target stack.
// M26 to M31 are reported only for 4.2.
// Usage, with JDK 11+: java tools/LegacyScan.java <project-root> [3.5|4.2]
// Output: one TSV line per marker and file, then totals per marker. Markers are textual evidence,
// not a compiler check; docs/CARACTERIZACAO_ORIGEM.md maps them to the official sources.
class LegacyScan {

    private record Marker(String id, String kind, Pattern pattern) { }

    private static final List<Marker> ALL_MARKERS = List.of(
            marker("M01-javax-jakarta", "quebra", "import\\s+javax\\.(persistence|validation|servlet|annotation|transaction)\\."),
            marker("M02-websecurityconfigureradapter", "quebra", "\\bWebSecurityConfigurerAdapter\\b"),
            marker("M03-antmatchers", "quebra", "\\.(antMatchers|mvcMatchers|regexMatchers)\\("),
            marker("M04-authorizerequests", "obsoleto", "\\.authorizeRequests\\(\\)"),
            marker("M05-security-and-chain", "obsoleto", "\\.and\\(\\)"),
            marker("M06-enablewebsecurity-sem-configuration", "quebra", null),
            marker("M07-csrf-sem-request-handler", "quebra", null),
            marker("M08-dialeto-versionado", "quebra", "org\\.hibernate\\.dialect\\.PostgreSQL\\d+Dialect"),
            marker("M09-propriedade-removida", "obsoleto", "initialization-mode"),
            marker("M10-java8", "quebra", "<java\\.version>1\\.8</java\\.version>|\\[1\\.8,1\\.9\\)"),
            marker("M11-boot-2.1", "quebra", "<version>2\\.1\\.\\d+\\.RELEASE</version>"),
            marker("M12-junit4", "quebra", "import\\s+org\\.junit\\.(Test|Rule|ClassRule|After|Before|AfterClass|BeforeClass|runner\\.RunWith)\\b"),
            marker("M13-spring-junit4", "quebra", "\\b(SpringRunner|SpringJUnit4ClassRunner|SpringClassRule|SpringMethodRule)\\b"),
            marker("M14-junitparams", "quebra", "\\bjunitparams\\b|JUnitParams"),
            marker("M15-testcontainers-classrule", "obsoleto", "@ClassRule\\s+public\\s+static\\s+final\\s+PostgreSQLContainer"),
            marker("M16-config-file-initializer", "quebra", "\\bConfigFileApplicationContextInitializer\\b"),
            marker("M17-localserverport-antigo", "quebra", "org\\.springframework\\.boot\\.web\\.server\\.LocalServerPort"),
            marker("M18-httpclient4", "quebra", "\\borg\\.apache\\.http\\.|<artifactId>httpclient</artifactId>"),
            marker("M19-context-initializer-teste", "obsoleto", "implements\\s+ApplicationContextInitializer"),
            marker("M20-mockbean", "obsoleto", "import\\s+org\\.springframework\\.boot\\.test\\.mock\\.mockito\\.(MockBean|SpyBean)\\b"),
            marker("M21-hibernate-type-nome", "quebra", "@Type\\(\\s*type\\s*="),
            marker("M22-jaxb-javax", "quebra", "import\\s+javax\\.xml\\.bind\\."),
            marker("M23-globalmethodsecurity", "obsoleto", "@EnableGlobalMethodSecurity\\b"),
            marker("M24-handlerinterceptoradapter", "quebra", "\\bHandlerInterceptorAdapter\\b"),
            marker("M25-outputcapture-junit4", "quebra", "org\\.springframework\\.boot\\.test\\.rule\\.OutputCapture\\b"),
            marker("M26-jackson2", "compat", "import\\s+com\\.fasterxml\\.jackson\\.(core|databind)\\."),
            marker("M27-jackson2-customizer", "quebra", "org\\.springframework\\.boot\\.autoconfigure\\.jackson\\.Jackson2ObjectMapperBuilderCustomizer"),
            marker("M28-testresttemplate-antigo", "quebra", "org\\.springframework\\.boot\\.test\\.web\\.client\\.TestRestTemplate"),
            marker("M29-webmvctest-antigo", "quebra", "org\\.springframework\\.boot\\.test\\.autoconfigure\\.web\\.servlet\\."),
            marker("M30-verifyzerointeractions", "quebra", "import\\s+static\\s+org\\.mockito\\.Mockito\\.verifyZeroInteractions\\b"),
            marker("M31-starter-web", "obsoleto", "<artifactId>spring-boot-starter-web</artifactId>"));

    // Kinds that differ on Boot 4.2 from the ones declared above, which describe Boot 3.5.
    private static final Map<String, String> KINDS_4_2 = Map.of(
            "M04", "quebra", "M05", "quebra", "M12", "compat", "M13", "compat", "M14", "compat",
            "M15", "compat", "M18", "compat", "M20", "quebra");

    private static List<Marker> markers(String target) {
        if (target.equals("3.5")) {
            return ALL_MARKERS.stream().filter(m -> m.id().compareTo("M26") < 0).collect(Collectors.toList());
        }
        return ALL_MARKERS.stream().map(m -> new Marker(m.id(),
                KINDS_4_2.getOrDefault(m.id().substring(0, 3), m.kind()), m.pattern())).collect(Collectors.toList());
    }

    private static Marker marker(String id, String kind, String regex) {
        return new Marker(id, kind, regex == null ? null : Pattern.compile(regex));
    }

    public static void main(String[] args) throws IOException {
        String target = args.length > 1 ? args[1] : "3.5";
        if (args.length < 1 || args.length > 2 || !List.of("3.5", "4.2").contains(target)) {
            throw new IllegalArgumentException("uso: java tools/LegacyScan.java <raiz-do-projeto> [3.5|4.2]");
        }
        List<Marker> markers = markers(target);
        Path root = Path.of(args[0]).toAbsolutePath().normalize();
        List<Path> files = new ArrayList<>();
        if (Files.isRegularFile(root.resolve("pom.xml"))) {
            files.add(root.resolve("pom.xml"));
        }
        for (String dir : List.of("src/main", "src/test")) {
            if (Files.isDirectory(root.resolve(dir))) {
                try (Stream<Path> walk = Files.walk(root.resolve(dir))) {
                    files.addAll(walk.filter(Files::isRegularFile)
                            .filter(f -> f.toString().matches(".*\\.(java|yml|yaml|properties|xml)$"))
                            .sorted().collect(Collectors.toList()));
                }
            }
        }
        Map<String, Integer> totals = new TreeMap<>();
        for (Marker marker : markers) {
            totals.put(marker.id(), 0);
        }
        System.out.println("marker\tkind\tfile\toccurrences");
        for (Path file : files) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            String relative = root.relativize(file).toString().replace('\\', '/');
            for (Marker marker : markers) {
                int n = count(marker, text);
                if (n > 0) {
                    totals.merge(marker.id(), n, Integer::sum);
                    System.out.printf("%s\t%s\t%s\t%d%n", marker.id(), marker.kind(), relative, n);
                }
            }
        }
        int all = 0;
        for (Marker marker : markers) {
            int n = totals.get(marker.id());
            all += n;
            System.out.printf("TOTAL\t%s\t%s\t%d%n", marker.kind(), marker.id(), n);
        }
        System.out.printf("TOTAL\t-\tall\t%d%n", all);
    }

    private static int count(Marker marker, String text) {
        switch (marker.id()) {
            case "M06-enablewebsecurity-sem-configuration":
                return text.contains("@EnableWebSecurity") && !text.contains("@Configuration") ? 1 : 0;
            case "M07-csrf-sem-request-handler":
                return text.contains("CookieCsrfTokenRepository") && !text.contains("csrfTokenRequestHandler") ? 1 : 0;
            default:
                Matcher matcher = marker.pattern().matcher(text);
                int n = 0;
                while (matcher.find()) {
                    n++;
                }
                return n;
        }
    }
}

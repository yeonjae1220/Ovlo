package me.yeonjae.ovlo.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 헥사고날 의존성 방향 검사: domain·application 은 adapter 를 import 하지 않는다.
 * ArchUnit 없이 소스 import 문만 본다 — 바이트코드 수준 우회(리플렉션 등)는 잡지 못한다.
 */
class LayerDependencyTest {

    private static final Path MAIN_ROOT = Path.of("src/main/java/me/yeonjae/ovlo");
    private static final String ADAPTER_IMPORT = "import me.yeonjae.ovlo.adapter.";

    @ParameterizedTest(name = "{0} 는 adapter 를 import 하지 않는다")
    @ValueSource(strings = {"domain", "application"})
    @DisplayName("안쪽 레이어는 adapter 에 의존하지 않는다")
    void innerLayerDoesNotImportAdapter(String layer) throws IOException {
        Path layerRoot = MAIN_ROOT.resolve(layer);
        assertThat(layerRoot).isDirectory();

        List<String> violations;
        try (Stream<Path> files = Files.walk(layerRoot)) {
            violations = files.filter(p -> p.toString().endsWith(".java"))
                    .flatMap(LayerDependencyTest::adapterImports)
                    .toList();
        }

        assertThat(violations).isEmpty();
    }

    private static Stream<String> adapterImports(Path file) {
        try {
            return Files.readAllLines(file).stream()
                    .filter(line -> line.startsWith(ADAPTER_IMPORT))
                    .map(line -> MAIN_ROOT.relativize(file) + ": " + line);
        } catch (IOException e) {
            throw new IllegalStateException("소스를 읽지 못했습니다: " + file, e);
        }
    }
}

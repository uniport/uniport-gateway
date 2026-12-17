package ch.uniport.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class GatewayLauncherTest {

    @Test
    void openTelemetryCreatesValidTraceIdsWithoutTracesExporter() {
        // given
        final OpenTelemetrySdk openTelemetry = GatewayLauncher.openTelemetrySdkBuilder()
            .addPropertiesSupplier(() -> Map.of(
                "otel.traces.exporter", "none",
                "otel.metrics.exporter", "none",
                "otel.logs.exporter", "none"))
            .build()
            .getOpenTelemetrySdk();

        try {
            // when
            final Span span = openTelemetry.getTracer("test").spanBuilder("span").startSpan();
            span.end();

            // then
            assertThat(span.getSpanContext().isValid()).isTrue();
            assertThat(span.getSpanContext().getTraceId()).isNotEqualTo("00000000000000000000000000000000");
        } finally {
            openTelemetry.close();
        }
    }
}

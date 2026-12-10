package ch.uniport.gateway.proxy.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ch.uniport.gateway.proxy.config.DynamicConfiguration;
import ch.uniport.gateway.proxy.config.model.ServiceModel;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.vertx.core.json.JsonObject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.ThrowingSupplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class ReverseProxyOptionsTest {

    @Test
    public void shouldParse() {
        // given
        final String aName = "aName";
        final String serverProto = "aServerProto";
        final String serverHost = "aServerHost";
        final Integer serverPort = 1234;
        final Boolean httpsVerifyHostname = true;
        final Boolean httpsTrustAll = true;
        final String httpsTrustStorePath = "aPath";
        final String httpsTrustStorePassword = "aPassword";
        final Boolean verbose = true;
        final Integer maxPoolSize = 42;
        final Integer maxWaitQueueSize = 100;

        final JsonObject json = JsonObject.of(
            DynamicConfiguration.SERVICE_NAME, aName,
            DynamicConfiguration.SERVICE_SERVERS, List.of(
                Map.of(
                    DynamicConfiguration.SERVICE_SERVER_PROTOCOL, serverProto,
                    DynamicConfiguration.SERVICE_SERVER_HOST, serverHost,
                    DynamicConfiguration.SERVICE_SERVER_PORT, serverPort,
                    DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS, Map.of(
                        DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_VERIFY_HOSTNAME, httpsVerifyHostname,
                        DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_ALL, httpsTrustAll,
                        DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PATH, httpsTrustStorePath,
                        DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PASSWORD, httpsTrustStorePassword))),
            DynamicConfiguration.SERVICE_VERBOSE, verbose,
            DynamicConfiguration.SERVICE_MAX_POOL_SIZE, maxPoolSize,
            DynamicConfiguration.SERVICE_MAX_WAIT_QUEUE_SIZE, maxWaitQueueSize);

        // when
        final ThrowingSupplier<ServiceModel> parse = () -> new ObjectMapper().readValue(json.encode(), ServiceModel.class);

        // then
        final ServiceModel options = assertDoesNotThrow(parse);
        assertNotNull(options);

        assertNotNull(options.getServers());
        assertNotNull(options.getServers().get(0));

        assertEquals(serverProto, options.getServers().get(0).getProtocol());
        assertEquals(serverHost, options.getServers().get(0).getHost());
        assertEquals(serverPort, options.getServers().get(0).getPort());

        assertNotNull(options.getServers().get(0).getHTTPs());
        assertEquals(httpsVerifyHostname, options.getServers().get(0).getHTTPs().verifyHostname());
        assertEquals(httpsTrustAll, options.getServers().get(0).getHTTPs().trustAll());
        assertEquals(httpsTrustStorePath, options.getServers().get(0).getHTTPs().getTrustStorePath());
        assertEquals(httpsTrustStorePassword, options.getServers().get(0).getHTTPs().getTrustStorePassword());

        assertEquals(verbose, options.isVerbose());
        assertEquals(maxPoolSize, options.getMaxPoolSize());
        assertEquals(maxWaitQueueSize, options.getMaxWaitQueueSize());
    }

    @Test
    public void shouldUseVertxPoolDefaults() {
        // given
        final JsonObject json = minimalService();

        // when
        final ThrowingSupplier<ServiceModel> parse = () -> new ObjectMapper().readValue(json.encode(), ServiceModel.class);

        // then
        final ServiceModel options = assertDoesNotThrow(parse);
        assertEquals(5, options.getMaxPoolSize());
        assertEquals(-1, options.getMaxWaitQueueSize());
    }

    @ParameterizedTest
    @CsvSource({
        "0, -1",
        "-1, -1",
        "5, -2",
    })
    public void shouldRejectInvalidPoolOptions(int maxPoolSize, int maxWaitQueueSize) {
        // given
        final JsonObject json = minimalService()
            .put(DynamicConfiguration.SERVICE_MAX_POOL_SIZE, maxPoolSize)
            .put(DynamicConfiguration.SERVICE_MAX_WAIT_QUEUE_SIZE, maxWaitQueueSize);

        // when / then
        assertThrows(Exception.class, () -> new ObjectMapper().readValue(json.encode(), ServiceModel.class));
    }

    private static JsonObject minimalService() {
        return JsonObject.of(
            DynamicConfiguration.SERVICE_NAME, "aName",
            DynamicConfiguration.SERVICE_SERVERS, List.of(
                Map.of(
                    DynamicConfiguration.SERVICE_SERVER_HOST, "aServerHost",
                    DynamicConfiguration.SERVICE_SERVER_PORT, 1234)));
    }
}

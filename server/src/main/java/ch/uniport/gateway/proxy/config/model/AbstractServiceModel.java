package ch.uniport.gateway.proxy.config.model;

import ch.uniport.gateway.proxy.config.DynamicConfiguration;
import ch.uniport.gateway.proxy.middleware.MiddlewareOptionsModel;
import ch.uniport.gateway.proxy.middleware.ModelStyle;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.google.common.base.Preconditions;
import io.vertx.core.http.HttpClientOptions;
import java.util.List;
import javax.annotation.Nullable;
import org.immutables.value.Value.Check;
import org.immutables.value.Value.Default;
import org.immutables.value.Value.Immutable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Immutable
@ModelStyle
@JsonDeserialize(builder = ServiceModel.Builder.class)
public abstract class AbstractServiceModel {
    private static final Logger LOGGER = LoggerFactory.getLogger(ServiceModel.class);

    // defaults
    public static final String DEFAULT_SERVICE_SERVER_PROTOCOL = "http";
    public static final boolean DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_VERIFY_HOSTNAME = false;
    public static final boolean DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_ALL = true;
    public static final String DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PATH = null;
    public static final String DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PASSWORD = null;
    public static final boolean DEFAULT_SERVICE_VERBOSE = false;
    public static final int DEFAULT_SERVICE_MAX_POOL_SIZE = HttpClientOptions.DEFAULT_MAX_POOL_SIZE;
    public static final int DEFAULT_SERVICE_MAX_WAIT_QUEUE_SIZE = HttpClientOptions.DEFAULT_MAX_WAIT_QUEUE_SIZE;

    @Check
    protected void validate() {
        Preconditions.checkState(!getServers().isEmpty(), "'getServers' must have at least one element");
        Preconditions.checkState(getMaxPoolSize() >= 1, "'maxPoolSize' must be at least 1");
        Preconditions.checkState(getMaxWaitQueueSize() >= -1, "'maxWaitQueueSize' must be at least -1 (-1 = unbounded)");
    }

    @JsonProperty(DynamicConfiguration.SERVICE_NAME)
    public abstract String getName();

    @JsonProperty(DynamicConfiguration.SERVICE_SERVERS)
    public abstract List<ServerOptions> getServers();

    @Default
    @JsonProperty(DynamicConfiguration.SERVICE_VERBOSE)
    public boolean isVerbose() {
        logDefault(LOGGER, DynamicConfiguration.SERVICE_VERBOSE, DEFAULT_SERVICE_VERBOSE);
        return DEFAULT_SERVICE_VERBOSE;
    }

    /**
     * Maximum number of HTTP/1.x connections to the backend per HTTP client. A client is created per router
     * referencing this service and per verticle instance.
     */
    @Default
    @JsonProperty(DynamicConfiguration.SERVICE_MAX_POOL_SIZE)
    public int getMaxPoolSize() {
        logDefault(LOGGER, DynamicConfiguration.SERVICE_MAX_POOL_SIZE, DEFAULT_SERVICE_MAX_POOL_SIZE);
        return DEFAULT_SERVICE_MAX_POOL_SIZE;
    }

    /**
     * Maximum number of requests waiting for a free connection per HTTP client. {@code -1} means unbounded.
     * Requests exceeding the limit fail with 502.
     */
    @Default
    @JsonProperty(DynamicConfiguration.SERVICE_MAX_WAIT_QUEUE_SIZE)
    public int getMaxWaitQueueSize() {
        logDefault(LOGGER, DynamicConfiguration.SERVICE_MAX_WAIT_QUEUE_SIZE, DEFAULT_SERVICE_MAX_WAIT_QUEUE_SIZE);
        return DEFAULT_SERVICE_MAX_WAIT_QUEUE_SIZE;
    }

    @Immutable
    @ModelStyle
    @JsonDeserialize(builder = ServerOptions.Builder.class)
    public abstract static class AbstractServerOptions implements MiddlewareOptionsModel {

        @Default
        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_PROTOCOL)
        public String getProtocol() {
            return DEFAULT_SERVICE_SERVER_PROTOCOL;
        }

        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_HOST)
        public abstract String getHost();

        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_PORT)
        public abstract int getPort();

        @Default
        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS)
        public HTTPsOptions getHTTPs() {
            logDefault(LOGGER, DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS);
            return HTTPsOptions.builder().build();
        }
    }

    @Immutable
    @ModelStyle
    @JsonDeserialize(builder = HTTPsOptions.Builder.class)
    public abstract static class AbstractHTTPsOptions implements MiddlewareOptionsModel {

        @Default
        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_VERIFY_HOSTNAME)
        public boolean verifyHostname() {
            logDefault(LOGGER, DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_VERIFY_HOSTNAME,
                DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_VERIFY_HOSTNAME);
            return DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_VERIFY_HOSTNAME;
        }

        @Default
        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_ALL)
        public boolean trustAll() {
            logDefault(LOGGER, DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_ALL,
                DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_ALL);
            return DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_ALL;
        }

        @Default
        @Nullable
        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PATH)
        public String getTrustStorePath() {
            logDefault(LOGGER, DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PATH,
                DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PATH);
            return DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PATH;
        }

        @Default
        @Nullable
        @JsonProperty(DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PASSWORD)
        public String getTrustStorePassword() {
            logDefault(LOGGER, DynamicConfiguration.SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PASSWORD,
                DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PASSWORD);
            return DEFAULT_SERVICE_SERVER_HTTPS_OPTIONS_TRUST_STORE_PASSWORD;
        }
    }

    private void logDefault(Logger logger, String key, Object defaultValue) {
        logger.debug("'{}' not configured. Using default value: '{}'", key, defaultValue);
    }
}
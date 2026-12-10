package ch.uniport.gateway.proxy.config;

import static ch.uniport.gateway.TestUtils.buildConfiguration;
import static ch.uniport.gateway.TestUtils.withMiddleware;
import static ch.uniport.gateway.TestUtils.withMiddlewareOpts;
import static ch.uniport.gateway.TestUtils.withMiddlewares;
import static ch.uniport.gateway.TestUtils.withRouter;
import static ch.uniport.gateway.TestUtils.withRouterMiddlewares;
import static ch.uniport.gateway.TestUtils.withRouterRule;
import static ch.uniport.gateway.TestUtils.withRouterService;
import static ch.uniport.gateway.TestUtils.withRouters;
import static ch.uniport.gateway.TestUtils.withServer;
import static ch.uniport.gateway.TestUtils.withServers;
import static ch.uniport.gateway.TestUtils.withService;
import static ch.uniport.gateway.TestUtils.withServices;
import static ch.uniport.gateway.proxy.middleware.VertxAssertions.assertEquals;
import static ch.uniport.gateway.proxy.middleware.VertxAssertions.assertNotNull;

import ch.uniport.gateway.proxy.middleware.authorization.authorizationBearer.AuthorizationBearerMiddlewareFactory;
import ch.uniport.gateway.proxy.middleware.customResponse.CustomResponseMiddlewareFactory;
import ch.uniport.gateway.proxy.middleware.headers.HeaderMiddlewareFactory;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.junit5.VertxExtension;
import io.vertx.junit5.VertxTestContext;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@SuppressWarnings("unchecked")
@ExtendWith(VertxExtension.class)
public class DynamicConfigurationTest {

    static Stream<Arguments> validateTestData() {
        /*
        covered cases:
        - json object: null, empty, wrong type, required keys, optional keys, additional keys
        - json array: null, 0, 1, 2 (valid/valid, valid/invalid)
        */

        // root
        final JsonObject nullConfig = null;

        final JsonObject emptyConfig = new JsonObject();

        final JsonObject unknownConfigKey = new JsonObject().put("blub", true);

        // http
        final JsonObject nullHttp = new JsonObject().put(DynamicConfiguration.HTTP, null);

        final JsonObject emptyHttp = new JsonObject().put(DynamicConfiguration.HTTP, new JsonObject());

        final JsonObject unknownHttpKey = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put("blub", new JsonArray()));

        // http routers
        final JsonObject nullHttpRouters = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, null));

        final JsonObject emptyHttpRouters = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, new JsonArray()));

        final JsonObject singleMinimalHttpRouter = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.ROUTER_NAME, "foo")
                    .put(DynamicConfiguration.ROUTER_RULE, "Path('/')")
                    .put(DynamicConfiguration.ROUTER_SERVICE, "bar"))));

        final JsonObject singleCompleteHttpRouter = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, new JsonArray().add(new JsonObject()
                .put(DynamicConfiguration.ROUTER_NAME, "foo")
                .put(DynamicConfiguration.ROUTER_SERVICE, "bar")
                .put(DynamicConfiguration.ROUTER_ENTRYPOINTS, new JsonArray())
                .put(DynamicConfiguration.ROUTER_MIDDLEWARES, new JsonArray())
                .put(DynamicConfiguration.ROUTER_RULE, "Path('/')")
                .put(DynamicConfiguration.ROUTER_PRIORITY, 42))));

        final JsonObject unkownKeyHttpRouter = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.ROUTER_NAME, "foo")
                    .put(DynamicConfiguration.ROUTER_SERVICE, "bar")
                    .put("blub", "baz"))));

        final JsonObject doubleMinimalHttpRouters = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS,
                new JsonArray()
                    .add(new JsonObject()
                        .put(DynamicConfiguration.ROUTER_NAME, "foo")
                        .put(DynamicConfiguration.ROUTER_RULE, "Path('/')")
                        .put(DynamicConfiguration.ROUTER_SERVICE, "bar"))
                    .add(new JsonObject()
                        .put(DynamicConfiguration.ROUTER_NAME, "blub")
                        .put(DynamicConfiguration.ROUTER_RULE, "Path('/')")
                        .put(DynamicConfiguration.ROUTER_SERVICE, "testing"))));

        final JsonObject duplicatedRouter = new JsonObject().put(DynamicConfiguration.ROUTER_NAME, "foo")
            .put(DynamicConfiguration.ROUTER_SERVICE, "bar");
        final JsonObject dublicatedMinimalHttpRouters = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject()
                .put(DynamicConfiguration.ROUTERS, new JsonArray().add(duplicatedRouter)
                    .add(duplicatedRouter)));

        final JsonObject minimalAndEmptyHttpRouters = new JsonObject()
            .put(DynamicConfiguration.HTTP,
                new JsonObject().put(DynamicConfiguration.ROUTERS,
                    new JsonArray()
                        .add(new JsonObject().put(
                            DynamicConfiguration.ROUTER_NAME,
                            "foo")
                            .put(DynamicConfiguration.ROUTER_SERVICE,
                                "bar"))
                        .add(new JsonObject())));

        // http middlewares
        final JsonObject nullHttpMiddlewares = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.MIDDLEWARES, null));

        final JsonObject emptyHttpMiddlewares = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.MIDDLEWARES, new JsonArray()));

        final JsonObject unkownHttpMiddleware = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.MIDDLEWARES,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.MIDDLEWARE_NAME, "foo")
                    .put(DynamicConfiguration.MIDDLEWARE_TYPE, "blub"))));

        final JsonObject unkownKeyHttpMiddleware = new JsonObject()
            .put(DynamicConfiguration.HTTP, new JsonObject()
                .put(DynamicConfiguration.MIDDLEWARES, JsonArray.of(
                    new JsonObject()
                        .put(DynamicConfiguration.MIDDLEWARE_NAME, "foo")
                        .put(DynamicConfiguration.MIDDLEWARE_TYPE, AuthorizationBearerMiddlewareFactory.TYPE)
                        .put(DynamicConfiguration.MIDDLEWARE_OPTIONS,
                            new JsonObject()
                                .put(AuthorizationBearerMiddlewareFactory.SESSION_SCOPE, "blub"))
                        .put("blub", true))));

        final JsonObject doubleHttpMiddlewares = new JsonObject()
            .put(DynamicConfiguration.HTTP, new JsonObject()
                .put(DynamicConfiguration.MIDDLEWARES, new JsonArray()
                    .add(new JsonObject()
                        .put(DynamicConfiguration.MIDDLEWARE_NAME, "foo")
                        .put(DynamicConfiguration.MIDDLEWARE_TYPE, HeaderMiddlewareFactory.TYPE)
                        .put(DynamicConfiguration.MIDDLEWARE_OPTIONS, new JsonObject()
                            .put(HeaderMiddlewareFactory.HEADERS_REQUEST, new JsonObject()
                                .put("foo", "bar"))))
                    .add(new JsonObject()
                        .put(DynamicConfiguration.MIDDLEWARE_NAME, "bar")
                        .put(DynamicConfiguration.MIDDLEWARE_TYPE, AuthorizationBearerMiddlewareFactory.TYPE)
                        .put(DynamicConfiguration.MIDDLEWARE_OPTIONS, new JsonObject()
                            .put(AuthorizationBearerMiddlewareFactory.SESSION_SCOPE, "blub")))));

        final JsonObject duplicatedMiddleware = new JsonObject()
            .put(DynamicConfiguration.MIDDLEWARE_NAME, "foo")
            .put(DynamicConfiguration.MIDDLEWARE_TYPE, AuthorizationBearerMiddlewareFactory.TYPE)
            .put(DynamicConfiguration.MIDDLEWARE_OPTIONS, new JsonObject()
                .put(AuthorizationBearerMiddlewareFactory.SESSION_SCOPE, "blub"));
        final JsonObject duplicatedHttpMiddlewares = new JsonObject()
            .put(DynamicConfiguration.HTTP, new JsonObject()
                .put(DynamicConfiguration.MIDDLEWARES, JsonArray.of(duplicatedMiddleware, duplicatedMiddleware)));

        final JsonObject completeAndEmptyHttpMiddlewares = new JsonObject()
            .put(DynamicConfiguration.HTTP, new JsonObject()
                .put(DynamicConfiguration.MIDDLEWARES, new JsonArray()
                    .add(new JsonObject()
                        .put(DynamicConfiguration.MIDDLEWARE_NAME, "foo")
                        .put(DynamicConfiguration.MIDDLEWARE_TYPE, AuthorizationBearerMiddlewareFactory.TYPE)
                        .put(DynamicConfiguration.MIDDLEWARE_OPTIONS, new JsonObject()
                            .put(AuthorizationBearerMiddlewareFactory.SESSION_SCOPE, "blub")))
                    .add(new JsonObject())));

        // http services
        final JsonObject nullHttpServices = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES, null));

        final JsonObject emptyHttpServices = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES, new JsonArray()));

        final JsonObject singleHttpServiceWithNoServers = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.SERVICE_NAME, "foo")
                    .put(DynamicConfiguration.SERVICE_SERVERS, null))));

        final JsonObject singleHttpServiceWithEmptyServers = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.SERVICE_NAME, "foo")
                    .put(DynamicConfiguration.SERVICE_SERVERS,
                        new JsonArray()))));

        final JsonObject singleHttpServiceWithOneServer = new JsonObject()
            .put(DynamicConfiguration.HTTP,
                new JsonObject().put(DynamicConfiguration.SERVICES,
                    new JsonArray().add(new JsonObject().put(
                        DynamicConfiguration.SERVICE_NAME,
                        "foo").put(
                            DynamicConfiguration.SERVICE_SERVERS,
                            new JsonArray().add(
                                new JsonObject()
                                    .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                        "localhost")
                                    .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                        1234))))));

        final JsonObject singleHttpServiceWithOneMissingKeyServer = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES, new JsonArray().add(new JsonObject()
                .put(DynamicConfiguration.SERVICE_NAME, "foo")
                .put(DynamicConfiguration.SERVICE_SERVERS, new JsonArray()
                    .add(new JsonObject().put(
                        DynamicConfiguration.SERVICE_SERVER_HOST,
                        "localhost"))))));

        final JsonObject singleHttpServiceWithOneUnkownKeyServer = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.SERVICE_NAME, "foo")
                    .put(DynamicConfiguration.SERVICE_SERVERS,
                        new JsonArray().add(new JsonObject()
                            .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                "localhost")
                            .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                1234)
                            .put("blub", true))))));

        final JsonObject singleHttpServiceWithTwoServers = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES, new JsonArray().add(new JsonObject()
                .put(DynamicConfiguration.SERVICE_NAME, "foo")
                .put(DynamicConfiguration.SERVICE_SERVERS, new JsonArray()
                    .add(new JsonObject().put(
                        DynamicConfiguration.SERVICE_SERVER_HOST,
                        "localhost")
                        .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                            1234))
                    .add(new JsonObject().put(
                        DynamicConfiguration.SERVICE_SERVER_HOST,
                        "remotehost")
                        .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                            5678))))));

        final JsonObject unkownKeyHttpService = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES,
                new JsonArray().add(new JsonObject()
                    .put(DynamicConfiguration.SERVICE_NAME, "foo")
                    .put(DynamicConfiguration.SERVICE_SERVERS,
                        new JsonArray().add(new JsonObject()
                            .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                "localhost")
                            .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                1234)))
                    .put("blub", true))));

        final JsonObject doubleHttpServices = new JsonObject()
            .put(DynamicConfiguration.HTTP,
                new JsonObject()
                    .put(DynamicConfiguration.SERVICES,
                        new JsonArray()
                            .add(new JsonObject()
                                .put(DynamicConfiguration.SERVICE_NAME,
                                    "foo")
                                .put(
                                    DynamicConfiguration.SERVICE_SERVERS,
                                    new JsonArray().add(
                                        new JsonObject()
                                            .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                                "localhost")
                                            .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                                1234))))
                            .add(new JsonObject()
                                .put(DynamicConfiguration.SERVICE_NAME,
                                    "bar")
                                .put(
                                    DynamicConfiguration.SERVICE_SERVERS,
                                    new JsonArray().add(
                                        new JsonObject()
                                            .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                                "localhost")
                                            .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                                1234))))));

        final JsonObject duplicatedService = new JsonObject().put(DynamicConfiguration.SERVICE_NAME, "foo").put(
            DynamicConfiguration.SERVICE_SERVERS,
            new JsonArray().add(new JsonObject()
                .put(DynamicConfiguration.SERVICE_SERVER_HOST, "localhost")
                .put(DynamicConfiguration.SERVICE_SERVER_PORT, 1234)));
        final JsonObject duplicatedHttpServices = new JsonObject().put(DynamicConfiguration.HTTP, new JsonObject()
            .put(DynamicConfiguration.SERVICES,
                new JsonArray().add(duplicatedService).add(duplicatedService)));

        final JsonObject completeAndEmptyHttpServices = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES,
                new JsonArray()
                    .add(new JsonObject().put(
                        DynamicConfiguration.SERVICE_NAME,
                        "foo").put(
                            DynamicConfiguration.SERVICE_SERVERS,
                            new JsonArray().add(
                                new JsonObject()
                                    .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                        "localhost")
                                    .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                        1234))))
                    .add(new JsonObject())));

        final JsonObject singleHttpServiceWithPoolOptions = buildConfiguration(
            withServices(
                withService("foo",
                    withServers(withServer("localhost", 1234)),
                    service -> service
                        .put(DynamicConfiguration.SERVICE_MAX_POOL_SIZE, 50)
                        .put(DynamicConfiguration.SERVICE_MAX_WAIT_QUEUE_SIZE, 200))));

        final JsonObject singleHttpServiceWithInvalidMaxPoolSize = buildConfiguration(
            withServices(
                withService("foo",
                    withServers(withServer("localhost", 1234)),
                    service -> service.put(DynamicConfiguration.SERVICE_MAX_POOL_SIZE, 0))));

        final JsonObject singleHttpServiceWithInvalidMaxWaitQueueSize = buildConfiguration(
            withServices(
                withService("foo",
                    withServers(withServer("localhost", 1234)),
                    service -> service.put(DynamicConfiguration.SERVICE_MAX_WAIT_QUEUE_SIZE, -2))));

        final JsonObject httpRouterWithMiddlewareAndService = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject()
                .put(DynamicConfiguration.ROUTERS, new JsonArray()
                    .add(new JsonObject()
                        .put(DynamicConfiguration.ROUTER_NAME, "routerFoo")
                        .put(DynamicConfiguration.ROUTER_RULE, "Path('/')")
                        .put(DynamicConfiguration.MIDDLEWARES, new JsonArray()
                            .add("middlewareFoo"))
                        .put(DynamicConfiguration.ROUTER_SERVICE, "serviceFoo")))
                .put(DynamicConfiguration.MIDDLEWARES, new JsonArray()
                    .add(new JsonObject()
                        .put(DynamicConfiguration.MIDDLEWARE_NAME, "middlewareFoo")
                        .put(DynamicConfiguration.MIDDLEWARE_TYPE, AuthorizationBearerMiddlewareFactory.TYPE)
                        .put(DynamicConfiguration.MIDDLEWARE_OPTIONS, new JsonObject()
                            .put(AuthorizationBearerMiddlewareFactory.SESSION_SCOPE, "blub"))))
                .put(DynamicConfiguration.SERVICES, new JsonArray()
                    .add(new JsonObject()
                        .put(DynamicConfiguration.SERVICE_NAME, "serviceFoo")
                        .put(DynamicConfiguration.SERVICE_SERVERS, new JsonArray()
                            .add(new JsonObject()
                                .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                    "localhost")
                                .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                    1234))))));

        final JsonObject httpRouterWithMissingMiddleware = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject()
                .put(DynamicConfiguration.ROUTERS,
                    new JsonArray().add(new JsonObject()
                        .put(DynamicConfiguration.ROUTER_NAME,
                            "routerFoo")
                        .put(DynamicConfiguration.MIDDLEWARES,
                            new JsonArray().add(
                                "middlewareFoo"))
                        .put(DynamicConfiguration.ROUTER_SERVICE,
                            "serviceFoo")))
                .put(DynamicConfiguration.SERVICES,
                    new JsonArray()
                        .add(new JsonObject().put(
                            DynamicConfiguration.SERVICE_NAME,
                            "serviceFoo").put(
                                DynamicConfiguration.SERVICE_SERVERS,
                                new JsonArray().add(
                                    new JsonObject()
                                        .put(DynamicConfiguration.SERVICE_SERVER_HOST,
                                            "localhost")
                                        .put(DynamicConfiguration.SERVICE_SERVER_PORT,
                                            1234))))));

        final JsonObject httpRouterWithMissingService = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject()
                .put(DynamicConfiguration.ROUTERS,
                    new JsonArray().add(new JsonObject()
                        .put(DynamicConfiguration.ROUTER_NAME,
                            "routerFoo")
                        .put(DynamicConfiguration.MIDDLEWARES,
                            new JsonArray().add(
                                "middlewareFoo"))
                        .put(DynamicConfiguration.ROUTER_SERVICE,
                            "serviceFoo")))
                .put(DynamicConfiguration.MIDDLEWARES,
                    new JsonArray().add(new JsonObject()
                        .put(DynamicConfiguration.MIDDLEWARE_NAME, "middlewareFoo")
                        .put(DynamicConfiguration.MIDDLEWARE_TYPE, AuthorizationBearerMiddlewareFactory.TYPE)
                        .put(DynamicConfiguration.MIDDLEWARE_OPTIONS, new JsonObject()
                            .put(AuthorizationBearerMiddlewareFactory.SESSION_SCOPE, "blub")))));

        // the sole purpose of the following variable are to improve readability
        final boolean expectedTrue = true;
        final boolean expectedFalse = false;

        // the default used in the following should be "complete" since it is more restrictive
        final boolean complete = true;
        final boolean incomplete = false;

        return Stream.of(
            // general
            Arguments.of("reject null config", nullConfig, complete, expectedFalse),
            Arguments.of("reject empty config", emptyConfig, complete, expectedFalse),
            Arguments.of("reject config with unknown key", unknownConfigKey, complete, expectedFalse),

            // http
            Arguments.of("reject null http config", nullHttp, complete, expectedFalse),
            Arguments.of("accept empty http", emptyHttp, complete, expectedTrue),
            Arguments.of("reject unkown http key", unknownHttpKey, complete, expectedFalse),

            // routers (incomplete)
            Arguments.of("reject null routers", nullHttpRouters, incomplete, expectedFalse),
            Arguments.of("accept empty routers", emptyHttpRouters, incomplete, expectedTrue),
            Arguments.of("accept single minimal router", singleMinimalHttpRouter, incomplete, expectedTrue),
            Arguments.of("accept single router with all properties", singleCompleteHttpRouter, incomplete, expectedTrue),
            Arguments.of("reject single router with unknown key", unkownKeyHttpRouter, incomplete, expectedFalse),
            Arguments.of("accept two minimal routers", doubleMinimalHttpRouters, incomplete, expectedTrue),
            Arguments.of("reject duplicated router", dublicatedMinimalHttpRouters, incomplete, expectedFalse),
            Arguments.of("reject minimal and empty routers", minimalAndEmptyHttpRouters, incomplete, expectedFalse),

            // middlewares
            Arguments.of("reject null middlewares", nullHttpMiddlewares, complete, expectedFalse),
            Arguments.of("accept empty middlewares", emptyHttpMiddlewares, complete, expectedTrue),
            Arguments.of("reject unkown middleware", unkownHttpMiddleware, complete, expectedFalse),
            Arguments.of("reject unkown key middleware", unkownKeyHttpMiddleware, complete, expectedFalse),
            Arguments.of("accept two valid middelwares", doubleHttpMiddlewares, complete, expectedTrue),
            Arguments.of("reject duplicated middlewares", duplicatedHttpMiddlewares, complete, expectedFalse),
            Arguments.of("reject complete and empty middlewares", completeAndEmptyHttpMiddlewares, complete, expectedFalse),

            // services
            Arguments.of("reject null services", nullHttpServices, complete, expectedFalse),
            Arguments.of("accept empty services", emptyHttpServices, complete, expectedTrue),
            Arguments.of("reject single service with no servers", singleHttpServiceWithNoServers, complete, expectedFalse),
            Arguments.of("reject single service with empty servers", singleHttpServiceWithEmptyServers, complete, expectedFalse),
            Arguments.of("accept single service with one valid server", singleHttpServiceWithOneServer, complete, expectedTrue),
            Arguments.of("reject single service with one server with a missing key", singleHttpServiceWithOneMissingKeyServer, complete, expectedFalse),
            Arguments.of("reject single service with one server with a unknown key", singleHttpServiceWithOneUnkownKeyServer, complete, expectedFalse),
            Arguments.of("accept single service with two valid servers", singleHttpServiceWithTwoServers, complete, expectedTrue),
            Arguments.of("reject single service with unkown key", unkownKeyHttpService, complete, expectedFalse),
            Arguments.of("accept two valid services", doubleHttpServices, complete, expectedTrue),
            Arguments.of("reject duplicated services", duplicatedHttpServices, complete, expectedFalse),
            Arguments.of("reject complete and empty services", completeAndEmptyHttpServices, complete, expectedFalse),
            Arguments.of("accept single service with pool options", singleHttpServiceWithPoolOptions, complete, expectedTrue),
            Arguments.of("reject single service with maxPoolSize < 1", singleHttpServiceWithInvalidMaxPoolSize, complete, expectedFalse),
            Arguments.of("reject single service with maxWaitQueueSize < -1", singleHttpServiceWithInvalidMaxWaitQueueSize, complete, expectedFalse),

            // routers (complete)
            Arguments.of("accept http config with router referencing middleware and service", httpRouterWithMiddlewareAndService, complete, expectedTrue),
            Arguments.of("reject http config with router referencing missing middleware", httpRouterWithMissingMiddleware, complete, expectedFalse),
            Arguments.of("accept http config with router referencing missing service", httpRouterWithMissingService, complete, expectedFalse));

    }

    static Stream<Arguments> validateWithDiscardAllowedTestData() {

        final JsonObject singleValidRouter = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Path('/')"),
                    withRouterService("sA"))),
            withServices(
                withService("sA",
                    withServers(
                        withServer("example.com", 1234)))));

        final JsonObject singleRouterWithInvalidRule = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Foo('/')"),
                    withRouterService("sA"))));

        final JsonObject singleRouterWithMissingService = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Foo('/')"),
                    withRouterService("sA"))));

        final JsonObject singleRouterWithInvalidService = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Foo('/')"),
                    withRouterService("sA"))),
            withServices(
                withService("sA",
                    withServers())));

        final JsonObject singleRouterWithMissingMiddleware = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Foo('/')"),
                    withRouterMiddlewares("rA"),
                    withRouterService("sA"))),
            withServices(
                withService("sA",
                    withServers(
                        withServer("example.com", 1234)))));

        final JsonObject singleRouterWithInvalidMiddleware = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Foo('/')"),
                    withRouterMiddlewares("rA"),
                    withRouterService("sA"))),
            withMiddlewares(
                withMiddleware("mA",
                    CustomResponseMiddlewareFactory.TYPE,
                    withMiddlewareOpts(
                        JsonObject.of(
                            CustomResponseMiddlewareFactory.STATUS_CODE, 200,
                            CustomResponseMiddlewareFactory.CONTENT, "test")))),
            withServices(
                withService("sA",
                    withServers(
                        withServer("example.com", 1234)))));

        final JsonObject duplicatedRouterName = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Path('/')"),
                    withRouterService("sA")),
                withRouter("rA",
                    withRouterRule("Path('/')"),
                    withRouterService("sA"))));

        final JsonObject multipleRoutersInvalidA = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Blub('/')"),
                    withRouterService("sA")),
                withRouter("rB",
                    withRouterRule("Path('/')"),
                    withRouterService("sB")),
                withRouter("rC",
                    withRouterRule("Path('/')"),
                    withRouterService("sC"))));

        final JsonObject multipleRoutersInvalidB = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Path('/')"),
                    withRouterService("sA")),
                withRouter("rB",
                    withRouterRule("Blub('/')"),
                    withRouterService("sB")),
                withRouter("rC",
                    withRouterRule("Path('/')"),
                    withRouterService("sC"))));

        final JsonObject multipleRoutersInvalidC = buildConfiguration(
            withRouters(
                withRouter("rA",
                    withRouterRule("Path('/')"),
                    withRouterService("sA")),
                withRouter("rB",
                    withRouterRule("Path('/')"),
                    withRouterService("sB")),
                withRouter("rC",
                    withRouterRule("Blub('/')"),
                    withRouterService("sC"))));

        // the default used in the following should be "complete" since it is more restrictive
        final boolean complete = true;
        final boolean incomplete = false;

        return Stream.of(
            Arguments.of("single valid router", singleValidRouter, complete, List.of("rA")),
            Arguments.of("single invalid router (invalid rule)", singleRouterWithInvalidRule, incomplete, List.of()),
            Arguments.of("single invalid router (missing service)", singleRouterWithMissingService, complete, List.of()),
            Arguments.of("single invalid router (invalid service)", singleRouterWithInvalidService, complete, List.of()),
            Arguments.of("single invalid router (missing middleware)", singleRouterWithMissingMiddleware, complete, List.of()),
            Arguments.of("single invalid router (invalid middleware)", singleRouterWithInvalidMiddleware, complete, List.of()),
            Arguments.of("duplicated router name, only take first", duplicatedRouterName, incomplete, List.of("rA")),
            Arguments.of("multiple router, invalid 1", multipleRoutersInvalidA, incomplete, List.of("rB", "rC")),
            Arguments.of("multiple router, invalid 2", multipleRoutersInvalidB, incomplete, List.of("rA", "rC")),
            Arguments.of("multiple router, invalid 3", multipleRoutersInvalidC, incomplete, List.of("rA", "rB"))

        );
    }

    static Stream<Arguments> isEmptyConfigurationTestData() {

        final JsonObject nullConfig = null;

        final JsonObject emptyConfig = new JsonObject();

        final JsonObject nullHttp = new JsonObject().put(DynamicConfiguration.HTTP, null);

        final JsonObject emptyHttp = new JsonObject().put(DynamicConfiguration.HTTP, new JsonObject());

        final JsonObject nullRouter = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, null));
        final JsonObject nullMiddleware = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES, null));
        final JsonObject nullService = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.MIDDLEWARES, null));
        final JsonObject someRouters = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, new JsonArray()));
        final JsonObject someMiddlewares = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.SERVICES, new JsonArray()));
        final JsonObject someServices = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.MIDDLEWARES, new JsonArray()));

        return Stream.of(Arguments.of("null config", nullConfig, true),
            Arguments.of("empty config", emptyConfig, true),
            Arguments.of("null http", nullHttp, true), Arguments.of("empty http", emptyHttp, true),
            Arguments.of("null router", nullRouter, true),
            Arguments.of("null middleware", nullMiddleware, true),
            Arguments.of("null service", nullService, true),
            Arguments.of("some router", someRouters, false),
            Arguments.of("some middleware", someMiddlewares, false),
            Arguments.of("some service", someServices, false));
    }

    static Stream<Arguments> mergeTestData() {
        final JsonObject defaultConfig = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, new JsonArray())
                .put(DynamicConfiguration.MIDDLEWARES, new JsonArray())
                .put(DynamicConfiguration.SERVICES, new JsonArray()));

        final Map<String, JsonObject> nullConfig = null;
        final Map<String, JsonObject> emptyConfig = new HashMap<String, JsonObject>(Map.ofEntries());

        final JsonObject emptyRoutersServicesMiddlewares = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, new JsonArray())
                .put(DynamicConfiguration.MIDDLEWARES, new JsonArray())
                .put(DynamicConfiguration.SERVICES, new JsonArray()));
        final Map<String, JsonObject> emptyRoutersMiddlewaresServicesConfigs = new HashMap<String, JsonObject>(
            Map.ofEntries(
                new AbstractMap.SimpleEntry<String, JsonObject>("oneConfig",
                    emptyRoutersServicesMiddlewares),
                new AbstractMap.SimpleEntry<String, JsonObject>("anotherConfig",
                    emptyRoutersServicesMiddlewares)));

        final JsonObject someConfig = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject()
                .put(DynamicConfiguration.ROUTERS,
                    new JsonArray()
                        .add(new JsonObject().put(
                            DynamicConfiguration.ROUTER_NAME,
                            "someRouter")))
                .put(DynamicConfiguration.MIDDLEWARES,
                    new JsonArray().add(
                        new JsonObject().put(
                            DynamicConfiguration.MIDDLEWARE_NAME,
                            "someMiddleware")))
                .put(DynamicConfiguration.SERVICES,
                    new JsonArray()
                        .add(new JsonObject().put(
                            DynamicConfiguration.SERVICE_NAME,
                            "someService")
                            .put(DynamicConfiguration.SERVICE_SERVERS,
                                new JsonArray()))));

        final Map<String, JsonObject> distinctConfigs = new HashMap<String, JsonObject>(Map.ofEntries(
            new AbstractMap.SimpleEntry<String, JsonObject>("someConfig", someConfig),
            new AbstractMap.SimpleEntry<String, JsonObject>("anotherConfig",
                new JsonObject().put(DynamicConfiguration.HTTP, new JsonObject()
                    .put(DynamicConfiguration.ROUTERS,
                        new JsonArray().add(new JsonObject()
                            .put(DynamicConfiguration.ROUTER_NAME,
                                "anotherRouter")))
                    .put(DynamicConfiguration.MIDDLEWARES,
                        new JsonArray().add(new JsonObject()
                            .put(DynamicConfiguration.MIDDLEWARE_NAME,
                                "anotherMiddleware")))
                    .put(DynamicConfiguration.SERVICES,
                        new JsonArray().add(new JsonObject()
                            .put(DynamicConfiguration.SERVICE_NAME,
                                "anotherService")
                            .put(DynamicConfiguration.SERVICE_SERVERS,
                                new JsonArray())))))));

        final JsonObject expectedMergedDistinctConfig = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject()
                .put(DynamicConfiguration.ROUTERS,
                    new JsonArray().add(new JsonObject().put(
                        DynamicConfiguration.ROUTER_NAME,
                        "someRouter"))
                        .add(new JsonObject().put(
                            DynamicConfiguration.ROUTER_NAME,
                            "anotherRouter")))
                .put(DynamicConfiguration.MIDDLEWARES,
                    new JsonArray()
                        .add(new JsonObject().put(
                            DynamicConfiguration.MIDDLEWARE_NAME,
                            "someMiddleware"))
                        .add(new JsonObject().put(
                            DynamicConfiguration.MIDDLEWARE_NAME,
                            "anotherMiddleware")))
                .put(DynamicConfiguration.SERVICES,
                    new JsonArray()
                        .add(new JsonObject().put(
                            DynamicConfiguration.SERVICE_NAME,
                            "someService")
                            .put(DynamicConfiguration.SERVICE_SERVERS,
                                new JsonArray()))
                        .add(new JsonObject().put(
                            DynamicConfiguration.SERVICE_NAME,
                            "anotherService")
                            .put(DynamicConfiguration.SERVICE_SERVERS,
                                new JsonArray()))));

        final Map<String, JsonObject> overlappingConfigs = new HashMap<String, JsonObject>(
            Map.ofEntries(new AbstractMap.SimpleEntry<String, JsonObject>("someConfig", someConfig),
                new AbstractMap.SimpleEntry<String, JsonObject>("sameConfig",
                    someConfig)));
        final JsonObject mergedOverlappingConfig = someConfig;

        return Stream.of(Arguments.of("null returns an empty configuration", nullConfig, defaultConfig),
            Arguments.of("empty returns an empty configuration", emptyConfig, defaultConfig),
            Arguments.of("empty routers, middlewares and services returns an empty configuration",
                emptyRoutersMiddlewaresServicesConfigs, defaultConfig),
            Arguments.of("distinct configs", distinctConfigs, expectedMergedDistinctConfig),
            Arguments.of("overlapping configs", overlappingConfigs, mergedOverlappingConfig));
    }

    static Stream<Arguments> getObjByKeyWithValueTestData() {
        final JsonArray nullArray = null;
        final JsonArray emptyArray = new JsonArray();

        final String theHolyKey = "someKey";
        final String theHolyValue = "someValue";

        final JsonObject theHolyObject = new JsonObject().put(theHolyKey, theHolyValue).put("foo", "bar");
        final JsonObject theUnwantedObject = new JsonObject().put(theHolyKey, "anotherValue").put("foo", "baz");
        final JsonObject theUnwantedObjectJunior = new JsonObject().put(theHolyKey, "wrongValue").put("foo", "baz");

        final JsonArray oneObjectWithMatch = new JsonArray().add(theHolyObject);
        final JsonArray oneObjectWithoutMatch = new JsonArray().add(theUnwantedObject);
        final JsonArray multipleObjectsWithMatch = new JsonArray().add(theHolyObject).add(theUnwantedObject);
        final JsonArray multipleObjectsWithoutMatch = new JsonArray().add(theUnwantedObject)
            .add(theUnwantedObjectJunior);
        final JsonArray stringArray = new JsonArray().add("blub").add("this").add("that");

        return Stream.of(Arguments.of("null array", nullArray, theHolyKey, theHolyValue, null),
            Arguments.of("empty array", emptyArray, theHolyKey, theHolyValue, null),
            Arguments.of("array with one element and it matches", oneObjectWithMatch, theHolyKey,
                theHolyValue,
                theHolyObject),
            Arguments.of("array with one element and it does not match", oneObjectWithoutMatch,
                theHolyKey,
                theHolyValue, null),
            Arguments.of("array with multiple elements and one matches", multipleObjectsWithMatch,
                theHolyKey,
                theHolyValue, theHolyObject),
            Arguments.of("array with multiple elements and none matches",
                multipleObjectsWithoutMatch, theHolyKey,
                theHolyValue, null),
            Arguments.of("array with multiple elements and no key match",
                multipleObjectsWithoutMatch, "blub",
                "nvm", null),
            Arguments.of("array with string items", stringArray, "hei", "hou", null));
    }

    @ParameterizedTest
    @MethodSource("validateTestData")
    void validateTest(
        String name, JsonObject json, Boolean complete, Boolean expected,
        Vertx vertx, VertxTestContext testCtx
    ) {
        DynamicConfiguration.validate(vertx, json, complete)
            .onComplete(ar -> {
                if (ar.succeeded() && expected || ar.failed() && !expected) {
                    testCtx.completeNow();
                } else {
                    testCtx.failNow(String.format(
                        "'%s' was expected to have '%s':\nError: '%s'\nInput: '%s'", name,
                        expected ? "succeeded" : "failed", ar.cause(),
                        json != null ? json.encodePrettily() : null));
                }
            });
    }

    @ParameterizedTest
    @MethodSource("validateWithDiscardAllowedTestData")
    void validateWithDiscardAllowedTest(
        String name, JsonObject json, Boolean complete, List<String> expectedRouterNames,
        Vertx vertx, VertxTestContext testCtx
    ) {
        DynamicConfiguration.validate(vertx, json, complete, true)
            .onSuccess(validRouters -> {
                assertNotNull(testCtx, validRouters, "validRouters should not be null");

                final List<String> actualRouterNames = new LinkedList<String>();
                for (int i = 0; i < validRouters.size(); i++) {
                    final JsonObject validRouter = validRouters.getJsonObject(i);
                    final String routerName = validRouter.getString(DynamicConfiguration.ROUTER_NAME);
                    actualRouterNames.add(routerName);
                }

                assertEquals(testCtx, expectedRouterNames, actualRouterNames);
                testCtx.completeNow();
            })
            .onFailure(err -> {
                testCtx.failNow(String.format("'%s' failed:\nError: '%s'\nInput: '%s'", name, err, json != null ? json.encodePrettily() : null));
            });
    }

    @Test
    void buildDefaultConfigurationTest(Vertx vertx, VertxTestContext testCtx) {
        final JsonObject actualConfig = DynamicConfiguration.buildDefaultConfiguration();
        final JsonObject expectedConfig = new JsonObject().put(DynamicConfiguration.HTTP,
            new JsonObject().put(DynamicConfiguration.ROUTERS, new JsonArray())
                .put(DynamicConfiguration.MIDDLEWARES, new JsonArray())
                .put(DynamicConfiguration.SERVICES, new JsonArray()));
        assertEquals(testCtx, expectedConfig, actualConfig);
        testCtx.completeNow();
    }

    @ParameterizedTest
    @MethodSource("isEmptyConfigurationTestData")
    void isEmptyConfigurationTest(
        String name, JsonObject json, boolean expected, Vertx vertx,
        VertxTestContext testCtx
    ) {
        final String errMsg = String.format("'%s' was expected to have '%s':\nInput: '%s'",
            name, expected ? "succeeded" : "failed", json != null ? json.encodePrettily() : json);
        assertEquals(testCtx, expected, DynamicConfiguration.isEmptyConfiguration(json), errMsg);
        testCtx.completeNow();
    }

    @ParameterizedTest
    @MethodSource("mergeTestData")
    void mergeTest(
        String name, Map<String, JsonObject> configurations, JsonObject expected, Vertx vertx,
        VertxTestContext testCtx
    ) {
        final String errMsg = String.format("'%s' failed\nInput: '%s'", name, configurations);

        final Comparator<JsonObject> sortByName = new Comparator<JsonObject>() {

            @Override
            public int compare(JsonObject a, JsonObject b) {
                final String nameA = a.getString(DynamicConfiguration.ROUTER_NAME);
                final String nameB = b.getString(DynamicConfiguration.ROUTER_NAME);

                return nameA.compareTo(nameB);
            }

        };

        final JsonObject actual = DynamicConfiguration.merge(configurations);
        assertNotNull(testCtx, actual, errMsg);

        final JsonObject expectedHttp = expected.getJsonObject(DynamicConfiguration.HTTP);
        final JsonObject actualHttp = actual.getJsonObject(DynamicConfiguration.HTTP);
        assertNotNull(testCtx, actualHttp, errMsg);

        final JsonArray expectedRouters = expectedHttp.getJsonArray(DynamicConfiguration.ROUTERS);
        final JsonArray actualRouters = actualHttp.getJsonArray(DynamicConfiguration.ROUTERS);
        Collections.sort((List<JsonObject>) expectedRouters.getList(), sortByName);
        Collections.sort((List<JsonObject>) actualRouters.getList(), sortByName);
        assertEquals(testCtx, expectedRouters, actualRouters, errMsg);

        final JsonArray expectedMiddlewares = expectedHttp.getJsonArray(DynamicConfiguration.MIDDLEWARES);
        final JsonArray actualMiddlewares = actualHttp.getJsonArray(DynamicConfiguration.MIDDLEWARES);
        Collections.sort((List<JsonObject>) expectedMiddlewares.getList(), sortByName);
        Collections.sort((List<JsonObject>) actualMiddlewares.getList(), sortByName);
        assertEquals(testCtx, expectedMiddlewares, actualMiddlewares, errMsg);

        final JsonArray expectedServices = expectedHttp.getJsonArray(DynamicConfiguration.SERVICES);
        final JsonArray actualServices = actualHttp.getJsonArray(DynamicConfiguration.SERVICES);
        Collections.sort((List<JsonObject>) expectedServices.getList(), sortByName);
        Collections.sort((List<JsonObject>) actualServices.getList(), sortByName);
        assertEquals(testCtx, expectedServices, actualServices, errMsg);
        testCtx.completeNow();
    }

    @ParameterizedTest
    @MethodSource("getObjByKeyWithValueTestData")
    void getObjByKeyWithValueTest(
        String name, JsonArray arr, String key, String value, JsonObject expected,
        Vertx vertx, VertxTestContext testCtx
    ) {
        final String errMsg = String.format("'%s' failed:\nArray: '%s'\nKey: '%s'\nValue: '%s'",
            name, arr != null ? arr.encodePrettily() : arr, key, value);
        assertEquals(testCtx, expected, DynamicConfiguration.getObjByKeyWithValue(arr, key, value), errMsg);
        testCtx.completeNow();
    }

}

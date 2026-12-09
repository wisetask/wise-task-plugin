package ru.leti.wise.task.plugin.it;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.leti.wise.task.plugin.PluginGrpc;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.plugin.PluginServiceGrpc;
import ru.leti.wise.task.plugin.domain.GraphType;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.domain.PluginType;
import ru.leti.wise.task.plugin.repository.PluginRepository;
import ru.leti.wise.task.plugin.service.PluginValidationService;
import ru.leti.wise.task.plugin.service.grpc.GraphGrpcService;
import ru.leti.wise.task.plugin.service.grpc.PluginGrpcService;
import ru.leti.wise.task.pagination.Pagination;

import java.time.Instant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {"spring.grpc.server.port=0", "spring.liquibase.change-log=classpath:/db/database-changelog.xml"})
@Testcontainers
class PluginGrpcIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired PluginGrpcService grpcService;
    @Autowired PluginRepository repository;
    @MockitoBean PluginValidationService validationService;
    @MockitoBean GraphGrpcService graphGrpcService;

    private Server server;
    private ManagedChannel channel;
    private PluginServiceGrpc.PluginServiceBlockingStub client;

    @BeforeEach
    void startGrpc() throws Exception {
        server = ServerBuilder.forPort(0).addService(grpcService).build().start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        client = PluginServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void stopGrpc() throws Exception {
        channel.shutdownNow();
        server.shutdownNow();
        repository.deleteAll();
    }

    @Test
    void createAndReadPlugin() {
        String id = UUID.randomUUID().toString();
        String authorId = UUID.randomUUID().toString();
        byte[] jar = {1, 2, 3, 4};
        var plugin = PluginOuterClass.Plugin.newBuilder()
                .setId(id).setName("Connectivity").setDescription("Checks components")
                .setCategory("Graphs").setJarName("connectivity.jar")
                .setFile(Base64.getEncoder().encodeToString(jar)).setBeanName("connectivity")
                .setAuthorId(authorId).setGraphType(PluginOuterClass.GraphType.UNDIRECT)
                .setIsValid(true).setPluginType(PluginOuterClass.PluginType.GRAPH_PROPERTY)
                .setIsInternal(false).build();

        assertEquals(plugin, client.createPlugin(PluginGrpc.CreatePluginRequest.newBuilder().setPlugin(plugin).build()).getPlugin());

        var saved = repository.findById(UUID.fromString(id)).orElseThrow();
        assertEquals(plugin.getName(), saved.getName());
        assertEquals(plugin.getDescription(), saved.getDescription());
        assertEquals(plugin.getCategory(), saved.getCategory());
        assertEquals(plugin.getJarName(), saved.getJarName());
        assertArrayEquals(jar, saved.getFile());
        assertEquals(plugin.getBeanName(), saved.getBeanName());
        assertEquals(UUID.fromString(authorId), saved.getAuthorId());
        assertEquals(plugin.getGraphType().name(), saved.getGraphType().name());
        assertEquals(plugin.getPluginType().name(), saved.getPluginType().name());
        assertTrue(saved.getIsValid());
        assertFalse(saved.getIsInternal());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        var returned = client.getPlugin(PluginGrpc.GetPluginRequest.newBuilder().setId(id).build()).getPlugin();
        assertEquals(plugin.getId(), returned.getId());
        assertEquals(plugin.getName(), returned.getName());
        assertEquals(plugin.getDescription(), returned.getDescription());
        assertEquals(plugin.getCategory(), returned.getCategory());
        assertEquals(plugin.getJarName(), returned.getJarName());
        assertTrue(returned.getFile().isEmpty());
        assertEquals(plugin.getBeanName(), returned.getBeanName());
        assertEquals(plugin.getAuthorId(), returned.getAuthorId());
        assertEquals(plugin.getGraphType(), returned.getGraphType());
        assertEquals(plugin.getPluginType(), returned.getPluginType());
        assertEquals(plugin.getIsValid(), returned.getIsValid());
        assertEquals(plugin.getIsInternal(), returned.getIsInternal());
        assertEquals(saved.getCreatedAt(), Instant.ofEpochSecond(returned.getCreatedAt().getSeconds(), returned.getCreatedAt().getNanos()));
        assertEquals(saved.getUpdatedAt(), Instant.ofEpochSecond(returned.getUpdatedAt().getSeconds(), returned.getUpdatedAt().getNanos()));
    }

    @Test
    void createsPluginWithGeneratedIdWhenRequestDoesNotProvideOne() {
        var plugin = PluginOuterClass.Plugin.newBuilder()
                .setName("Plugin without id")
                .setDescription("Description")
                .setCategory("Graphs")
                .setJarName("plugin.jar")
                .setFile(Base64.getEncoder().encodeToString(new byte[]{1, 2, 3}))
                .setGraphType(PluginOuterClass.GraphType.UNDIRECT)
                .setPluginType(PluginOuterClass.PluginType.GRAPH_PROPERTY)
                .setIsValid(true)
                .setIsInternal(false)
                .build();

        var created = client.createPlugin(PluginGrpc.CreatePluginRequest.newBuilder()
                .setPlugin(plugin).build()).getPlugin();

        assertDoesNotThrow(() -> UUID.fromString(created.getId()));
        assertTrue(repository.existsById(UUID.fromString(created.getId())));
    }

    @Test
    void saveAndExecuteExternalPluginOnOneRandomGraph() throws IOException {
        String id = UUID.randomUUID().toString();
        byte[] jar = Files.readAllBytes(Path.of(System.getProperty("test.plugin.jar")));
        var plugin = PluginOuterClass.Plugin.newBuilder()
                .setId(id)
                .setName("Search induced wheel")
                .setDescription("Finds an induced wheel")
                .setCategory("Graphs")
                .setJarName("SearchInducedWheel")
                .setFile(Base64.getEncoder().encodeToString(jar))
                .setAuthorId(UUID.randomUUID().toString())
                .setGraphType(PluginOuterClass.GraphType.UNDIRECT)
                .setPluginType(PluginOuterClass.PluginType.GRAPH_PROPERTY)
                .setIsValid(true)
                .setIsInternal(false)
                .build();

        client.createPlugin(PluginGrpc.CreatePluginRequest.newBuilder().setPlugin(plugin).build());
        assertArrayEquals(jar, repository.findById(UUID.fromString(id)).orElseThrow().getFile());

        var graph = GraphUtils.randomGraph(6, 8, false);
        var response = client.executePluginOnGraphs(PluginGrpc.ExecutePluginOnGraphsRequest.newBuilder()
                .setPluginId(id)
                .addGraphs(graph)
                .build());

        assertEquals(1, response.getResultsCount());
        assertTrue(response.getResults(0).equals("true") || response.getResults(0).equals("false"),
                "GraphProperty must return a boolean result");
    }

    @Test
    void saveAndExecuteExternalNewGraphPluginOnTwoGraphs() throws IOException {
        String id = UUID.randomUUID().toString();
        byte[] jar;
        try (var input = getClass().getResourceAsStream("/plugins/EqualChromaticPolynomials.jar")) {
            assertNotNull(input);
            jar = input.readAllBytes();
        }
        var plugin = PluginOuterClass.Plugin.newBuilder()
                .setId(id)
                .setName("Equal chromatic polynomials")
                .setDescription("Checks whether two graphs have equal chromatic polynomials")
                .setCategory("Graphs")
                .setJarName("EqualChromaticPolynomials")
                .setFile(Base64.getEncoder().encodeToString(jar))
                .setAuthorId(UUID.randomUUID().toString())
                .setGraphType(PluginOuterClass.GraphType.UNDIRECT)
                .setPluginType(PluginOuterClass.PluginType.GRAPH_NEW_GRAPH)
                .setIsValid(true)
                .setIsInternal(false)
                .build();
        client.createPlugin(PluginGrpc.CreatePluginRequest.newBuilder().setPlugin(plugin).build());

        var graphs = List.of(GraphUtils.randomGraph(5, 6, false), GraphUtils.randomGraph(5, 6, false));
        var response = client.executePluginOnGraphs(PluginGrpc.ExecutePluginOnGraphsRequest.newBuilder()
                .setPluginId(id)
                .addAllGraphs(graphs)
                .build());

        assertEquals(1, response.getResultsCount());
        assertTrue(response.getResults(0).equals("true") || response.getResults(0).equals("false"));
    }

    @Test
    void executesInternalPluginWhenBeanNameDiffersOnlyByCase() {
        String pluginId = UUID.randomUUID().toString();
        repository.save(PluginEntity.builder()
                .id(UUID.fromString(pluginId))
                .name("k-factor")
                .beanName("kFactor")
                .graphType(GraphType.UNDIRECT)
                .pluginType(PluginType.GRAPH_PROPERTY)
                .isInternal(true)
                .isValid(true)
                .build());

        var response = client.executePluginOnGraphs(PluginGrpc.ExecutePluginOnGraphsRequest.newBuilder()
                .setPluginId(pluginId)
                .addGraphs(GraphUtils.randomGraph(6, 8, false))
                .build());

        assertEquals(1, response.getResultsCount());
        assertTrue(response.getResults(0).equals("true") || response.getResults(0).equals("false"));
    }

    @Test
    void getAllPluginsAppliesFiltersAndPagination() {
        var first = createPlugin(UUID.randomUUID().toString(), "Connectivity", true);
        createPlugin(UUID.randomUUID().toString(), "Other plugin", false);

        var response = client.getAllPlugins(PluginGrpc.GetAllPluginRequest.newBuilder()
                .setPagination(Pagination.PaginationRequest.newBuilder().setPage(0).setPageSize(1))
                .setFilter(PluginGrpc.PluginFilter.newBuilder().setName("connect"))
                .build());

        assertEquals(1, response.getItemsCount());
        assertEquals(first.getId(), response.getItems(0).getId());
        assertEquals(1, response.getPagination().getTotalCount());
        assertFalse(response.getPagination().getHasNext());
    }

    @Test
    void getPluginsByIdsReturnsStoredPlugins() {
        var first = createPlugin(UUID.randomUUID().toString(), "First", true);
        var second = createPlugin(UUID.randomUUID().toString(), "Second", true);

        var response = client.getPluginsByIds(PluginGrpc.PluginIds.newBuilder()
                .addPluginIds(first.getId()).addPluginIds(second.getId()).build());

        assertEquals(2, response.getPluginsCount());
        assertEquals(java.util.Set.of(first.getId(), second.getId()), response.getPluginsList().stream()
                .map(PluginOuterClass.Plugin::getId).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void updatePluginPersistsChangedFields() throws IOException {
        var original = createPlugin(UUID.randomUUID().toString(), "Original", true);
        var jar = Files.readAllBytes(Path.of(System.getProperty("test.plugin.jar")));
        var updated = original.toBuilder()
                .setName("Updated")
                .setDescription("Updated description")
                .setCategory("Updated category")
                .setFile(Base64.getEncoder().encodeToString(jar))
                .setJarName("SearchInducedWheel")
                .setIsValid(false)
                .build();

        var response = client.updatePlugin(PluginGrpc.UpdatePluginRequest.newBuilder()
                .setPlugin(updated).build()).getPlugin();
        var saved = repository.findById(UUID.fromString(original.getId())).orElseThrow();

        assertEquals(updated.getName(), response.getName());
        assertEquals(updated.getDescription(), saved.getDescription());
        assertEquals(updated.getCategory(), saved.getCategory());
        assertEquals(updated.getJarName(), saved.getJarName());
        assertArrayEquals(jar, saved.getFile());
        assertFalse(saved.getIsValid());
    }

    @Test
    void deletePluginRemovesStoredPlugin() {
        var plugin = createPlugin(UUID.randomUUID().toString(), "To delete", true);

        var response = client.deletePlugin(PluginGrpc.DeletePluginRequest.newBuilder()
                .setId(plugin.getId()).build());

        assertEquals(plugin.getId(), response.getId());
        assertFalse(repository.existsById(UUID.fromString(plugin.getId())));
    }

    @Test
    void validatePluginMarksStoredPluginAsValid() {
        var plugin = createPlugin(UUID.randomUUID().toString(), "Invalid", false);
        assertFalse(repository.findById(UUID.fromString(plugin.getId())).orElseThrow().getIsValid());

        var response = client.validatePlugin(PluginGrpc.ValidatePluginRequest.newBuilder()
                .setId(plugin.getId()).build());

        assertEquals(plugin.getId(), response.getId());
        assertTrue(repository.findById(UUID.fromString(plugin.getId())).orElseThrow().getIsValid());
    }

    @Test
    void checkPluginImplementationReturnsResultsForAllRuns() throws IOException {
        var jar = Files.readAllBytes(Path.of(System.getProperty("test.plugin.jar")));
        var plugin = createPlugin(UUID.randomUUID().toString(), "Implementation", true, jar, "SearchInducedWheel");
        when(graphGrpcService.getGraph(any(Integer.class), any(Integer.class), any(Boolean.class)))
                .thenAnswer(invocation -> GraphUtils.randomGraph(
                        invocation.getArgument(1), invocation.getArgument(0), invocation.getArgument(2)));

        var response = client.checkPluginImplementation(PluginGrpc.CheckPluginImplementationRequest.newBuilder()
                .setId(plugin.getId()).setFile(com.google.protobuf.ByteString.copyFrom(jar)).build());

        assertTrue(response.getImplementationResult().getResult());
        assertEquals(5, response.getImplementationResult().getGraphTestResultsCount());
        assertTrue(response.getImplementationResult().getGraphTestResultsList().stream()
                .allMatch(result -> result.getResult().equals(result.getOriginalResult())));
    }

    private PluginOuterClass.Plugin createPlugin(String id, String name, boolean valid) {
        return createPlugin(id, name, valid, new byte[]{1, 2, 3});
    }

    private PluginOuterClass.Plugin createPlugin(String id, String name, boolean valid, byte[] jar) {
        return createPlugin(id, name, valid, jar, "plugin.jar");
    }

    private PluginOuterClass.Plugin createPlugin(String id, String name, boolean valid, byte[] jar, String jarName) {
        var plugin = PluginOuterClass.Plugin.newBuilder()
                .setId(id).setName(name).setDescription("Description")
                .setCategory("Graphs").setJarName(jarName)
                .setFile(Base64.getEncoder().encodeToString(jar)).setBeanName("plugin")
                .setAuthorId(UUID.randomUUID().toString()).setGraphType(PluginOuterClass.GraphType.UNDIRECT)
                .setIsValid(valid).setPluginType(PluginOuterClass.PluginType.GRAPH_PROPERTY)
                .setIsInternal(false).build();
        client.createPlugin(PluginGrpc.CreatePluginRequest.newBuilder().setPlugin(plugin).build());
        return plugin;
    }
}

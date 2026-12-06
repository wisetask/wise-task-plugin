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
import ru.leti.wise.task.plugin.repository.PluginRepository;
import ru.leti.wise.task.plugin.service.PluginValidationService;
import ru.leti.wise.task.plugin.service.grpc.PluginGrpcService;

import java.time.Instant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"spring.grpc.server.port=0", "spring.liquibase.change-log=classpath:/db/database-changelog.xml"})
@Testcontainers
class PluginGrpcIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired PluginGrpcService grpcService;
    @Autowired PluginRepository repository;
    @MockitoBean PluginValidationService validationService;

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
}

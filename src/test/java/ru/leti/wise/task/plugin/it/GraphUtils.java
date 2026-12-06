package ru.leti.wise.task.plugin.it;

import com.google.protobuf.Timestamp;
import ru.leti.wise.task.graph.GraphOuterClass;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Graph fixtures based on the random graph generator in wise-task-graph. */
public final class GraphUtils {

    private GraphUtils() {
    }

    public static GraphOuterClass.Graph randomGraph(int vertexCount, int edgeCount, boolean direct) {
        if (vertexCount < 1 || edgeCount < 0) {
            throw new IllegalArgumentException("vertexCount must be positive and edgeCount nonnegative");
        }
        var now = Instant.now();
        var graph = GraphOuterClass.Graph.newBuilder()
                .setId(UUID.randomUUID().toString())
                .setAuthorId(UUID.randomUUID().toString())
                .setVertexCount(vertexCount)
                .setEdgeCount(edgeCount)
                .setIsDirect(direct)
                .setCreatedAt(Timestamp.newBuilder()
                        .setSeconds(now.getEpochSecond()).setNanos(now.getNano()));

        for (int i = 0; i < vertexCount; i++) {
            graph.addVertexList(GraphOuterClass.Vertex.newBuilder()
                    .setId(i)
                    .setColor(GraphOuterClass.Color.RED)
                    .setWeight(random(1, 15))
                    .setLabel(UUID.randomUUID().toString())
                    .setXCoordinate(random(1, 1000))
                    .setYCoordinate(random(1, 1000)));
        }
        for (int i = 0; i < edgeCount; i++) {
            int source = ThreadLocalRandom.current().nextInt(vertexCount);
            int target = ThreadLocalRandom.current().nextInt(vertexCount);
            int weight = random(1, 15);
            String label = UUID.randomUUID().toString();
            graph.addEdgeList(GraphOuterClass.Edge.newBuilder()
                    .setSource(source).setTarget(target).setColor(GraphOuterClass.Color.RED)
                    .setWeight(weight).setLabel(label));
            if (!direct) {
                graph.addEdgeList(GraphOuterClass.Edge.newBuilder()
                        .setSource(target).setTarget(source).setColor(GraphOuterClass.Color.RED)
                        .setWeight(weight).setLabel(label));
            }
        }
        return graph.build();
    }

    private static int random(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }
}

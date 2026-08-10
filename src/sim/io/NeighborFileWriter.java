package sim.io;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Writes the Cell Index Method's output in the assignment's format (point 5): one line per
 * particle, "[id id_of_neighbor_1 id_of_neighbor_2 ...]", or just "[id]" when it has no
 * neighbors - matching visualizer/test_data/neighbors.txt, which the visualizer already parses.
 */
public final class NeighborFileWriter {

    private NeighborFileWriter() {}

    public static void write(Path path, Map<Integer, List<Integer>> neighborsByParticle) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, List<Integer>> entry : neighborsByParticle.entrySet()) {
            sb.append('[').append(entry.getKey());
            for (int neighborId : entry.getValue()) {
                sb.append(' ').append(neighborId);
            }
            sb.append(']').append('\n');
        }

        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, sb.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
